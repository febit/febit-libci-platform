<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { ActionHandler } from "@/shared/contract";
import { NButton, NPopconfirm, NTooltip } from "naive-ui";

import { computed, nextTick, ref, watch } from "vue";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";
import { useFeedback } from "@/shared/composables/useFeedback";
import { normalizeError } from "@/shared/http/error";
import { isActionFailure } from "@/shared/utils/actionResult";

const props = withDefaults(
  defineProps<{
    action: ActionHandler;
    title?: string;
    positiveText?: string;
    negativeText?: string;
    type?: "primary" | "default" | "error" | "warning" | "success" | "info" | "tertiary";
    disabled?: boolean;
    disabledTooltip?: string;
    tooltip?: string;
    trigger?: string;
    placement?: string;
    show?: boolean;
    manual?: boolean;
    negative?: () => void;
  }>(),
  {
    type: "error",
    disabled: false,
    disabledTooltip: undefined,
    tooltip: undefined,
    placement: "top",
    show: undefined,
    manual: false,
    negative: undefined,
  },
);
const emit = defineEmits<{ (e: "done"): void; (e: "update:show", v: boolean): void }>();

const { t } = useI18n();

// Computed, not a prop default: a module-level default would freeze the language of the first load.
const positiveText = computed(() => props.positiveText ?? t("base.action.confirm.label"));
const negativeText = computed(() => props.negativeText ?? t("base.action.cancel.label"));

const innerShow = ref(false);

const show = computed({
  get: () => props.show ?? innerShow.value,
  set: v => {
    innerShow.value = v;
    if (props.show !== undefined) {
      emit("update:show", v);
    }
  },
});
const loading = ref(false);
const popoverRef = ref<{ syncPosition: () => void } | null>(null);

// The drawer can still be animating when the confirm opens: its trigger rect is stale at mount.
watch(
  show,
  async value => {
    if (!value) {
      return;
    }
    await nextTick();
    popoverRef.value?.syncPosition();
    requestAnimationFrame(() => popoverRef.value?.syncPosition());
  },
  { immediate: true },
);

async function onPositive() {
  // Re-entry while a confirm is in flight is ignored: re-entry is guarded here, not by `disabled`.
  if (loading.value) {
    return;
  }
  loading.value = true;
  try {
    const ok = await props.action();
    // The failure verdict is shared with ActionButton: `false` and `{ ok: false }` must both keep the popover open.
    if (isActionFailure(ok)) {
      return;
    }
    show.value = false;
    emit("done");
  } catch (e) {
    useFeedback().notify(normalizeError(e));
  } finally {
    loading.value = false;
  }
}

function onNegative() {
  show.value = false;
  props.negative?.();
}
</script>

<template>
  <NPopconfirm
    ref="popoverRef"
    v-model:show="show"
    :placement="placement as never"
    :trigger="manual ? 'manual' : undefined"
    content-class="libci-popconfirm-content"
  >
    <template #trigger>
      <NTooltip v-if="(disabled && disabledTooltip) || tooltip" trigger="hover">
        <template #trigger>
          <slot name="trigger">
            <NButton :disabled="disabled" :type="type as never">
              <slot>{{ trigger ?? t("cmp.popConfirm.action.delete.label") }}</slot>
            </NButton>
          </slot>
        </template>
        {{ (disabled && disabledTooltip) || tooltip }}
      </NTooltip>
      <slot v-else name="trigger">
        <NButton :disabled="disabled" :type="type as never">
          <slot>{{ trigger ?? t("cmp.popConfirm.action.delete.label") }}</slot>
        </NButton>
      </slot>
    </template>
    <template #action>
      <NButton
        :aria-busy="loading || undefined"
        :disabled="loading"
        :type="type as never"
        class="libci-popconfirm__action-btn"
        size="small"
        @click="onPositive"
      >
        <template v-if="loading" #icon>
          <LoadingDotsFade :size="14" />
        </template>
        {{ positiveText }}
      </NButton>
      <NButton :disabled="loading" class="libci-popconfirm__action-btn" quaternary size="small" @click="onNegative">
        {{ negativeText }}
      </NButton>
    </template>
    <slot>{{ title }}</slot>
  </NPopconfirm>
</template>

<style>
/* Global + libci-prefixed because it is teleported to body; `anywhere` lets min-content honor soft wrapping. */
.libci-popconfirm-content {
  max-width: 320px;
}

.libci-popconfirm-content .n-popconfirm__body {
  overflow-wrap: anywhere;
}

.libci-popconfirm__action-btn > .n-button__content {
  align-items: center;
  display: flex;
}
</style>
