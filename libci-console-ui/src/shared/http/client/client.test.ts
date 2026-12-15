/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it, vi } from "vitest";

import { createAxiosInstance, getAxiosInstance, setAxiosInstance, transportConfig } from "@/shared/http/client";

describe("shared/http/client", () => {
  describe("transportConfig", () => {
    it("default timeout 30s (429 Retry-After handles retries, no general retry config)", () => {
      expect(transportConfig.timeout).toBe(30_000);
      expect(transportConfig).not.toHaveProperty("retry");
    });
  });

  describe("createAxiosInstance", () => {
    it("inherits transportConfig timeout by default", () => {
      const inst = createAxiosInstance();
      expect(inst.defaults.timeout).toBe(30_000);
    });
    it("opts override baseURL and timeout", () => {
      const inst = createAxiosInstance({ baseURL: "/api", timeout: 5000 });
      expect(inst.defaults.baseURL).toBe("/api");
      expect(inst.defaults.timeout).toBe(5000);
    });
    // The backend binds ids/gitRepoIds; axios's default ids[]= fails to bind and the filter is silently dropped.
    it("array query params serialized as repeated keys", () => {
      const inst = createAxiosInstance();
      expect(inst.getUri({ url: "/x", params: { ids: [1, 2], days: 3 } })).toBe("/x?ids=1&ids=2&days=3");
    });
  });

  describe("transportConfig defaults", () => {
    it("baseURL defaults to empty string", () => {
      expect(transportConfig.baseURL).toBe("");
    });
  });

  describe("createAxiosInstance defaults", () => {
    it("default baseURL is transportConfig.baseURL (empty)", () => {
      const inst = createAxiosInstance();
      expect(inst.defaults.baseURL).toBe("");
    });
  });

  describe("instance singleton", () => {
    it("set then get returns same instance", () => {
      const inst = createAxiosInstance();
      setAxiosInstance(inst);
      expect(getAxiosInstance()).toBe(inst);
    });

    it("getAxiosInstance throws before init (module isolation check)", async () => {
      vi.resetModules();
      const mod = await import("@/shared/http/client");
      expect(() => mod.getAxiosInstance()).toThrow(/not initialized/i);
    });

    it("setAxiosInstance override returns latest instance on get", () => {
      const a = createAxiosInstance();
      const b = createAxiosInstance();
      setAxiosInstance(a);
      setAxiosInstance(b);
      expect(getAxiosInstance()).toBe(b);
    });

    it("getAxiosInstance returns same instance on repeated calls", () => {
      const inst = createAxiosInstance();
      setAxiosInstance(inst);
      expect(getAxiosInstance()).toBe(getAxiosInstance());
      expect(getAxiosInstance()).toBe(inst);
    });
  });
});
