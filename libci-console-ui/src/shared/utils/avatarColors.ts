/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { CSSProperties } from "vue";

import { fnv1aHash } from "./hash";

export type AvatarTheme = "light" | "dark";

/** Must intersect CSSProperties: Vue's StyleValue needs the CSS-variable index signature, a plain literal fails. */
export type AvatarColors = CSSProperties & {
  color: string;
  backgroundColor: string;
};

const FOREGROUND = "#ffffff";

export const AVATAR_PALETTES: Record<AvatarTheme, readonly [AvatarColors, ...AvatarColors[]]> = {
  light: [
    { color: FOREGROUND, backgroundColor: "#4f719e" },
    { color: FOREGROUND, backgroundColor: "#3a7596" },
    { color: FOREGROUND, backgroundColor: "#29788b" },
    { color: FOREGROUND, backgroundColor: "#247b7b" },
    { color: FOREGROUND, backgroundColor: "#347b65" },
    { color: FOREGROUND, backgroundColor: "#4f7950" },
    { color: FOREGROUND, backgroundColor: "#70699d" },
    { color: FOREGROUND, backgroundColor: "#866290" },
    { color: FOREGROUND, backgroundColor: "#9c5f5a" },
    { color: FOREGROUND, backgroundColor: "#976346" },
    { color: FOREGROUND, backgroundColor: "#8c6938" },
    { color: FOREGROUND, backgroundColor: "#7a7036" },
    { color: FOREGROUND, backgroundColor: "#9a5e6c" },
  ],
  dark: [
    { color: FOREGROUND, backgroundColor: "#5476a3" },
    { color: FOREGROUND, backgroundColor: "#3f7a9b" },
    { color: FOREGROUND, backgroundColor: "#307e90" },
    { color: FOREGROUND, backgroundColor: "#2b8080" },
    { color: FOREGROUND, backgroundColor: "#3a806a" },
    { color: FOREGROUND, backgroundColor: "#537e55" },
    { color: FOREGROUND, backgroundColor: "#756ea2" },
    { color: FOREGROUND, backgroundColor: "#8b6895" },
    { color: FOREGROUND, backgroundColor: "#a1645f" },
    { color: FOREGROUND, backgroundColor: "#9d684b" },
    { color: FOREGROUND, backgroundColor: "#916e3d" },
    { color: FOREGROUND, backgroundColor: "#7f753b" },
    { color: FOREGROUND, backgroundColor: "#9f6371" },
  ],
};

export function avatarColors(name: string, theme: AvatarTheme = "light"): AvatarColors {
  const key = name.trim();
  const list = AVATAR_PALETTES[theme];
  const index = key ? fnv1aHash(key) % list.length : 0;
  return list[index] ?? AVATAR_PALETTES.light[0];
}

export function avatarText(name: string): string {
  const key = name.trim();
  if (!key) {
    return "?";
  }
  const words = key.split(/[\s\-_.]+/).filter(Boolean);
  if (words.length > 1) {
    return words
      .slice(0, 3)
      .map(w => w.charAt(0).toUpperCase())
      .join("");
  }
  return key.charAt(0).toUpperCase() + key.charAt(1).toLowerCase();
}
