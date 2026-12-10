<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import IconSvgSpinnersBarsScaleFade from "~icons/svg-spinners/bars-scale-fade";
import { useSvgSpinnerMotion } from "./svgSpinnerMotion";

defineOptions({ name: "LoadingBars" });

const props = withDefaults(defineProps<{ size?: number }>(), { size: 22 });

const host = ref<HTMLElement | null>(null);
useSvgSpinnerMotion(host);
</script>

<template>
  <span ref="host" class="libci-loading-bars">
    <IconSvgSpinnersBarsScaleFade :height="props.size" :width="props.size" />
  </span>
</template>

<style scoped>
/* Loading colour stays primary, as Spin/Table/Switch do in tokens.ts. */
.libci-loading-bars {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  color: var(--libci-color-primary);

  /* Owned here: consumers must not re-add the same delay on their wrapper. */
  animation: libci-status-fade-in var(--transition-base) var(--ease-standard) 0.3s backwards;
}
</style>
