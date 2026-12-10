/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
/* oxlint-disable typescript/no-explicit-any */
import type {
  _SpecP,
  BodyArg,
  CheckSpec,
  Endpoint,
  HttpMethod,
  SpecShape,
  TypeCarrier,
  Unwrap,
  UnwrapBody,
  WriteSpec,
} from "./types";

function noop<T>(): (v: T) => void {
  return (_: T) => {};
}

function fnOrUndef(fn?: unknown): ((v: unknown) => unknown) | undefined {
  return typeof fn === "function" ? (fn as (v: unknown) => unknown) : undefined;
}

function makeEndpoint<M extends HttpMethod>(
  method: M,
  source: boolean,
  paged: boolean,
  url: string,
  bodyFn?: (v: unknown) => unknown,
  decodeFn?: (v: unknown) => unknown,
  transformFn?: Record<string, (v: unknown) => unknown>,
): Endpoint<any, any, any, any, any, any, any, M> {
  return {
    method,
    url,
    source,
    paged,
    _body: bodyFn,
    _decode: decodeFn,
    _transform: transformFn,
    _r: noop(),
    _b: noop(),
    _ba: noop(),
    _p: noop(),
  };
}

export function typeOf<T>(): TypeCarrier<T> {
  return {} as TypeCarrier<T>;
}

export function GET<const T extends SpecShape>(
  spec: T & CheckSpec<T, false>,
): Endpoint<Unwrap<T["returns"]>, void, void, _SpecP<T>, T["url"], false, false, "GET"> {
  return makeEndpoint(
    "GET",
    false,
    false,
    spec.url,
    undefined,
    fnOrUndef(spec.returns),
    spec.transform as Record<string, (v: unknown) => unknown> | undefined,
  );
}

export function POST<const T extends WriteSpec>(
  spec: T & CheckSpec<T, true>,
): Endpoint<
  Unwrap<T["returns"]>,
  UnwrapBody<T["body"]>,
  BodyArg<T["body"]>,
  _SpecP<T>,
  T["url"],
  false,
  false,
  "POST"
> {
  return makeEndpoint(
    "POST",
    false,
    false,
    spec.url,
    fnOrUndef(spec.body),
    fnOrUndef(spec.returns),
    spec.transform as Record<string, (v: unknown) => unknown> | undefined,
  );
}

export function PUT<const T extends WriteSpec>(
  spec: T & CheckSpec<T, true>,
): Endpoint<Unwrap<T["returns"]>, UnwrapBody<T["body"]>, BodyArg<T["body"]>, _SpecP<T>, T["url"], false, false, "PUT"> {
  return makeEndpoint(
    "PUT",
    false,
    false,
    spec.url,
    fnOrUndef(spec.body),
    fnOrUndef(spec.returns),
    spec.transform as Record<string, (v: unknown) => unknown> | undefined,
  );
}

export function PATCH<const T extends WriteSpec>(
  spec: T & CheckSpec<T, true>,
): Endpoint<
  Unwrap<T["returns"]>,
  UnwrapBody<T["body"]>,
  BodyArg<T["body"]>,
  _SpecP<T>,
  T["url"],
  false,
  false,
  "PATCH"
> {
  return makeEndpoint(
    "PATCH",
    false,
    false,
    spec.url,
    fnOrUndef(spec.body),
    fnOrUndef(spec.returns),
    spec.transform as Record<string, (v: unknown) => unknown> | undefined,
  );
}

export function DELETE<const T extends SpecShape>(
  spec: T & CheckSpec<T, false>,
): Endpoint<Unwrap<T["returns"]>, void, void, _SpecP<T>, T["url"], false, false, "DELETE"> {
  return makeEndpoint(
    "DELETE",
    false,
    false,
    spec.url,
    undefined,
    fnOrUndef(spec.returns),
    spec.transform as Record<string, (v: unknown) => unknown> | undefined,
  );
}

export function SEARCH<const T extends WriteSpec>(
  spec: T & CheckSpec<T, true>,
): Endpoint<Unwrap<T["returns"]>, UnwrapBody<T["body"]>, BodyArg<T["body"]>, _SpecP<T>, T["url"], true, true, "POST"> {
  return makeEndpoint(
    "POST",
    true,
    true,
    spec.url,
    fnOrUndef(spec.body),
    fnOrUndef(spec.returns),
    spec.transform as Record<string, (v: unknown) => unknown> | undefined,
  );
}

export function LIST<const T extends WriteSpec>(
  spec: T & CheckSpec<T, true>,
): Endpoint<Unwrap<T["returns"]>, UnwrapBody<T["body"]>, BodyArg<T["body"]>, _SpecP<T>, T["url"], true, false, "POST"> {
  return makeEndpoint(
    "POST",
    true,
    false,
    spec.url,
    fnOrUndef(spec.body),
    fnOrUndef(spec.returns),
    spec.transform as Record<string, (v: unknown) => unknown> | undefined,
  );
}
