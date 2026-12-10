<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import IconLucideGitBranch from "~icons/lucide/git-branch";

defineOptions({ name: "GitRepoPickCard" });

defineProps<{
  title?: string;
  hint?: string;
}>();

const model = defineModel<string | null>({ required: true });
</script>

<template>
  <GitRepoPopselect v-model="model" placement="bottom">
    <PickCardShell :hint="hint" :icon="IconLucideGitBranch" :title="title" />
  </GitRepoPopselect>
</template>
