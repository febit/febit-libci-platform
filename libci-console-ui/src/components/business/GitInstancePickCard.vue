<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import IconLucideServer from "~icons/lucide/server";

defineOptions({ name: "GitInstancePickCard" });

withDefaults(
  defineProps<{
    modelValue?: string | null;
    placeholder?: string;
    hint?: string;
    quickLinkOnly?: boolean;
  }>(),
  { modelValue: null, placeholder: undefined, hint: undefined, quickLinkOnly: false },
);

const emit = defineEmits<{
  (e: "update:modelValue", value: string | null): void;
}>();

function onUpdate(value: string | null): void {
  emit("update:modelValue", value);
}
</script>

<template>
  <GitInstancePopselect
    :model-value="modelValue"
    :placeholder="placeholder"
    :quick-link-only="quickLinkOnly"
    placement="bottom"
    @update:model-value="onUpdate"
  >
    <template #default="{ brandIcon, brandIconColor, label }">
      <PickCardShell
        :hint="hint"
        :icon="brandIcon ?? IconLucideServer"
        :icon-color="brandIconColor"
        :title="label"
        class="libci-git-instance-pick-card"
      />
    </template>
  </GitInstancePopselect>
</template>

<style scoped>
.libci-git-instance-pick-card {
  align-self: center;
}
</style>
