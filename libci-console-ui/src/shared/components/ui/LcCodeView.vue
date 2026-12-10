<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { computed } from "vue";
import IconLucideCopy from "~icons/lucide/copy";
import { useCopyClipboard } from "@/shared/composables/useCopyClipboard";

const props = withDefaults(
  defineProps<{
    text: string;
    html: string;
    language: string;
    variant?: string;
  }>(),
  { variant: "" },
);

const { t } = useI18n();
const { copy } = useCopyClipboard();

const isEmpty = computed(() => props.text.trim() === "");

function onCopy(): void {
  void copy(props.text);
}
</script>

<template>
  <div :class="variant" class="libci-codeview">
    <div class="libci-codeview__header">
      <span class="libci-codeview__lang">{{ language }}</span>
      <NButton quaternary size="small" @click="onCopy">
        <template #icon>
          <IconLucideCopy :size="14" />
        </template>
        {{ t("base.action.copy.label") }}
      </NButton>
    </div>
    <div v-if="isEmpty" class="libci-codeview__empty">
      {{ t("cmp.codeView.empty") }}
    </div>
    <div v-else class="libci-codeview__body hljs" v-html="html" />
  </div>
</template>
