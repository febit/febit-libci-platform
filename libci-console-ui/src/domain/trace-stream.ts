/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Slice } from "@/shared/trace/buffer";
import type { TraceSource, TraceSubscription } from "@/shared/trace/source";
import { buildAuthHeaders, signOut } from "@/api/client";
import { consumeSse } from "@/shared/http/sse";
import { GRACEFUL_RETRY_DELAY_MS, PAGE_LIMIT, RETRY_BASE_MS, RETRY_MAX, SSE_TIMEOUT_MS } from "@/shared/trace/config";
import { logger } from "@/shared/utils/logger";
import { isTracePage, toSlice } from "./trace-page";

export type TracePollResult = "live" | "terminal" | null;

export interface TraceStreamConfig {
  readonly logTag: string;
  readonly logContext: Record<string, unknown>;
  readonly fetchPage: (before?: number) => Promise<Slice>;
  readonly sseUrl: () => string;
  readonly poll?: {
    readonly intervalMs: number;
    readonly probe: () => Promise<TracePollResult>;
  };
}

export function createTraceSource(config: TraceStreamConfig): TraceSource {
  return {
    fetchLatest: () => config.fetchPage(),
    fetchBefore: before => config.fetchPage(before),
    subscribe(sink): TraceSubscription {
      let disposed = false;
      let finishedFlag = false;
      let controller: AbortController | null = null;
      let pollTimer: number | null = null;
      let retryTimer: number | null = null;
      let reconnectAttempts = 0;
      let gaveUp = false;
      let afterCursor = 0;
      let lastLineComplete = true;
      let serverUnavailable = false;

      const { logTag, logContext } = config;

      function isActive(): boolean {
        return !disposed && !finishedFlag;
      }

      function recordDelivery(slice: Slice): void {
        afterCursor = slice.anchor + slice.lines.length;
        lastLineComplete = slice.lastLineComplete !== false;
      }

      function resumeAfter(): number {
        return lastLineComplete ? afterCursor : afterCursor - 1;
      }

      function clearRetryTimer(): void {
        if (retryTimer != null) {
          clearTimeout(retryTimer);
          retryTimer = null;
        }
      }

      function stopPoll(): void {
        if (pollTimer != null) {
          clearInterval(pollTimer);
          pollTimer = null;
        }
      }

      function stopTransport(): void {
        clearRetryTimer();
        stopPoll();
        controller?.abort();
        controller = null;
      }

      function finish(): void {
        if (finishedFlag) {
          return;
        }
        finishedFlag = true;
        stopTransport();
        sink.onFinished();
      }

      function scheduleRetry(graceful = false): void {
        if (!isActive() || gaveUp) {
          return;
        }
        if (!graceful && reconnectAttempts >= RETRY_MAX) {
          gaveUp = true;
          return;
        }
        const delay = graceful ? GRACEFUL_RETRY_DELAY_MS : RETRY_BASE_MS * 2 ** reconnectAttempts;
        if (!graceful) {
          reconnectAttempts++;
        }
        clearRetryTimer();
        retryTimer = window.setTimeout(() => {
          retryTimer = null;
          startStream();
        }, delay);
      }

      function startStream(): void {
        if (!isActive() || gaveUp || controller) {
          return;
        }
        controller = new AbortController();
        const after = resumeAfter();
        const params = new URLSearchParams();
        if (after > 0) {
          params.set("after", String(after));
        }
        params.set("limit", String(PAGE_LIMIT));
        const url = `${config.sseUrl()}?${params.toString()}`;
        void consumeSse({
          url,
          headers: buildAuthHeaders(),
          signal: controller.signal,
          timeoutMs: SSE_TIMEOUT_MS,
          onEvent: (name, data, isJson) => {
            if (!isActive()) {
              return;
            }
            if (name !== "server_unavailable") {
              serverUnavailable = false;
            }
            if (name === "trace") {
              if (isJson === false || !isTracePage(data)) {
                logger.warn(logTag, "Ignoring malformed trace frame", logContext);
                return;
              }
              reconnectAttempts = 0;
              const slice = toSlice(data);
              recordDelivery(slice);
              sink.onSlice(slice);
              return;
            }
            if (name === "finished") {
              finish();
              return;
            }
            if (name === "server_unavailable" || name === "terminated") {
              if (name === "server_unavailable" && !serverUnavailable) {
                serverUnavailable = true;
                reconnectAttempts = 0;
                logger.info(logTag, "Server node unavailable, reconnecting gracefully", logContext);
              }
              controller?.abort();
              controller = null;
            }
          },
          onClose: () => {
            controller = null;
            if (isActive()) {
              scheduleRetry(serverUnavailable);
            }
          },
          onError: (error, status) => {
            controller = null;
            if (!isActive() || gaveUp) {
              return;
            }
            if (status === 401 || status === 403) {
              logger.warn(logTag, "Trace stream rejected, clearing sign-in state", { ...logContext, status });
              signOut();
              return;
            }
            sink.onError(error);
            scheduleRetry(serverUnavailable);
          },
        }).catch((error: unknown) => {
          controller = null;
          if (!isActive() || gaveUp) {
            return;
          }
          const wrapped = error instanceof Error ? error : new Error(String(error));
          logger.warn(logTag, "Trace stream failed outside the read loop", wrapped);
          sink.onError(wrapped);
        });
      }

      async function pollOnce(poll: NonNullable<TraceStreamConfig["poll"]>): Promise<void> {
        try {
          const result = await poll.probe();
          if (!isActive() || result == null) {
            return;
          }
          if (result === "live") {
            startStream();
            return;
          }
          const slice = await config.fetchPage();
          if (!isActive()) {
            return;
          }
          recordDelivery(slice);
          sink.onSnapshot(slice);
          finish();
        } catch (error: unknown) {
          if (isActive()) {
            sink.onError(error instanceof Error ? error : new Error("Failed to refresh trace status"));
          }
        }
      }

      function startPolling(): void {
        const poll = config.poll;
        if (!poll) {
          return;
        }
        void pollOnce(poll);
        pollTimer = window.setInterval(() => {
          if (isActive()) {
            void pollOnce(poll);
          }
        }, poll.intervalMs);
      }

      void (async () => {
        try {
          const slice = await config.fetchPage();
          if (disposed) {
            return;
          }
          recordDelivery(slice);
          sink.onSnapshot(slice);
          if (slice.finished) {
            finish();
            return;
          }
          if (config.poll) {
            startPolling();
          } else {
            startStream();
          }
        } catch (error: unknown) {
          if (!disposed) {
            sink.onError(error instanceof Error ? error : new Error("Failed to load trace snapshot"));
          }
        }
      })();

      return {
        dispose: () => {
          disposed = true;
          stopTransport();
        },
      };
    },
  };
}
