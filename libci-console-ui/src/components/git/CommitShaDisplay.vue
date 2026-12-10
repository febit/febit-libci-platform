<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { NPopover } from "naive-ui";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideGitCommit from "~icons/lucide/git-commit";
import { SHORT_SHA_LENGTH } from "@/domain/git-commit";

const props = withDefaults(
  defineProps<{
    sha?: string | null;
    shortLength?: number;
  }>(),
  { shortLength: SHORT_SHA_LENGTH },
);

const { t } = useI18n();

const shortSha = computed(() => (props.sha ? props.sha.slice(0, props.shortLength) : null));
</script>

<template>
  <NPopover
    v-if="shortSha"
    :delay="300"
    :duration="200"
    placement="right"
    style="max-width: var(--popover-max-width)"
    trigger="hover"
  >
    <template #trigger>
      <Chip :icon="IconLucideGitCommit" :round="false" :title="sha ?? undefined" mono size="tiny">
        {{ shortSha }}
      </Chip>
    </template>
    <div class="libci-commit-sha">
      <div class="libci-pop-header">
        <IconLucideGitCommit :size="14" />
        <span class="libci-commit-sha__title libci-truncate">{{ shortSha }}</span>
      </div>
      <div class="libci-commit-sha__row">
        <span class="libci-commit-sha__label">{{ t("cmp.commit.short") }}</span>
        <CopyableText :value="shortSha" mono />
      </div>
      <div class="libci-commit-sha__row">
        <span class="libci-commit-sha__label">{{ t("cmp.commit.full") }}</span>
        <CopyableText :value="sha ?? ''" mono />
      </div>
    </div>
  </NPopover>
  <span v-else class="libci-muted">—</span>
</template>

<!-- NPopover content teleports to body, so scoped styles do not apply. -->
<style>
.libci-commit-sha {
  display: flex;
  flex-direction: column;
  gap: var(--space-6);
  min-width: 260px;
}

.libci-commit-sha__title {
  font-size: var(--text-md);
  font-weight: 600;
}

.libci-commit-sha__row {
  align-items: center;
  display: flex;
  gap: var(--space-sm);
}

.libci-commit-sha__label {
  color: var(--libci-color-text-secondary);
  flex: 0 0 auto;
  font-size: var(--text-sm);
  width: 64px;
}
</style>
