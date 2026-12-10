<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { computed } from "vue";
import hljs from "@/shared/utils/highlight";
import LcCodeView from "./LcCodeView.vue";

const props = defineProps<{ data: unknown }>();

const text = computed(() => {
  if (props.data === null || props.data === undefined) {
    return "";
  }
  try {
    return JSON.stringify(props.data, null, 2);
  } catch {
    return String(props.data);
  }
});

const html = computed(() => (text.value.trim() === "" ? "" : hljs.highlight(text.value, { language: "json" }).value));
</script>

<template>
  <LcCodeView :html="html" :text="text" language="JSON" variant="libci-json" />
</template>

<style scoped>
.libci-json {
  height: 100%;
}
</style>

<!-- highlight.js syntax colors come from the global theme; token colors are not hardcoded here. -->
