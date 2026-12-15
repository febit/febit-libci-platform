/*
 * Copyright 2026-present febit.org (support@febit.org)
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitRepoCardData } from "@/api/schema";
import { flushPromises, mount } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { GitRepoRunnersApi, GitReposApi, WebhooksApi } from "@/api";
import i18n from "@/i18n";
import GitRepoLifecycleDrawer from "./GitRepoLifecycleDrawer.vue";

const fetchRuns = vi.fn();
const modalMock = vi.fn();
const messageMock = vi.fn();
const mockedState = { error: null as unknown, loading: false };
const reauthMock = vi.hoisted(() => ({
  reauthorize: vi.fn(async () => {}),
  loading: { value: false, __v_isRef: true },
  error: { value: null, __v_isRef: true },
  options: null as { onGranted?: (token: string) => Promise<void> | void } | null,
}));
const cleanupMock = vi.hoisted(() => ({ hasUsableDelegateToken: vi.fn(() => true) }));
let fetchIndex = 0;
let mockFetchData: unknown[][] = [[], [], []];

vi.mock("@/api", () => ({
  GitReposApi: {
    find: vi.fn(),
    revokeCredentials: vi.fn(),
    listActiveCredentials: vi.fn(),
    archive: vi.fn(),
    unarchive: vi.fn(),
    unlink: vi.fn(),
  },
  GitWebhooksApi: { list: vi.fn() },
  GitRepoRunnersApi: { list: vi.fn(), deregister: vi.fn() },
  WebhooksApi: { disable: vi.fn() },
}));

vi.mock("@/composables/useGitDelegateReauth", () => ({
  useGitDelegateReauth: (options: { onGranted?: (token: string) => Promise<void> | void }) => {
    reauthMock.options = options;
    return {
      reauthorize: reauthMock.reauthorize,
      loading: reauthMock.loading,
      error: reauthMock.error,
    };
  },
}));

vi.mock("@/composables/useGitRepoQuickLinkCleanup", () => ({
  GIT_REPO_QUICKLINK_REAUTH_REQUIRED: "GIT_REPO_QUICKLINK_REAUTH_REQUIRED",
  hasUsableDelegateToken: cleanupMock.hasUsableDelegateToken,
}));

vi.mock("@/shared/composables/useFetch", () => ({
  useFetch: () => ({
    loading: { value: mockedState.loading },
    error: { value: mockedState.error },
    lastData: { value: mockFetchData[fetchIndex++] ?? [] },
    run: fetchRuns,
    retry: vi.fn(),
  }),
}));

vi.mock("@/shared/composables/useFeedback", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/composables/useFeedback")>()),
  useFeedback: () => ({ message: messageMock, modal: modalMock }),
}));

vi.mock("@/shared/composables/useBus", () => ({
  useBus: () => ({ dataChange: { emit: vi.fn() } }),
}));

describe("views/project/components/GitRepoLifecycleDrawer", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    fetchIndex = 0;
    mockFetchData = [[], [], []];
    mockedState.error = null;
    mockedState.loading = false;
    reauthMock.options = null;
    cleanupMock.hasUsableDelegateToken.mockReturnValue(true);
  });

  interface DrawerProps {
    repo: GitRepoCardData;
    mode: "archive" | "unbind";
    show: boolean;
    beforeUnbind?: () => Promise<void>;
  }

  function mountDrawer(overrides: Partial<DrawerProps> = {}) {
    return mount(GitRepoLifecycleDrawer, {
      props: {
        repo: { id: 42, projectId: 11, path: "acme/demo", name: "demo" },
        mode: "archive",
        show: true,
        ...overrides,
      },
      global: { plugins: [i18n] },
    });
  }

  function findButton(label: string) {
    const buttons = Array.from(document.querySelectorAll("button"));
    return buttons.find(button => (button.textContent ?? "").trim() === label);
  }

  async function typeStrictPath(value: string): Promise<void> {
    const input = document.querySelector<HTMLInputElement>('input[placeholder="acme/demo"]');
    if (!input) {
      throw new Error("strict path input not found");
    }
    input.value = value;
    input.dispatchEvent(new Event("input", { bubbles: true }));
    await flushPromises();
  }

  it("loads preflight when opened", async () => {
    const wrapper = mountDrawer();
    await flushPromises();
    expect(fetchRuns).toHaveBeenCalledTimes(3);
    expect(document.body.textContent).toContain("停用订阅");
    expect(document.body.textContent).not.toContain("删除订阅");
    wrapper.unmount();
  });

  it("disables execution when a preflight fetch fails", async () => {
    mockedState.error = { code: "SYSTEM", message: "boom", status: 500 };
    const wrapper = mountDrawer();
    await flushPromises();

    const prepare = findButton("开始清理");
    expect(prepare).toBeDefined();
    expect(prepare?.hasAttribute("disabled")).toBe(true);
    wrapper.unmount();
  });

  it("shows the quick-link cleanup step without running it before confirmation", async () => {
    const beforeUnbind = vi.fn<() => Promise<void>>();
    const wrapper = mountDrawer({ mode: "unbind", beforeUnbind });
    await flushPromises();

    expect(document.body.textContent).toContain("清理 Git 平台授权");
    expect(document.body.textContent).toContain("停用订阅");
    expect(document.body.textContent).not.toContain("删除订阅");
    expect(beforeUnbind).not.toHaveBeenCalled();
    wrapper.unmount();
  });

  it("collapses nested group items from the parent task", async () => {
    const wrapper = mountDrawer();
    await flushPromises();
    const toggle = Array.from(document.querySelectorAll("button")).find(
      button => button.getAttribute("aria-label") === "Webhook 订阅",
    );
    expect(toggle).toBeDefined();
    toggle?.click();
    await flushPromises();
    expect(document.querySelector(".libci-plan__group-body")?.getAttribute("style")).toContain("display: none");
    wrapper.unmount();
  });

  it("offers archive directly when there is nothing to clean", async () => {
    const wrapper = mountDrawer();
    await flushPromises();

    expect(document.body.textContent).toContain("无需清理，可直接归档");
    expect(findButton("归档")).toBeDefined();
    expect(findButton("开始清理")).toBeUndefined();
    wrapper.unmount();
  });

  it("keeps the task list checked and the drawer open after archiving", async () => {
    mockFetchData = [
      [{ webhookId: "hook-1", name: "push", url: "https://example.com/hook", enabled: true }],
      [{ id: 1, name: "bot", subjectType: "PROJECT", expiresAt: null }],
      [{ id: 1, name: "runner-1", enabled: true, locked: false, tags: ["docker"] }],
    ];
    modalMock.mockResolvedValue(true);
    vi.mocked(GitReposApi.revokeCredentials).mockResolvedValue(undefined);
    vi.mocked(WebhooksApi.disable).mockResolvedValue(undefined);
    vi.mocked(GitRepoRunnersApi.deregister).mockResolvedValue(undefined);
    vi.mocked(GitReposApi.archive).mockResolvedValue(undefined);

    const wrapper = mountDrawer();
    await flushPromises();

    findButton("开始清理")?.click();
    await flushPromises();

    expect(document.body.textContent).toContain("可执行归档");
    expect(document.body.textContent).toContain("已完成 3/4 项");
    expect(document.body.textContent).toContain("已禁用");
    expect(GitReposApi.archive).not.toHaveBeenCalled();
    expect(document.querySelectorAll(".libci-plan__task--done:not(.libci-plan__task--group)")).toHaveLength(3);

    findButton("归档")?.click();
    await flushPromises();

    expect(GitReposApi.archive).toHaveBeenCalledWith({ repoId: "42" });
    expect(document.body.textContent).toContain("仓库已归档");
    expect(messageMock).toHaveBeenCalledWith({ kind: "success", message: "仓库已归档" });
    expect(document.body.textContent).toContain("已完成 4/4 项");
    expect(document.querySelectorAll(".libci-plan__task--done:not(.libci-plan__task--group)")).toHaveLength(4);
    expect(wrapper.props("show")).toBe(true);
    wrapper.unmount();
  });

  it("re-asks confirmation before retrying a failed archive", async () => {
    mockFetchData = [
      [{ webhookId: "hook-1", name: "push", url: "https://example.com/hook", enabled: true }],
      [{ id: 1, name: "bot", subjectType: "PROJECT", expiresAt: null }],
      [{ id: 1, name: "runner-1", enabled: true, locked: false, tags: ["docker"] }],
    ];
    modalMock.mockResolvedValue(true);
    vi.mocked(GitReposApi.revokeCredentials).mockResolvedValue(undefined);
    vi.mocked(WebhooksApi.disable).mockResolvedValue(undefined);
    vi.mocked(GitRepoRunnersApi.deregister).mockResolvedValue(undefined);
    vi.mocked(GitReposApi.archive).mockRejectedValueOnce(new Error("archive failed")).mockResolvedValueOnce(undefined);

    const wrapper = mountDrawer();
    await flushPromises();

    findButton("开始清理")?.click();
    await flushPromises();
    findButton("归档")?.click();
    await flushPromises();

    expect(document.body.textContent).toContain("操作未完成");
    expect(modalMock).toHaveBeenCalledTimes(1);
    expect(GitReposApi.archive).toHaveBeenCalledTimes(1);

    findButton("重试")?.click();
    await flushPromises();

    expect(modalMock).toHaveBeenCalledTimes(2);
    expect(GitReposApi.archive).toHaveBeenCalledTimes(2);
    wrapper.unmount();
  });

  it("lets the strict modal reconfirm after a failed prerequisite", async () => {
    const beforeUnbind = vi
      .fn<() => Promise<void>>()
      .mockRejectedValueOnce(new Error("cleanup failed"))
      .mockResolvedValue(undefined);
    const wrapper = mountDrawer({ mode: "unbind", beforeUnbind });
    await flushPromises();

    findButton("开始清理")?.click();
    await flushPromises();
    await typeStrictPath("acme/demo");
    findButton("确认解绑")?.click();
    await flushPromises();
    expect(document.body.textContent).toContain("操作未完成");
    expect(beforeUnbind).toHaveBeenCalledTimes(1);

    findButton("重新确认")?.click();
    await flushPromises();
    findButton("确认解绑")?.click();
    await flushPromises();

    expect(beforeUnbind).toHaveBeenCalledTimes(2);
    wrapper.unmount();
  });

  it("offers reauthorization and resumes cleanup after the grant", async () => {
    const beforeUnbind = vi
      .fn<() => Promise<void>>()
      .mockRejectedValueOnce(Object.assign(new Error("reauthorize"), { code: "GIT_REPO_QUICKLINK_REAUTH_REQUIRED" }))
      .mockResolvedValue(undefined);
    const wrapper = mountDrawer({ mode: "unbind", beforeUnbind });
    await flushPromises();

    findButton("开始清理")?.click();
    await flushPromises();
    await typeStrictPath("acme/demo");
    findButton("确认解绑")?.click();
    await flushPromises();

    expect(document.body.textContent).toContain("需完成 Git 平台授权才能解绑。");
    expect(beforeUnbind).toHaveBeenCalledTimes(1);

    findButton("重新授权")?.click();
    await flushPromises();
    await typeStrictPath("acme/demo");
    findButton("确认解绑")?.click();
    await flushPromises();
    expect(reauthMock.reauthorize).toHaveBeenCalledTimes(1);

    await reauthMock.options?.onGranted?.("fresh-token");
    await flushPromises();

    expect(beforeUnbind).toHaveBeenCalledTimes(2);
    expect(document.body.textContent).not.toContain("操作未完成");
    wrapper.unmount();
  });

  it("asks for reauthorization before starting cleanup when the token is missing", async () => {
    cleanupMock.hasUsableDelegateToken.mockReturnValue(false);
    const beforeUnbind = vi.fn<() => Promise<void>>();
    const wrapper = mountDrawer({
      mode: "unbind",
      beforeUnbind,
      repo: {
        id: 42,
        projectId: 11,
        path: "acme/demo",
        name: "demo",
        instanceId: 7,
        instance: { id: 7, kind: "GITLAB_CE" },
      },
    });
    await flushPromises();

    expect(document.body.textContent).toContain("需完成 Git 平台授权才能解绑。");
    expect(findButton("重新授权")).toBeDefined();
    expect(findButton("开始清理")).toBeUndefined();
    expect(beforeUnbind).not.toHaveBeenCalled();

    findButton("重新授权")?.click();
    await flushPromises();
    await typeStrictPath("acme/demo");
    findButton("确认解绑")?.click();
    await flushPromises();

    expect(reauthMock.reauthorize).toHaveBeenCalledTimes(1);
    expect(beforeUnbind).not.toHaveBeenCalled();

    cleanupMock.hasUsableDelegateToken.mockReturnValue(true);
    await reauthMock.options?.onGranted?.("fresh-token");
    await flushPromises();

    expect(beforeUnbind).toHaveBeenCalledTimes(1);
    expect(document.body.textContent).not.toContain("需完成 Git 平台授权才能解绑。");
    wrapper.unmount();
  });
});
