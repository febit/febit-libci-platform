<!-- Fetch/action wiring sample. Replace Xxx and add the target entry to AdminScope. -->
<script lang="ts" setup>
import { ref } from "vue";
import { useI18n } from "vue-i18n";
import { AdminScope } from "@/domain/admin-scopes";
import { readyData, useFetch } from "@/shared/composables/useFetch";
import { useMutation } from "@/shared/composables/useMutation";
import type { Page } from "@/shared/contract";
import { XxxApi } from "@/api";
import type { XxxVO } from "@/api/schema";

const { t } = useI18n();

// TODO: add the target entry to AdminScope; admin:* codes are frontend-only.
const deleteCode = AdminScope.XxxDelete;

const reloadToken = ref(0);
function reload() {
  reloadToken.value++;
}

const list = useFetch<Page<XxxVO>>(() => XxxApi.search({}), {
  errorsToCaller: true,
  refreshOn: () => reloadToken.value,
});

const remove = useMutation<{ id: string }, void>(
  ({ id }) => XxxApi.remove({ id }),
  {
    onSuccess: (_data, vars) => {
      void vars;
      reload();
    },
  },
);

async function onRemove(row: XxxVO): Promise<boolean> {
  return (await remove.run({ id: row.id })).ok;
}
</script>

<template>
  <div v-for="item in readyData(list.state.value)?.rows ?? []" :key="item.id">
    <span>{{ item.name }}</span>
    <ActionButton
      :can="deleteCode"
      :action="() => onRemove(item)"
      confirm
      :confirm-title="t('base.action.delete.confirm.title', { name: item.name })"
      tone="danger"
    >
      {{ t("base.action.delete.label") }}
    </ActionButton>
  </div>

  <WidgetState v-if="list.error.value" :error="list.error.value" :retry="list.retry" kind="error" />
</template>
