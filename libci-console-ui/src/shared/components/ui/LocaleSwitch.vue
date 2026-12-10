<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DropdownOption } from "naive-ui";
import type { Locale } from "@/stores/preferences";
import { usePreferencesStore } from "@/stores/preferences";
import { computed } from "vue";
import IconLucideCheck from "~icons/lucide/check";
import IconLucideLanguages from "~icons/lucide/languages";
import { renderMenuIcon } from "@/shared/components/ui/renderMenuIcon";
import { SUPPORTED_LOCALES } from "@/shared/i18n";

withDefaults(
  defineProps<{
    placement?: "bottom" | "bottom-start" | "bottom-end";
    buttonClass?: string;
  }>(),
  { placement: "bottom", buttonClass: undefined },
);

const { t } = useI18n();
const preferences = usePreferencesStore();

// Endonyms stay untranslated (i18n contract): readers must recognize their own language.
// Keyed by the supported-locale list so adding a language can't silently omit the menu entry.
const ENDONYMS: Record<Locale, string> = {
  "zh-CN": "中文",
  "en-US": "English",
};
const LOCALE_OPTIONS: Array<{ label: string; key: Locale }> = SUPPORTED_LOCALES.map(key => ({
  label: ENDONYMS[key],
  key,
}));

const options = computed<DropdownOption[]>(() =>
  LOCALE_OPTIONS.map(option => ({
    ...option,
    icon: option.key === preferences.locale ? renderMenuIcon(IconLucideCheck, 16) : undefined,
  })),
);

function onSelect(key: string | number) {
  preferences.setLocale(key as Locale);
}
</script>

<template>
  <NDropdown :options="options" :placement="placement" trigger="click" @select="onSelect">
    <NButton
      :aria-label="t('base.action.switchLanguage.label')"
      :class="buttonClass"
      :title="t('base.action.switchLanguage.label')"
      data-test="locale-switch"
      quaternary
    >
      <NIcon :size="18">
        <IconLucideLanguages />
      </NIcon>
    </NButton>
  </NDropdown>
</template>
