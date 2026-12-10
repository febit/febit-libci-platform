<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { ProtectedRef } from "@/api/schema";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import IconLucidePlus from "~icons/lucide/plus";
import IconLucideTrash2 from "~icons/lucide/trash2";
import { ENUMS } from "@/components/meta/enums";
import { DEFAULT_MATCH_TYPE, protectedRefPatternProblem } from "@/domain/protected-ref";
import LcInlineError from "@/shared/components/ui/LcInlineError.vue";
import { createRowKey } from "@/shared/utils/rowKey";

defineOptions({ name: "BranchMatchInput" });

const props = withDefaults(
  defineProps<{
    modelValue: ProtectedRef[];
    placeholder?: string;
    addLabel?: string;
    disabled?: boolean;
    confirmDelete?: boolean;
    confirmDeleteTitle?: string;
  }>(),
  {
    placeholder: undefined,
    addLabel: undefined,
    disabled: false,
    confirmDelete: false,
    confirmDeleteTitle: undefined,
  },
);

const emit = defineEmits<{ (e: "update:modelValue", v: ProtectedRef[]): void }>();

const { t } = useI18n();

function rowProblem(rule: ProtectedRef): string | undefined {
  return protectedRefPatternProblem(rule) === "edge-space" ? t("validation.protectedRef.edgeSpace") : undefined;
}

const matchTypeOptions = computed(() =>
  Object.entries(ENUMS.protectedRefMatchType).map(([value, def]) => ({
    label: def.label(),
    value,
  })),
);

function onMatchTypeUpdate(rule: ProtectedRef, value: string | number | Array<string | number> | null) {
  if (typeof value === "string") {
    rule.matchType = value as ProtectedRef["matchType"];
  }
}

function add() {
  emit("update:modelValue", [...props.modelValue, { pattern: "", matchType: DEFAULT_MATCH_TYPE }]);
}

function remove(index: number) {
  const next = props.modelValue.slice();
  next.splice(index, 1);
  emit("update:modelValue", next);
}

function removeAction(index: number): Promise<void> {
  remove(index);
  return Promise.resolve();
}

const rowKey = createRowKey<ProtectedRef>();
</script>

<template>
  <div class="libci-branch-match">
    <div v-for="(rule, index) in modelValue" :key="rowKey(rule)" class="libci-branch-match__row">
      <div class="libci-branch-match__line">
        <NInputGroup class="libci-branch-match__group">
          <NSelect
            :disabled="disabled"
            :options="matchTypeOptions"
            :value="rule.matchType"
            size="small"
            style="width: 96px"
            @update:value="v => onMatchTypeUpdate(rule, v)"
          />
          <NInput
            v-model:value="rule.pattern"
            :disabled="disabled"
            :placeholder="placeholder"
            class="libci-branch-match__input"
            size="small"
          />
        </NInputGroup>

        <ActionButton
          :action="confirmDelete ? () => removeAction(index) : undefined"
          :aria-label="t('base.action.delete.label')"
          :confirm="confirmDelete"
          :confirm-title="confirmDeleteTitle"
          :disabled="disabled"
          :icon="IconLucideTrash2"
          :tooltip="t('base.action.delete.label')"
          size="small"
          tone="danger"
          @click="!confirmDelete ? remove(index) : undefined"
        />
      </div>
      <LcInlineError v-if="rowProblem(rule)" :message="rowProblem(rule)" />
    </div>

    <ActionButton
      :disabled="disabled"
      :icon="IconLucidePlus"
      :label="addLabel ?? t('base.action.add.label')"
      block
      dashed
      size="small"
      tone="brand"
      @click="add"
    />
  </div>
</template>

<style scoped>
.libci-branch-match {
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
  width: 100%;
}

.libci-branch-match__row {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.libci-branch-match__line {
  align-items: center;
  display: flex;
  gap: var(--space-sm);
}

.libci-branch-match__group {
  flex: 1;
  min-width: 0;
}

.libci-branch-match__input {
  flex: 1;
  min-width: 0;
}
</style>
