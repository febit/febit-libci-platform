/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it, vi } from "vitest";

import { createAxiosInstance, getAxiosInstance, setAxiosInstance, transportConfig } from "@/shared/http/client";

describe("shared/http/client", () => {
  describe("transportConfig", () => {
    it("默认 timeout 30s（重试由 429 Retry-After 路径负责，无通用重试配置）", () => {
      expect(transportConfig.timeout).toBe(30_000);
      expect(transportConfig).not.toHaveProperty("retry");
    });
  });

  describe("createAxiosInstance", () => {
    it("默认继承 transportConfig 的 timeout", () => {
      const inst = createAxiosInstance();
      expect(inst.defaults.timeout).toBe(30_000);
    });
    it("opts 覆盖 baseURL 与 timeout", () => {
      const inst = createAxiosInstance({ baseURL: "/api", timeout: 5000 });
      expect(inst.defaults.baseURL).toBe("/api");
      expect(inst.defaults.timeout).toBe(5000);
    });
    // The backend binds ids/gitRepoIds; axios's default ids[]= fails to bind and the filter is silently dropped.
    it("数组 query 参数按重复键序列化", () => {
      const inst = createAxiosInstance();
      expect(inst.getUri({ url: "/x", params: { ids: [1, 2], days: 3 } })).toBe("/x?ids=1&ids=2&days=3");
    });
  });

  describe("transportConfig 默认值", () => {
    it("baseURL 默认空字符串", () => {
      expect(transportConfig.baseURL).toBe("");
    });
  });

  describe("createAxiosInstance 默认值", () => {
    it("默认 baseURL 为 transportConfig.baseURL（空）", () => {
      const inst = createAxiosInstance();
      expect(inst.defaults.baseURL).toBe("");
    });
  });

  describe("instance 单例", () => {
    it("set 后可 get 同一实例", () => {
      const inst = createAxiosInstance();
      setAxiosInstance(inst);
      expect(getAxiosInstance()).toBe(inst);
    });

    it("未初始化时 getAxiosInstance 抛错（模块隔离校验）", async () => {
      vi.resetModules();
      const mod = await import("@/shared/http/client");
      expect(() => mod.getAxiosInstance()).toThrow(/not initialized/i);
    });

    it("setAxiosInstance 覆盖后 get 返回最新实例", () => {
      const a = createAxiosInstance();
      const b = createAxiosInstance();
      setAxiosInstance(a);
      setAxiosInstance(b);
      expect(getAxiosInstance()).toBe(b);
    });

    it("getAxiosInstance 多次调用返回同一实例", () => {
      const inst = createAxiosInstance();
      setAxiosInstance(inst);
      expect(getAxiosInstance()).toBe(getAxiosInstance());
      expect(getAxiosInstance()).toBe(inst);
    });
  });
});
