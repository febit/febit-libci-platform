/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AvatarCrop } from "@/api/schema/avatar";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { applyAvatar, avatarTier, hasAvatar, loadAvatarSrc, removeAvatar } from "@/api/avatar-resource";

const api = vi.hoisted(() => ({
  avatarUrl: vi.fn((...args: unknown[]) => `url:${args.join(":")}`),
  setAvatarProject: vi.fn(async () => ({})),
  deleteAvatarProject: vi.fn(async () => ({})),
  setAvatarSpace: vi.fn(async () => ({})),
  deleteAvatarSpace: vi.fn(async () => ({})),
  setAvatarUser: vi.fn(async () => ({})),
  deleteAvatarUser: vi.fn(async () => ({})),
}));

vi.mock("@/api/avatar", () => ({ avatarUrl: api.avatarUrl }));
vi.mock("@/api/client", () => ({ buildAuthHeaders: vi.fn(() => ({})) }));
vi.mock("@/api/project", () => ({
  ProjectsApi: { setAvatar: api.setAvatarProject, deleteAvatar: api.deleteAvatarProject },
}));
vi.mock("@/api/space", () => ({
  ProjectSpacesApi: { setAvatar: api.setAvatarSpace, deleteAvatar: api.deleteAvatarSpace },
}));
vi.mock("@/api/user", () => ({
  UserAvatarApi: { set: api.setAvatarUser, delete: api.deleteAvatarUser },
}));

const fetchMock = vi.fn(async () => ({ ok: true, blob: async () => ({}) }));

describe("api/avatar-resource（头像读取 / 写入路由）", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    const urlStatics = URL as unknown as {
      createObjectURL: (blob: Blob) => string;
      revokeObjectURL: (url: string) => void;
    };
    urlStatics.createObjectURL = vi.fn(() => "blob:x");
    urlStatics.revokeObjectURL = vi.fn();
    vi.stubGlobal("fetch", fetchMock);
  });

  describe("hasAvatar", () => {
    it("version 为 0 / undefined / null → 无头像", () => {
      expect(hasAvatar(0)).toBe(false);
      expect(hasAvatar(undefined)).toBe(false);
      expect(hasAvatar(null)).toBe(false);
    });
    it("version > 0 → 有头像", () => {
      expect(hasAvatar(1)).toBe(true);
      expect(hasAvatar(5)).toBe(true);
    });
  });

  describe("avatarTier", () => {
    it("展示尺寸 < 128 → 取 64", () => {
      expect(avatarTier(64)).toBe(64);
      expect(avatarTier(127)).toBe(64);
    });
    it("展示尺寸 ≥ 128 → 取 256", () => {
      expect(avatarTier(128)).toBe(256);
      expect(avatarTier(256)).toBe(256);
    });
  });

  describe("applyAvatar（按 kind 路由写接口）", () => {
    const crop = { x: 0, y: 0, size: 100 } as unknown as AvatarCrop;
    it("account → UserAvatarApi.set", async () => {
      await applyAvatar("account", 1, crop);
      expect(api.setAvatarUser).toHaveBeenCalledWith({ body: { crop } });
    });
    it("project → ProjectsApi.setAvatar（带 id）", async () => {
      await applyAvatar("project", 1, crop);
      expect(api.setAvatarProject).toHaveBeenCalledWith({ id: 1, body: { crop } });
    });
    it("project-space → ProjectSpacesApi.setAvatar（带 id）", async () => {
      await applyAvatar("project-space", 1, crop);
      expect(api.setAvatarSpace).toHaveBeenCalledWith({ id: 1, body: { crop } });
    });
  });

  describe("removeAvatar（按 kind 路由删接口）", () => {
    it("account → UserAvatarApi.delete", async () => {
      await removeAvatar("account", 1);
      expect(api.deleteAvatarUser).toHaveBeenCalled();
    });
    it("project → ProjectsApi.removeAvatar（带 id）", async () => {
      await removeAvatar("project", 1);
      expect(api.deleteAvatarProject).toHaveBeenCalledWith({ id: 1 });
    });
    it("project-space → ProjectSpacesApi.removeAvatar（带 id）", async () => {
      await removeAvatar("project-space", 1);
      expect(api.deleteAvatarSpace).toHaveBeenCalledWith({ id: 1 });
    });
  });

  describe("loadAvatarSrc（进程内缓存）", () => {
    it("同 URL 仅取一次，后续走缓存", async () => {
      const a = await loadAvatarSrc("account", 1, 1, 64);
      const b = await loadAvatarSrc("account", 1, 1, 64);
      expect(a).toBe("blob:x");
      expect(b).toBe("blob:x");
      expect(fetchMock).toHaveBeenCalledTimes(1);
    });
  });
});
