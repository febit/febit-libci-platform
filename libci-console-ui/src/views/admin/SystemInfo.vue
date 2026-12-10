<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SystemInfoCategoryVO, SystemInfoConnectivityStatus, SystemInfoVO } from "@/api/schema";
import { NDescriptions, NDescriptionsItem, NInput, NTag } from "naive-ui";
import { computed, ref } from "vue";
import IconLucideDownload from "~icons/lucide/download";

import IconLucideRefreshCw from "~icons/lucide/refresh-cw";
import { AdminSystemInfoApi } from "@/api";
import { useSectionScrollSpy } from "@/composables";
import { useFetch } from "@/shared/composables/useFetch";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { ENUMS } from "@/components/meta/enums";
import { downloadBlob } from "@/shared/utils/download";
import SystemInfoValue from "@/views/admin/components/SystemInfoValue.vue";

const { t } = useI18n();

usePageTitle(() => t("feat.systemInfo.title"));

// Categories absent from this list are hidden.
const CATEGORY_ORDER: string[] = [
  "application",
  "runtime-jvm",
  "runtime-memory",
  "runtime-threads",
  "runtime-cpu",
  "os-system",
  "middleware-postgres",
  "middleware-rabbitmq",
  "rabbitmq-listeners",
  "middleware-redis",
  "env",
  "sysProps",
  "middleware-etcd",
  "business-tokens",
  "business-local-storage",
  "business-job-trace",
  "business-avatars",
  "business-webhook-retry",
  "business-lifecycle",
  "eventbus",
  "framework-core",
  "framework-deps",
  "framework-febit",
  "classpath",
];

const categoryLabels = computed<Record<string, string>>(() => ({
  "application": t("feat.systemInfo.category.application"),
  "runtime-jvm": t("feat.systemInfo.category.runtime-jvm"),
  "runtime-memory": t("feat.systemInfo.category.runtime-memory"),
  "runtime-threads": t("feat.systemInfo.category.runtime-threads"),
  "runtime-cpu": t("feat.systemInfo.category.runtime-cpu"),
  "os-system": t("feat.systemInfo.category.os-system"),
  "middleware-postgres": t("feat.systemInfo.category.middleware-postgres"),
  "middleware-rabbitmq": t("feat.systemInfo.category.middleware-rabbitmq"),
  "rabbitmq-listeners": t("feat.systemInfo.category.rabbitmq-listeners"),
  "middleware-redis": t("feat.systemInfo.category.middleware-redis"),
  "env": t("feat.systemInfo.category.env"),
  "sysProps": t("feat.systemInfo.category.sysProps"),
  "middleware-etcd": t("feat.systemInfo.category.middleware-etcd"),
  "business-tokens": t("feat.systemInfo.category.business-tokens"),
  "business-local-storage": t("feat.systemInfo.category.business-local-storage"),
  "business-job-trace": t("feat.systemInfo.category.business-job-trace"),
  "business-avatars": t("feat.systemInfo.category.business-avatars"),
  "business-webhook-retry": t("feat.systemInfo.category.business-webhook-retry"),
  "business-lifecycle": t("feat.systemInfo.category.business-lifecycle"),
  "eventbus": t("feat.systemInfo.category.eventbus"),
  "framework-core": t("feat.systemInfo.category.framework-core"),
  "framework-deps": t("feat.systemInfo.category.framework-deps"),
  "framework-febit": t("feat.systemInfo.category.framework-febit"),
  "classpath": t("feat.systemInfo.category.classpath"),
}));
const connectivityLabels = computed<Record<SystemInfoConnectivityStatus, string>>(() => ({
  OK: t("feat.systemInfo.connectivity.OK"),
  DEGRADED: t("feat.systemInfo.connectivity.DEGRADED"),
  UNREACHABLE: t("feat.systemInfo.connectivity.UNREACHABLE"),
}));

function categoryLabel(key: string): string {
  return categoryLabels.value[key] ?? key;
}

function connectivityLabel(status: SystemInfoConnectivityStatus): string {
  return connectivityLabels.value[status] ?? status;
}

const fetch = useFetch<SystemInfoVO>(() => AdminSystemInfoApi.info(), { immediate: true });

const categories = computed<SystemInfoCategoryVO[]>(() => {
  const data = fetch.lastData.value;
  if (!data?.categories) {
    return [];
  }
  const byKey = new Map(data.categories.map(c => [c.key, c]));
  return CATEGORY_ORDER.map(k => byKey.get(k)).filter((c): c is SystemInfoCategoryVO => !!c);
});

const spy = useSectionScrollSpy(() => categories.value.map(c => c.key), { initial: CATEGORY_ORDER[0] });

const KEY_FILTER_MIN_ITEMS = 12;

const keywords = ref<Record<string, string>>({});

function keyFilterable(cat: SystemInfoCategoryVO): boolean {
  return cat.items.length > KEY_FILTER_MIN_ITEMS;
}

function visibleItems(cat: SystemInfoCategoryVO): SystemInfoCategoryVO["items"] {
  // Ignore leftover keywords when the filter box is not rendered: an invisible filter must not hide items.
  const q = keyFilterable(cat) ? (keywords.value[cat.key] ?? "").trim().toLowerCase() : "";
  return q ? cat.items.filter(item => item.key.toLowerCase().includes(q)) : cat.items;
}

const connectivityType: Record<SystemInfoConnectivityStatus, "success" | "warning" | "error" | "default"> = {
  OK: "success",
  DEGRADED: "warning",
  UNREACHABLE: "error",
};

function exportJson(): void {
  const data = fetch.lastData.value;
  if (!data) {
    return;
  }
  // Export carries no plaintext: sensitive items keep presence only.
  const payload = {
    generatedAt: new Date().toISOString(),
    categories: data.categories.map(c => ({
      key: c.key,
      sensitivity: c.sensitivity,
      connectivity: c.connectivity,
      items: c.items.map(it =>
        it.sensitive
          ? { key: it.key, sensitive: true, present: it.present }
          : { key: it.key, value: it.value, valueType: it.valueType },
      ),
    })),
  };
  downloadBlob(
    new Blob([JSON.stringify(payload, null, 2)], { type: "application/json" }),
    `system-info-${Date.now()}.json`,
  );
}
</script>

<template>
  <section class="libci-page admin-system-info">
    <PageHeader :desc="t('feat.systemInfo.desc')" :title="t('feat.systemInfo.title')">
      <template #extra>
        <!-- Not `:action`: the export is a local blob download, so there is no request to report on. -->
        <ActionButton
          :icon="IconLucideDownload"
          :label="t('feat.systemInfo.export')"
          size="small"
          @click="exportJson"
        />
        <ActionButton
          :action="() => fetch.retry()"
          :icon="IconLucideRefreshCw"
          :tooltip="t('base.action.refresh.tooltip')"
          size="small"
        />
      </template>
    </PageHeader>

    <WidgetState v-if="fetch.loading.value && !fetch.lastData.value" :message="t('cmp.state.loading')" kind="loading" />
    <WidgetState
      v-else-if="fetch.error.value && !fetch.lastData.value"
      :error="fetch.error.value ?? null"
      :retry="fetch.retry"
      kind="error"
    />
    <WidgetState v-else-if="!categories.length" :message="t('feat.systemInfo.empty')" kind="empty" />

    <div v-else class="admin-system-info__body">
      <nav class="admin-system-info__nav">
        <NButton
          v-for="cat in categories"
          :key="cat.key"
          :class="{ 'is-active': spy.activeSection.value === cat.key }"
          class="libci-section-nav__item admin-system-info__nav-item"
          quaternary
          @click="spy.scrollToSection(cat.key)"
        >
          <span>{{ categoryLabel(cat.key) }}</span>
          <EnumDisplay
            v-if="cat.sensitivity === 'RESTRICTED'"
            :bordered="false"
            :options="ENUMS.systemInfoSensitivity"
            :value="cat.sensitivity"
            size="tiny"
          />
        </NButton>
      </nav>

      <div class="admin-system-info__content">
        <section
          v-for="cat in categories"
          :key="cat.key"
          :data-section="cat.key"
          class="libci-panel admin-system-info__category"
        >
          <header :class="{ 'is-stuck': spy.stuckSection.value === cat.key }" class="libci-panel__section-head">
            <h3>{{ categoryLabel(cat.key) }}</h3>
            <div class="admin-system-info__head-tools">
              <EnumDisplay
                :bordered="false"
                :options="ENUMS.systemInfoSensitivity"
                :value="cat.sensitivity"
                size="small"
              />
              <NTag
                v-if="cat.connectivity"
                :bordered="false"
                :type="connectivityType[cat.connectivity.status]"
                size="small"
              >
                {{ connectivityLabel(cat.connectivity.status) }}
                <template v-if="cat.connectivity.latencyMs != null"> · {{ cat.connectivity.latencyMs }} ms</template>
              </NTag>
              <template v-if="keyFilterable(cat)">
                <NInput
                  v-model:value="keywords[cat.key]"
                  :placeholder="t('feat.systemInfo.filters.keys.placeholder')"
                  class="admin-system-info__filter"
                  clearable
                  size="small"
                />
                <span class="admin-system-info__filter-count"
                  >{{ visibleItems(cat).length }} / {{ cat.items.length }}</span
                >
              </template>
            </div>
          </header>

          <NDescriptions :column="1" bordered label-placement="left" size="small">
            <NDescriptionsItem v-for="item in visibleItems(cat)" :key="item.key" :label="item.key">
              <SystemInfoValue :item="item" />
            </NDescriptionsItem>
          </NDescriptions>
        </section>
      </div>
    </div>
  </section>
</template>

<style scoped>
.admin-system-info__body {
  display: flex;
  gap: var(--space-lg);
  align-items: flex-start;
}

.admin-system-info__nav {
  position: sticky;
  top: var(--space-lg);
  flex: 0 0 200px;
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

/* The sensitivity tag sits opposite the label; the shared nav contract supplies the rest. */
.admin-system-info__nav-item {
  justify-content: space-between;
}

.admin-system-info__content {
  flex: 1 1 auto;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-lg);
}

/* overflow must stay visible: the panel's overflow: hidden is the nearest scroll container and would break the sticky titles. */
.admin-system-info__category {
  scroll-margin-top: var(--space-lg);
  overflow: visible;
}

.admin-system-info__category > .libci-panel__section-head {
  position: sticky;
  top: 0;
  z-index: 1;
  gap: var(--space-md);
  margin-bottom: 0;
  padding-bottom: var(--space-sm);
  background: var(--libci-color-surface-bg);
  box-shadow: 0 0 0 0 transparent;
  transition: box-shadow var(--transition-fast) var(--ease-standard);
}

.admin-system-info__category > .libci-panel__section-head.is-stuck {
  box-shadow:
    inset 0 -1px 0 var(--libci-color-border),
    var(--libci-color-shadow-1);
}

.admin-system-info__head-tools {
  display: flex;
  align-items: center;
  gap: var(--space-md);
}

.admin-system-info__filter {
  width: 200px;
}

.admin-system-info__filter-count {
  color: var(--libci-color-text-tertiary);
  font-family: var(--font-mono);
  font-size: var(--text-sm);
}

/* NDescriptions has no label-width: lock the header column width; overflow-wrap is needed for min-content. */
.admin-system-info__category :deep(.n-descriptions-table-header) {
  width: 220px;
  min-width: 220px;
  max-width: 220px;
  white-space: normal;
  overflow-wrap: anywhere;
}
</style>
