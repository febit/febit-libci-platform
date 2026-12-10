/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { RunnerTokenVO } from "@/api/schema";

export interface RunnerTokenSnippetContext {
  token?: RunnerTokenVO | null;
  runnerName?: string;
  origin: string;
}

/** Drops milliseconds so the value matches the RFC3339 form Go writes into config.toml. */
export function rfc3339(value?: string): string {
  if (!value) {
    return "";
  }
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return "";
  }
  return date.toISOString().replace(/\.\d{3}Z$/, "Z");
}

function runnerNameOf(ctx: RunnerTokenSnippetContext): string {
  return ctx.runnerName?.trim() || "runner";
}

/**
 * The full non-interactive register command. A `glrt-` token still goes through `runners/verify`, and the runner
 * backfills `id` / `token_obtained_at` / `token_expires_at`; `--name` is mandatory in non-interactive mode.
 */
export function buildRegisterCommand(ctx: RunnerTokenSnippetContext): string {
  return [
    "gitlab-runner register --non-interactive",
    `  --url ${ctx.origin}`,
    `  --token ${ctx.token?.token ?? ""}`,
    `  --name ${runnerNameOf(ctx)}`,
    "  --executor docker",
    "  --docker-image alpine:3.20",
  ].join(" \\\n");
}

/**
 * A hand-written `[[runners]]` block. Both timestamps are emitted: `token_expires_at` without
 * `token_obtained_at` makes the runner compute the renewal instant from year 1 and renew in a loop.
 */
export function buildTomlSnippet(ctx: RunnerTokenSnippetContext): string {
  return [
    "[[runners]]",
    `  id = ${ctx.token?.id ?? 0}`,
    `  name = "${runnerNameOf(ctx)}"`,
    `  url = "${ctx.origin}"`,
    `  token = "${ctx.token?.token ?? ""}"`,
    `  token_obtained_at = ${rfc3339(ctx.token?.tokenObtainedAt)}`,
    `  token_expires_at = ${rfc3339(ctx.token?.tokenExpiresAt)}`,
    '  executor = "docker"',
    "  [runners.docker]",
    '    image = "alpine:3.20"',
  ].join("\n");
}
