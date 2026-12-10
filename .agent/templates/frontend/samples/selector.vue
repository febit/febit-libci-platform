<!-- Selector sample. Replace XxxApi/XxxBrief/ENUMS.xxxStatus with the target domain contracts. -->
<script lang="ts" setup>
import { computed, provide } from "vue";
import { NSelect } from "naive-ui";
import { useI18n } from "vue-i18n";
import { ENUMS } from "@/components/meta/enums";
import { XxxApi } from "@/api";
import type { XxxBrief } from "@/api/schema";
import { readyData, useFetch } from "@/shared/composables/useFetch";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import LcInlineError from "@/shared/components/ui/LcInlineError.vue";
import SelectEmpty from "@/shared/components/ui/SelectEmpty.vue";

const { t } = useI18n();

interface XxxForm {
  status: string | null;
  xxxId: number | null;
}

const xxxFetch = useFetch<XxxBrief[]>(() => XxxApi.list({}), {
  immediate: true,
  errorsToCaller: true,
});
const xxxOptions = computed(() =>
  (readyData(xxxFetch.state.value) ?? []).map(item => ({ label: item.name, value: item.id })),
);

const form = useFormModel<XxxForm>({
  defaultValues: () => ({ status: null, xxxId: null }),
});
provide(LC_FORM_MODEL_KEY, form);
</script>

<template>
  <LcInlineError v-if="xxxFetch.error.value" :error="xxxFetch.error.value" :retry="xxxFetch.retry" />

  <NForm label-placement="top">
    <LcFormItem :label="t('entity.xxx.props.status.label')" path="status">
      <EnumSelect
        v-model="form.status"
        :options="ENUMS.xxxStatus"
        :placeholder="t('entity.xxx.props.status.placeholder')"
      />
    </LcFormItem>
    <LcFormItem :label="t('entity.xxx.props.xxxId.label')" path="xxxId">
      <NSelect
        v-model:value="form.xxxId"
        :options="xxxOptions"
        filterable
        clearable
        :placeholder="t('entity.xxx.props.xxxId.placeholder')"
      >
        <template #empty>
          <SelectEmpty
            :loading="xxxFetch.loading.value"
            :message="xxxFetch.error.value ? t('cmp.state.loadFailed') : undefined"
          />
        </template>
      </NSelect>
    </LcFormItem>
  </NForm>
</template>
