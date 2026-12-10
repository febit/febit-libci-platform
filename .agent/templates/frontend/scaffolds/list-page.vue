<!-- List page scaffold; replace Xxx and Access-derived permission placeholders before copying. -->
<script setup lang="ts">
import { computed, h, ref } from "vue";
import { useI18n } from "vue-i18n";
import IconLucidePencil from "~icons/lucide/pencil";
import IconLucidePlus from "~icons/lucide/plus";
import IconLucideRefreshCw from "~icons/lucide/refresh-cw";
import IconLucideTrash2 from "~icons/lucide/trash-2";
import { NInput } from "naive-ui";
import type { DataTableColumns } from "naive-ui";
import ActionButton from "@/components/ui/ActionButton.vue";
import EnumDisplay from "@/shared/components/enum/EnumDisplay.vue";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { useMutation } from "@/shared/composables/useMutation";
import { useOffsetTableSource } from "@/shared/table/source";
import { ENUMS } from "@/components/meta/enums";
import { fromPromise } from "@/shared/source";
import { AdminScope } from "@/domain/admin-scopes";

const { t } = useI18n();

usePageTitle(() => t("feat.xxx.title"));

// TODO: add the target entries to AdminScope; admin:* codes are frontend-only.
const createCode = AdminScope.XxxCreate;
const updateCode = AdminScope.XxxUpdate;
const deleteCode = AdminScope.XxxDelete;

interface XxxVO {
  id: string;
  name: string;
  status?: string;
}
interface XxxFilter {
  q: string;
  status: string | null;
}

const table = useOffsetTableSource<XxxVO, XxxFilter>({
  rowKey: "id",
  filters: { q: "", status: null },
  initialSort: ["id"],
  fetch: ({ page, filter }) => {
    // TODO: return XxxApi.search({ page, body: filter }).
    return fromPromise(
      Promise.resolve({ rows: [] as XxxVO[], meta: { total: 0, page: page.page, size: page.size } }),
    );
  },
});
const { filters } = table;

const remove = useMutation<{ id: string }, void>(
  ({ id }) => {
    // TODO: return XxxApi.remove({ id }).
    void id;
    return Promise.resolve();
  },
  {
    onSuccess: () => {
      void table.refresh();
    },
  },
);

const showCreate = ref(false);
const showEdit = ref(false);
const editEntity = ref<XxxVO | null>(null);

function openCreate() {
  showCreate.value = true;
}
function openEdit(row: XxxVO) {
  editEntity.value = row;
  showEdit.value = true;
}
function onSaved() {
  void table.refresh();
}

function renderOps(row: XxxVO) {
  return h("div", { class: "libci-row-ops" }, [
    h(ActionButton, {
      icon: IconLucidePencil,
      tone: "indigo",
      can: updateCode,
      ariaLabel: t("base.action.edit.label"),
      tooltip: t("base.action.edit.label"),
      onClick: () => openEdit(row),
    }),
    h(ActionButton, {
      icon: IconLucideTrash2,
      tone: "danger",
      can: deleteCode,
      ariaLabel: t("base.action.delete.label"),
      tooltip: t("base.action.delete.label"),
      confirm: true,
      confirmTitle: t("base.action.delete.confirm.title", { name: row.name }),
      action: () => remove.run({ id: row.id }),
    }),
  ]);
}

const columns = computed<DataTableColumns<XxxVO>>(() => [
  { title: t("base.props.name"), key: "name", minWidth: 160, render: row => row.name },
  {
    title: t("base.props.status"),
    key: "status",
    width: 120,
    minWidth: 120,
    render: row => h(EnumDisplay, { options: ENUMS.xxxStatus, value: row.status, size: "small" }),
  },
  {
    title: t("base.props.ops"),
    key: "ops",
    width: 100,
    minWidth: 100,
    fixed: "right",
    render: row => renderOps(row),
  },
]);
</script>

<template>
  <section class="libci-page xxx">
    <PageHeader :desc="t('feat.xxx.desc')" :title="t('feat.xxx.title')">
      <template #extra>
        <ActionButton
          :icon="IconLucideRefreshCw"
          :action="() => table.refresh()"
          :tooltip="t('base.action.refresh.tooltip')"
        />
      </template>
    </PageHeader>

    <div class="libci-panel libci-panel--table">
      <LcTableToolbar :source="table">
        <LcTableToolbarFilter name="q">
          <NInput
            v-model:value="filters.q"
            :placeholder="t('feat.xxx.filters.q.placeholder')"
            clearable
            style="width: 240px"
          />
        </LcTableToolbarFilter>
        <LcTableToolbarFilter name="status">
          <EnumSelect
            v-model="filters.status"
            :options="ENUMS.xxxStatus"
            :placeholder="t('base.props.status.placeholder')"
            style="width: 140px"
          />
        </LcTableToolbarFilter>

        <template #actions>
          <ActionButton :icon="IconLucidePlus" :can="createCode" tone="brand" @click="openCreate">
            {{ t("base.action.create.label") }}
          </ActionButton>
        </template>
      </LcTableToolbar>

      <LcTableView :columns="columns" :source="table">
        <template #empty>
          <span v-if="filters.q || filters.status != null">{{ t("feat.xxx.emptyFiltered") }}</span>
          <span v-else>{{ t("feat.xxx.empty") }}</span>
        </template>
      </LcTableView>
    </div>

    <!-- TODO: import the matching create/edit drawers. -->
    <!-- <XxxCreateDrawer v-model:show="showCreate" @saved="onSaved" /> -->
    <!-- <XxxEditDrawer v-model:show="showEdit" :entity="editEntity" @saved="onSaved" /> -->
  </section>
</template>
