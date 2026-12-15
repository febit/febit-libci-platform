<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import { asRecord, asText } from "@/domain/job-spec";
import { createRowKey } from "@/shared/utils/rowKey";
import { whenIcon } from "./whenMeta";

const props = defineProps<{ rules: unknown }>();

const { t } = useI18n();

const RULE_WHEN: Record<string, { label: string; tone: "on" | "info" | "warn" | "off" }> = {
  on_success: { label: t("entity.jobSpec.props.rules.when.on.label"), tone: "on" },
  on_failure: { label: t("entity.jobSpec.props.rules.when.onFailure.label"), tone: "warn" },
  always: { label: t("entity.jobSpec.props.rules.when.always.label"), tone: "on" },
  manual: { label: t("entity.jobSpec.props.rules.when.manual.label"), tone: "info" },
  delayed: { label: t("entity.jobSpec.props.rules.when.delayed.label"), tone: "info" },
  never: { label: t("entity.jobSpec.props.rules.when.never.label"), tone: "off" },
};

function whenOf(rule: Record<string, unknown>): { label: string; tone: string } {
  const w = rule.when as string | undefined;
  if (!w) {
    return {
      label: t("entity.jobSpec.props.rules.when.on.label"),
      tone: "on",
    };
  }
  return RULE_WHEN[w] ?? { label: asText(w), tone: "on" };
}

const list = computed<Record<string, unknown>[]>(() =>
  Array.isArray(props.rules) ? (props.rules as Record<string, unknown>[]) : [],
);

const rowKey = createRowKey<Record<string, unknown>>();

function rulePaths(value: unknown): string[] {
  const paths = asRecord(value)?.paths;
  return Array.isArray(paths) ? paths.map(asText) : [];
}

function hasCond(rule: Record<string, unknown>): boolean {
  return typeof rule.if === "string" || rulePaths(rule.changes).length > 0 || rulePaths(rule.exists).length > 0;
}

function ruleNeeds(needs: unknown): string[] {
  const items: unknown[] = Array.isArray(needs) ? needs : needs ? [needs] : [];
  return items.map(item => (typeof item === "string" ? item : asText((item as Record<string, unknown>)?.job ?? item)));
}
</script>

<template>
  <div class="libci-rules">
    <p class="libci-text-note libci-text-note--flush">
      {{ t("entity.jobSpec.props.rules.hint") }}
    </p>

    <div v-for="(rule, i) in list" :key="rowKey(rule)" :class="`libci-rule--${whenOf(rule).tone}`" class="libci-rule">
      <div class="libci-rule__head">
        <span class="libci-rule__idx">{{ t("entity.jobSpec.props.rules.index.label", { n: i + 1 }) }}</span>
        <span :class="`libci-bool-chip--${whenOf(rule).tone}`" class="libci-bool-chip libci-rule__action">
          <NIcon :size="12"><component :is="whenIcon(rule.when)" /></NIcon>
          {{ whenOf(rule).label }}
        </span>
      </div>

      <div class="libci-rule__cond">
        <template v-if="hasCond(rule)">
          <code v-if="typeof rule.if === 'string'" class="libci-code-inline">if：{{ rule.if }}</code>
          <span v-if="rulePaths(rule.changes).length" class="libci-rule__cond-item">
            <span class="libci-rule__cond-label">changes</span>
            <ColorTag v-for="c in rulePaths(rule.changes)" :key="c" :label="c" :bordered="false" size="small" />
          </span>
          <span v-if="rulePaths(rule.exists).length" class="libci-rule__cond-item">
            <span class="libci-rule__cond-label">exists</span>
            <ColorTag v-for="c in rulePaths(rule.exists)" :key="c" :label="c" :bordered="false" size="small" />
          </span>
        </template>
        <span v-else class="libci-rule__default">{{ t("entity.jobSpec.props.rules.default.label") }}</span>
      </div>

      <div v-if="asRecord(rule.allowFailure)?.value !== undefined" class="libci-rule__row">
        <span class="libci-rule__row-label">allowFailure</span>
        <span class="libci-rule__row-val">{{
          asRecord(rule.allowFailure)?.value
            ? t("entity.jobSpec.props.rules.allowFailure.label")
            : t("entity.jobSpec.props.rules.blockPipeline.label")
        }}</span>
      </div>

      <div v-if="rule.variables && typeof rule.variables === 'object'" class="libci-rule__row">
        <span class="libci-rule__row-label">variables</span>
        <span class="libci-rule__row-val libci-rule__vars">
          <code
            v-for="[k, v] in Object.entries(rule.variables as Record<string, unknown>)"
            :key="k"
            class="libci-rule__var"
            >{{ k }} = {{ asText(v) }}</code
          >
        </span>
      </div>

      <div v-if="rule.needs" class="libci-rule__row">
        <span class="libci-rule__row-label">needs</span>
        <span class="libci-rule__row-val">
          <ColorTag v-for="n in ruleNeeds(rule.needs)" :key="n" :label="n" :bordered="false" size="small" />
        </span>
      </div>
    </div>
  </div>
</template>

<style scoped>
.libci-rules {
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
}

.libci-rule {
  border: 1px solid var(--libci-color-border);
  border-left: 3px solid var(--libci-color-border);
  border-radius: var(--radius-md);
  padding: var(--space-sm) var(--space-10);
  background: var(--libci-color-bg-elevated);
  transition: box-shadow var(--transition-base) var(--ease-standard);
}

.libci-rule--on {
  border-left-color: var(--libci-color-primary);
}

.libci-rule--info {
  border-left-color: var(--libci-color-info);
}

.libci-rule--warn {
  border-left-color: var(--libci-color-warning);
}

.libci-rule--off {
  border-left-color: var(--libci-color-text-tertiary);
  opacity: 0.82;
}

.libci-rule__head {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  margin-bottom: var(--space-6);
}

.libci-rule__idx {
  font-size: var(--text-sm);
  font-weight: 600;
  color: var(--libci-color-text-secondary);
}

.libci-rule__action {
  border-radius: var(--radius-sm);
  gap: var(--space-xs);
}

.libci-rule__cond {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-6);
  align-items: center;
}

.libci-rule__cond-item {
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
}

.libci-rule__cond-label {
  font-size: var(--text-xs);
  font-weight: 600;
  color: var(--libci-color-text-tertiary);
}

.libci-rule__default {
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
  font-style: italic;
}

.libci-rule__row {
  display: flex;
  gap: var(--space-sm);
  margin-top: var(--space-6);
  align-items: baseline;
}

.libci-rule__row-label {
  flex: 0 0 auto;
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
}

.libci-rule__row-val {
  font-size: var(--text-sm);
}

.libci-rule__vars {
  align-items: center;
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-6);
}

.libci-rule__var {
  font-family: var(--font-mono);
  font-size: var(--text-sm);
  color: var(--libci-json-key);
  background: var(--libci-color-surface-muted);
  padding: 1px var(--space-6);
  border-radius: var(--radius-sm);
}
</style>
