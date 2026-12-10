/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
/* oxlint-disable typescript/no-explicit-any */
import type { ApiOf, Endpoint } from "./types";
import type { Pageable } from "@/shared/contract";
import type { DataQuery, EndpointSpec, WriteOp } from "@/shared/http/provider";
import { createHttpProvider } from "@/shared/http/provider";
import type { Source } from "@/shared/source";

function isEndpoint(v: unknown): v is Endpoint<any, any, any, any, any, any, any, any> {
  return v !== null && typeof v === "object" && "url" in v && "method" in v;
}

const WRITE_KIND: Record<"POST" | "PUT" | "PATCH", WriteOp["kind"]> = {
  POST: "create",
  PUT: "update",
  PATCH: "patch",
};

export function defineApi<E extends Record<string, unknown>>(endpoints: E): ApiOf<E> {
  const out: Record<string, any> = {};
  for (const [key, val] of Object.entries(endpoints)) {
    if (!isEndpoint(val)) {
      out[key] = val;
      continue;
    }
    const ep = val as Endpoint<any, any, any, any, any, any, any, any>;
    const spec: EndpointSpec = { url: ep.url, method: ep.method };
    const provider = createHttpProvider(spec);
    const decodeFn = ep._decode;
    const decode = <T>(src: Source<T>): Source<T> => (decodeFn ? src.map(v => decodeFn(v) as T) : src);
    const decodeP = <T>(p: Promise<T>): Promise<T> => (decodeFn ? p.then(v => decodeFn(v) as T) : p);
    const applyTransform = (params?: Record<string, unknown>): Record<string, unknown> | undefined => {
      if (!ep._transform || !params) {
        return params;
      }
      const out: Record<string, unknown> = { ...params };
      for (const [k, fn] of Object.entries(ep._transform)) {
        out[k] = fn(out[k]);
      }
      return out;
    };

    if (ep.method === "GET") {
      out[key] = (args?: Record<string, unknown>) => {
        const { headers, ...params } = args ?? {};
        const q: DataQuery = { params: applyTransform(params) };
        if (headers !== undefined) {
          q.headers = headers as Record<string, string | number | boolean>;
        }
        return decode(provider.read(q));
      };
    } else if (ep.source) {
      out[key] = (args?: Record<string, unknown>) => {
        const { body, page, headers, ...params } = args ?? {};
        const q: DataQuery = { params: applyTransform(params) };
        if (headers !== undefined) {
          q.headers = headers as Record<string, string | number | boolean>;
        }
        if (page !== undefined) {
          q.page = page as Pageable;
        }
        if (body !== undefined) {
          q.body = ep._body ? ep._body(body) : body;
        }
        return decode(provider.read(q));
      };
    } else if (ep.method === "DELETE") {
      out[key] = (args?: Record<string, unknown>) => {
        const { headers, ...params } = args ?? {};
        return decodeP(
          provider
            .write({
              kind: "remove",
              params: applyTransform(params),
              headers: headers as Record<string, string | number | boolean> | undefined,
            })
            .toPromise(),
        );
      };
    } else {
      const kind = WRITE_KIND[ep.method as "POST" | "PUT" | "PATCH"];
      out[key] = (args?: Record<string, unknown>) => {
        const { body, headers, ...params } = args ?? {};
        const wire = ep._body ? ep._body(body) : body;
        return decodeP(
          provider
            .write({
              kind,
              body: wire,
              params: applyTransform(params),
              headers: headers as Record<string, string | number | boolean> | undefined,
            })
            .toPromise(),
        );
      };
    }
  }
  return out as ApiOf<E>;
}
