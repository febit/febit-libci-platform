/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { JobArtifactVO } from "@/api/schema";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { downloadArtifact } from "@/api/job";

// Mutable holder: cases switch the token between calls.
const mocks = vi.hoisted(() => ({ token: { value: null as string | null }, signOut: vi.fn() }));

vi.mock("@/api/client", () => ({ signOut: mocks.signOut }));

vi.mock("@/config/env", () => ({ apiBase: "/api/v1" }));

vi.mock("@/stores/auth", () => ({
  useAuthStore: () => ({ token: mocks.token.value }),
}));

function artifact(partial: Partial<JobArtifactVO> = {}): JobArtifactVO {
  return {
    id: "00000000-0000-0000-0000-000000000009",
    jobId: 7,
    attempt: 2,
    fileName: "build.zip",
    ...partial,
  } as unknown as JobArtifactVO;
}

function response(ok: boolean, status = ok ? 200 : 500, body = "", requestId?: string): Response {
  const headers = new Headers();
  if (requestId) {
    headers.set("x-request-id", requestId);
  }
  return {
    ok,
    status,
    headers,
    text: () => Promise.resolve(body),
    blob: () => Promise.resolve(new Blob(["payload"])),
  } as unknown as Response;
}

let fetchMock: ReturnType<typeof vi.fn>;
let clicked: HTMLAnchorElement[];
let parentAtClick: (Node | null)[];

beforeEach(() => {
  mocks.token.value = null;
  mocks.signOut.mockClear();
  clicked = [];
  parentAtClick = [];
  fetchMock = vi.fn().mockResolvedValue(response(true));
  vi.stubGlobal("fetch", fetchMock);
  URL.createObjectURL = vi.fn(() => "blob:mock-url");
  URL.revokeObjectURL = vi.fn();
  // jsdom has no blob: navigation: intercept click and record the anchor and its mount point.
  vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(function (this: HTMLAnchorElement) {
    clicked.push(this);
    parentAtClick.push(this.parentNode);
  });
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe("api/job（产物二进制下载）", () => {
  it("下载链接由 job/attempt/artifact 拼装，挂在 apiBase 下", async () => {
    await downloadArtifact(artifact());
    expect(fetchMock).toHaveBeenCalledWith(
      "/api/v1/jobs/7/attempts/2/artifacts/00000000-0000-0000-0000-000000000009/download",
      expect.objectContaining({ headers: {} }),
    );
  });

  it("无 token → 不带 Authorization 头", async () => {
    await downloadArtifact(artifact());
    expect((fetchMock.mock.calls[0]![1] as { headers: Record<string, string> }).headers).toEqual({});
  });

  it("裸 token → 补 Bearer 前缀", async () => {
    mocks.token.value = "abc";
    await downloadArtifact(artifact());
    const headers = (fetchMock.mock.calls[0]![1] as { headers: Record<string, string> }).headers;
    expect(headers.Authorization).toBe("Bearer abc");
  });

  it("已带 Bearer/Fake 前缀的 token 原样透传，不重复加前缀", async () => {
    mocks.token.value = "Bearer xyz";
    await downloadArtifact(artifact());
    expect((fetchMock.mock.calls[0]![1] as { headers: Record<string, string> }).headers.Authorization).toBe(
      "Bearer xyz",
    );

    mocks.token.value = "Fake dev-token";
    await downloadArtifact(artifact());
    expect((fetchMock.mock.calls[1]![1] as { headers: Record<string, string> }).headers.Authorization).toBe(
      "Fake dev-token",
    );
  });

  it("响应非 2xx → 带服务端原因与请求 id，且不触发任何下载副作用", async () => {
    fetchMock.mockResolvedValue(response(false, 500, "storage unavailable", "req-42"));
    await expect(downloadArtifact(artifact())).rejects.toMatchObject({
      code: "DOWNLOAD_FAILED",
      httpStatus: 500,
      domain: "transport",
      message: expect.stringContaining("storage unavailable"),
      requestId: "req-42",
    });

    expect(URL.createObjectURL).not.toHaveBeenCalled();
    expect(clicked).toHaveLength(0);
  });

  it("下载链接指向 blob 并使用 fileName", async () => {
    await downloadArtifact(artifact({ fileName: "logs.tar.gz" }));
    expect(clicked).toHaveLength(1);
    expect(clicked[0]!.download).toBe("logs.tar.gz");
    expect(clicked[0]!.getAttribute("href")).toBe("blob:mock-url");
  });

  it("fileName 缺失 → 回落 artifact", async () => {
    await downloadArtifact(artifact({ fileName: undefined }));
    expect(clicked[0]!.download).toBe("artifact");
  });

  it("anchor 触发后即从文档移除，objectURL 延后释放", async () => {
    vi.useFakeTimers();
    try {
      const removeSpy = vi.spyOn(Element.prototype, "remove");
      await downloadArtifact(artifact());

      // Must be attached at click time (some browsers ignore detached anchors) and removed right after.
      expect(parentAtClick[0]).toBe(document.body);
      expect(clicked[0]!.parentNode).toBeNull();
      expect(removeSpy).toHaveBeenCalledTimes(1);
      expect(document.body.children).toHaveLength(0);
      // Same-task revocation cancels the download in Firefox / Safari, so it must be deferred.
      expect(URL.revokeObjectURL).not.toHaveBeenCalled();
      vi.advanceTimersByTime(1000);
      expect(URL.revokeObjectURL).toHaveBeenCalledWith("blob:mock-url");
    } finally {
      vi.useRealTimers();
    }
  });

  it("401 清理会话且仍报下载失败", async () => {
    fetchMock.mockResolvedValue(response(false, 401, "expired"));
    await expect(downloadArtifact(artifact())).rejects.toMatchObject({ code: "DOWNLOAD_FAILED", httpStatus: 401 });
    expect(mocks.signOut).toHaveBeenCalledTimes(1);
  });

  it("403 是权限不足，不清理会话", async () => {
    fetchMock.mockResolvedValue(response(false, 403, "forbidden"));
    await expect(downloadArtifact(artifact())).rejects.toMatchObject({ code: "DOWNLOAD_FAILED", httpStatus: 403 });
    expect(mocks.signOut).not.toHaveBeenCalled();
  });

  it("路径分段逐段编码，id 无法改变请求路径", async () => {
    await downloadArtifact(artifact({ jobId: "7/../8" as unknown as number }));
    expect(fetchMock).toHaveBeenCalledWith(
      "/api/v1/jobs/7%2F..%2F8/attempts/2/artifacts/00000000-0000-0000-0000-000000000009/download",
      expect.anything(),
    );
  });

  it("fileName 的路径分隔符与控制字符被替换", async () => {
    await downloadArtifact(artifact({ fileName: "../../etc/pa\u0000sswd" }));
    expect(clicked[0]!.download).toBe(".._.._etc_pa_sswd");
  });
});
