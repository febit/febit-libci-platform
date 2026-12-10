<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { computed } from "vue";
import { stringify } from "yaml";
import hljs from "@/shared/utils/highlight";
import LcCodeView from "./LcCodeView.vue";

const props = defineProps<{ data: unknown }>();

const text = computed(() => {
  const d = props.data;
  if (d === null || d === undefined) {
    return "";
  }
  if (typeof d === "string") {
    return d;
  }
  try {
    return stringify(d as never, { indent: 2, lineWidth: 0 });
  } catch {
    return String(d);
  }
});

const language = computed(() => {
  if (typeof props.data === "string") {
    const t = text.value.trim();
    return t[0] === "{" || t[0] === "[" ? "json" : "yaml";
  }
  return "yaml";
});

const html = computed(() =>
  text.value.trim() === "" ? "" : hljs.highlight(text.value, { language: language.value }).value,
);
</script>

<template>
  <LcCodeView :html="html" :language="language" :text="text" variant="libci-yaml" />
</template>

<style scoped>
.libci-yaml {
  height: 100%;
}
</style>
