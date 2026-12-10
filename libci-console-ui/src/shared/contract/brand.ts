/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
declare const __brand: unique symbol;
export type Brand<T, B extends string> = T & { readonly [__brand]: B };

export function brand<T, B extends string>(value: T): Brand<T, B> {
  return value as Brand<T, B>;
}

export function assertNever(x: never): never {
  throw new Error(`unhandled discriminant: ${JSON.stringify(x)}`);
}
