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

vi.mock("vue-i18n", () => ({
  useI18n: () => ({ t: (key: string) => `T:${key}` }),
}));

vi.mock("@/stores/access", () => ({
  useAccessStore: () => ({ can: mocks.can }),
}));

vi.mock("@/shared/composables/useFeedback", () => ({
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

describe("components/ui/ActionButton（动作按钮）", () => {
  beforeEach(() => {
    mocks.can.mockReset();
    mocks.can.mockReturnValue(true);
    mocks.notify.mockReset();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  describe("渲染模式", () => {
    it("无 action → sync 态，直接渲染按钮", () => {
      const w = mountAction({ label: "编辑" });
      expect(buttonOf(w).text()).toBe("编辑");
      expect(w.find(".libci-async-btn").exists()).toBe(false);
      expect(popOf(w).exists()).toBe(false);
    });

    it("有 action → async 态，包一层 .libci-async-btn", () => {
      const w = mountAction({ label: "跑", action: () => Promise.resolve() });
      expect(w.find(".libci-async-btn").exists()).toBe(true);
      expect(popOf(w).exists()).toBe(false);
    });

    it("confirm + action → confirm 态，交 PopConfirm 承载", () => {
      const w = mountAction({ label: "删", action: () => Promise.resolve(), confirm: true });
      expect(popOf(w).exists()).toBe(true);
      expect(w.find(".libci-async-btn").exists()).toBe(false);
      expect(buttonOf(w).exists()).toBe(true);
    });

    it("confirm 但无 action → 回落 sync（不产生无动作的气泡）", () => {
      const w = mountAction({ label: "删", confirm: true });
      expect(popOf(w).exists()).toBe(false);
      expect(buttonOf(w).exists()).toBe(true);
    });
  });

  describe("图标位", () => {
    it("#icon 插槽与 icon prop 等价，不被静默丢弃", () => {
      const w = mountAction({ label: "改密码" }, { icon: () => [h(Icon)] });
      expect(w.find(".stub-icon").exists()).toBe(true);
    });

    it("执行期间插槽图标让位给 3-dots-fade", async () => {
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

  describe("权限门控（can / canAny）", () => {
    it("有权限 → 按钮可用", () => {
      const w = mountAction({ label: "x", can: "project:this:repo:edit" });
      expect(buttonOf(w).exists()).toBe(true);
      expect(isDisabled(w)).toBe(false);
    });

    it("无权限 + canMode=hide（默认）→ 整块隐藏", () => {
      mocks.can.mockReturnValue(false);
      const w = mountAction({ label: "x", can: "project:this:repo:edit" });
      expect(buttonOf(w).exists()).toBe(false);
      expect(w.html()).not.toContain("button");
    });

    it("无权限但显式 disabled → 保留按钮并置灰，不隐藏", () => {
      mocks.can.mockReturnValue(false);
      const w = mountAction({ label: "x", can: "c1", disabled: true });
      expect(buttonOf(w).exists()).toBe(true);
      expect(isDisabled(w)).toBe(true);
    });

    it("无权限 + canMode=tooltip → 显示禁用并给出无权限提示", () => {
      mocks.can.mockReturnValue(false);
      const w = mountAction({ label: "x", can: "c1", canMode: "tooltip" });
      expect(buttonOf(w).exists()).toBe(true);
      expect(isDisabled(w)).toBe(true);
      expect(w.find(".stub-content").text()).toBe("T:base.status.noPermission");
    });

    it("can 数组默认 every：缺一即拒", () => {
      mocks.can.mockImplementation(code => code !== "b");
      const w = mountAction({ label: "x", can: ["a", "b"] });
      expect(buttonOf(w).exists()).toBe(false);
    });

    it("canAny=true → some：任一通过即可用", () => {
      mocks.can.mockImplementation(code => code === "b");
      const w = mountAction({ label: "x", can: ["a", "b"], canAny: true });
      expect(buttonOf(w).exists()).toBe(true);
      expect(isDisabled(w)).toBe(false);
    });
  });

  describe("accessDecision（外部决策）", () => {
    it("true → 可用；false → 隐藏", () => {
      expect(buttonOf(mountAction({ label: "x", accessDecision: true })).exists()).toBe(true);
      expect(buttonOf(mountAction({ label: "x", accessDecision: false })).exists()).toBe(false);
    });

    it("字符串 → 禁用并把该串作为禁用原因提示", () => {
      const w = mountAction({ label: "x", accessDecision: "环境已归档" });
      expect(isDisabled(w)).toBe(true);
      expect(w.find(".stub-content").text()).toBe("环境已归档");
    });

    // Must be a function: a static snapshot is unref'd once, so later state flips no longer drive the button.
    it("函数形式随响应式状态翻转重算（传静态快照则失效）", async () => {
      const allowed = ref(false);
      const w = mountAction({ label: "x", accessDecision: () => (allowed.value ? true : "不可用") });
      expect(isDisabled(w)).toBe(true);

      allowed.value = true;
      await w.vm.$nextTick();
      expect(isDisabled(w)).toBe(false);
    });

    // `disabled` is the caller's own state and must not be swallowed by decision mode.
    it("决策通过但显式 disabled → 置灰，并给出 disabledTooltip", () => {
      const w = mountAction({ label: "x", accessDecision: true, disabled: true, disabledTooltip: "未改动" });
      expect(isDisabled(w)).toBe(true);
      expect(w.find(".stub-content").text()).toBe("未改动");
    });

    it("决策给出拒绝原因时优先于 disabledTooltip", () => {
      const w = mountAction({ accessDecision: "环境已归档", disabled: true, disabledTooltip: "未改动", label: "x" });
      expect(w.find(".stub-content").text()).toBe("环境已归档");
    });
  });

  describe("提示优先级", () => {
    it("可用 → 悬停提示为 tooltip", () => {
      const w = mountAction({ label: "x", tooltip: "触发流水线" });
      expect(w.find(".stub-content").text()).toBe("触发流水线");
    });

    it("禁用 → 禁用原因压过 tooltip", () => {
      const w = mountAction({ label: "x", tooltip: "触发流水线", accessDecision: "需要更高权限" });
      expect(w.find(".stub-content").text()).toBe("需要更高权限");
    });

    it("禁用但无原因 → 回落 tooltip", () => {
      const w = mountAction({ label: "x", tooltip: "触发流水线", disabled: true });
      expect(w.find(".stub-content").text()).toBe("触发流水线");
    });
  });

  describe("异步动作状态机", () => {
    it("执行期间 loading 且禁用，结束后恢复", async () => {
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

    it("执行期间 icon 位换成 3-dots-fade，不用 Naive 自带转圈", async () => {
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

    it("成功 → 闪对勾（成功态可见）", async () => {
      const w = mountAction({ label: "跑", action: () => Promise.resolve() });
      void buttonOf(w).trigger("click");

      await vi.waitUntil(() => buttonOf(w).classes().includes("libci-action-btn--ok"));
    });

    it("成功瞬间图标位切换为对勾", async () => {
      const w = mountAction({ icon: Icon, label: "跑", action: () => Promise.resolve() });
      void buttonOf(w).trigger("click");

      await vi.waitUntil(() => w.find(".libci-action-btn__check").exists());
      expect(w.find(".stub-icon").exists()).toBe(false);
    });

    it("action 返回 false → 不闪成功", async () => {
      const w = mountAction({ label: "跑", action: () => Promise.resolve(false) });
      await buttonOf(w).trigger("click");
      await vi.waitUntil(() => !isDisabled(w));

      expect(buttonOf(w).classes()).not.toContain("libci-action-btn--ok");
    });

    it("抛错 + errorsToCaller（默认）→ 就地展示错误文案，不 toast", async () => {
      const action = vi.fn(() =>
        Promise.reject(Object.assign(new Error("x"), { code: "BOOM", message: "raw", domain: "business" })),
      );
      const w = mountAction({ label: "跑", action });

      await buttonOf(w).trigger("click");
      await vi.waitUntil(() => w.find(".libci-inline-error").exists());

      expect(w.find(".libci-inline-error__msg").text()).toBe("T:error.BOOM");
      expect(mocks.notify).not.toHaveBeenCalled();
    });

    it("errorsToCaller=false → 错误走全局 notify，不就地渲染", async () => {
      const err = Object.assign(new Error("x"), { code: "BOOM2", message: "raw", domain: "business" });
      const w = mountAction({ label: "跑", action: () => Promise.reject(err), errorsToCaller: false });

      await buttonOf(w).trigger("click");
      await vi.waitUntil(() => mocks.notify.mock.calls.length > 0);

      expect(w.find(".libci-inline-error").exists()).toBe(false);
    });

    it("transport 错误 → 提供重试按钮，点击可重跑", async () => {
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

    it("成功态 1.2s 后自动回落（对勾不常驻）", async () => {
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

  describe("tone 彩底与确认气泡配色", () => {
    it("tone 覆盖 type：以 color/textColor 驱动实心彩底与 AA 前景", () => {
      const w = mountAction({ label: "删", tone: "danger", type: "error" });
      const style = buttonOf(w).attributes("style") ?? "";
      const expected = readableFill(STATUS_COLORS.danger);

      expect(style).toContain(expected.fill);
      expect(style).toContain(expected.text);
      // A tone must reset type to default, or the native outline pollutes the solid fill.
      expect(buttonOf(w).classes()).toContain("n-button--default-type");
    });

    it("带文字 + tone → 保留实色白字，不进幽灵态（白字不能落在透明底上）", () => {
      const w = mountAction({ label: "创建子空间", tone: "brand" });
      const expected = readableFill("#3b82f6");

      expect(buttonOf(w).classes()).toContain("n-button--default-type");
      expect(buttonOf(w).classes()).not.toContain("libci-action-btn--toned");
      const style = buttonOf(w).attributes("style") ?? "";
      expect(style).toContain(expected.fill);
      expect(style).toContain(expected.text);
    });

    it("icon-only + tone → 走幽灵态，图标靠 tone 色承载语义", () => {
      const w = mountAction({ icon: Icon, ariaLabel: "编辑", tone: "indigo" });

      expect(buttonOf(w).classes()).toContain("n-button--tertiary-type");
      expect(buttonOf(w).classes()).toContain("libci-action-btn--toned");
    });

    it("未设 tone → 沿用原生 type，不注入彩底", () => {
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
    ])("confirm 气泡主按钮按 tone 映射：%s → %s", (tone, expected) => {
      const w = mountAction({ label: "x", tone, action: () => Promise.resolve(), confirm: true });
      expect(popOf(w).attributes("data-type")).toBe(expected);
    });

    it("无 tone 时气泡沿用 type", () => {
      const w = mountAction({ label: "x", type: "warning", action: () => Promise.resolve(), confirm: true });
      expect(popOf(w).attributes("data-type")).toBe("warning");
    });

    it("确认气泡透传标题与禁用提示", () => {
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

  describe("可访问性与属性透传", () => {
    it("仅图标（无文案）→ 补 aria-label，优先级 ariaLabel > tooltip > confirmTitle", () => {
      expect(buttonOf(mountAction({ icon: Icon, ariaLabel: "A", tooltip: "B" })).attributes("aria-label")).toBe("A");
      expect(buttonOf(mountAction({ icon: Icon, tooltip: "B" })).attributes("aria-label")).toBe("B");
      expect(buttonOf(mountAction({ icon: Icon, confirmTitle: "C" })).attributes("aria-label")).toBe("C");
      expect(buttonOf(mountAction({ icon: Icon })).attributes("aria-label")).toBeUndefined();
    });

    it("有文案时不设 aria-label（避免重复朗读）", () => {
      expect(
        buttonOf(mountAction({ icon: Icon, label: "编辑", ariaLabel: "A" })).attributes("aria-label"),
      ).toBeUndefined();
    });

    it("默认插槽优先于 label", () => {
      const w = mountAction({ label: "来自 prop" }, { default: () => [h("span", "来自插槽")] });
      expect(buttonOf(w).text()).toBe("来自插槽");
    });

    it("未声明属性透传到内部按钮", () => {
      expect(buttonOf(mountAction({ label: "x" })).attributes("data-attr")).toBe("kept");
    });

    it("tooltip 分支包裹 NTooltip 且触发区仍含按钮", () => {
      const w = mountAction({ label: "x", tooltip: "说明" });
      expect(w.find(".stub-content").text()).toBe("说明");
      expect(w.find(".stub-trigger button.n-button").exists()).toBe(true);
    });

    it("sync 态点击触发 onClick（异步态则由 action 接管）", async () => {
      const onClick = vi.fn();
      const w = mountAction({ label: "x", onClick });
      await buttonOf(w).trigger("click");
      expect(onClick).toHaveBeenCalledTimes(1);
    });

    it("异步态点击不触发 onClick（避免与 action 双跑）", async () => {
      const onClick = vi.fn();
      const action = vi.fn(() => Promise.resolve(true));
      const w = mountAction({ label: "x", onClick, action });

      await buttonOf(w).trigger("click");
      await vi.waitUntil(() => action.mock.calls.length > 0);
      expect(onClick).not.toHaveBeenCalled();
    });
  });
});
