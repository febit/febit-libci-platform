<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script generic="T = Record<string, unknown>" lang="ts" setup>
import type { FormDraft } from "@/shared/form/formDraft";
import { NAlert, NButton } from "naive-ui";
import { computed, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import { formatRelativeTime } from "@/shared/utils/time";

/** Never revert from api.baseline: apply rewrites it, so revert from the snapshot taken when `present` first turns true. */
const props = withDefaults(defineProps<{ api?: FormDraft<T> }>(), {});
const { t } = useI18n();

const visible = ref(false);
const restored = ref(false);
let original: T | null = null;

const savedAtText = computed(() => (props.api ? formatRelativeTime(props.api.savedAt.value) : ""));

watch(
  () => props.api?.present.value,
  present => {
    if (present && props.api) {
      original = structuredClone(props.api.baseline);
      visible.value = true;
      restored.value = false;
    } else {
      visible.value = false;
      restored.value = false;
      original = null;
    }
  },
  { immediate: true },
);

function restore() {
  const api = props.api;
  if (!api) {
    return;
  }
  const d = api.peek();
  if (d === null) {
    // Another tab already committed it: there is nothing to restore, and "undo" would write back a stale baseline.
    visible.value = false;
    return;
  }
  api.apply(d);
  restored.value = true;
}

function undo() {
  const api = props.api;
  if (!api || original == null) {
    return;
  }
  api.apply(original);
  restored.value = false;
}

function discard() {
  props.api?.commit();
}
</script>

<template>
  <NAlert v-if="visible" style="margin-bottom: var(--space-md)" type="warning">
    <div class="libci-draft-line">
      <span class="libci-draft-text libci-truncate">{{ t("cmp.drawer.draft.offer", { time: savedAtText }) }}</span>
      <div class="libci-draft-actions">
        <template v-if="!restored">
          <NButton size="tiny" type="primary" @click="restore">
            {{ t("cmp.drawer.action.draftRestore.label") }}
          </NButton>
          <NButton size="tiny" @click="discard">
            {{ t("cmp.drawer.action.draftDiscard.label") }}
          </NButton>
        </template>
        <NButton v-else quaternary size="tiny" @click="undo">
          {{ t("cmp.drawer.action.draftUndo.label") }}
        </NButton>
      </div>
    </div>
  </NAlert>
</template>

<style scoped>
.libci-draft-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-md);
}

.libci-draft-text {
  flex: 1;
  min-width: 0;
}

.libci-draft-actions {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: var(--space-sm);
}
</style>
