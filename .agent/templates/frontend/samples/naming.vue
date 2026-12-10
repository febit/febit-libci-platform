<!-- Component prop/emit naming sample; custom wrappers use bare v-model. -->
<script lang="ts" setup>
import { useI18n } from "vue-i18n";
import { NInput } from "naive-ui";

const value = defineModel<string>("value", { default: "" });
const show = defineModel<boolean>("show", { default: false });
const visible = defineModel<boolean>("visible", { default: false });
const clearable = defineModel<boolean>("clearable", { default: true });
const editable = defineModel<boolean>("editable", { default: true });
const disabled = defineModel<boolean>("disabled", { default: false });
const readonly = defineModel<boolean>("readonly", { default: false });
const autoRefresh = defineModel<boolean>("autoRefresh", { default: false });

defineEmits<{
  (e: "saved", id: string): void;
  (e: "change", value: string): void;
}>();

const { t } = useI18n();
</script>

<template>
  <NInput
    v-model:value="value"
    :disabled="disabled"
    :readonly="readonly"
    :placeholder="t('base.props.value')"
  />
</template>
