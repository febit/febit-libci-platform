<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { HighlightTheme, ThemePreference } from "@/stores/preferences";
import { highlightThemeOptions, usePreferencesStore } from "@/stores/preferences";
import { NForm, NSelect, NSwitch } from "naive-ui";
import IconLucideMonitor from "~icons/lucide/monitor";
import IconLucideMoon from "~icons/lucide/moon";
import IconLucideSun from "~icons/lucide/sun";
import { usePageTitle } from "@/shared/composables/usePageTitle";

const { t } = useI18n();

const preferences = usePreferencesStore();
usePageTitle(() => t("feat.nav.preferences"));

const themeOptions = computed(() => [
  { value: "light", label: t("feat.home.preferences.option.themeLight"), icon: IconLucideSun },
  { value: "dark", label: t("feat.home.preferences.option.themeDark"), icon: IconLucideMoon },
  { value: "system", label: t("feat.home.preferences.option.themeSystem"), icon: IconLucideMonitor },
]);

const highlightOptions = computed(() => highlightThemeOptions());

const previewData = {
  name: "demo-pipeline",
  enabled: true,
  triggers: ["push", "manual"],
  stages: [{ name: "build", image: "node:20", commands: ["pnpm install", "pnpm build"] }],
};
</script>

<template>
  <section class="libci-page libci-page--flow preferences libci-account-page libci-generic-settings">
    <PageHeader :desc="t('feat.home.preferences.desc')" :title="t('feat.nav.preferences')" />

    <section class="libci-form-section">
      <header class="libci-panel__section-title">
        <h3 class="libci-form-section__title">
          {{ t("feat.home.preferences.section.appearance.title") }}
        </h3>
      </header>
      <NForm
        class="libci-form--label-left"
        label-align="left"
        label-placement="left"
        label-width="var(--form-label-width)"
      >
        <LcFormItem>
          <template #label>
            <div class="libci-form-field-label">
              <span>{{ t("feat.home.preferences.option.theme") }}</span>
              <small>{{ t("feat.home.preferences.option.themeHint") }}</small>
            </div>
          </template>
          <SegmentedSwitcher
            :model-value="preferences.theme"
            :options="themeOptions"
            @update:model-value="v => preferences.setTheme(v as ThemePreference)"
          />
        </LcFormItem>

        <LcFormItem>
          <template #label>
            <div class="libci-form-field-label">
              <span>{{ t("feat.home.preferences.option.showPageHeaderDesc") }}</span>
              <small>{{ t("feat.home.preferences.option.showPageHeaderDescHint") }}</small>
            </div>
          </template>
          <NSwitch
            :round="false"
            :value="preferences.showPageHeaderDesc"
            class="preferences__control"
            @update:value="(v: boolean) => (preferences.showPageHeaderDesc = v)"
          />
        </LcFormItem>

        <LcFormItem>
          <template #label>
            <div class="libci-form-field-label">
              <span>{{ t("feat.home.preferences.option.decorativeAnimations") }}</span>
              <small>{{ t("feat.home.preferences.option.decorativeAnimationsHint") }}</small>
            </div>
          </template>
          <NSwitch
            :round="false"
            :value="preferences.decorativeAnimations"
            class="preferences__control"
            @update:value="(v: boolean) => (preferences.decorativeAnimations = v)"
          />
        </LcFormItem>
      </NForm>
    </section>

    <section class="libci-form-section">
      <header class="libci-panel__section-title">
        <h3 class="libci-form-section__title">
          {{ t("feat.home.preferences.section.code.title") }}
        </h3>
      </header>
      <NForm
        class="libci-form--label-left"
        label-align="left"
        label-placement="left"
        label-width="var(--form-label-width)"
      >
        <LcFormItem>
          <template #label>
            <div class="libci-form-field-label">
              <span>{{ t("feat.home.preferences.option.highlightTheme") }}</span>
              <small>{{ t("feat.home.preferences.option.highlightHint") }}</small>
            </div>
          </template>
          <NSelect
            :options="highlightOptions"
            :value="preferences.highlightTheme"
            class="preferences__control"
            size="medium"
            style="width: 240px"
            @update:value="v => preferences.setHighlightTheme(v as HighlightTheme)"
          />
        </LcFormItem>
      </NForm>
      <div class="libci-preferences__preview">
        <YamlView :data="previewData" />
      </div>
    </section>
  </section>
</template>

<style scoped>
.preferences__control {
  margin-left: auto;
}

.libci-preferences__preview {
  height: 280px;
}
</style>
