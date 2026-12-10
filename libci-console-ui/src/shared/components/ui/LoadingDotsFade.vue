<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import IconSvgSpinners3DotsFade from "~icons/svg-spinners/3-dots-fade";
import { useSvgSpinnerMotion } from "./svgSpinnerMotion";

defineOptions({ name: "LoadingDotsFade" });

const props = withDefaults(defineProps<{ size?: number }>(), { size: 16 });

const host = ref<HTMLElement | null>(null);
useSvgSpinnerMotion(host);
</script>

<template>
  <span ref="host" class="libci-loading-dots-fade">
    <IconSvgSpinners3DotsFade :height="props.size" :width="props.size" />
  </span>
</template>

<style scoped>
.libci-loading-dots-fade {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
}
</style>
