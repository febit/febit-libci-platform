/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
/** Rest placeholders keep their separators: `{*fullPath}` is multi-segment, so `/` must not become `%2F`. */
function encodeRest(value: unknown): string {
  return String(value)
    .split("/")
    .map(segment => encodeURIComponent(segment))
    .join("/");
}

export function expandUrl(
  url: string,
  params?: Record<string, unknown>,
): {
  path: string;
  query: Record<string, unknown>;
} {
  const rest: Record<string, unknown> = {};
  let path = url;
  if (params) {
    for (const [k, v] of Object.entries(params)) {
      if (v === undefined) {
        continue;
      }
      const placeholder = `{${k}}`;
      const restPlaceholder = `{*${k}}`;
      if (path.includes(restPlaceholder)) {
        path = path.split(restPlaceholder).join(encodeRest(v));
      } else if (path.includes(placeholder)) {
        path = path.split(placeholder).join(encodeURIComponent(String(v)));
      } else {
        rest[k] = v;
      }
    }
  }
  return { path, query: rest };
}
