/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// WAI-ARIA tablist: arrow keys must move selection and focus together, or the advertised role lies.
import type { VueWrapper } from "@vue/test-utils";
import { mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vitest";

interface SwitchOption {
  value: string;
  label: string;
  disabled?: boolean;
  reason?: string;
}

const OPTIONS: SwitchOption[] = [
  { value: "a", label: "A" },
  { value: "b", label: "B" },
  { value: "c", label: "C" },
];

interface Harness {
  wrapper: VueWrapper;
  selected: ReturnType<typeof vi.fn>;
}

const mounted: VueWrapper[] = [];

function mountSwitcher(options: SwitchOption[] = OPTIONS, modelValue = "a", composite?: string): Harness {
  const selected = vi.fn();
  const wrapper = mount(SegmentedSwitcher, {
    attachTo: document.body,
    props: {
      options,
      modelValue,
      composite,
      // v-model's listener half, as a real parent binds it.
      "onUpdate:modelValue": selected,
    },
  });
  mounted.push(wrapper);
  return { wrapper, selected };
}

/** Real-user shape: the keydown fires on the focused tab and bubbles to the tablist. */
async function keydown(wrapper: VueWrapper, key: string, fromIndex = 0): Promise<void> {
  const tab = wrapper.findAll('[role="tab"]')[fromIndex]!.element as HTMLElement;
  tab.dispatchEvent(new KeyboardEvent("keydown", { key, bubbles: true, cancelable: true }));
  await wrapper.vm.$nextTick();
}

function focusedIndex(wrapper: VueWrapper): number {
  const tabs = wrapper.findAll('[role="tab"]').map(tab => tab.element);
  return tabs.indexOf(document.activeElement as Element);
}

afterEach(() => {
  for (const wrapper of mounted.splice(0)) {
    wrapper.unmount();
  }
});

describe("shared/components/ui/SegmentedSwitcher（键盘模型）", () => {
  it("→ 选中下一项并把焦点带过去", async () => {
    const { wrapper, selected } = mountSwitcher();
    await keydown(wrapper, "ArrowRight");
    expect(selected).toHaveBeenCalledWith("b");
    expect(focusedIndex(wrapper)).toBe(1);
  });

  it("← 在首项回绕到末项", async () => {
    const { wrapper, selected } = mountSwitcher();
    await keydown(wrapper, "ArrowLeft");
    expect(selected).toHaveBeenCalledWith("c");
    expect(focusedIndex(wrapper)).toBe(2);
  });

  it("末项 → 回绕到首项", async () => {
    const { wrapper, selected } = mountSwitcher(OPTIONS, "c");
    await keydown(wrapper, "ArrowRight");
    expect(selected).toHaveBeenCalledWith("a");
    expect(focusedIndex(wrapper)).toBe(0);
  });

  it("home / end 直取两端", async () => {
    const { wrapper, selected } = mountSwitcher(OPTIONS, "b");
    await keydown(wrapper, "Home");
    await keydown(wrapper, "End");
    expect(selected.mock.calls.map(call => call[0])).toEqual(["a", "c"]);
    expect(focusedIndex(wrapper)).toBe(2);
  });

  it("其它按键不拦截（Tab / Enter 仍走原生行为）", async () => {
    const { wrapper, selected } = mountSwitcher();
    await keydown(wrapper, "Tab");
    await keydown(wrapper, "Enter");
    expect(selected).not.toHaveBeenCalled();
  });

  // A popselect's text input in the slot owns the arrow keys (it moves the caret): never switch the view there.
  it("焦点不在 tab 上时不接管方向键", async () => {
    const { wrapper, selected } = mountSwitcher();
    const input = document.createElement("input");
    wrapper.find('[role="tablist"]').element.appendChild(input);
    input.dispatchEvent(new KeyboardEvent("keydown", { key: "ArrowRight", bubbles: true, cancelable: true }));
    await wrapper.vm.$nextTick();
    expect(selected).not.toHaveBeenCalled();
  });

  it("选中值与任何选项都不匹配时，→ 落到首项而不是原地不动", async () => {
    const { wrapper, selected } = mountSwitcher(OPTIONS, "unknown");
    await keydown(wrapper, "ArrowRight");
    expect(selected).toHaveBeenCalledWith("a");
    expect(focusedIndex(wrapper)).toBe(0);
  });

  // An unavailable option must stay visible (greyed + reason) but never become the selection.
  it("置灰项点击不派发选中", async () => {
    const { wrapper, selected } = mountSwitcher([
      { value: "a", label: "A" },
      { value: "b", label: "B", disabled: true, reason: "不可用" },
    ]);
    await wrapper.findAll('[role="tab"]')[1]!.trigger("click");
    expect(selected).not.toHaveBeenCalled();
  });

  it("方向键跳过置灰项", async () => {
    const { wrapper, selected } = mountSwitcher([
      { value: "a", label: "A" },
      { value: "b", label: "B", disabled: true, reason: "不可用" },
      { value: "c", label: "C" },
    ]);
    await keydown(wrapper, "ArrowRight");
    expect(selected).toHaveBeenCalledWith("c");
    expect(focusedIndex(wrapper)).toBe(2);
  });

  it("composite 变体：焦点顺序与 options 渲染顺序一致", async () => {
    const selected = vi.fn();
    const wrapper = mount(SegmentedSwitcher, {
      attachTo: document.body,
      props: { "options": OPTIONS, "modelValue": "a", "composite": "b", "onUpdate:modelValue": selected },
      slots: { composite: () => h("button", { role: "tab" }, "B!") },
    });
    mounted.push(wrapper);
    await keydown(wrapper, "ArrowRight");
    expect(selected).toHaveBeenCalledWith("b");
    expect(focusedIndex(wrapper)).toBe(1);
  });

  // A second switcher beside a real tab bar must look secondary: the modifier class carries that difference.
  it("outline 变体带专属修饰类，默认不带", () => {
    const plain = mount(SegmentedSwitcher, { props: { modelValue: "a", options: OPTIONS } });
    const outline = mount(SegmentedSwitcher, { props: { modelValue: "a", options: OPTIONS, variant: "outline" } });
    mounted.push(plain, outline);
    expect(plain.classes()).not.toContain("libci-segmented--outline");
    expect(outline.classes()).toContain("libci-segmented--outline");
  });

  it("filter 变体带专属修饰类，不叠 outline", () => {
    const plain = mount(SegmentedSwitcher, { props: { modelValue: "a", options: OPTIONS } });
    const filter = mount(SegmentedSwitcher, { props: { modelValue: "a", options: OPTIONS, variant: "filter" } });
    mounted.push(plain, filter);
    expect(plain.classes()).not.toContain("libci-segmented--filter");
    expect(filter.classes()).toContain("libci-segmented--filter");
    expect(filter.classes()).not.toContain("libci-segmented--outline");
  });

  it("filter 变体的选项用按钮类型：选中 primary、其余 default", () => {
    const filter = mount(SegmentedSwitcher, { props: { modelValue: "a", options: OPTIONS, variant: "filter" } });
    mounted.push(filter);
    const tabs = filter.findAll('[role="tab"]');
    expect(tabs[0]!.classes()).toContain("n-button--primary-type");
    expect(tabs[1]!.classes()).toContain("n-button--default-type");
  });
});
