<!-- Non-table block state sample; loading, error, and empty are mutually exclusive. -->
<script lang="ts" setup>
import { useI18n } from "vue-i18n";
import { fromPromise } from "@/shared/source";
import { useFetch, useFetchView } from "@/shared/composables/useFetch";

const { t } = useI18n();

// TODO: replace with the real API source.
const fetch = useFetch<unknown>(() => fromPromise(Promise.resolve(undefined)), {
  immediate: true,
  errorsToCaller: true,
});
const view = useFetchView(fetch);
</script>

<template>
  <WidgetState v-if="view.loading.value" kind="loading" />
  <WidgetState
    v-else-if="view.failed.value"
    :error="fetch.error.value"
    :retry="fetch.retry"
    center
    kind="error"
  />
  <WidgetState v-else-if="fetch.state.value.kind === 'empty'" :message="t('feat.xxx.empty')" kind="empty" />
</template>
