<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SelectOption, SelectRenderLabel } from "naive-ui";
import { NButton, NPopselect, NTag } from "naive-ui";
import type { Component } from "vue";
import { computed, h } from "vue";
import type { GitInstanceLiteVO } from "@/api/schema";
import { useI18n } from "vue-i18n";
import IconLucideChevronDown from "~icons/lucide/chevron-down";
import { GitInstancesApi } from "@/api";
import { useFetch } from "@/shared/composables/useFetch";
import LcInlineError from "@/shared/components/ui/LcInlineError.vue";
import { gitInstanceKindMeta } from "@/components/meta/enums";

defineOptions({ name: "GitInstancePopselect" });

const props = withDefaults(
  defineProps<{
    modelValue?: string | null;
    quickLinkOnly?: boolean;
    placeholder?: string;
    width?: number | "trigger";
    placement?: "bottom" | "bottom-start" | "bottom-end" | "top" | "top-start" | "top-end";
  }>(),
  {
    modelValue: null,
    quickLinkOnly: false,
    placeholder: undefined,
    width: "trigger",
    placement: "bottom",
  },
);

const emit = defineEmits<{
  (e: "update:modelValue", value: string | null): void;
}>();

const { t } = useI18n();

const instancesFetch = useFetch<GitInstanceLiteVO[]>(() => GitInstancesApi.list({}), { immediate: false });
const instances = computed(() => instancesFetch.lastData.value ?? []);
let hasLoaded = false;

async function loadOptions(): Promise<void> {
  if (hasLoaded || instancesFetch.loading.value) {
    return;
  }
  hasLoaded = true;
  const data = await instancesFetch.run();
  // A failed first load must stay retryable on the next open or inline retry.
  if (data == null) {
    hasLoaded = false;
  }
}

if (props.modelValue) {
  loadOptions();
}

const candidates = computed(() => instances.value.filter(it => !props.quickLinkOnly || it.quickLinkEnabled === true));

const options = computed<SelectOption[]>(() =>
  candidates.value.map(it => ({
    label: it.name,
    value: it.id == null ? undefined : String(it.id),
    disabled: !it.enabled,
  })),
);

const selectedInstance = computed(() => instances.value.find(it => String(it.id) === props.modelValue));

const triggerLabel = computed(
  () => selectedInstance.value?.name ?? props.placeholder ?? t("cmp.selects.gitInstancePlaceholder"),
);

const brand = computed<{ icon: Component; color: string | undefined } | undefined>(() => {
  const inst = selectedInstance.value;
  if (!inst) {
    return undefined;
  }
  const item = gitInstanceKindMeta(inst.kind);
  return {
    icon: item.icon,
    color: item.iconColor,
  };
});

const renderLabel: SelectRenderLabel = option => {
  const inst = candidates.value.find(it => it.id != null && String(it.id) === option.value);
  if (!inst) {
    return option.label as string;
  }
  const item = gitInstanceKindMeta(inst.kind);
  return h("div", { class: "libci-pop-node" }, [
    h("span", { class: "libci-pop-node__icon" }, [
      h(item.icon, { width: 18, height: 18, color: item.iconColor, style: { flexShrink: "0" } }),
    ]),
    h("span", { class: "libci-pop-node__name libci-pop-node__name--fill" }, inst.name),
    h("span", { class: "libci-pop-node__meta" }, item.label),
    !inst.enabled
      ? h(
          NTag,
          { class: "libci-pop-node__tag", size: "small", type: "warning", bordered: false },
          { default: () => t("base.status.disabled") },
        )
      : null,
  ]);
};

function onUpdate(value: string | number | Array<string | number> | null) {
  if (value == null || Array.isArray(value)) {
    emit("update:modelValue", null);
    return;
  }
  emit("update:modelValue", String(value));
}

function onShow(shown: boolean) {
  if (shown) {
    loadOptions();
  }
}
</script>

<template>
  <span class="libci-gip-root">
    <NPopselect
      :options="options"
      :placement="placement"
      :render-label="renderLabel"
      :value="modelValue"
      :width="width"
      scrollable
      size="small"
      trigger="click"
      @update:show="onShow"
      @update:value="onUpdate"
    >
      <slot :brand-icon="brand?.icon" :brand-icon-color="brand?.color" :label="triggerLabel">
        <NButton class="libci-git-inst-pop-select" quaternary>
          <component
            :is="brand?.icon"
            v-if="brand"
            :color="brand.color"
            :height="16"
            :style="{ flexShrink: '0' }"
            :width="16"
          />
          <span class="libci-git-inst-pop-select__text libci-truncate">{{ triggerLabel }}</span>
          <IconLucideChevronDown class="libci-git-inst-pop-select__caret" />
        </NButton>
      </slot>
    </NPopselect>
    <LcInlineError v-if="instancesFetch.error.value" :error="instancesFetch.error.value" :retry="loadOptions" />
  </span>
</template>

<style scoped>
.libci-gip-root {
  display: inline-flex;
  flex-direction: column;
  width: 100%;
}

.libci-git-inst-pop-select {
  display: inline-flex;
  align-items: center;
  width: 100%;
  height: 34px;
  padding: 0 var(--space-10);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-md);
  background: var(--libci-color-surface-bg);
  color: var(--libci-color-text-primary);
  font-size: var(--text-md);
  cursor: pointer;
  transition: border-color var(--transition-base) var(--ease-standard);
}

/* NButton wraps default slot content in __content: spacing and width must target that wrapper, not the slot children */
.libci-git-inst-pop-select :deep(.n-button__content) {
  display: flex;
  align-items: center;
  gap: var(--space-6);
  width: 100%;
  min-width: 0;
}

.libci-git-inst-pop-select:hover {
  border-color: var(--libci-color-primary);
}

.libci-git-inst-pop-select__text {
  flex: 1;
  min-width: 0;
  text-align: left;
}

.libci-git-inst-pop-select__caret {
  flex: 0 0 auto;
  width: 14px;
  height: 14px;
  color: var(--libci-color-text-tertiary);
}
</style>
