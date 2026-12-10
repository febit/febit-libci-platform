<!-- Non-table panel scaffold; render loading/error/empty through WidgetState. -->
<script lang="ts" setup>
import type { XxxVO } from "@/api/schema";
import IconLucideRefreshCw from "~icons/lucide/refresh-cw";
import { fromPromise } from "@/shared/source";
import { useFetch, useFetchView } from "@/shared/composables/useFetch";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { useI18n } from "vue-i18n";

const { t } = useI18n();
usePageTitle(() => t("feat.xxx.title"));

// TODO: replace with XxxApi.find({ id }); defineApi already returns Source.
const fetch = useFetch<XxxVO>(() => fromPromise(Promise.resolve({} as XxxVO)), {
  immediate: true,
  errorsToCaller: true,
});
const view = useFetchView(fetch);
</script>

<template>
  <section class="libci-page xxx">
    <PageHeader :desc="t('feat.xxx.desc')" :title="t('feat.xxx.title')">
      <template #extra>
        <ActionButton
          :action="fetch.retry"
          :icon="IconLucideRefreshCw"
          :tooltip="t('base.action.refresh.tooltip')"
        />
      </template>
    </PageHeader>

    <div class="libci-panel">
      <WidgetState v-if="view.loading.value" kind="loading" />
      <WidgetState
        v-else-if="view.failed.value"
        :error="fetch.error.value"
        kind="error"
        :retry="fetch.retry"
      />
      <WidgetState
        v-else-if="fetch.state.value.kind === 'empty'"
        :message="t('feat.xxx.empty')"
        kind="empty"
      />
      <div v-else class="xxx-content">
        <!-- TODO: render fetch.lastData.value. -->
        <p>{{ fetch.lastData.value?.name }}</p>
      </div>
    </div>
  </section>
</template>
