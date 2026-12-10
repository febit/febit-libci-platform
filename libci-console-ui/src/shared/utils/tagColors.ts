/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import {
  converter,
  formatRgb,
  modeLrgb,
  modeOklab,
  modeOklch,
  modeRgb,
  modeXyz65,
  toGamut,
  useMode,
  wcagContrast,
} from "culori/fn";
import { fnv1aHash } from "./hash";

useMode(modeRgb);
useMode(modeXyz65);
useMode(modeOklab);
useMode(modeOklch);
useMode(modeLrgb);

const toOklch = converter("oklch");

const toGamutRgb = toGamut("rgb", "oklch");

function parseHexBase(hex: string): { mode: "rgb"; r: number; g: number; b: number } | null {
  const m = /^#([0-9a-f]{6})$/i.exec(hex);
  const value = m?.[1];
  if (!value) {
    return null;
  }
  const n = Number.parseInt(value, 16);
  return {
    mode: "rgb",
    r: ((n >> 16) & 255) / 255,
    g: ((n >> 8) & 255) / 255,
    b: (n & 255) / 255,
  };
}

export interface TagColorResult {
  bg: string;
  color: string;
  border: string;
}

export const NEUTRAL: Record<"light" | "dark", TagColorResult> = {
  light: { bg: "#eef1f4", color: "#56647a", border: "#dfe4ea" },
  dark: { bg: "#2c3138", color: "#c5ccd6", border: "#3c434d" },
};

const MIN_CONTRAST = 4.5;

const MIN_CHROMA = 0.05;

interface OklchSpec {
  mode: "oklch";
  l: number;
  c: number;
  h: number;
}

function oklchSpec(l: number, c: number, h: number): OklchSpec {
  return { mode: "oklch", l, c, h };
}

function toRgbCss(spec: OklchSpec): string {
  return formatRgb(toGamutRgb(spec));
}

export function tagColors(baseColor: string, theme: "light" | "dark"): TagColorResult {
  const parsed = parseHexBase(baseColor);
  if (!parsed) {
    return NEUTRAL[theme];
  }

  const color = toOklch(parsed);
  const hue = color?.h;
  if (!color || hue === undefined || Number.isNaN(hue)) {
    return NEUTRAL[theme];
  }

  const chroma = Math.max(color.c, MIN_CHROMA);
  const baseL = color.l;

  if (theme === "light") {
    const bg = oklchSpec(0.94, Math.min(chroma * 0.8, 0.14), hue);
    const fg = oklchSpec(baseL, chroma, hue);
    const border = oklchSpec(0.82, Math.min(chroma, 0.18), hue);
    return {
      bg: toRgbCss(bg),
      color: toRgbCss(adjustForContrast(bg, fg, theme, hue)),
      border: toRgbCss(border),
    };
  }

  const bg = oklchSpec(Math.min(baseL * 0.58, 0.35), Math.min(chroma * 0.8, 0.16), hue);
  const fg = oklchSpec(0.86, Math.min(chroma * 1.05, 0.22), hue);
  const border = oklchSpec(0.52, Math.min(chroma, 0.18), hue);
  return {
    bg: toRgbCss(bg),
    color: toRgbCss(adjustForContrast(bg, fg, theme, hue)),
    border: toRgbCss(border),
  };
}

const AUTO_TAG_BASE_COLORS = ["#4f719e", "#70699d", "#247b7b", "#9a5e6c", "#7a7036", "#976346"] as const;

/** Stable categorical base colour for free-text tags, before light/dark derivation. */
export function autoTagBaseColor(text: string): string {
  const key = text.trim();
  const index = key ? fnv1aHash(key) % AUTO_TAG_BASE_COLORS.length : 0;
  return AUTO_TAG_BASE_COLORS[index] ?? AUTO_TAG_BASE_COLORS[0];
}

/** Same label stays the same colour across rows and reloads. */
export function autoTagColor(text: string, theme: "light" | "dark"): TagColorResult {
  return tagColors(autoTagBaseColor(text), theme);
}

function adjustForContrast(bg: OklchSpec, fg: OklchSpec, theme: "light" | "dark", hue: number): OklchSpec {
  let current = fg;
  let guard = 0;
  while (wcagContrast(toRgbCss(current), toRgbCss(bg)) < MIN_CONTRAST && guard < 8) {
    const delta = theme === "light" ? -0.06 : 0.06;
    current = oklchSpec(current.l + delta, current.c, hue);
    guard += 1;
  }
  return current;
}

export interface FillWithText {
  fill: string;
  text: string;
}

/** Filled buttons keep white labels: darken the fill until it clears AA. */
export function readableFill(fill: string): FillWithText {
  const white = "#ffffff";
  if (wcagContrast(fill, white) >= MIN_CONTRAST) {
    return { fill, text: white };
  }
  const base = toOklch(fill);
  if (!base || base.h === undefined) {
    return { fill, text: white };
  }
  let lightness = base.l;
  let adjusted = fill;
  while (wcagContrast(adjusted, white) < MIN_CONTRAST && lightness > 0.05) {
    lightness -= 0.01;
    adjusted = toRgbCss(oklchSpec(lightness, base.c, base.h));
  }
  return { fill: adjusted, text: white };
}
