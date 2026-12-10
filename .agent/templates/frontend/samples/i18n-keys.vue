<!-- i18n key naming sample; keep zh-CN.ts and en-US.ts structures aligned. -->
<script lang="ts" setup>
import { useI18n } from "vue-i18n";

const { t } = useI18n();

const title = t("feat.xxxEdit.title", { name: "demo" });
const nameLabel = t("base.props.name");
</script>

<template>
  <PageHeader :desc="t('feat.xxx.desc')" :title="t('feat.xxx.title')" />
  <span v-if="false">{{ t("feat.xxx.empty") }}</span>
  <ActionButton
    :confirm-title="t('base.action.delete.confirm.title', { name: 'demo' })"
    confirm
    tone="danger"
  >
    {{ t("base.action.delete.label") }}
  </ActionButton>
</template>

<!-- Mirror these keys in both language packs:
{
  xxx: { desc: "…", empty: "暂无数据", title: "Xxx 管理" },
  xxxEdit: { title: "编辑 Xxx、{name}" }
}
-->
