/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitRepoBrief } from "@/api/schema";
import { nextTick } from "vue";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ProjectGitRepoPinsApi } from "@/api";
import { fromPromise } from "@/shared/source";
import { setupPinia } from "@/test-utils/pinia";
import { useAuthStore } from "@/stores/auth";
import { useProjectGitRepoPinsStore } from "./projectGitRepoPins";

vi.mock("@/api", async importOriginal => {
  const actual = await importOriginal<typeof import("@/api")>();
  return { ...actual, ProjectGitRepoPinsApi: { ...actual.ProjectGitRepoPinsApi, list: vi.fn(), set: vi.fn() } };
});
vi.mock("@/shared/composables/useFeedback", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/composables/useFeedback")>()),
  useFeedback: () => ({ message: vi.fn(), notify: vi.fn() }),
}));

const list = vi.mocked(ProjectGitRepoPinsApi.list);

function deferred<T>() {
  let resolve!: (value: T) => void;
  const promise = new Promise<T>(r => (resolve = r));
  return { promise, resolve };
}

function repo(id: number): GitRepoBrief {
  return { id } as GitRepoBrief;
}

describe("stores/projectGitRepoPins (project switch loading)", () => {
  beforeEach(() => {
    setupPinia();
    list.mockReset();
    useAuthStore().$patch({ token: "stable-token" });
  });

  it("concurrent ensureLoaded for same project -> one fetch", async () => {
    list.mockImplementation(() => fromPromise<GitRepoBrief[]>(Promise.resolve([])));
    const pins = useProjectGitRepoPinsStore();

    pins.ensureLoaded(1);
    pins.ensureLoaded(1);
    await nextTick();

    expect(list).toHaveBeenCalledTimes(1);
  });

  it("switching project with pending request -> new fetch", async () => {
    const first = deferred<GitRepoBrief[]>();
    const second = deferred<GitRepoBrief[]>();
    list.mockImplementation(({ id }) => fromPromise(id === 1 ? first.promise : second.promise));
    const pins = useProjectGitRepoPinsStore();

    pins.ensureLoaded(1);
    await nextTick();
    pins.ensureLoaded(2);
    await nextTick();
    expect(list).toHaveBeenCalledTimes(2);

    first.resolve([repo(11)]);
    await nextTick();
    second.resolve([repo(22)]);
    await vi.waitFor(() => expect(pins.rows.map(r => r.id)).toEqual([22]));

    pins.ensureLoaded(2);
    expect(list).toHaveBeenCalledTimes(2);
  });
});
