<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { JobVarVO } from "@/api/schema";
import type { ActionHandler, AppError } from "@/shared/contract";
import { NAlert } from "naive-ui";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideLock from "~icons/lucide/lock";

defineOptions({ name: "JobVarsView" });

const props = defineProps<{
  vars: JobVarVO[];
  loading?: boolean;
  error?: AppError | null;
  retry?: ActionHandler;
}>();

const { t } = useI18n();

const hasSensitive = computed(() => props.vars.some(v => v.masked || v.file));

/** One marker icon covers both hiding reasons; the tooltip spells out which ones apply. */
function markerLabel(v: JobVarVO): string | undefined {
  const labels: string[] = [];
  if (v.masked) {
    labels.push(t("cmp.ciVariable.props.masked.label"));
  }
  if (v.file) {
    labels.push(t("enum.ciVariableKind.FILE"));
  }
  return labels.length ? labels.join(" · ") : undefined;
}
</script>

<template>
  <div class="libci-job-vars">
    <div v-if="loading || error || !vars.length" class="libci-job-vars__state">
      <WidgetState
        :error="error"
        :kind="loading ? 'loading' : error ? 'error' : 'empty'"
        :message="loading ? t('cmp.state.loading') : error ? undefined : t('entity.jobPlan.empty.noVars')"
        :retry="retry"
      />
    </div>

    <template v-else>
      <NAlert v-if="hasSensitive" :bordered="false" :show-icon="false" class="libci-job-vars__alert" type="info">
        {{ t("entity.jobPlan.hint.sensitiveHidden") }}
      </NAlert>
      <div class="libci-job-vars__table">
        <div class="libci-job-vars__row libci-job-vars__row--head">
          <span />
          <span>{{ t("cmp.ciVariable.props.key.label") }}</span>
          <span>{{ t("cmp.ciVariable.props.value.label") }}</span>
        </div>
        <div v-for="v in vars" :key="v.key" class="libci-job-vars__row">
          <span v-if="v.masked || v.file" :title="markerLabel(v)" class="libci-job-vars__marker">
            <IconLucideLock :size="13" />
          </span>
          <span v-else />
          <CopyableText :value="v.key ?? null" mono />
          <CopyableText v-if="v.value != null" :value="v.value" mono wrap />
          <span v-else :aria-label="t('entity.jobPlan.hint.sensitiveHidden')" class="libci-job-vars__masked">••••</span>
        </div>
      </div>
    </template>
  </div>
</template>

<style scoped>
.libci-job-vars {
  padding: var(--space-md) 0;
}

.libci-job-vars__alert {
  margin-bottom: var(--space-xs);
}

.libci-job-vars__alert :deep(.n-alert-body) {
  padding: var(--space-sm) var(--space-md);
}

.libci-job-vars__state {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  padding: var(--space-sm) var(--space-md);
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-base);
}

.libci-job-vars__table {
  display: flex;
  flex-direction: column;
}

.libci-job-vars__row {
  display: grid;
  grid-template-columns: 16px minmax(120px, 1fr) minmax(0, 1.6fr);
  gap: var(--space-sm);
  align-items: start;
  padding: var(--space-sm) var(--space-md);
  border-bottom: 1px solid var(--libci-color-border);
  font-size: var(--text-base);
}

.libci-job-vars__row:last-child {
  border-bottom: none;
}

.libci-job-vars__row--head {
  align-items: center;
  color: var(--libci-color-text-secondary);
  font-size: var(--text-sm);
  font-weight: 600;
}

/* The shared copyable text is too tall for this dense row; tighten it so descenders clear the divider. */
.libci-job-vars__row :deep(.libci-copyable__text) {
  line-height: 1.25;
}

.libci-job-vars__marker {
  display: flex;
  align-items: center;
  height: calc(var(--text-base) * 1.25);
  color: var(--libci-color-text-tertiary);
}

.libci-job-vars__masked {
  color: var(--libci-color-text-tertiary);
  font-family: var(--font-mono);
  letter-spacing: 0.1em;
  line-height: 1.25;
}

/* Copy stays out of the way until the row is touched; it still takes space, so nothing shifts. */
.libci-job-vars__row :deep(.libci-copyable .n-button) {
  opacity: 0;
}

.libci-job-vars__row:hover :deep(.libci-copyable .n-button),
.libci-job-vars__row:focus-within :deep(.libci-copyable .n-button) {
  opacity: 0.55;
}

.libci-job-vars__row :deep(.libci-copyable .n-button:hover),
.libci-job-vars__row :deep(.libci-copyable .n-button:focus-visible) {
  opacity: 1;
}
</style>
