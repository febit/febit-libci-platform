/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export type ConnectionStatus = "idle" | "connecting" | "connected" | "active" | "disconnected";

export interface RealtimeMessage {
  method: string;
  params: Record<string, unknown>;
}

export type EventHandler = (msg: RealtimeMessage) => void;
