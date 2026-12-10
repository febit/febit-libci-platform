/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { logger } from "@/shared/utils/logger";

/** Defensive bound: a malformed emitter without line breaks must not grow memory indefinitely. */
const MAX_BUFFER_CHARS = 8 * 1024 * 1024;

export interface SseStreamOptions {
  url: string;
  headers?: Record<string, string>;
  onEvent?: (name: string, data: unknown, isJson?: boolean) => void;
  /** `status` is the HTTP status for a rejected connect; callers need it to tell auth failures from transport ones. */
  onError?: (err: Error, status?: number) => void;
  onClose?: () => void;
  signal?: AbortSignal;
  timeoutMs?: number;
}

interface SseFrame {
  event: string;
  data: string;
  /** Distinct from `data !== ""`: `data:` with an empty payload is a valid event. */
  hasData: boolean;
}

export async function consumeSse(opts: SseStreamOptions): Promise<void> {
  // The idle timer below only starts after headers arrive. A server that accepts the socket but never
  // responds would otherwise hang fetch forever and block the caller's reconnect path.
  const connectController = new AbortController();
  let connectTimedOut = false;
  let connectTimer: ReturnType<typeof setTimeout> | null = null;
  const abortFrom = (signal: AbortSignal | undefined): void => {
    if (!signal) {
      return;
    }
    if (signal.aborted) {
      connectController.abort();
      return;
    }
    signal.addEventListener("abort", () => connectController.abort(), { once: true });
  };
  abortFrom(opts.signal);
  if (opts.timeoutMs != null && opts.timeoutMs > 0) {
    connectTimer = setTimeout(() => {
      connectTimedOut = true;
      connectController.abort();
    }, opts.timeoutMs);
  }

  let response: Response;
  try {
    response = await fetch(opts.url, {
      headers: { Accept: "text/event-stream", ...opts.headers },
      signal: connectController.signal,
      cache: "no-store",
    });
  } catch (e) {
    if (connectTimer != null) {
      clearTimeout(connectTimer);
    }
    if (connectTimedOut) {
      opts.onError?.(new Error("SSE connect timeout"));
      return;
    }
    if (isAbort(e)) {
      opts.onClose?.();
      return;
    }
    opts.onError?.(e instanceof Error ? e : new Error("SSE connection failed"));
    return;
  }
  if (connectTimer != null) {
    clearTimeout(connectTimer);
  }

  if (!response.ok || !response.body) {
    opts.onError?.(new Error(`SSE connection failed (HTTP ${response.status})`), response.status);
    return;
  }

  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";
  let frame: SseFrame | null = null;

  let idleTimer: ReturnType<typeof setTimeout> | null = null;
  let timedOut = false;
  const clearIdleTimer = (): void => {
    if (idleTimer != null) {
      clearTimeout(idleTimer);
      idleTimer = null;
    }
  };
  const armIdleTimer = (): void => {
    if (opts.timeoutMs == null || opts.timeoutMs <= 0) {
      return;
    }
    clearIdleTimer();
    idleTimer = setTimeout(() => {
      timedOut = true;
      reader.cancel().catch(() => {});
    }, opts.timeoutMs);
  };
  armIdleTimer();

  const flush = (): void => {
    if (frame?.hasData) {
      const event = frame.event || "message";
      if (frame.data === "") {
        opts.onEvent?.(event, "", false);
      } else {
        let parsed: unknown = frame.data;
        let isJson = true;
        try {
          parsed = JSON.parse(frame.data) as unknown;
        } catch {
          isJson = false;
          logger.warn("sse", "SSE frame data is not JSON", { event });
        }
        opts.onEvent?.(event, parsed, isJson);
      }
    }
    frame = null;
  };

  const handleLine = (raw: string): void => {
    const line = raw.endsWith("\r") ? raw.slice(0, -1) : raw;
    if (line === "") {
      flush();
      return;
    }
    if (line.startsWith(":")) {
      return;
    }
    if (line.startsWith("event:")) {
      frame ??= { event: "message", data: "", hasData: false };
      frame.event = line.slice(6).trim();
      return;
    }
    if (line.startsWith("data:")) {
      frame ??= { event: "message", data: "", hasData: false };
      const chunk = line.slice(5);
      // SSE strips exactly one leading space; keeping the rest preserves indentation in log payloads.
      const value = chunk.startsWith(" ") ? chunk.slice(1) : chunk;
      frame.data = frame.hasData ? `${frame.data}\n${value}` : value;
      frame.hasData = true;
    }
  };

  try {
    for (;;) {
      const { done, value } = await reader.read();
      if (done) {
        break;
      }
      armIdleTimer();
      buffer += decoder.decode(value, { stream: true });
      // A stream without newlines (or one oversized event) must not grow the buffer without bound.
      if (buffer.length > MAX_BUFFER_CHARS) {
        throw new Error(`SSE frame exceeds ${MAX_BUFFER_CHARS} characters`);
      }
      let nl = buffer.indexOf("\n");
      while (nl !== -1) {
        handleLine(buffer.slice(0, nl));
        buffer = buffer.slice(nl + 1);
        nl = buffer.indexOf("\n");
      }
    }
    // SSE requires events to end with a blank line: a trailing partial frame on EOF/timeout is discarded.
    // Flushing it would emit truncated JSON, which consumers turn into a bogus page (cursor reset).
  } catch (e) {
    void reader.cancel().catch(() => {});
    clearIdleTimer();
    if (isAbort(e)) {
      opts.onClose?.();
      return;
    }
    opts.onError?.(e instanceof Error ? e : new Error("SSE read failed"));
    return;
  }

  clearIdleTimer();
  if (timedOut) {
    opts.onError?.(new Error("SSE idle timeout"));
  } else {
    opts.onClose?.();
  }
}

function isAbort(e: unknown): boolean {
  return e instanceof DOMException && e.name === "AbortError";
}
