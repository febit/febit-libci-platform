/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { expect } from "vitest";

export class FakeWebSocket {
  static instances: FakeWebSocket[] = [];
  static CONNECTING = 0;
  static OPEN = 1;
  static CLOSING = 2;
  static CLOSED = 3;

  readyState = FakeWebSocket.CONNECTING;
  sent: string[] = [];
  onopen: (() => void) | null = null;
  onmessage: ((ev: { data: string }) => void) | null = null;
  onerror: (() => void) | null = null;
  onclose: ((ev: { code: number; reason: string }) => void) | null = null;

  constructor(public url: string) {
    FakeWebSocket.instances.push(this);
  }

  send(data: string): void {
    this.sent.push(data);
  }

  close(code = 1000, reason = ""): void {
    this.readyState = FakeWebSocket.CLOSED;
    this.onclose?.({ code, reason });
  }
}

export interface SentRequest {
  method?: string;
  id?: string;
  params?: Record<string, unknown>;
}

export function openSocket(ws = FakeWebSocket.instances.at(-1)!): FakeWebSocket {
  ws.readyState = FakeWebSocket.OPEN;
  ws.onopen?.();
  return ws;
}

export function sentMessages(ws: FakeWebSocket): SentRequest[] {
  return ws.sent.map(s => JSON.parse(s));
}

export function ackRequest(ws: FakeWebSocket, method: string): void {
  const msg = sentMessages(ws).find(m => m.method === method);
  expect(msg).toBeDefined();
  ws.onmessage?.({ data: JSON.stringify({ id: msg?.id, result: {} }) });
}

export function ackAll(ws: FakeWebSocket, method: string): void {
  const msgs = sentMessages(ws).filter(m => m.method === method);
  expect(msgs.length).toBeGreaterThan(0);
  for (const m of msgs) {
    ws.onmessage?.({ data: JSON.stringify({ id: m.id, result: {} }) });
  }
}

export function emitEvent<T>(ws: FakeWebSocket, method: string, params: T): void {
  ws.onmessage?.({ data: JSON.stringify({ method, params }) });
}
