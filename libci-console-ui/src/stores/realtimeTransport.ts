/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { ref, watch } from "vue";
import { toAuthorizationValue } from "@/shared/auth/authorization";
import { Jsonrpc2WebSocketProtocol, RpcError } from "@/shared/rpc/websocketProtocol";
import { logger } from "@/shared/utils/logger";
import { useAuthStore } from "@/stores/auth";
import { RealtimeError } from "./realtimeError";
import type { ConnectionStatus } from "./realtimeTypes";

const PING_INTERVAL = 10_000;
const PONG_TIMEOUT = 90_000;
const CONNECT_TIMEOUT = 15_000;
const MAX_RECONNECT_DELAY = 30_000;
// A connection must stay up this long before it counts as "recovered" and resets the backoff.
const STABLE_CONNECTION_MS = 5_000;
const PING_MISSES_BEFORE_CLOSE = 3;

// The transport only knows the raw socket state; "active" (connected + has subscriptions) is layered on by the store.
const RECONNECTABLE_STATUSES: ReadonlySet<ConnectionStatus> = new Set(["connecting", "connected"]);

const PING = "/v1/ping";
const AUTH = "/v1/auth";

// 4000-4999 is the application-defined close-code range; 1001 = GOING_AWAY.
export const CLOSE_NORMAL = 1000;
const CLOSE_GOING_AWAY = 1001;
export const CLOSE_AUTH_FAILED = 1008;
const CLOSE_CONNECT_TIMEOUT = 4000;
const CLOSE_PONG_TIMEOUT = 4001;

// Means "node temporarily unavailable" (shutdown / draining / overload): graceful-close, do not treat as an error.
const SYSTEM_UNAVAILABLE = "/v1/notification/system/unavailable";

export interface RealtimeTransport {
  status: Ref<ConnectionStatus>;
  isOnline: Ref<boolean>;
  retryCount: Ref<number>;
  error: Ref<RealtimeError | null>;
  connect: () => Promise<void>;
  disconnect: () => void;
  reauthenticate: () => Promise<void>;
  request: (method: string, params?: Record<string, unknown>) => Promise<unknown>;
  notify: (method: string, params?: unknown) => void;
  isConnected: () => boolean;
  closeWithGoingAway: (reason: string) => void;
  onOpen: (cb: () => void) => void;
  onNotification: (cb: (method: string, params: unknown) => void) => void;
  onAuthFailed: (cb: () => void) => void;
}

/**
 * The realtime transport: socket lifecycle, JSON-RPC protocol, heartbeat, exponential reconnect,
 * network listeners and re-authentication. It knows nothing about subscription batching or event
 * dispatch — those live in `useRealtimeStore`, which composes this transport and drives it through
 * `request`/`notify` while reacting to its `onOpen`/`onNotification`/`onAuthFailed` callbacks.
 */
export function useRealtimeTransport(): RealtimeTransport {
  const status = ref<ConnectionStatus>("idle");
  const retryCount = ref(0);
  const lastPongAt = ref(0);
  const error = ref<RealtimeError | null>(null);
  const isOnline = ref(typeof navigator !== "undefined" ? navigator.onLine : true);

  let networkPaused = false;
  let listenersBound = false;

  let socket: WebSocket | null = null;
  let connectedAt = 0;
  let missedPongs = 0;
  let pingTimer: ReturnType<typeof setInterval> | null = null;
  let reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  let connectTimer: ReturnType<typeof setTimeout> | null = null;

  // Set when the notification already triggered the graceful close, so the 1001 fallback branch does not log twice.
  let serverUnavailableNotified = false;
  let resubscribeFailed = false;
  // Sockets deliberately detached (`socket = null`) whose close events still belong to us.
  // Multiple node switches can overlap, so a single slot would lose ownership of the earlier ones.
  const detachingSockets = new Set<WebSocket>();

  const openCallbacks: (() => void)[] = [];
  const notificationCallbacks: ((method: string, params: unknown) => void)[] = [];
  const authFailedCallbacks: (() => void)[] = [];

  const protocol = new Jsonrpc2WebSocketProtocol({
    send: text => sendRaw(text),
  });
  protocol.onNotification("", (method, params) => {
    // Shutdown/draining is a transport concern, handled here; everything else is a subscription event.
    if (method === SYSTEM_UNAVAILABLE) {
      handleServerUnavailable();
      return;
    }
    for (const cb of notificationCallbacks) {
      cb(method, params);
    }
  });

  function isConnected(): boolean {
    return status.value === "connected";
  }

  function getEndpoint(): string {
    const proto = location.protocol === "https:" ? "wss:" : "ws:";
    // No credentials in the URL: the token only travels in WS auth frames.
    return `${proto}//${location.host}/api/ws/realtime`;
  }

  function sendRaw(text: string): void {
    if (!socket || socket.readyState !== WebSocket.OPEN) {
      // Must throw: a silent drop leaves the RPC pending for its 30s timeout instead of failing now.
      throw new Error("realtime socket is not open");
    }
    socket.send(text);
  }

  function onMessage(raw: string): void {
    protocol.handleMessage(raw);
  }

  // Shutdown / draining is not a connection error: reset backoff instead of escalating reconnect delay.
  function handleServerUnavailable(): void {
    logger.info(
      "realtime",
      "Server node unavailable (/v1/notification/system/unavailable), closing and scheduling a graceful reconnect",
    );
    retryCount.value = 0;
    serverUnavailableNotified = true;
    const ws = socket;
    socket = null;
    if (ws) {
      detachingSockets.add(ws);
    }
    try {
      ws?.close(CLOSE_GOING_AWAY, "server unavailable");
    } catch {}
  }

  function startPing(): void {
    if (networkPaused) {
      return;
    }
    stopPing();
    lastPongAt.value = Date.now();
    missedPongs = 0;
    pingTimer = setInterval(() => {
      if (Date.now() - lastPongAt.value > PONG_TIMEOUT) {
        // A throttled/backgrounded tab can miss one window: require consecutive misses before tearing down,
        // and stop the interval so it does not keep firing on a socket we are about to close.
        missedPongs++;
        if (missedPongs >= PING_MISSES_BEFORE_CLOSE) {
          stopPing();
          socket?.close(CLOSE_PONG_TIMEOUT, "pong timeout");
        }
        return;
      }
      missedPongs = 0;
      void protocol
        .request(PING, {})
        .then(() => {
          lastPongAt.value = Date.now();
          missedPongs = 0;
        })
        .catch(() => {});
    }, PING_INTERVAL);
  }

  function stopPing(): void {
    if (pingTimer) {
      clearInterval(pingTimer);
      pingTimer = null;
    }
  }

  function clearConnectTimer(): void {
    if (connectTimer) {
      clearTimeout(connectTimer);
      connectTimer = null;
    }
  }

  function clearReconnectTimer(): void {
    if (reconnectTimer) {
      clearTimeout(reconnectTimer);
      reconnectTimer = null;
    }
  }

  function scheduleReconnect(): void {
    if (networkPaused) {
      return;
    }
    clearReconnectTimer();
    const delay = Math.min(1000 * 2 ** retryCount.value, MAX_RECONNECT_DELAY);
    retryCount.value++;
    logger.warn("realtime", "Scheduling a realtime reconnect", { attempt: retryCount.value, delayMs: delay });
    reconnectTimer = setTimeout(() => {
      if (status.value === "disconnected") {
        void connect();
      }
    }, delay);
  }

  async function handleOpen(owner: WebSocket): Promise<void> {
    // The handshake is async: this socket may already be replaced/detached by the time it finishes.
    if (socket !== owner) {
      return;
    }
    // Only a successful auth turns the connection into "connected".
    const token = useAuthStore().token;
    if (!token) {
      onAuthFailed(new RealtimeError(401, "No token for realtime auth"));
      return;
    }
    try {
      await protocol.request(AUTH, { token: toAuthorizationValue(token) });
    } catch (err) {
      if (socket !== owner) {
        return;
      }
      // Only an explicit 401 stops reconnecting; a closed socket or timeout is transport failure, not an auth verdict.
      if (err instanceof RpcError && err.code === 401) {
        onAuthFailed(err);
        return;
      }
      logger.warn("realtime", "Realtime auth request failed, treating it as a transport fault", err);
      socket?.close();
      return;
    }
    if (socket !== owner || networkPaused || status.value === "idle") {
      return;
    }
    clearConnectTimer();
    status.value = "connected";
    // Do not reset the backoff here: an auth that succeeds and drops immediately must keep escalating.
    connectedAt = Date.now();
    // Reset the flag, or a leftover from the previous connection swallows this one's 1001 log.
    serverUnavailableNotified = false;
    resubscribeFailed = false;
    startPing();
    logger.info("realtime", "Realtime channel connected and authenticated");

    for (const cb of openCallbacks) {
      cb();
    }
  }

  // Re-authenticate on token renewal: the server-side session follows the new token, no reconnect needed.
  watch(
    () => useAuthStore().token,
    token => {
      if (token) {
        void reauthenticate();
      }
    },
  );

  async function reauthenticate(): Promise<void> {
    if (!isConnected()) {
      return;
    }
    const token = useAuthStore().token;
    if (!token) {
      return;
    }
    try {
      await protocol.request(AUTH, { token: toAuthorizationValue(token) });
      logger.info("realtime", "Realtime channel re-authenticated with the latest token");
    } catch (err) {
      if (err instanceof RpcError && err.code === 401) {
        onAuthFailed(err);
        return;
      }
      logger.warn("realtime", "Realtime re-authentication failed", err);
    }
  }

  function onAuthFailed(err: Error): void {
    status.value = "idle";
    error.value = new RealtimeError(401, err.message);
    logger.error("realtime", "Realtime authentication failed, stopping reconnect", err);
    // Without this the ping interval keeps firing on a null socket and every queued subscribe hangs forever.
    clearConnectTimer();
    clearReconnectTimer();
    stopPing();
    retryCount.value = 0;
    const ws = socket;
    socket = null;
    try {
      ws?.close(CLOSE_AUTH_FAILED, "auth failed");
    } catch {}
    protocol.clear();
    for (const cb of authFailedCallbacks) {
      cb();
    }
  }

  function handleMessage(event: MessageEvent<string>): void {
    onMessage(event.data);
  }

  function handleClose(event: CloseEvent | undefined, owner: WebSocket): void {
    if (socket !== owner) {
      if (!detachingSockets.has(owner)) {
        // A replaced socket's close can arrive after `connect()` installed a newer one: it must not tear down the live connection.
        logger.debug("realtime", "Ignoring a close event from a retired connection");
        return;
      }
      // Detached on purpose (graceful 1001 close); its close still drives the reconnect,
      // unless a newer connection was installed meanwhile — tearing that one down would orphan it.
      detachingSockets.delete(owner);
      if (socket != null) {
        logger.debug("realtime", "Detached connection closed after a newer one was installed; ignoring");
        return;
      }
    }
    // Only a connection that survived the stability window counts as a recovery; a rapid auth-then-drop loop
    // otherwise resets to the 1s floor forever.
    if (connectedAt > 0 && Date.now() - connectedAt >= STABLE_CONNECTION_MS) {
      retryCount.value = 0;
    }
    connectedAt = 0;
    clearConnectTimer();
    stopPing();
    // Reject every pending request, or the promises dangle.
    protocol.clear();

    socket = null;
    if (event?.code === CLOSE_GOING_AWAY) {
      if (serverUnavailableNotified) {
        serverUnavailableNotified = false;
      } else if (!resubscribeFailed) {
        logger.info(
          "realtime",
          "Realtime channel closed by the server (1001 going away); node unavailable, scheduling a graceful reconnect",
        );
      }
      // A failed resubscribe is our own fault, not a graceful node drain: keep escalating the backoff.
      if (!resubscribeFailed) {
        retryCount.value = 0;
      }
      resubscribeFailed = false;
    }
    if (RECONNECTABLE_STATUSES.has(status.value)) {
      status.value = "disconnected";
      if (networkPaused) {
        logger.info("realtime", "Realtime channel closed (offline); will reconnect when back online");
      } else {
        scheduleReconnect();
      }
    }
  }

  function bindNetworkListeners(): void {
    if (listenersBound || typeof window === "undefined") {
      return;
    }
    listenersBound = true;
    window.addEventListener("offline", handleOffline);
    window.addEventListener("online", handleOnline);
  }

  function handleOffline(): void {
    networkPaused = true;
    isOnline.value = false;
    stopPing();
    // Close the dangling connection right away, or a heartbeat timeout triggers a pointless reconnect.
    if (socket && (socket.readyState === WebSocket.CONNECTING || socket.readyState === WebSocket.OPEN)) {
      try {
        socket.close();
      } catch {
        // Ignore close errors.
      }
    }
  }

  function handleOnline(): void {
    isOnline.value = true;
    networkPaused = false;
    if (status.value === "disconnected") {
      void connect();
    }
  }

  async function connect(): Promise<void> {
    if (networkPaused) {
      status.value = "disconnected";
      return;
    }

    if (socket && (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING)) {
      return;
    }

    if (status.value === "connecting") {
      return;
    }

    bindNetworkListeners();
    status.value = "connecting";
    error.value = null;

    clearConnectTimer();
    connectTimer = setTimeout(() => {
      if (status.value === "connecting") {
        socket?.close(CLOSE_CONNECT_TIMEOUT, "connect timeout");
      }
    }, CONNECT_TIMEOUT);

    let ws: WebSocket;
    try {
      ws = new WebSocket(getEndpoint());
    } catch (e) {
      // A constructor failure would otherwise leave `connecting` forever with no socket to time out.
      clearConnectTimer();
      status.value = "disconnected";
      logger.warn("realtime", "Failed to create the realtime socket", e);
      scheduleReconnect();
      return;
    }
    socket = ws;
    ws.onopen = () => {
      void handleOpen(ws);
    };
    ws.onmessage = handleMessage;
    ws.onclose = event => handleClose(event, ws);
  }

  function disconnect(): void {
    clearConnectTimer();
    clearReconnectTimer();
    stopPing();
    detachingSockets.clear();
    connectedAt = 0;
    missedPongs = 0;
    protocol.clear();
    if (socket) {
      socket.close(CLOSE_NORMAL, "client disconnect");
      socket = null;
    }
    status.value = "idle";
    error.value = null;
    // Must reset here: the listeners are removed below, so a later `online` event can never clear the pause flag.
    networkPaused = false;
    isOnline.value = typeof navigator !== "undefined" ? navigator.onLine : true;
    if (listenersBound) {
      window.removeEventListener("offline", handleOffline);
      window.removeEventListener("online", handleOnline);
      listenersBound = false;
    }
  }

  return {
    status,
    isOnline,
    retryCount,
    error,
    connect,
    disconnect,
    reauthenticate,
    request: (method, params) => protocol.request(method, params),
    notify: (method, params) => protocol.notify(method, params),
    isConnected,
    closeWithGoingAway: reason => {
      resubscribeFailed = reason === "resubscribe failed";
      try {
        socket?.close(CLOSE_GOING_AWAY, reason);
      } catch {}
    },
    onOpen: cb => {
      openCallbacks.push(cb);
    },
    onNotification: cb => {
      notificationCallbacks.push(cb);
    },
    onAuthFailed: cb => {
      authFailedCallbacks.push(cb);
    },
  };
}
