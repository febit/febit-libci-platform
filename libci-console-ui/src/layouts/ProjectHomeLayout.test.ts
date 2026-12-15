/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectVO } from "@/api/schema";
import i18n from "@/i18n";
import ProjectHomeLayout from "@/layouts/ProjectHomeLayout.vue";
import { flushPromises, mount } from "@vue/test-utils";
import { createPinia, setActivePinia } from "pinia";
import { describe, expect, it, vi } from "vitest";
import { createMemoryHistory, createRouter } from "vue-router";

const mocks = vi.hoisted(() => ({
  scope: {
    resolving: false,
    brief: null as ProjectVO | null,
    notFound: false,
    can: () => false,
  },
}));

vi.mock("@/composables/useProjectScope", async importOriginal => ({
  ...(await importOriginal<typeof import("@/composables/useProjectScope")>()),
  useProjectScope: () => mocks.scope,
}));

vi.mock("@/stores/auth", async importOriginal => ({
  ...(await importOriginal<typeof import("@/stores/auth")>()),
  useAuthStore: () => ({ isLoggedIn: true }),
}));

vi.mock("@/stores/access", async importOriginal => ({
  ...(await importOriginal<typeof import("@/stores/access")>()),
  useAccessStore: () => ({ can: () => false }),
}));

async function mountLayout() {
  setActivePinia(createPinia());
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: "/", name: "landing", component: { template: "<div>landing view</div>" } },
      {
        path: "/projects/:fullPath(.*)/-",
        name: "home",
        component: { template: "<div>home view</div>" },
      },
    ],
  });
  await router.push("/projects/missing/-");
  await router.isReady();
  const wrapper = mount(ProjectHomeLayout, {
    global: {
      plugins: [router, i18n],
      stubs: { AppTopBar: true, AppSidebar: true },
    },
  });
  return { router, wrapper };
}

describe("layouts/ProjectHomeLayout", () => {
  it("shows path-moved hint and skips child route when project is not found", async () => {
    mocks.scope.resolving = false;
    mocks.scope.brief = null;
    mocks.scope.notFound = true;

    const { router, wrapper } = await mountLayout();
    await flushPromises();

    expect(wrapper.find('[data-test="project-not-found"]').exists()).toBe(true);
    expect(wrapper.text()).toContain("无法打开项目");
    expect(wrapper.text()).toContain("项目不存在，或已经迁移其他路径");
    expect(wrapper.text()).not.toContain("home view");

    await wrapper.find('[data-test="project-not-found"] button').trigger("click");
    await flushPromises();
    expect(router.currentRoute.value.name).toBe("landing");
    wrapper.unmount();
  });

  it("renders child route without not-found hint when project exists", async () => {
    mocks.scope.resolving = false;
    mocks.scope.brief = { id: 7, fullPath: "acme/project" } as ProjectVO;
    mocks.scope.notFound = false;

    const { wrapper } = await mountLayout();
    await flushPromises();

    expect(wrapper.find('[data-test="project-not-found"]').exists()).toBe(false);
    expect(wrapper.text()).toContain("home view");
    wrapper.unmount();
  });
});
