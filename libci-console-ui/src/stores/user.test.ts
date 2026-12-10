/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AccountVO } from "@/api/schema";
import { beforeEach, describe, expect, it } from "vitest";
import { toUserProfile, useUserStore } from "@/stores/user";
import { setupPinia } from "@/test-utils/pinia";

describe("stores/user", () => {
  describe("toUserProfile 字段契约", () => {
    const vo: AccountVO = {
      id: 7,
      username: "alice",
      displayName: "Alice",
      status: "ACTIVE",
      kind: "USER",
      mfaEnabled: true,
      mfaEnrolledAt: "2024-01-02T00:00:00Z",
      avatarRevision: 3,
      createdAt: "2024-01-01T00:00:00Z",
      updatedAt: "2024-02-01T00:00:00Z",
      lastLoginAt: "2024-02-02T03:04:05Z",
      lastLoginIp: "203.0.113.7",
      createdBy: "system",
      updatedBy: "system",
    };

    it("搬运用户档案字段 id/username/displayName/status/mfa/avatar/createdAt/updatedAt/lastLogin", () => {
      expect(toUserProfile(vo)).toEqual({
        id: 7,
        username: "alice",
        displayName: "Alice",
        status: "ACTIVE",
        mfaEnabled: true,
        mfaEnrolledAt: "2024-01-02T00:00:00Z",
        avatarRevision: 3,
        createdAt: "2024-01-01T00:00:00Z",
        updatedAt: "2024-02-01T00:00:00Z",
        lastLoginAt: "2024-02-02T03:04:05Z",
        lastLoginIp: "203.0.113.7",
      });
    });

    it("email / avatarUrl 不存在于 UserProfile（AccountVO 无此字段）", () => {
      const p = toUserProfile(vo);
      expect("email" in p).toBe(false);
      expect("avatarUrl" in p).toBe(false);
    });
  });
  describe("store 状态", () => {
    beforeEach(() => {
      setupPinia();
    });

    it("setProfile 写入、clear 复位 profile 与 accessTokens", () => {
      const s = useUserStore();
      s.setProfile({ id: 1, username: "a" });
      expect(s.profile).toEqual({ id: 1, username: "a" });
      s.accessTokens = [{ id: "t1", name: "token" }];
      s.clear();
      expect(s.profile).toBeNull();
      expect(s.accessTokens).toEqual([]);
    });
  });
});
