<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import IconSvgSpinners3DotsScale from "~icons/svg-spinners/3-dots-scale";
import { useSvgSpinnerMotion } from "./svgSpinnerMotion";

defineOptions({ name: "LoadingDots" });

const props = withDefaults(defineProps<{ size?: number }>(), { size: 16 });

const host = ref<HTMLElement | null>(null);
useSvgSpinnerMotion(host);
</script>

<template>
  <span ref="host" class="libci-loading-dots">
    <IconSvgSpinners3DotsScale :height="props.size" :width="props.size" />
  </span>
</template>

<style scoped>
.libci-loading-dots {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
}
</style>
