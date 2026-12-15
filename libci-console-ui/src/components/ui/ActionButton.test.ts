/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { VNode } from "vue";
import { h, ref } from "vue";
import { mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { STATUS_COLORS } from "@/shared/utils/statusColors";
import { readableFill } from "@/shared/utils/tagColors";

type StubSlots = Record<string, (() => VNode[]) | undefined>;

const mocks = vi.hoisted(() => ({
  can: vi.fn<(code: string) => boolean>(),
  notify: vi.fn(),
}));

vi.mock("vue-i18n", async importOriginal => ({
  ...(await importOriginal<typeof import("vue-i18n")>()),
  useI18n: () => ({ t: (key: string) => `T:${key}` }),
}));

vi.mock("@/stores/access", () => ({
  useAccessStore: () => ({ can: mocks.can }),
}));

vi.mock("@/shared/composables/useFeedback", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/composables/useFeedback")>()),
  useFeedback: () => ({ notify: mocks.notify }),
}));

vi.mock("@/shared/i18n", async () => {
  const { mockSharedI18n } = await import("@/test-utils/i18n");
  return mockSharedI18n();
});

vi.mock("@/shared/i18n/errors", () => ({
  resolveErrorMessage: (code: string, fallback: string) => (code ? `T:error.${code}` : fallback),
}));

// NTooltip renders lazily and teleports, so it must be stubbed to read its content.
vi.mock("naive-ui", async importOriginal => {
  const original = await importOriginal<typeof import("naive-ui")>();
  return {
    ...original,
    NTooltip: {
      name: "NTooltip",
      setup:
        (_p: unknown, { slots }: { slots: StubSlots }) =>
        () =>
          h("div", { class: "stub-tooltip" }, [
            h("span", { class: "stub-trigger" }, slots.trigger?.()),
            h("span", { class: "stub-content" }, slots.default?.()),
          ]),
    },
  };
});

// PopConfirm owns its state machine elsewhere; stub it as props-passthrough to assert what ActionButton passes down.
vi.mock("@/shared/components/ui/PopConfirm.vue", () => ({
  default: {
    name: "PopConfirm",
    props: ["type", "title", "positiveText", "negativeText", "action", "disabled", "disabledTooltip", "tooltip"],
    setup(props: Record<string, unknown>, { slots }: { slots: StubSlots }) {
      return () =>
        h(
          "div",
          {
            "class": "stub-popconfirm",
            "data-type": String(props.type),
            "data-title": props.title == null ? undefined : String(props.title),
            "data-disabled": String(!!props.disabled),
            "data-disabled-tooltip": props.disabledTooltip == null ? undefined : String(props.disabledTooltip),
            "data-tooltip": props.tooltip == null ? undefined : String(props.tooltip),
          },
          slots.trigger?.(),
        );
    },
  },
}));

const Icon = { name: "StubIcon", template: "<i class='stub-icon'/>" };

function mountAction(props: Record<string, unknown> = {}, slots: StubSlots = {}) {
  return mount(ActionButton, { props, slots, attrs: { "data-attr": "kept" } });
}

const buttonOf = (w: ReturnType<typeof mountAction>) => w.find("button.n-button");
const popOf = (w: ReturnType<typeof mountAction>) => w.find(".stub-popconfirm");
const isDisabled = (w: ReturnType<typeof mountAction>) => (buttonOf(w).element as HTMLButtonElement).disabled;

describe("components/ui/ActionButton (action button)", () => {
  beforeEach(() => {
    mocks.can.mockReset();
    mocks.can.mockReturnValue(true);
    mocks.notify.mockReset();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  describe("render modes", () => {
    it("no action -> sync mode, renders button", () => {
      const w = mountAction({ label: "编辑" });
      expect(buttonOf(w).text()).toBe("编辑");
      expect(w.find(".libci-async-btn").exists()).toBe(false);
      expect(popOf(w).exists()).toBe(false);
    });

    it("with action -> async mode, wraps .libci-async-btn", () => {
      const w = mountAction({ label: "跑", action: () => Promise.resolve() });
      expect(w.find(".libci-async-btn").exists()).toBe(true);
      expect(popOf(w).exists()).toBe(false);
    });

    it("confirm + action -> confirm mode via PopConfirm", () => {
      const w = mountAction({ label: "删", action: () => Promise.resolve(), confirm: true });
      expect(popOf(w).exists()).toBe(true);
      expect(w.find(".libci-async-btn").exists()).toBe(false);
      expect(buttonOf(w).exists()).toBe(true);
    });

    it("confirm without action -> falls back to sync", () => {
      const w = mountAction({ label: "删", confirm: true });
      expect(popOf(w).exists()).toBe(false);
      expect(buttonOf(w).exists()).toBe(true);
    });
  });

  describe("icon slot", () => {
    it("#icon slot equals icon prop", () => {
      const w = mountAction({ label: "改密码" }, { icon: () => [h(Icon)] });
      expect(w.find(".stub-icon").exists()).toBe(true);
    });

    it("during execution, slot icon gives way to 3-dots-fade", async () => {
      let release!: () => void;
      const action = vi.fn(
        () =>
          new Promise<boolean>(r => {
            release = () => r(true);
          }),
      );
      const w = mountAction({ label: "跑", action }, { icon: () => [h(Icon)] });

      void buttonOf(w).trigger("click");
      await w.vm.$nextTick();

      expect(w.find(".stub-icon").exists()).toBe(false);
      expect(w.find(".libci-loading-dots-fade").exists()).toBe(true);

      release();
      await vi.waitUntil(() => !isDisabled(w));
    });
  });

  describe("permission gating (can / canAny)", () => {
    it("permitted -> button enabled", () => {
      const w = mountAction({ label: "x", can: "project:this:repo:edit" });
      expect(buttonOf(w).exists()).toBe(true);
      expect(isDisabled(w)).toBe(false);
    });

    it("no permission + canMode=hide (default) -> hidden", () => {
      mocks.can.mockReturnValue(false);
      const w = mountAction({ label: "x", can: "project:this:repo:edit" });
      expect(buttonOf(w).exists()).toBe(false);
      expect(w.html()).not.toContain("button");
    });

    it("no permission but disabled -> button stays, disabled not hidden", () => {
      mocks.can.mockReturnValue(false);
      const w = mountAction({ label: "x", can: "c1", disabled: true });
      expect(buttonOf(w).exists()).toBe(true);
      expect(isDisabled(w)).toBe(true);
    });

    it("no permission + canMode=tooltip -> disabled with tooltip", () => {
      mocks.can.mockReturnValue(false);
      const w = mountAction({ label: "x", can: "c1", canMode: "tooltip" });
      expect(buttonOf(w).exists()).toBe(true);
      expect(isDisabled(w)).toBe(true);
      expect(w.find(".stub-content").text()).toBe("T:base.status.noPermission");
    });

    it("can array uses every by default", () => {
      mocks.can.mockImplementation(code => code !== "b");
      const w = mountAction({ label: "x", can: ["a", "b"] });
      expect(buttonOf(w).exists()).toBe(false);
    });

    it("canAny=true -> uses some", () => {
      mocks.can.mockImplementation(code => code === "b");
      const w = mountAction({ label: "x", can: ["a", "b"], canAny: true });
      expect(buttonOf(w).exists()).toBe(true);
      expect(isDisabled(w)).toBe(false);
    });
  });

  describe("accessDecision (external decision)", () => {
    it("true -> enabled; false -> hidden", () => {
      expect(buttonOf(mountAction({ label: "x", accessDecision: true })).exists()).toBe(true);
      expect(buttonOf(mountAction({ label: "x", accessDecision: false })).exists()).toBe(false);
    });

    it("string -> disabled with reason tooltip", () => {
      const w = mountAction({ label: "x", accessDecision: "环境已归档" });
      expect(isDisabled(w)).toBe(true);
      expect(w.find(".stub-content").text()).toBe("环境已归档");
    });

    // Must be a function: a static snapshot is unref'd once, so later state flips no longer drive the button.
    it("function form recomputes on reactive change", async () => {
      const allowed = ref(false);
      const w = mountAction({ label: "x", accessDecision: () => (allowed.value ? true : "不可用") });
      expect(isDisabled(w)).toBe(true);

      allowed.value = true;
      await w.vm.$nextTick();
      expect(isDisabled(w)).toBe(false);
    });

    // `disabled` is the caller's own state and must not be swallowed by decision mode.
    it("decision passes but disabled -> disabled with disabledTooltip", () => {
      const w = mountAction({ label: "x", accessDecision: true, disabled: true, disabledTooltip: "未改动" });
      expect(isDisabled(w)).toBe(true);
      expect(w.find(".stub-content").text()).toBe("未改动");
    });

    it("decision reason takes priority over disabledTooltip", () => {
      const w = mountAction({ accessDecision: "环境已归档", disabled: true, disabledTooltip: "未改动", label: "x" });
      expect(w.find(".stub-content").text()).toBe("环境已归档");
    });
  });

  describe("tooltip priority", () => {
    it("enabled -> hover shows tooltip", () => {
      const w = mountAction({ label: "x", tooltip: "触发流水线" });
      expect(w.find(".stub-content").text()).toBe("触发流水线");
    });

    it("disabled -> reason overrides tooltip", () => {
      const w = mountAction({ label: "x", tooltip: "触发流水线", accessDecision: "需要更高权限" });
      expect(w.find(".stub-content").text()).toBe("需要更高权限");
    });

    it("disabled without reason -> falls back to tooltip", () => {
      const w = mountAction({ label: "x", tooltip: "触发流水线", disabled: true });
      expect(w.find(".stub-content").text()).toBe("触发流水线");
    });
  });

  describe("async action state machine", () => {
    it("during execution loading and disabled, restores after", async () => {
      let release!: () => void;
      const action = vi.fn(
        () =>
          new Promise<boolean>(r => {
            release = () => r(true);
          }),
      );
      const w = mountAction({ label: "跑", action });

      void buttonOf(w).trigger("click");
      await w.vm.$nextTick();
      expect(isDisabled(w)).toBe(true);

      release();
      await vi.waitUntil(() => !isDisabled(w));
      expect(action).toHaveBeenCalledTimes(1);
    });

    it("during execution icon becomes 3-dots-fade, not Naive spinner", async () => {
      let release!: () => void;
      const action = vi.fn(
        () =>
          new Promise<boolean>(r => {
            release = () => r(true);
          }),
      );
      const w = mountAction({ icon: Icon, label: "跑", action });

      void buttonOf(w).trigger("click");
      await w.vm.$nextTick();

      expect(w.find(".libci-loading-dots-fade").exists()).toBe(true);
      expect(w.find(".stub-icon").exists()).toBe(false);
      expect(buttonOf(w).classes()).not.toContain("n-button--loading");
      expect(buttonOf(w).attributes("aria-busy")).toBe("true");

      release();
      await vi.waitUntil(() => !isDisabled(w));
    });

    it("success -> shows checkmark briefly", async () => {
      const w = mountAction({ label: "跑", action: () => Promise.resolve() });
      void buttonOf(w).trigger("click");

      await vi.waitUntil(() => buttonOf(w).classes().includes("libci-action-btn--ok"));
    });

    it("on success icon switches to checkmark", async () => {
      const w = mountAction({ icon: Icon, label: "跑", action: () => Promise.resolve() });
      void buttonOf(w).trigger("click");

      await vi.waitUntil(() => w.find(".libci-action-btn__check").exists());
      expect(w.find(".stub-icon").exists()).toBe(false);
    });

    it("action returns false -> no success flash", async () => {
      const w = mountAction({ label: "跑", action: () => Promise.resolve(false) });
      await buttonOf(w).trigger("click");
      await vi.waitUntil(() => !isDisabled(w));

      expect(buttonOf(w).classes()).not.toContain("libci-action-btn--ok");
    });

    it("throws + errorsToCaller (default) -> shows error inline, no toast", async () => {
      const action = vi.fn(() =>
        Promise.reject(Object.assign(new Error("x"), { code: "BOOM", message: "raw", domain: "business" })),
      );
      const w = mountAction({ label: "跑", action });

      await buttonOf(w).trigger("click");
      await vi.waitUntil(() => w.find(".libci-inline-error").exists());

      expect(w.find(".libci-inline-error__msg").text()).toBe("T:error.BOOM");
      expect(mocks.notify).not.toHaveBeenCalled();
    });

    it("errorsToCaller=false -> error goes to global notify", async () => {
      const err = Object.assign(new Error("x"), { code: "BOOM2", message: "raw", domain: "business" });
      const w = mountAction({ label: "跑", action: () => Promise.reject(err), errorsToCaller: false });

      await buttonOf(w).trigger("click");
      await vi.waitUntil(() => mocks.notify.mock.calls.length > 0);

      expect(w.find(".libci-inline-error").exists()).toBe(false);
    });

    it("transport error -> retry button reruns action", async () => {
      const action = vi
        .fn<() => Promise<unknown>>()
        .mockRejectedValueOnce(Object.assign(new Error("x"), { code: "NET", message: "net", domain: "transport" }))
        .mockResolvedValueOnce(true);
      const w = mountAction({ label: "跑", action });

      await buttonOf(w).trigger("click");
      await vi.waitUntil(() => w.find(".libci-inline-error").exists());
      expect(mocks.notify).not.toHaveBeenCalled();

      const retry = w.findAll("button.n-button").at(-1)!;
      await retry.trigger("click");
      await vi.waitUntil(() => action.mock.calls.length === 2);
      expect(w.find(".libci-inline-error").exists()).toBe(false);
    });

    it("success state resets after 1.2s", async () => {
      vi.useFakeTimers();
      try {
        const w = mountAction({ label: "跑", action: () => Promise.resolve() });
        void buttonOf(w).trigger("click");
        await vi.waitUntil(() => buttonOf(w).classes().includes("libci-action-btn--ok"));

        vi.advanceTimersByTime(1200);
        await vi.waitUntil(() => !buttonOf(w).classes().includes("libci-action-btn--ok"));
      } finally {
        vi.useRealTimers();
      }
    });
  });

  describe("tone colors and confirm popover colors", () => {
    it("tone overrides type: uses color/textColor for solid background", () => {
      const w = mountAction({ label: "删", tone: "danger", type: "error" });
      const style = buttonOf(w).attributes("style") ?? "";
      const expected = readableFill(STATUS_COLORS.danger);

      expect(style).toContain(expected.fill);
      expect(style).toContain(expected.text);
      // A tone must reset type to default, or the native outline pollutes the solid fill.
      expect(buttonOf(w).classes()).toContain("n-button--default-type");
    });

    it("label + tone -> solid with white text, not ghost", () => {
      const w = mountAction({ label: "创建子空间", tone: "brand" });
      const expected = readableFill("#3b82f6");

      expect(buttonOf(w).classes()).toContain("n-button--default-type");
      expect(buttonOf(w).classes()).not.toContain("libci-action-btn--toned");
      const style = buttonOf(w).attributes("style") ?? "";
      expect(style).toContain(expected.fill);
      expect(style).toContain(expected.text);
    });

    it("icon-only + tone -> ghost mode with tone-colored icon", () => {
      const w = mountAction({ icon: Icon, ariaLabel: "编辑", tone: "indigo" });

      expect(buttonOf(w).classes()).toContain("n-button--tertiary-type");
      expect(buttonOf(w).classes()).toContain("libci-action-btn--toned");
    });

    it("no tone -> uses native type, no custom background", () => {
      const w = mountAction({ label: "x", type: "primary" });
      const style = buttonOf(w).attributes("style") ?? "";

      expect(buttonOf(w).classes()).toContain("n-button--primary-type");
      expect(style).not.toContain("#ffffff");
    });

    it.each([
      ["danger", "error"],
      ["rose", "primary"],
      ["warning", "warning"],
      ["orange", "warning"],
      ["brand", "primary"],
      ["success", "success"],
      ["info", "info"],
      ["neutral", "default"],
    ])("confirm popover primary button maps tone: %s -> %s", (tone, expected) => {
      const w = mountAction({ label: "x", tone, action: () => Promise.resolve(), confirm: true });
      expect(popOf(w).attributes("data-type")).toBe(expected);
    });

    it("confirm popover without tone -> uses type", () => {
      const w = mountAction({ label: "x", type: "warning", action: () => Promise.resolve(), confirm: true });
      expect(popOf(w).attributes("data-type")).toBe("warning");
    });

    it("confirm popover passes title and disabled tooltip", () => {
      mocks.can.mockReturnValue(false);
      const w = mountAction({
        label: "x",
        can: "c1",
        canMode: "tooltip",
        confirm: true,
        confirmTitle: "确认删除？",
        action: () => Promise.resolve(),
      });

      expect(popOf(w).attributes("data-title")).toBe("确认删除？");
      expect(popOf(w).attributes("data-disabled")).toBe("true");
      expect(popOf(w).attributes("data-disabled-tooltip")).toBe("T:base.status.noPermission");
    });
  });

  describe("accessibility and attribute passthrough", () => {
    it("icon-only -> adds aria-label, priority ariaLabel > tooltip > confirmTitle", () => {
      expect(buttonOf(mountAction({ icon: Icon, ariaLabel: "A", tooltip: "B" })).attributes("aria-label")).toBe("A");
      expect(buttonOf(mountAction({ icon: Icon, tooltip: "B" })).attributes("aria-label")).toBe("B");
      expect(buttonOf(mountAction({ icon: Icon, confirmTitle: "C" })).attributes("aria-label")).toBe("C");
      expect(buttonOf(mountAction({ icon: Icon })).attributes("aria-label")).toBeUndefined();
    });

    it("with label -> no aria-label", () => {
      expect(
        buttonOf(mountAction({ icon: Icon, label: "编辑", ariaLabel: "A" })).attributes("aria-label"),
      ).toBeUndefined();
    });

    it("default slot takes priority over label", () => {
      const w = mountAction({ label: "来自 prop" }, { default: () => [h("span", "来自插槽")] });
      expect(buttonOf(w).text()).toBe("来自插槽");
    });

    it("undeclared attrs pass to inner button", () => {
      expect(buttonOf(mountAction({ label: "x" })).attributes("data-attr")).toBe("kept");
    });

    it("tooltip branch wraps NTooltip with button trigger", () => {
      const w = mountAction({ label: "x", tooltip: "说明" });
      expect(w.find(".stub-content").text()).toBe("说明");
      expect(w.find(".stub-trigger button.n-button").exists()).toBe(true);
    });

    it("sync click triggers onClick", async () => {
      const onClick = vi.fn();
      const w = mountAction({ label: "x", onClick });
      await buttonOf(w).trigger("click");
      expect(onClick).toHaveBeenCalledTimes(1);
    });

    it("async click does not trigger onClick", async () => {
      const onClick = vi.fn();
      const action = vi.fn(() => Promise.resolve(true));
      const w = mountAction({ label: "x", onClick, action });

      await buttonOf(w).trigger("click");
      await vi.waitUntil(() => action.mock.calls.length > 0);
      expect(onClick).not.toHaveBeenCalled();
    });
  });
});
