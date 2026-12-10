<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { PasswordStrengthLevel } from "@/shared/utils/passwordStrength";
import { evaluatePasswordStrength } from "@/shared/utils/passwordStrength";
import { computed } from "vue";
import { useI18n } from "vue-i18n";

/** Advisory only, never a validation gate: the backend imposes no password policy. */
defineOptions({ name: "PasswordStrength" });

const props = withDefaults(
  defineProps<{
    password?: string;
    personal?: readonly string[];
  }>(),
  { password: "", personal: () => [] },
);

const { t } = useI18n();

const SEGMENT_TOTAL = 4;
const FILLED_BY_LEVEL: Record<PasswordStrengthLevel, number> = {
  veryWeak: 1,
  weak: 2,
  fair: 3,
  strong: 4,
};

/** Keys must stay literal (never `t(\`…${level}\`)`): the i18n audit only recognizes literal keys as in use. */
const LEVEL_LABEL_KEYS: Record<PasswordStrengthLevel, string> = {
  veryWeak: "cmp.passwordStrength.level.veryWeak",
  weak: "cmp.passwordStrength.level.weak",
  fair: "cmp.passwordStrength.level.fair",
  strong: "cmp.passwordStrength.level.strong",
};

const result = computed(() => evaluatePasswordStrength(props.password, props.personal));
const filled = computed(() => FILLED_BY_LEVEL[result.value.level]);
const levelLabel = computed(() => t(LEVEL_LABEL_KEYS[result.value.level]));
</script>

<template>
  <div
    v-if="password"
    :class="`libci-password-strength--${result.level}`"
    aria-live="polite"
    class="libci-password-strength"
    role="status"
  >
    <div class="libci-password-strength__meter">
      <div aria-hidden="true" class="libci-password-strength__bars">
        <span
          v-for="index in SEGMENT_TOTAL"
          :key="index"
          :class="{ 'is-filled': index <= filled }"
          class="libci-password-strength__bar"
        />
      </div>
      <span class="libci-password-strength__level">{{ levelLabel }}</span>
    </div>
  </div>
</template>

<style scoped>
.libci-password-strength {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  margin-top: var(--space-6);
}

.libci-password-strength__meter {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
}

.libci-password-strength__bars {
  display: flex;
  flex: 1;
  gap: var(--space-xs);
}

.libci-password-strength__bar {
  flex: 1;
  height: 4px;
  background: var(--libci-color-bg-hover);
  border-radius: var(--radius-pill);
  transition: background-color var(--transition-base) ease;
}

.libci-password-strength__level {
  flex: none;
  font-size: var(--text-sm);
  color: var(--libci-color-text-secondary);
  white-space: nowrap;
}

.libci-password-strength--veryWeak .libci-password-strength__bar.is-filled,
.libci-password-strength--weak .libci-password-strength__bar.is-filled {
  background: var(--libci-color-danger);
}

.libci-password-strength--fair .libci-password-strength__bar.is-filled {
  background: var(--libci-color-warning);
}

.libci-password-strength--strong .libci-password-strength__bar.is-filled {
  background: var(--libci-color-success);
}
</style>
