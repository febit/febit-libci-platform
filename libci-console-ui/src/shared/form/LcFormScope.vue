<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { LcFormModelContext } from "@/shared/form/useFormModel";
import { LC_FORM_MODEL_KEY } from "@/shared/form/useFormModel";
import { provide } from "vue";

const props = defineProps<{ form: LcFormModelContext }>();
provide(LC_FORM_MODEL_KEY, props.form);
</script>

<template>
  <slot />
</template>
