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

  it("entering project loads brief, writes project codes, and can matches", async () => {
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

  it("multiple roles write all codes without truncating to last role", async () => {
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

  it("route change clears previous project codes without leakage", async () => {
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

  it("fast project switch: late old request skips overwriting new brief", async () => {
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

  it("superseded request error shows no unrelated notification", async () => {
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

  it("current project resolution failure clears old brief", async () => {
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

  it("project 404 exposes notFound for inline presentation without duplicate toast", async () => {
    mocks.getByFullPath.mockRejectedValue(fakeAppError({ code: "CONSOLE_PROJECT_NOT_FOUND", message: "missing" }));

    const router = makeRouter();
    await router.push("/projects/missing");
    await router.isReady();
    wrapper = mount(Comp, { global: { plugins: [router, pinia] } });
    await flushPromises();

    expect(scope.notFound).toBe(true);
    expect(scope.error?.code).toBe("CONSOLE_PROJECT_NOT_FOUND");
    expect(useNotifyStore().notifications).toHaveLength(0);
  });

  it("plain HTTP 404 is also classified as notFound", async () => {
    mocks.getByFullPath.mockRejectedValue(
      fakeAppError({ code: "HTTP_CLIENT_ERROR", message: "missing", httpStatus: 404 }),
    );

    const router = makeRouter();
    await router.push("/projects/missing");
    await router.isReady();
    wrapper = mount(Comp, { global: { plugins: [router, pinia] } });
    await flushPromises();

    expect(scope.notFound).toBe(true);
    expect(useNotifyStore().notifications).toHaveLength(0);
  });

  it("member permission failure keeps brief and fails closed", async () => {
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

  it("resolving is singleton: later consumers see resolving state", async () => {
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

  it("permissions granted while project open survive project switch", async () => {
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

  it("unmount restores pre-entry codes without clearing or leaking beforeCodes", async () => {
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
