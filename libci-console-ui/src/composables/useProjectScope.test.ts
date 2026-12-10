/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectVO } from "@/api/schema";
import type { ProjectScopeApi } from "@/composables";
import { resetProjectScope, useProjectScope } from "@/composables";
import { flushPromises, mount } from "@vue/test-utils";
import { createPinia, setActivePinia } from "pinia";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { createMemoryHistory, createRouter } from "vue-router";
import { useNotifyStore } from "@/stores/notify";
import { usePermissionStore } from "@/stores/permission";
import { useProjectStore } from "@/stores/project";
import { fakeAppError } from "@/test-utils/app-error";
import { asMemberCode } from "@/test-utils/member-code";

const mocks = vi.hoisted(() => ({
  getByFullPath: vi.fn(),
  myMembership: vi.fn(),
}));

vi.mock("@/api", () => ({
  ProjectsApi: { getByFullPath: mocks.getByFullPath },
  ProjectMembershipsApi: { myMembership: mocks.myMembership },
}));

function briefFor(fullPath: string, id: number): ProjectVO {
  return { id, spaceId: 1, fullPath, name: fullPath } as unknown as ProjectVO;
}

function makeRouter() {
  return createRouter({
    history: createMemoryHistory(),
    routes: [{ path: "/projects/:fullPath", component: { template: "<div/>" } }],
  });
}

let scope!: ProjectScopeApi;
const Comp = {
  setup() {
    scope = useProjectScope();
    return {};
  },
};

let wrapper: ReturnType<typeof mount> | null = null;
let pinia: ReturnType<typeof createPinia>;

afterEach(() => {
  wrapper?.unmount();
  wrapper = null;
  vi.clearAllMocks();
});

describe("composables/useProjectScope", () => {
  beforeEach(() => {
    resetProjectScope();
    pinia = createPinia();
    setActivePinia(pinia);
    mocks.getByFullPath.mockImplementation(({ fullPath }: { fullPath: string }) =>
      Promise.resolve(briefFor(fullPath, fullPath === "other" ? 2 : 1)),
    );
    mocks.myMembership.mockResolvedValue({ accesses: [{ module: "GIT_REPO", value: "view" }], roles: ["owner"] });
  });

  it("进入项目 → 装配 brief 并写入 project 权限码；can 命中", async () => {
    const perm = usePermissionStore();
    const before = asMemberCode("global:keep");
    perm.setCodes([before]);

    const router = makeRouter();
    await router.push("/projects/my-proj");
    await router.isReady();
    wrapper = mount(Comp, { global: { plugins: [router, pinia] } });
    await flushPromises();

    expect(scope.brief?.id).toBe(1);
    const added = [...perm.codes].filter(c => c !== before);
    expect(added.length).toBeGreaterThan(0);
    expect(added.every(c => c.startsWith("project:"))).toBe(true);
    // Global codes that existed before entering must not be cleared by mistake.
    expect(perm.codes.has(before)).toBe(true);
    expect(scope.can(asMemberCode("project:this:git_repo:view"))).toBe(true);
    expect(scope.can(asMemberCode("project:this:repo:edit"))).toBe(false);
    // Role and access codes share the single `project:this:` namespace: no `project:<id>:` form is written.
    expect(perm.codes.has(asMemberCode("project:this:role:owner"))).toBe(true);
    expect([...perm.codes].some(c => /^project:\d+:/.test(c))).toBe(false);
  });

  it("多角色 → 每个角色的码都写入，不按最后一个角色截断", async () => {
    mocks.myMembership.mockResolvedValue({
      accesses: [{ module: "GIT_REPO", value: "view" }],
      roles: ["OWNER", "VIEWER"],
    });

    const router = makeRouter();
    await router.push("/projects/my-proj");
    await router.isReady();
    wrapper = mount(Comp, { global: { plugins: [router, pinia] } });
    await flushPromises();

    const codes = usePermissionStore().codes;
    expect(codes.has(asMemberCode("project:this:role:owner"))).toBe(true);
    expect(codes.has(asMemberCode("project:this:role:viewer"))).toBe(true);
  });

  it("路由切换项目 → 上一个项目的权限码被清掉，不跨项目残留", async () => {
    mocks.myMembership.mockImplementation(({ id }: { id: string }) =>
      Promise.resolve(
        id === "1"
          ? { accesses: [{ module: "GIT_REPO", value: "view" }], roles: ["owner"] }
          : { accesses: [{ module: "PIPELINE", value: "trigger" }], roles: ["developer"] },
      ),
    );

    const router = makeRouter();
    await router.push("/projects/my-proj");
    await router.isReady();
    wrapper = mount(Comp, { global: { plugins: [router, pinia] } });
    await flushPromises();
    expect(scope.brief?.id).toBe(1);
    expect(usePermissionStore().codes.has(asMemberCode("project:this:git_repo:view"))).toBe(true);

    await router.push("/projects/other");
    await flushPromises();

    expect(scope.brief?.id).toBe(2);
    const codes = [...usePermissionStore().codes];
    expect(codes).toContain(asMemberCode("project:this:pipeline:trigger"));
    expect(codes).toContain(asMemberCode("project:this:role:developer"));
    expect(codes).not.toContain(asMemberCode("project:this:git_repo:view"));
    expect(codes).not.toContain(asMemberCode("project:this:role:owner"));
  });

  it("快速切项目：旧请求晚到不得覆盖新项目 brief", async () => {
    let resolveSlow!: (b: ProjectVO) => void;
    mocks.getByFullPath.mockImplementation(({ fullPath }: { fullPath: string }) =>
      fullPath === "slow"
        ? new Promise<ProjectVO>(resolve => {
            resolveSlow = resolve;
          })
        : Promise.resolve(briefFor(fullPath, 2)),
    );

    const router = makeRouter();
    await router.push("/projects/slow");
    await router.isReady();
    wrapper = mount(Comp, { global: { plugins: [router, pinia] } });
    await flushPromises();

    await router.push("/projects/fast");
    await flushPromises();
    expect(scope.brief?.id).toBe(2);

    // The old request resolves only now: it must be dropped by the sequence guard, otherwise brief would fall back to the old project.
    resolveSlow(briefFor("slow", 1));
    await flushPromises();
    expect(scope.brief?.id).toBe(2);
  });

  it("被取代的请求报错 → 不弹与当前页面无关的通知", async () => {
    let rejectSlow!: (e: unknown) => void;
    mocks.getByFullPath.mockImplementation(({ fullPath }: { fullPath: string }) =>
      fullPath === "slow"
        ? new Promise<ProjectVO>((_resolve, reject) => {
            rejectSlow = reject;
          })
        : Promise.resolve(briefFor(fullPath, 2)),
    );

    const router = makeRouter();
    await router.push("/projects/slow");
    await router.isReady();
    wrapper = mount(Comp, { global: { plugins: [router, pinia] } });
    await flushPromises();

    await router.push("/projects/fast");
    await flushPromises();

    rejectSlow(fakeAppError({ code: "PROJECT_LOAD_RACE", message: "x", severity: "error" }));
    await flushPromises();
    expect(useNotifyStore().notifications).toHaveLength(0);
  });

  it("当前项目解析失败 → 清空旧 brief，不让旧项目数据挂在新 URL 下", async () => {
    const projectStore = useProjectStore();
    projectStore.initFromRoute(briefFor("old", 1));
    mocks.getByFullPath.mockRejectedValue(fakeAppError({ code: "PROJECT_NOT_FOUND", message: "missing" }));

    const router = makeRouter();
    await router.push("/projects/missing");
    await router.isReady();
    wrapper = mount(Comp, { global: { plugins: [router, pinia] } });
    await flushPromises();

    expect(projectStore.brief).toBeNull();
    expect(scope.resolving).toBe(false);
    expect(useNotifyStore().notifications).toHaveLength(1);
  });

  it("成员权限解析失败 → 保留已加载 brief，只让权限判定 fail-closed", async () => {
    mocks.myMembership.mockRejectedValue(fakeAppError({ code: "PERMISSION_LOAD_FAILED", message: "denied" }));

    const router = makeRouter();
    await router.push("/projects/my-proj");
    await router.isReady();
    wrapper = mount(Comp, { global: { plugins: [router, pinia] } });
    await flushPromises();

    expect(scope.brief?.id).toBe(1);
    expect(scope.resolving).toBe(false);
    expect(scope.can(asMemberCode("project:this:git_repo:view"))).toBe(false);
    expect(useNotifyStore().notifications).toHaveLength(1);
  });

  it("resolving 是单例状态：后创建的消费者也能看到解析中", async () => {
    let resolveSlow!: (b: ProjectVO) => void;
    mocks.getByFullPath.mockImplementation(
      () =>
        new Promise<ProjectVO>(resolve => {
          resolveSlow = resolve;
        }),
    );

    let first!: ProjectScopeApi;
    let second!: ProjectScopeApi;
    const Child = {
      setup() {
        second = useProjectScope();
        return {};
      },
      template: "<span />",
    };
    const Parent = {
      components: { Child },
      setup() {
        first = useProjectScope();
        return {};
      },
      template: "<div><Child /></div>",
    };

    const router = makeRouter();
    await router.push("/projects/slow");
    await router.isReady();
    wrapper = mount(Parent, { global: { plugins: [router, pinia] } });

    expect(first.resolving).toBe(true);
    expect(second.resolving).toBe(true);

    resolveSlow(briefFor("slow", 1));
    await flushPromises();
    expect(first.resolving).toBe(false);
    expect(second.resolving).toBe(false);
  });

  it("项目打开期间新授予的账号权限，切项目后不得被裁掉", async () => {
    const perm = usePermissionStore();

    const router = makeRouter();
    await router.push("/projects/my-proj");
    await router.isReady();
    wrapper = mount(Comp, { global: { plugins: [router, pinia] } });
    await flushPromises();

    const late = asMemberCode("global:late");
    perm.setCodes([...perm.codes, late]);

    await router.push("/projects/other");
    await flushPromises();

    expect(perm.codes.has(late)).toBe(true);
  });

  it("卸载（离开项目作用域）→ 权限码还原为进入前（beforeCodes 不得误清/泄漏）", async () => {
    const perm = usePermissionStore();
    const before = asMemberCode("global:keep");
    perm.setCodes([before]);

    const router = makeRouter();
    await router.push("/projects/my-proj");
    await router.isReady();
    wrapper = mount(Comp, { global: { plugins: [router, pinia] } });
    await flushPromises();
    expect([...perm.codes].length).toBeGreaterThan(1);

    wrapper.unmount();
    wrapper = null;

    expect([...perm.codes]).toEqual([before]);
  });
});
