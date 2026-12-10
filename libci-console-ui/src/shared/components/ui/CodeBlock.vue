<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { computed } from "vue";
import type { HighlightLanguage } from "@/shared/utils/highlight";
import hljs from "@/shared/utils/highlight";
import LcCodeView from "./LcCodeView.vue";

const props = defineProps<{
  code: string;
  language: HighlightLanguage;
  label?: string;
}>();

const html = computed(() =>
  props.code.trim() === "" ? "" : hljs.highlight(props.code, { language: props.language }).value,
);
</script>

<template>
  <LcCodeView :html="html" :language="label ?? language" :text="code" variant="libci-code-block" />
</template>

<style scoped>
.libci-code-block {
  height: auto;
  max-height: 360px;
}
</style>
