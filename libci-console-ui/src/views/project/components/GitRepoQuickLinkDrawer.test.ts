/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// The review step provisions the bot, then advances to the credential step; it must never close the drawer.
import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ref } from "vue";
import { GiteaBotsApi, GiteaReposApi, GiteaWebhooksApi, GitLabBotsApi, GitLabReposApi } from "@/api";
import i18n from "@/i18n";
import GitRepoQuickLinkDrawer from "./GitRepoQuickLinkDrawer.vue";

const giteaRepo = {
  id: 7,
  name: "demo",
  fullName: "acme/demo",
  description: "demo repo",
  defaultBranch: "main",
  cloneUrl: "https://gitea.example/acme/demo.git",
  sshUrl: "git@gitea.example:acme/demo.git",
  htmlUrl: "https://gitea.example/acme/demo",
  private: false,
  owner: { id: 3, login: "acme" },
  permissions: { admin: true },
};

// useFetch is mocked at the source boundary, so the fixture must already be the provider-mapped view.
const repo = {
  ...giteaRepo,
  key: "acme/demo",
  displayName: "acme/demo",
  description: "demo repo",
  isPrivate: false,
  canLink: true,
  raw: giteaRepo,
};

let instanceKind = "GITEA_CE";
let fetchedRepo: unknown = repo;

vi.mock("@/composables/useProjectScope", async importOriginal => ({
  ...(await importOriginal<typeof import("@/composables/useProjectScope")>()),
  useProjectScope: () => ({ brief: { id: 1, fullPath: "acme/project" } }),
}));

vi.mock("@/composables/useGiteaDelegateAuth", async importOriginal => ({
  ...(await importOriginal<typeof import("@/composables/useGiteaDelegateAuth")>()),
  useGiteaDelegateAuth: () => ({
    token: ref("delegate-token"),
    loading: ref(false),
    error: ref(undefined),
    restore: () => "delegate-token",
    authorize: vi.fn(async () => {}),
    abandon: vi.fn(),
    forget: vi.fn(),
    reset: vi.fn(),
  }),
}));

vi.mock("@/composables/useGitLabDelegateAuth", async importOriginal => ({
  ...(await importOriginal<typeof import("@/composables/useGitLabDelegateAuth")>()),
  useGitLabDelegateAuth: () => ({
    token: ref("delegate-token"),
    loading: ref(false),
    error: ref(undefined),
    restore: () => "delegate-token",
    authorize: vi.fn(async () => {}),
    abandon: vi.fn(),
    forget: vi.fn(),
    reset: vi.fn(),
  }),
}));

const feedback = vi.hoisted(() => ({
  message: vi.fn(),
  notify: vi.fn(),
  modal: vi.fn(async () => true),
}));

vi.mock("@/shared/composables/useFeedback", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/composables/useFeedback")>()),
  useFeedback: () => feedback,
}));

vi.mock("@/shared/composables/useFetch", () => ({
  useFetch: () => {
    const lastData = ref<unknown>(null);
    const loading = ref(false);
    const error = ref(undefined);
    return {
      lastData,
      loading,
      error,
      run: vi.fn(async (ctx?: unknown) => {
        if (ctx === undefined) {
          lastData.value = [{ id: "instance-1", kind: instanceKind }];
          return;
        }
        lastData.value =
          ctx && typeof ctx === "object" && "page" in ctx ? { rows: [fetchedRepo], meta: { total: 1 } } : [];
      }),
    };
  },
}));

vi.mock("@/api", () => ({
  GITEA_DELEGATE_TOKEN_HEADER: "X-Delegate-Token",
  GITLAB_DELEGATE_TOKEN_HEADER: "X-GitLab-Token",
  GitInstancesApi: { list: vi.fn(async () => []) },
  GiteaBotsApi: {
    issue: vi.fn(async () => ({ username: "bot", token: "once-token" })),
    add: vi.fn(async () => {}),
  },
  GiteaReposApi: {
    search: vi.fn(async () => ({ rows: [], meta: { total: 0 } })),
    link: vi.fn(async () => ({ id: 11 })),
  },
  GiteaWebhooksApi: {
    reconcile: vi.fn(async () => {}),
  },
  GitLabBotsApi: {
    issue: vi.fn(async () => ({ username: "project_7_bot_libci", token: "gitlab-token" })),
  },
  GitLabReposApi: {
    search: vi.fn(async () => ({ rows: [], meta: { total: 0 } })),
    link: vi.fn(async () => ({ id: 12 })),
  },
  GitLabWebhooksApi: {
    reconcile: vi.fn(async () => {}),
  },
  GitWebhooksApi: {
    list: vi.fn(async () => []),
    create: vi.fn(async () => {}),
  },
  ProjectGitReposApi: { list: vi.fn(async () => []) },
}));

function deferred<T>(): { promise: Promise<T>; resolve: (value: T) => void; reject: (error: unknown) => void } {
  let resolve!: (value: T) => void;
  let reject!: (error: unknown) => void;
  const promise = new Promise<T>((res, rej) => {
    resolve = res;
    reject = rej;
  });
  return { promise, resolve, reject };
}

function currentStepTitle(): string {
  const active = Array.from(document.querySelectorAll(".n-step")).find(el =>
    (el.getAttribute("class") ?? "").includes("n-step--process-status"),
  );
  return active?.textContent?.trim() ?? "";
}

function clickByText(text: string): void {
  const buttons = Array.from(document.querySelectorAll("button"));
  const target = buttons.find(b => (b.textContent ?? "").includes(text));
  if (!target) {
    throw new Error(`button not found: ${text}`);
  }
  target.click();
}

describe("views/project/components/GitRepoQuickLinkDrawer", () => {
  beforeEach(() => {
    document.body.innerHTML = "";
    vi.clearAllMocks();
    instanceKind = "GITEA_CE";
    fetchedRepo = repo;
  });
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("confirm and authorize advances to credentials, drawer stays open", async () => {
    const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
    const wrapper = mount(GitRepoQuickLinkDrawer, {
      props: { show: true, gitInstanceId: "instance-1" },
      global: { plugins: [i18n] },
      attachTo: document.body,
    });
    await flushPromises();
    expect(document.body.textContent).toContain("请选择一个仓库后继续");

    document.querySelector(".libci-quick-link__repo")?.dispatchEvent(new MouseEvent("click", { bubbles: true }));
    await flushPromises();
    expect(document.body.textContent).toContain("已选：acme/demo");
    clickByText("下一步");
    await flushPromises();
    expect(document.body.textContent).toContain("确认信息");
    expect(currentStepTitle()).toContain("确认信息");
    expect(warn.mock.calls.some(args => String(args[0]).includes("Failed to resolve component"))).toBe(false);

    clickByText("确认并授权");
    await flushPromises();

    expect(wrapper.emitted("update:show")).toBeUndefined();
    expect(currentStepTitle()).toContain("确认凭据");
    expect(document.body.textContent).toContain("once-token");
  });

  it("webhook reconcile failure stays on credentials, retry does not re-create repo", async () => {
    const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
    vi.mocked(GiteaWebhooksApi.reconcile).mockRejectedValueOnce(new Error("reconcile failed"));
    const wrapper = mount(GitRepoQuickLinkDrawer, {
      props: { show: true, gitInstanceId: "instance-1" },
      global: { plugins: [i18n] },
      attachTo: document.body,
    });
    await flushPromises();
    document.querySelector(".libci-quick-link__repo")?.dispatchEvent(new MouseEvent("click", { bubbles: true }));
    await flushPromises();
    clickByText("下一步");
    await flushPromises();
    clickByText("确认并授权");
    await flushPromises();
    clickByText("确认并关联");
    await flushPromises();

    expect(wrapper.emitted("update:show")).toBeUndefined();
    expect(document.querySelector(".libci-form-error-tip")).not.toBeNull();
    expect(GiteaReposApi.link).toHaveBeenCalledTimes(1);

    clickByText("确认并关联");
    await flushPromises();
    await flushPromises();

    expect(GiteaWebhooksApi.reconcile).toHaveBeenCalledTimes(2);
    expect(GiteaReposApi.link).toHaveBeenCalledTimes(1);
    expect(document.querySelector(".libci-form-error-tip")).toBeNull();
    expect(warn.mock.calls.some(args => String(args[0]).includes("Failed to resolve component"))).toBe(false);
  });

  it("stale provisioning response ignored after reopen", async () => {
    const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
    const gate = deferred<void>();
    vi.mocked(GiteaBotsApi.add).mockReturnValueOnce(gate.promise);
    const wrapper = mount(GitRepoQuickLinkDrawer, {
      props: { show: true, gitInstanceId: "instance-1" },
      global: { plugins: [i18n] },
      attachTo: document.body,
    });
    await flushPromises();
    document.querySelector(".libci-quick-link__repo")?.dispatchEvent(new MouseEvent("click", { bubbles: true }));
    await flushPromises();
    clickByText("下一步");
    await flushPromises();
    clickByText("确认并授权");
    await flushPromises();

    await wrapper.setProps({ show: false });
    await flushPromises();
    await wrapper.setProps({ show: true });
    await flushPromises();
    gate.resolve();
    await flushPromises();
    await flushPromises();

    expect(document.body.textContent).not.toContain("once-token");
    expect(currentStepTitle()).not.toContain("确认凭据");
    expect(warn.mock.calls.some(args => String(args[0]).includes("Failed to resolve component"))).toBe(false);
  });

  it("collaborator provisioning failure stays off credentials", async () => {
    vi.spyOn(console, "warn").mockImplementation(() => {});
    vi.mocked(GiteaBotsApi.add).mockRejectedValueOnce(new Error("collaborator failed"));
    mount(GitRepoQuickLinkDrawer, {
      props: { show: true, gitInstanceId: "instance-1" },
      global: { plugins: [i18n] },
      attachTo: document.body,
    });
    await flushPromises();
    document.querySelector(".libci-quick-link__repo")?.dispatchEvent(new MouseEvent("click", { bubbles: true }));
    await flushPromises();
    clickByText("下一步");
    await flushPromises();
    clickByText("确认并授权");
    await flushPromises();
    await flushPromises();

    expect(currentStepTitle()).not.toContain("确认凭据");
    expect(document.querySelector(".libci-form-error-tip")).not.toBeNull();
  });

  it("gitLab uses project access token, no Gitea calls", async () => {
    vi.spyOn(console, "warn").mockImplementation(() => {});
    instanceKind = "GITLAB_CE";
    const gitLabRepo = {
      id: 8,
      name: "demo",
      pathWithNamespace: "group/demo",
      description: "gitlab repo",
      visibility: "private",
      httpUrlToRepo: "https://gitlab.example/group/demo.git",
      sshUrlToRepo: "git@gitlab.example:group/demo.git",
      permissions: { projectAccess: { accessLevel: 40 } },
      namespace: { id: 5, fullPath: "group" },
    };
    fetchedRepo = {
      ...gitLabRepo,
      key: "group/demo",
      displayName: "group/demo",
      description: "gitlab repo",
      isPrivate: true,
      canLink: true,
      raw: gitLabRepo,
    };
    mount(GitRepoQuickLinkDrawer, {
      props: { show: true, gitInstanceId: "instance-1" },
      global: { plugins: [i18n] },
      attachTo: document.body,
    });
    await flushPromises();
    document.querySelector(".libci-quick-link__repo")?.dispatchEvent(new MouseEvent("click", { bubbles: true }));
    await flushPromises();
    expect(document.body.textContent).toContain("已选：group/demo");
    clickByText("下一步");
    await flushPromises();
    clickByText("确认并授权");
    await flushPromises();

    expect(GitLabBotsApi.issue).toHaveBeenCalledTimes(1);
    expect(GitLabReposApi.link).not.toHaveBeenCalled();
    expect(GiteaBotsApi.issue).not.toHaveBeenCalled();
    expect(GiteaBotsApi.add).not.toHaveBeenCalled();
    expect(document.body.textContent).toContain("gitlab-token");
    expect(document.body.textContent).toContain("project_7_bot_libci");
  });

  it("unsupported kind closes drawer, no provider calls", async () => {
    instanceKind = "GITHUB";
    mount(GitRepoQuickLinkDrawer, {
      props: { show: true, gitInstanceId: "instance-1" },
      global: { plugins: [i18n] },
      attachTo: document.body,
    });
    await flushPromises();

    expect(feedback.message).toHaveBeenCalledWith(
      expect.objectContaining({ message: "该 Git 实例类型不支持快捷关联" }),
    );
    expect(GiteaBotsApi.issue).not.toHaveBeenCalled();
    expect(GitLabBotsApi.issue).not.toHaveBeenCalled();
  });
});
