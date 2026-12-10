<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { useI18n } from "vue-i18n";
import { usePageTitle } from "@/shared/composables/usePageTitle";

const { t } = useI18n();

usePageTitle(() => t("feat.systemVariable.title"));
</script>

<template>
  <section class="libci-page admin-system-variable">
    <PageHeader :desc="t('feat.systemVariable.desc')" :title="t('feat.systemVariable.title')" />

    <div class="libci-panel libci-panel--table">
      <CiVariableTable scope="SYSTEM" />
    </div>
  </section>
</template>
