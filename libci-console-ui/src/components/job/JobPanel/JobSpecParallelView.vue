<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideLayers from "~icons/lucide/layers";
import { asText } from "@/domain/job-spec";

const props = defineProps<{ parallel: unknown }>();

const { t } = useI18n();

const isNumber = computed(() => typeof props.parallel === "number");
const parallelNumber = computed(() => props.parallel as number);

const parallelObject = computed(() => {
  const parallel = props.parallel;
  if (!parallel || typeof parallel !== "object" || Array.isArray(parallel)) {
    return undefined;
  }
  return parallel as Record<string, unknown>;
});

const matrix = computed<Record<string, unknown>[]>(() => {
  const value = parallelObject.value?.matrix;
  return Array.isArray(value) ? (value as Record<string, unknown>[]) : [];
});

const total = computed<number | undefined>(() => {
  const value = parallelObject.value?.total;
  return typeof value === "number" ? value : undefined;
});

const matrixEntries = computed(() =>
  matrix.value.map(entry =>
    Object.entries(entry).map(([k, v]) => ({
      name: k,
      values: Array.isArray(v) ? (v as unknown[]).map(asText) : [asText(v)],
    })),
  ),
);

const comboCount = computed(() => {
  let n = 1;
  for (const entry of matrixEntries.value) {
    for (const col of entry) {
      n *= Math.max(1, col.values.length);
    }
  }
  return n;
});
</script>

<template>
  <div class="libci-parallel">
    <p v-if="isNumber" class="libci-parallel__line">
      {{ t("entity.jobSpec.props.parallel.runs.label", { n: parallelNumber }) }}
    </p>
    <p v-else-if="total !== undefined" class="libci-parallel__line">
      {{ t("entity.jobSpec.props.parallel.runsSimple.label", { n: total }) }}
    </p>

    <template v-if="matrixEntries.length">
      <p class="libci-meta-row libci-parallel__hint">
        <NIcon :size="13">
          <IconLucideLayers />
        </NIcon>
        {{ t("entity.jobSpec.props.parallel.matrix.label", { count: comboCount }) }}
      </p>
      <div v-for="(entry, ei) in matrixEntries" :key="ei" class="libci-parallel__matrix">
        <span class="libci-parallel__matrix-title">{{
          t("entity.jobSpec.props.parallel.dimension.label", { n: ei + 1 })
        }}</span>
        <div v-for="col in entry" :key="col.name" class="libci-parallel__col">
          <span class="libci-parallel__col-name">{{ col.name }}</span>
          <ColorTag v-for="v in col.values" :key="v" :label="v" :bordered="false" size="small" />
        </div>
      </div>
    </template>

    <p v-if="!isNumber && !matrixEntries.length && total === undefined" class="libci-parallel__line">
      {{ t("entity.jobSpec.props.parallel.config.label", { value: asText(parallel) }) }}
    </p>
  </div>
</template>

<style scoped>
.libci-parallel {
  display: flex;
  flex-direction: column;
  gap: var(--space-6);
}

.libci-parallel__line {
  margin: 0;
  font-size: var(--text-base);
  color: var(--libci-color-text-primary);
}

.libci-parallel__line b {
  color: var(--libci-color-primary);
  font-weight: 600;
}

.libci-parallel__hint {
  margin: 0;
}

.libci-parallel__hint .n-icon {
  color: var(--libci-color-info);
}

.libci-parallel__matrix {
  display: flex;
  flex-direction: column;
  gap: var(--space-6);
  padding: var(--space-sm) var(--space-10) var(--space-sm) var(--space-md);
  border: 1px dashed var(--libci-color-border);
  border-left: 3px solid var(--libci-color-info);
  border-radius: var(--radius-md);
}

.libci-parallel__matrix-title {
  font-size: var(--text-xs);
  font-weight: 600;
  color: var(--libci-color-text-tertiary);
  letter-spacing: 0.02em;
}

.libci-parallel__col {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-6);
}

.libci-parallel__col-name {
  flex: 0 0 auto;
  font-size: var(--text-sm);
  font-weight: 600;
  color: var(--libci-json-key);
}
</style>
