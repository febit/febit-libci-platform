<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { Component } from "vue";

defineOptions({ name: "SegmentedSwitcher" });

interface SwitcherOption {
  value: string;
  label: string;
  icon?: Component;
  // Must stay rendered rather than filtered out: greyed + `reason` is the only way to say why it is unavailable.
  disabled?: boolean;
  reason?: string;
}

const props = withDefaults(
  defineProps<{
    modelValue: string;
    options: SwitcherOption[];
    composite?: string;
    showLabel?: boolean;
    /** `outline`: a lighter switch beside a tab bar; `filter`: one segmented control in a filter row. */
    variant?: "default" | "outline" | "filter";
  }>(),
  {
    showLabel: true,
    variant: "default",
  },
);

const emit = defineEmits<{ (e: "update:modelValue", v: string): void }>();

const listEl = ref<HTMLElement | null>(null);

function select(option: SwitcherOption) {
  if (option.disabled) {
    return;
  }
  emit("update:modelValue", option.value);
}

/** Every option renders exactly one tab element, in order — the composite variant renders its own. */
function focusValue(value: string) {
  const index = props.options.findIndex(option => option.value === value);
  if (index < 0) {
    return;
  }
  listEl.value?.querySelectorAll<HTMLElement>('[role="tab"]')[index]?.focus();
}

/** WAI-ARIA tabs: ←/→ must move selection and focus together, or the announced role is a lie. */
function onKeydown(event: KeyboardEvent) {
  if (!["ArrowLeft", "ArrowRight", "Home", "End"].includes(event.key)) {
    return;
  }
  // Only while focus is on a tab: a popselect's text input in the slot owns the arrow keys.
  if (!(event.target instanceof HTMLElement) || event.target.getAttribute("role") !== "tab") {
    return;
  }
  // A disabled option can never become the selection, so the arrow keys must step over it.
  const values = props.options.filter(option => !option.disabled).map(option => option.value);
  if (values.length === 0) {
    return;
  }
  const last = values.length - 1;
  const current = values.indexOf(props.modelValue);
  const next =
    event.key === "Home"
      ? 0
      : event.key === "End"
        ? last
        : event.key === "ArrowLeft"
          ? current <= 0
            ? last
            : current - 1
          : current === last || current < 0
            ? 0
            : current + 1;
  event.preventDefault();
  const value = values[next];
  if (value !== undefined) {
    emit("update:modelValue", value);
    focusValue(value);
  }
}
</script>

<template>
  <div
    ref="listEl"
    :class="{
      'libci-segmented--icons': !props.showLabel,
      'libci-segmented--outline': props.variant === 'outline',
      'libci-segmented--filter': props.variant === 'filter',
    }"
    class="libci-segmented"
    role="tablist"
    @keydown="onKeydown"
  >
    <template v-for="opt in options" :key="opt.value">
      <NTooltip v-if="opt.value !== composite" :disabled="!opt.disabled || !opt.reason">
        <template #trigger>
          <NButton
            :aria-disabled="opt.disabled ? 'true' : undefined"
            :aria-label="opt.disabled && opt.reason ? `${opt.label}: ${opt.reason}` : undefined"
            :aria-selected="modelValue === opt.value"
            :class="{ 'is-active': modelValue === opt.value, 'is-disabled': opt.disabled }"
            :quaternary="props.variant !== 'filter'"
            :title="opt.disabled ? undefined : opt.label"
            :type="props.variant === 'filter' ? (modelValue === opt.value ? 'primary' : 'default') : undefined"
            class="libci-segmented__item"
            role="tab"
            @click="select(opt)"
          >
            <component :is="opt.icon" v-if="opt.icon" :size="15" class="libci-segmented__item-icon" />
            <span v-if="props.showLabel" class="libci-segmented__item-label">{{ opt.label }}</span>
          </NButton>
        </template>
        {{ opt.reason }}
      </NTooltip>
      <slot v-else name="composite" />
    </template>
  </div>
</template>

<!-- Not scoped: the composite variant renders its active item through the #composite slot, and slot content
     carries the *consumer's* scope id, so a scoped rule here cannot reach `.libci-segmented__item`
     (see spec-libci-ui 样式所有权) -->
<style>
.libci-segmented {
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
  padding: var(--space-xs);
  border-radius: var(--radius-lg);
  background: var(--libci-color-surface-muted);
}

.libci-segmented--icons {
  gap: var(--space-2);
}

/* Paired with .n-button: Naive injects its CSS at runtime, so equal specificity would lose. */
.libci-segmented__item.n-button {
  display: inline-flex;
  align-items: center;

  /* NButton has a fixed height: padding-sized buttons must reset it. */
  height: auto;
  padding: var(--space-sm) var(--space-20);
  border: none;
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--libci-color-text-secondary);
  font-size: var(--text-md);
  line-height: 1.4;
  cursor: pointer;
  transition:
    background-color var(--transition-base) var(--ease-standard),
    color var(--transition-base) var(--ease-standard),
    box-shadow var(--transition-base) var(--ease-standard);
}

/* Must target .n-button__content, where NButton wraps the default slot. */
.libci-segmented__item.n-button > .n-button__content {
  align-items: center;
  display: flex;
  gap: var(--space-sm);
}

.libci-segmented--icons .libci-segmented__item {
  padding: var(--space-6) var(--space-10);
}

/* Outline variant: transparent with a hairline, one type size down — must not read as a second tab bar. */
.libci-segmented--outline {
  background: transparent;
  box-shadow: inset 0 0 0 1px var(--libci-color-border);
}

.libci-segmented--outline .libci-segmented__item.n-button {
  padding: var(--space-6) var(--space-md);
  font-size: var(--text-sm);
}

/* Hover must use the neutral tint (the active pill owns primary); :not keeps disabled grey. */
.libci-segmented--outline .libci-segmented__item.n-button:not(.is-disabled):hover {
  background: var(--libci-color-bg-hover);
  color: var(--libci-color-text-primary);
}

.libci-segmented--outline .libci-segmented__item.n-button.is-active {
  background: var(--libci-color-primary-soft);
  box-shadow: inset 0 0 0 1px var(--libci-color-primary-alpha-border);
}

/* Filter variant: a button group — one outlined row, the selected option filled primary. */
.libci-segmented--filter {
  background: transparent;
  box-shadow: none;
  gap: 0;
  padding: 0;
}

/* Fixed height and weight: switching a filter must not resize the row or shift its neighbours. */
.libci-segmented--filter .libci-segmented__item.n-button {
  background: var(--libci-color-surface-bg);
  border: 1px solid var(--libci-color-border);
  border-radius: 0;
  color: var(--libci-color-text-primary);
  font-size: var(--text-sm);
  font-weight: 500;
  height: 34px;
  padding: 0 var(--space-md);
}

.libci-segmented--filter .libci-segmented__item.n-button:first-child {
  border-radius: var(--radius-md) 0 0 var(--radius-md);
}

.libci-segmented--filter .libci-segmented__item.n-button:last-child {
  border-radius: 0 var(--radius-md) var(--radius-md) 0;
}

.libci-segmented--filter .libci-segmented__item.n-button + .libci-segmented__item.n-button {
  margin-left: -1px;
}

.libci-segmented--filter .libci-segmented__item.n-button.is-active {
  background: var(--libci-color-primary-btn);
  border-color: var(--libci-color-primary-btn);
  box-shadow: none;
  color: var(--libci-color-on-fill);
  font-weight: 500;
  position: relative;
  z-index: 1;
}

.libci-segmented--filter .libci-segmented__item.n-button.is-active:hover {
  background: var(--libci-color-primary-btn-hover);
}

.libci-segmented__item.n-button:hover {
  background: var(--libci-color-primary-soft);
  color: var(--libci-color-primary);
}

.libci-segmented__item.n-button:active {
  background: var(--libci-color-primary-alpha);
}

.libci-segmented__item.n-button.is-active {
  background: var(--libci-color-surface-bg);
  color: var(--libci-color-primary);
  font-weight: 600;
  box-shadow:
    var(--libci-color-shadow-sm),
    inset 0 0 0 1px var(--libci-color-primary-alpha-border);
}

.libci-segmented__item-icon {
  flex-shrink: 0;
  opacity: 0.75;
}

.libci-segmented__item.is-active .libci-segmented__item-icon {
  opacity: 1;
}

/* Cannot select, but must stay hoverable: the tooltip carries the reason it is unavailable. */
.libci-segmented__item.n-button.is-disabled,
.libci-segmented__item.n-button.is-disabled:hover {
  background: transparent;
  color: var(--libci-color-text-tertiary);
  font-weight: 400;
  box-shadow: none;
  cursor: not-allowed;
}

.libci-segmented__item.is-disabled .libci-segmented__item-icon {
  opacity: 0.4;
}
</style>
