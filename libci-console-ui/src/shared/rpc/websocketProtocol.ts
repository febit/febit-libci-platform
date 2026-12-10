/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// Protocol: JSON-RPC 2.0 over WebSocket, wire-compatible with febit-commons-jsonrpc2 (Jsonrpc2Message); heartbeat/reconnect are the caller's.
import { logger } from "@/shared/utils/logger";

export interface Jsonrpc2Message {
  jsonrpc?: "2.0";
  id?: number | string;
  method?: string;
  params?: unknown;
  result?: unknown;
  error?: { code: number; message: string; data?: unknown };
}

export interface RpcErrorDetail {
  code: number;
  message: string;
  data?: unknown;
}

export class RpcError extends Error {
  readonly code: number;
  readonly data?: unknown;

  constructor(detail: RpcErrorDetail) {
    super(detail.message);
    this.name = "RpcError";
    this.code = detail.code;
    this.data = detail.data;
  }
}

/** Contract: the caller guarantees the socket is open. */
export interface RpcTransport {
  send: (text: string) => void;
}

/** Contract: `method` is the full notification name. */
export type NotificationHandler = (method: string, params: unknown) => void;

interface PendingRequest {
  resolve: (value: unknown) => void;
  reject: (err: Error) => void;
  timer: ReturnType<typeof setTimeout>;
}

const REQUEST_TIMEOUT = 30_000;

export class Jsonrpc2WebSocketProtocol {
  private idSeq = 1;
  private readonly pending = new Map<number, PendingRequest>();
  private readonly notificationHandlers: Array<{ prefix: string; handler: NotificationHandler }> = [];

  constructor(private readonly transport: RpcTransport) {}

  /** Contract: `params` is a plain object (backend FLATTEN_OBJECT binding); rejects on 30s timeout or when the transport is cleared. */
  request(method: string, params?: Record<string, unknown>): Promise<unknown> {
    const id = this.idSeq++;
    return new Promise((resolve, reject) => {
      const timer = setTimeout(() => {
        this.pending.delete(id);
        reject(new RpcError({ code: 408, message: `request timeout: ${method}` }));
      }, REQUEST_TIMEOUT);
      this.pending.set(id, { resolve, reject, timer });
      try {
        this.send({
          jsonrpc: "2.0",
          id,
          method,
          ...(params === undefined ? {} : { params }),
        });
      } catch (e) {
        // A synchronous transport failure would otherwise leave the entry and its 30s timer behind.
        clearTimeout(timer);
        this.pending.delete(id);
        reject(e instanceof Error ? e : new Error(String(e)));
      }
    });
  }

  notify(method: string, params?: unknown): void {
    try {
      this.send({
        jsonrpc: "2.0",
        method,
        ...(params === undefined ? {} : { params }),
      });
    } catch (e) {
      // Notifications are fire-and-forget: a send/serialize failure must not abort the caller's cleanup loop.
      logger.warn("rpc", "Failed to send a notification", { method }, e);
    }
  }

  onNotification(prefix: string, handler: NotificationHandler): () => void {
    const entry = { prefix, handler };
    this.notificationHandlers.push(entry);
    return () => {
      const i = this.notificationHandlers.indexOf(entry);
      if (i >= 0) {
        this.notificationHandlers.splice(i, 1);
      }
    };
  }

  handleMessage(raw: string): void {
    let msg: Jsonrpc2Message;
    try {
      msg = JSON.parse(raw);
    } catch (e) {
      logger.warn("rpc", "Discarded malformed frame", { rawLength: raw.length }, e);
      return;
    }
    if (msg.id != null && (msg.result !== undefined || msg.error != null)) {
      this.handleResponse(msg);
      return;
    }
    if (msg.method) {
      this.handleNotification(msg.method, msg.params);
    }
  }

  clear(): void {
    for (const { reject, timer } of this.pending.values()) {
      clearTimeout(timer);
      reject(new RpcError({ code: -32000, message: "connection closed" }));
    }
    this.pending.clear();
  }

  private handleResponse(msg: Jsonrpc2Message): void {
    const id = Number(msg.id);
    const pending = this.pending.get(id);
    if (!pending) {
      return;
    }
    clearTimeout(pending.timer);
    this.pending.delete(id);
    if (msg.error) {
      pending.reject(new RpcError({ code: msg.error.code, message: msg.error.message, data: msg.error.data }));
    } else {
      pending.resolve(msg.result);
    }
  }

  private handleNotification(method: string, params: unknown): void {
    for (const { prefix, handler } of this.notificationHandlers) {
      if (!method.startsWith(prefix)) {
        continue;
      }
      try {
        handler(method, params);
      } catch (e) {
        // One failing subscriber must not starve the others.
        logger.warn("rpc", "Notification handler failed", { method }, e);
      }
    }
  }

  private send(msg: Jsonrpc2Message): void {
    this.transport.send(JSON.stringify(msg));
  }
}
