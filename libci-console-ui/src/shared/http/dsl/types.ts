/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Pageable } from "@/shared/contract";
import type { Source } from "@/shared/source";

export type HttpMethod = "GET" | "POST" | "PUT" | "PATCH" | "DELETE";

export type ApiHeaders = Record<string, string | number | boolean>;

export interface Endpoint<
  R,
  B,
  BA,
  P,
  U extends string = string,
  S extends boolean = boolean,
  G extends boolean = boolean,
  M extends HttpMethod = HttpMethod,
> {
  method: M;
  url: U;
  source: S;
  paged: G;
  _body?: (v: unknown) => unknown;
  _decode?: (v: unknown) => unknown;
  _transform?: Record<string, (v: unknown) => unknown>;
  _r: (r: R) => void;
  _b: (b: B) => void;
  _ba: (ba: BA) => void;
  _p: (p: P) => void;
}

export type PathKeys<U extends string> = U extends `${string}{*${infer K}}${infer Rest}`
  ? [K, ...PathKeys<Rest>]
  : U extends `${string}{${infer K}}${infer Rest}`
    ? [K, ...PathKeys<Rest>]
    : [];

export interface TypeCarrier<T> {
  readonly __type?: T;
}

// oxlint-disable-next-line typescript/no-explicit-any
export type Unwrap<C> = C extends (...args: any[]) => infer R ? R : C extends TypeCarrier<infer T> ? T : never;

export type UnwrapOrEmpty<C> = C extends TypeCarrier<infer T> ? T : Record<never, never>;
// oxlint-disable-next-line typescript/no-explicit-any
export type UnwrapBody<C> = C extends (...args: any[]) => infer B ? B : C extends TypeCarrier<infer T> ? T : void;
// oxlint-disable-next-line typescript/no-explicit-any
export type BodyArg<C> = C extends (arg: infer A) => any ? A : C extends TypeCarrier<infer T> ? T : never;

export interface SpecShape {
  url: string;
  returns: unknown;
  path?: TypeCarrier<unknown>;
  query?: TypeCarrier<unknown>;
  transform?: Record<string, (v: never) => unknown>;
}

export type WriteSpec = SpecShape & { body?: unknown };

export type PathOk<T extends SpecShape> = "path" extends keyof T
  ? PathKeys<T["url"]> extends readonly (keyof UnwrapOrEmpty<T["path"]>)[]
    ? Record<never, never>
    : {
        __error_missing_path: Exclude<PathKeys<T["url"]>, keyof UnwrapOrEmpty<T["path"]>>;
      }
  : PathKeys<T["url"]> extends readonly []
    ? Record<never, never>
    : { __error_missing_path: PathKeys<T["url"]> };

export type BodyOk<T extends WriteSpec, NeedBody extends boolean> = NeedBody extends true
  ? Record<never, never>
  : "body" extends keyof T
    ? { __error_unexpected_body: true }
    : Record<never, never>;

export type TransformOk<T extends WriteSpec> = "transform" extends keyof T
  ? keyof T["transform"] extends keyof _SpecP<T>
    ? Record<never, never>
    : {
        __error_bad_transform_key: Exclude<keyof T["transform"], keyof _SpecP<T>>;
      }
  : Record<never, never>;

export type CheckSpec<T extends WriteSpec, NeedBody extends boolean> = PathOk<T> & BodyOk<T, NeedBody> & TransformOk<T>;

export type _SpecP<T extends WriteSpec> = UnwrapOrEmpty<T["path"]> & UnwrapOrEmpty<T["query"]>;

export type ReadArgs<P> = keyof P extends never
  ? [args?: { headers?: ApiHeaders }]
  : [args: P & { headers?: ApiHeaders }];

export type ApiOf<E extends Record<string, unknown>> = {
  [K in keyof E]: E[K] extends Endpoint<infer R, infer B, infer BA, infer P, infer _U, infer S, infer G>
    ? S extends true
      ? G extends true
        ? (args: P & Partial<{ body?: BA; page?: Pageable; headers?: ApiHeaders }>) => Source<R>
        : (args: P & Partial<{ body?: BA; headers?: ApiHeaders }>) => Source<R>
      : E[K]["method"] extends "GET"
        ? (...args: ReadArgs<P>) => Source<R>
        : [B] extends [void]
          ? (...args: ReadArgs<P>) => Promise<R>
          : (args: P & { body: BA; headers?: ApiHeaders }) => Promise<R>
    : E[K];
};
