/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectVO } from "@/api/schema";
import type { AppError } from "@/shared/contract";
import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { ProjectsApi } from "@/api";
import i18n from "@/i18n";
import { logger } from "@/shared/utils/logger";
import ProjectLifecycleDrawer from "./ProjectLifecycleDrawer.vue";

interface FetchMockState {
  error: AppError | null;
  loading: boolean;
  data: unknown[];
}

const fetchRuns = vi.fn((index: number) => index);
const modalMock = vi.fn();
const messageMock = vi.fn();
const busEmitMock = vi.fn();
const fetchStates: FetchMockState[] = [
  { error: null, loading: false, data: [] },
  { error: null, loading: false, data: [] },
];
let fetchIndex = 0;

vi.mock("@/api", () => ({
  ProjectGitReposApi: { list: vi.fn() },
  ProjectRunnersApi: { list: vi.fn() },
  ProjectsApi: { archive: vi.fn(), deleteById: vi.fn(), get: vi.fn() },
}));

vi.mock("@/shared/composables/useFetch", () => ({
  useFetch: () => {
    const index = fetchIndex++;
    const state = fetchStates[index] ?? { error: null, loading: false, data: [] };
    return {
      loading: { value: state.loading },
      error: { value: state.error },
      lastData: { value: state.data },
      run: () => {
        fetchRuns(index);
        return Promise.resolve(state.data);
      },
      retry: () => {
        fetchRuns(index);
        return Promise.resolve(state.data);
      },
    };
  },
}));

vi.mock("@/shared/composables/useFeedback", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/composables/useFeedback")>()),
  useFeedback: () => ({ message: messageMock, modal: modalMock }),
}));

vi.mock("@/shared/composables/useBus", () => ({
  useBus: () => ({ dataChange: { emit: busEmitMock } }),
}));

vi.mock("@/shared/utils/logger", () => ({
  logger: { error: vi.fn(), warn: vi.fn(), info: vi.fn(), debug: vi.fn() },
}));

describe("views/project/components/ProjectLifecycleDrawer", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    fetchIndex = 0;
    for (const state of fetchStates) {
      state.error = null;
      state.loading = false;
      state.data = [];
    }
  });

  afterEach(() => {
    document.body.innerHTML = "";
  });

  const project: ProjectVO = {
    id: 7,
    spaceId: 1,
    name: "demo",
    fullPath: "acme/demo",
    path: "demo",
    description: "",
    visibility: "PRIVATE",
    archived: false,
    rootSpaceId: 1,
    avatarRevision: 0,
    createdAt: "2026-01-01T00:00:00Z",
    updatedAt: "2026-01-01T00:00:00Z",
    createdBy: "system",
    updatedBy: "system",
    starred: false,
  };

  function mountDrawer(mode: "archive" | "delete" = "archive") {
    return mount(ProjectLifecycleDrawer, {
      props: { project, mode, show: true },
      global: { plugins: [i18n] },
    });
  }

  function findButton(label: string): HTMLButtonElement {
    const button = Array.from(document.querySelectorAll("button")).find(
      item => (item.textContent ?? "").trim() === label,
    );
    if (!button) {
      throw new Error(`button not found: ${label}`);
    }
    return button;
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

  function httpError(httpStatus: number): AppError {
    return { code: "E_TEST", message: "request failed", domain: "business", httpStatus };
  }

  it("confirms the checklist before archiving", async () => {
    fetchStates[0]!.data = [{ id: 1, projectId: 7, name: "repo", path: "acme/demo/repo" }];
    modalMock.mockResolvedValue(true);
    vi.mocked(ProjectsApi.archive).mockResolvedValue(undefined);

    const wrapper = mountDrawer();
    await flushPromises();

    expect(document.body.textContent).toContain("acme/demo/repo");
    findButton("确认清理项").click();
    await flushPromises();

    expect(document.body.textContent).toContain("可执行归档");
    findButton("归档").click();
    await flushPromises();

    expect(ProjectsApi.archive).toHaveBeenCalledWith({ id: 7 });
    expect(messageMock).toHaveBeenCalledWith({ kind: "success", message: "项目已归档" });
    expect(busEmitMock).toHaveBeenCalledWith("project", { id: 7 });
    expect(document.body.textContent).toContain("已归档");
    wrapper.unmount();
  });

  it("shows runners as unaffected in the archive checklist", async () => {
    fetchStates[1]!.data = [{ id: 5, name: "shared-runner", tags: ["docker"] }];

    const wrapper = mountDrawer();
    await flushPromises();

    expect(document.body.textContent).toContain("shared-runner");
    expect(document.body.textContent).toContain("不受影响");
    expect(document.body.textContent).not.toContain("注销");
    expect(fetchRuns).toHaveBeenCalledTimes(2);
    wrapper.unmount();
  });

  it("requires strict path confirmation before deleting", async () => {
    const wrapper = mountDrawer("delete");
    await flushPromises();

    findButton("确认清理项").click();
    await flushPromises();

    expect(document.body.textContent).toContain("可执行删除");
    findButton("删除项目").click();
    await flushPromises();

    expect(document.body.textContent).toContain("请输入项目全路径以确认。");
    expect(ProjectsApi.deleteById).not.toHaveBeenCalled();
    wrapper.unmount();
  });

  it("deletes the project after the strict path is entered", async () => {
    vi.mocked(ProjectsApi.deleteById).mockResolvedValue(undefined);

    const wrapper = mountDrawer("delete");
    await flushPromises();

    findButton("确认清理项").click();
    await flushPromises();
    findButton("删除项目").click();
    await flushPromises();
    await typeStrictPath("acme/demo");

    findButton("确认删除").click();
    await flushPromises();

    expect(ProjectsApi.deleteById).toHaveBeenCalledWith({ id: 7 });
    expect(messageMock).toHaveBeenCalledWith({ kind: "success", message: "项目已删除" });
    expect(busEmitMock).toHaveBeenCalledWith("project", { id: 7 });
    expect(document.body.textContent).toContain("已删除");
    wrapper.unmount();
  });

  it("offers a recheck when preflight fails", async () => {
    fetchStates[1]!.error = {
      code: "E_TEST",
      message: "runners failed",
      domain: "business",
    };

    const wrapper = mountDrawer();
    await flushPromises();

    expect(document.body.textContent).toContain("核对失败");
    expect(fetchRuns).toHaveBeenCalledTimes(2);

    findButton("重新核对").click();
    await flushPromises();

    expect(fetchRuns).toHaveBeenCalledTimes(4);
    wrapper.unmount();
  });

  it("re-asks confirmation before retrying a failed archive", async () => {
    modalMock.mockResolvedValue(true);
    vi.mocked(ProjectsApi.archive).mockRejectedValueOnce(new Error("archive failed")).mockResolvedValueOnce(undefined);

    const wrapper = mountDrawer();
    await flushPromises();

    findButton("确认清理项").click();
    await flushPromises();
    findButton("归档").click();
    await flushPromises();

    expect(document.body.textContent).toContain("操作未完成");
    expect(modalMock).toHaveBeenCalledTimes(1);
    expect(ProjectsApi.archive).toHaveBeenCalledTimes(1);

    findButton("重试").click();
    await flushPromises();

    expect(modalMock).toHaveBeenCalledTimes(2);
    expect(ProjectsApi.archive).toHaveBeenCalledTimes(2);
    wrapper.unmount();
  });

  it("treats an archive conflict as success when the project is already archived", async () => {
    modalMock.mockResolvedValue(true);
    vi.mocked(ProjectsApi.archive).mockRejectedValueOnce(httpError(409));
    vi.mocked(ProjectsApi.get).mockResolvedValue({ ...project, archived: true });

    const wrapper = mountDrawer();
    await flushPromises();

    findButton("确认清理项").click();
    await flushPromises();
    findButton("归档").click();
    await flushPromises();
    expect(document.body.textContent).toContain("操作未完成");

    findButton("重试").click();
    await flushPromises();

    expect(ProjectsApi.get).toHaveBeenCalledWith({ id: 7 });
    expect(ProjectsApi.archive).toHaveBeenCalledTimes(1);
    expect(document.body.textContent).not.toContain("操作未完成");
    expect(document.body.textContent).toContain("已归档");
    wrapper.unmount();
  });

  it("treats a delete 404 as success after the project disappears", async () => {
    vi.mocked(ProjectsApi.deleteById).mockRejectedValueOnce(httpError(404));

    const wrapper = mountDrawer("delete");
    await flushPromises();

    findButton("确认清理项").click();
    await flushPromises();
    findButton("删除项目").click();
    await flushPromises();
    await typeStrictPath("acme/demo");
    findButton("确认删除").click();
    await flushPromises();
    expect(document.body.textContent).toContain("操作未完成");

    findButton("重试").click();
    await flushPromises();

    expect(ProjectsApi.deleteById).toHaveBeenCalledTimes(1);
    expect(document.body.textContent).not.toContain("操作未完成");
    expect(document.body.textContent).toContain("已删除");
    wrapper.unmount();
  });

  it("does not turn a failing change listener into an archive failure", async () => {
    modalMock.mockResolvedValue(true);
    vi.mocked(ProjectsApi.archive).mockResolvedValue(undefined);
    busEmitMock.mockImplementationOnce(() => {
      throw new Error("listener failed");
    });

    const wrapper = mountDrawer();
    await flushPromises();

    findButton("确认清理项").click();
    await flushPromises();
    findButton("归档").click();
    await flushPromises();

    expect(ProjectsApi.archive).toHaveBeenCalledTimes(1);
    expect(logger.error).toHaveBeenCalled();
    expect(document.body.textContent).not.toContain("操作未完成");
    expect(document.body.textContent).toContain("已归档");
    wrapper.unmount();
  });

  it("lets the strict modal reconfirm after a failed delete", async () => {
    vi.mocked(ProjectsApi.deleteById)
      .mockRejectedValueOnce(new Error("delete failed"))
      .mockResolvedValueOnce(undefined);

    const wrapper = mountDrawer("delete");
    await flushPromises();

    findButton("确认清理项").click();
    await flushPromises();
    findButton("删除项目").click();
    await flushPromises();
    await typeStrictPath("acme/demo");
    findButton("确认删除").click();
    await flushPromises();
    expect(document.body.textContent).toContain("操作未完成");

    findButton("重新确认").click();
    await flushPromises();
    findButton("确认删除").click();
    await flushPromises();

    expect(ProjectsApi.deleteById).toHaveBeenCalledTimes(2);
    expect(document.body.textContent).toContain("已删除");
    wrapper.unmount();
  });
});
