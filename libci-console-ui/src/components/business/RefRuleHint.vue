<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { useI18n } from "vue-i18n";
import type { ProtectedRef } from "@/api/schema";
import { ENUMS } from "@/components/meta/enums";

defineOptions({ name: "RefRuleHint" });

interface Example {
  matchType: ProtectedRef["matchType"];
  pattern: string;
  ref: string;
  match: boolean;
  note?: string;
}

const { t } = useI18n();

const TYPES = Object.keys(ENUMS.protectedRefMatchType) as ProtectedRef["matchType"][];

const DESC: Record<ProtectedRef["matchType"], string> = {
  EXACT: "cmp.refRuleHint.desc.exact",
  PREFIX: "cmp.refRuleHint.desc.prefix",
  ANT: "cmp.refRuleHint.desc.ant",
  REGEX: "cmp.refRuleHint.desc.regex",
};

// Probed against the backend matcher: the examples are behaviour, not copy.
const EXAMPLES: Example[] = [
  { matchType: "EXACT", pattern: "main", ref: "main", match: true },
  { matchType: "PREFIX", pattern: "feature", ref: "features/x", match: true },
  { matchType: "ANT", pattern: "refs/heads/*", ref: "refs/heads/main", match: true },
  {
    matchType: "ANT",
    pattern: "refs/heads/*",
    ref: "refs/heads/feature/x",
    match: false,
    note: "cmp.refRuleHint.examples.starOneSegment",
  },
  {
    matchType: "ANT",
    pattern: "refs/heads/**",
    ref: "refs/heads/feature/x",
    match: true,
    note: "cmp.refRuleHint.examples.doubleStar",
  },
  {
    matchType: "REGEX",
    pattern: "v\\d+",
    ref: "release-v1",
    match: false,
    note: "cmp.refRuleHint.examples.fullMatch",
  },
];
</script>

<template>
  <div class="libci-ref-rule-hint">
    <h3 class="libci-form-section__title libci-ref-rule-hint__heading">{{ t("cmp.refRuleHint.title") }}</h3>
    <dl class="libci-ref-rule-hint__rows">
      <template v-for="type in TYPES" :key="type">
        <dt class="libci-ref-rule-hint__type">{{ ENUMS.protectedRefMatchType[type].label() }}</dt>
        <dd class="libci-ref-rule-hint__desc">{{ t(DESC[type]) }}</dd>
      </template>
    </dl>

    <h3 class="libci-form-section__title libci-ref-rule-hint__heading">{{ t("cmp.refRuleHint.examples.title") }}</h3>
    <ul class="libci-ref-rule-hint__examples">
      <li v-for="ex in EXAMPLES" :key="`${ex.pattern} ${ex.ref}`" class="libci-ref-rule-hint__example">
        <span class="libci-ref-rule-hint__type">{{ ENUMS.protectedRefMatchType[ex.matchType].label() }}</span>
        <code class="libci-code-inline">{{ ex.pattern }}</code>
        <span aria-hidden="true" class="libci-ref-rule-hint__arrow">→</span>
        <code class="libci-code-inline">{{ ex.ref }}</code>
        <span :class="['libci-ref-rule-hint__verdict', ex.match ? 'is-match' : 'is-miss']">
          {{ t(ex.match ? "cmp.refRuleHint.examples.match" : "cmp.refRuleHint.examples.miss") }}
        </span>
        <span v-if="ex.note" class="libci-ref-rule-hint__note">{{ t(ex.note) }}</span>
      </li>
    </ul>
  </div>
</template>

<style scoped>
/* Paragraph-level note: compact body so it never outweighs the fields below it. */
.libci-ref-rule-hint {
  background: var(--libci-color-info-bg);
  border-radius: var(--radius-md);
  padding: var(--space-sm) var(--space-md);
}

.libci-ref-rule-hint__heading {
  margin: 0;
}

.libci-ref-rule-hint__rows {
  display: grid;
  gap: var(--space-2) var(--space-md);
  grid-template-columns: max-content 1fr;
  margin: var(--space-xs) 0 0;
}

.libci-ref-rule-hint__type {
  color: var(--libci-color-text-secondary);
  font-size: var(--text-sm);
}

.libci-ref-rule-hint__desc {
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-sm);
  line-height: 1.5;
  margin: 0;
}

.libci-ref-rule-hint__examples {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  list-style: none;
  margin: var(--space-xs) 0 0;
  padding: 0;
}

.libci-ref-rule-hint__example {
  align-items: center;
  display: flex;
  flex-wrap: wrap;
  font-size: var(--text-sm);
  gap: var(--space-sm);
}

.libci-ref-rule-hint__arrow,
.libci-ref-rule-hint__verdict,
.libci-ref-rule-hint__note {
  font-size: var(--text-sm);
}

.libci-ref-rule-hint__arrow {
  color: var(--libci-color-text-tertiary);
}

.libci-ref-rule-hint__verdict.is-match {
  color: var(--libci-color-success);
}

.libci-ref-rule-hint__verdict.is-miss {
  color: var(--libci-color-danger);
}

.libci-ref-rule-hint__note {
  color: var(--libci-color-text-tertiary);
}
</style>
