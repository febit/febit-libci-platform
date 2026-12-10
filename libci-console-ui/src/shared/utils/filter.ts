/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
function isPlainObject(v: unknown): v is Record<string, unknown> {
  return typeof v === "object" && v !== null && !Array.isArray(v);
}

export function isDefaultValue(value: unknown, def: unknown): boolean {
  if (Array.isArray(value) && Array.isArray(def)) {
    return value.length === def.length && value.every((v, i) => Object.is(v, def[i]));
  }
  // Structural: the picker returns a new reference each time, so Object.is alone would mark an unchanged range active.
  if (isPlainObject(value) && isPlainObject(def)) {
    const vk = Object.keys(value);
    const dk = Object.keys(def);
    return vk.length === dk.length && vk.every(k => Object.is(value[k], def[k]));
  }
  return Object.is(value, def);
}
