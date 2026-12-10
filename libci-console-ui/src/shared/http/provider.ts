/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AxiosRequestConfig } from "axios";
import type { ApiEnvelope, Pageable } from "@/shared/contract";
import { pageToQuery } from "@/shared/contract";
import type { Source } from "@/shared/source";
import { SourceImpl } from "@/shared/source";
import { getAxiosInstance } from "@/shared/http/client";
import { unwrap } from "@/shared/http/error";
import { expandUrl } from "@/shared/http/url";

export interface DataQuery {
  params?: Record<string, unknown>;
  page?: Pageable;
  signal?: AbortSignal;
  body?: unknown;
  headers?: Record<string, string | number | boolean>;
}

export interface WriteOp {
  kind: "create" | "update" | "patch" | "remove";
  body?: unknown;
  id?: string | number;
  params?: Record<string, unknown>;
  headers?: Record<string, string | number | boolean>;
}

export interface EndpointSpec {
  url: string;
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
}

export interface DataProvider<T> {
  read: (query?: DataQuery) => Source<T>;
  write?: (op: WriteOp) => Source<T>;
}

const METHOD_BY_KIND: Record<WriteOp["kind"], "POST" | "PUT" | "PATCH" | "DELETE"> = {
  create: "POST",
  update: "PUT",
  patch: "PATCH",
  remove: "DELETE",
};

class HttpProvider<T, B = unknown> implements DataProvider<T> {
  constructor(private readonly spec: EndpointSpec) {}

  read(query?: DataQuery): Source<T> {
    return this.request<T>(this.spec.method ?? "GET", query, query?.body as B | undefined);
  }

  write(op: WriteOp): Source<T> {
    const method = METHOD_BY_KIND[op.kind];
    const params: Record<string, unknown> = { ...op.params };
    if (op.id !== undefined) {
      params.id = op.id;
    }
    return this.request<T>(method, { params, headers: op.headers }, op.body as B);
  }

  private request<R>(method: "GET" | "POST" | "PUT" | "PATCH" | "DELETE", query?: DataQuery, body?: B): Source<R> {
    const { path, query: q } = expandUrl(this.spec.url, query?.params);
    const cfg: AxiosRequestConfig = { method, url: path };
    const params: Record<string, unknown> = { ...q, ...pageToQuery(query?.page) };
    if (Object.keys(params).length) {
      cfg.params = params;
    }
    if (query?.headers) {
      cfg.headers = { ...cfg.headers, ...query.headers };
    }
    if (method !== "GET" && method !== "DELETE" && body !== undefined) {
      cfg.data = body;
    }
    const signal = query?.signal;
    return new SourceImpl<R>(sig =>
      getAxiosInstance()
        .request<ApiEnvelope<R>>({
          ...cfg,
          signal: sig ?? signal,
        })
        .then(unwrap),
    );
  }
}

export function createHttpProvider<T, B = unknown>(spec: EndpointSpec): HttpProvider<T, B> {
  return new HttpProvider<T, B>(spec);
}
