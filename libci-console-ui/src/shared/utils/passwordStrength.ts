/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export const PASSWORD_STRENGTH_LEVELS = ["veryWeak", "weak", "fair", "strong"] as const;

export type PasswordStrengthLevel = (typeof PASSWORD_STRENGTH_LEVELS)[number];

export const PASSWORD_STRENGTH_SUGGESTIONS = [
  "tooShort",
  "avoidCommon",
  "avoidPersonal",
  "avoidSequence",
  "avoidRepeat",
  "avoidNumeric",
  "addVariety",
  "lengthen",
] as const;

export type PasswordStrengthSuggestion = (typeof PASSWORD_STRENGTH_SUGGESTIONS)[number];

export interface PasswordStrengthResult {
  level: PasswordStrengthLevel;
  suggestions: readonly PasswordStrengthSuggestion[];
}

const COMMON_PASSWORDS = new Set([
  "000000",
  "111111",
  "123123",
  "123456",
  "1234567",
  "12345678",
  "123456789",
  "1234567890",
  "abc123",
  "abcdef",
  "admin",
  "admin123",
  "administrator",
  "asdfghjkl",
  "baseball",
  "changeme",
  "default",
  "docker",
  "dragon",
  "football",
  "gitea",
  "github",
  "gitlab",
  "guest",
  "iloveyou",
  "jenkins",
  "letmein",
  "libci",
  "master",
  "monkey",
  "passw0rd",
  "password",
  "password1",
  "princess",
  "qwerty",
  "qwerty123",
  "qwertyuiop",
  "root",
  "runner",
  "secret",
  "sunshine",
  "test",
  "test123",
  "toor",
  "welcome",
  "welcome1",
  "zxcvbnm",
  "p@ssw0rd",
]);

const SEQUENCES = ["0123456789", "abcdefghijklmnopqrstuvwxyz", "qwertyuiop", "asdfghjkl", "zxcvbnm"];

const MIN_COMMON_FRAGMENT = 6;

const MIN_LENGTH = 8;
const MIN_PERSONAL_LENGTH = 3;
const MIN_SEQUENCE_LENGTH = 4;
const SUGGESTION_LIMIT = 2;

const POOL_LOWER = 26;
const POOL_UPPER = 26;
const POOL_DIGIT = 10;
const POOL_SYMBOL = 33;

const BITS_WEAK = 28;
const BITS_FAIR = 48;
const BITS_STRONG = 72;
// Capped, not zeroed: length still counts.
const BITS_CAP_COMMON = 8;
const BITS_CAP_SHORT = 24;
const BITS_CAP_PERSONAL = 20;
const FACTOR_SEQUENCE = 0.5;
const FACTOR_REPEAT = 0.5;
const FACTOR_NUMERIC_ONLY = 0.5;
const FACTOR_FEW_CLASSES = 0.8;

const REPEAT_PATTERN = /(.)\1{2,}|(.{2,})\2/;

const CHAR_CLASSES = [
  { pattern: /[a-z]/, pool: POOL_LOWER },
  { pattern: /[A-Z]/, pool: POOL_UPPER },
  { pattern: /\d/, pool: POOL_DIGIT },
  { pattern: /[^A-Z0-9]/i, pool: POOL_SYMBOL },
] as const;

function charClassCount(password: string): number {
  return CHAR_CLASSES.reduce((count, { pattern }) => count + (pattern.test(password) ? 1 : 0), 0);
}

function poolSize(password: string): number {
  return CHAR_CLASSES.reduce((size, { pattern, pool }) => size + (pattern.test(password) ? pool : 0), 0);
}

function hasSequence(lowered: string): boolean {
  return SEQUENCES.some(seq => {
    for (let i = 0; i + MIN_SEQUENCE_LENGTH <= seq.length; i++) {
      const piece = seq.slice(i, i + MIN_SEQUENCE_LENGTH);
      const reversed = [...piece].reverse().join("");
      if (lowered.includes(piece) || lowered.includes(reversed)) {
        return true;
      }
    }
    return false;
  });
}

function hasRepeat(lowered: string): boolean {
  return REPEAT_PATTERN.test(lowered);
}

function containsPersonal(lowered: string, personal: readonly string[]): boolean {
  return personal.some(token => {
    const normalized = token.trim().toLowerCase();
    return normalized.length >= MIN_PERSONAL_LENGTH && lowered.includes(normalized);
  });
}

function hitsCommonPassword(lowered: string): boolean {
  if (COMMON_PASSWORDS.has(lowered)) {
    return true;
  }
  for (const word of COMMON_PASSWORDS) {
    if (word.length >= MIN_COMMON_FRAGMENT && lowered.includes(word)) {
      return true;
    }
  }
  return false;
}

export function evaluatePasswordStrength(password: string, personal: readonly string[] = []): PasswordStrengthResult {
  const lowered = password.toLowerCase();
  const length = [...password].length;

  const common = hitsCommonPassword(lowered);
  const personalHit = containsPersonal(lowered, personal);
  const sequence = hasSequence(lowered);
  const repeat = hasRepeat(lowered);
  const numericOnly = /^\d+$/.test(password);
  const classes = charClassCount(password);

  const bits = length * Math.log2(poolSize(password) || POOL_LOWER);
  let effective = bits;
  if (common) {
    effective = Math.min(effective, BITS_CAP_COMMON);
  }
  if (personalHit) {
    effective = Math.min(effective, BITS_CAP_PERSONAL);
  }
  if (length < MIN_LENGTH) {
    effective = Math.min(effective, BITS_CAP_SHORT);
  }
  if (sequence) {
    effective *= FACTOR_SEQUENCE;
  }
  if (repeat) {
    effective *= FACTOR_REPEAT;
  }
  if (numericOnly) {
    effective *= FACTOR_NUMERIC_ONLY;
  }
  if (classes <= 2) {
    effective *= FACTOR_FEW_CLASSES;
  }

  const suggestions: PasswordStrengthSuggestion[] = [];
  if (length < MIN_LENGTH) {
    suggestions.push("tooShort");
  }
  if (common) {
    suggestions.push("avoidCommon");
  }
  if (personalHit) {
    suggestions.push("avoidPersonal");
  }
  if (sequence) {
    suggestions.push("avoidSequence");
  }
  if (repeat) {
    suggestions.push("avoidRepeat");
  }
  if (numericOnly) {
    suggestions.push("avoidNumeric");
  }
  if (classes <= 2) {
    suggestions.push("addVariety");
  }

  const level = levelOf(effective);
  if (level !== "strong" && suggestions.length === 0) {
    suggestions.push("lengthen");
  }
  return {
    level,
    suggestions: level === "strong" ? [] : suggestions.slice(0, SUGGESTION_LIMIT),
  };
}

function levelOf(bits: number): PasswordStrengthLevel {
  if (bits < BITS_WEAK) {
    return "veryWeak";
  }
  if (bits < BITS_FAIR) {
    return "weak";
  }
  if (bits < BITS_STRONG) {
    return "fair";
  }
  return "strong";
}
