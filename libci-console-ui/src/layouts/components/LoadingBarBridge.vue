<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { onUnmounted } from "vue";
import { useLoadingBar } from "naive-ui";
import { registerGlobalLoadingBar, unregisterGlobalLoadingBar } from "@/shared/composables/useGlobalLoadingBar";

registerGlobalLoadingBar(useLoadingBar());
onUnmounted(() => unregisterGlobalLoadingBar());
</script>

<template>
  <div />
</template>
