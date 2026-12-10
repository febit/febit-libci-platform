<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { useFullscreen } from "@vueuse/core";
import { NIcon } from "naive-ui";
import { useFeedback } from "@/shared/composables/useFeedback";

const { t } = useI18n();
const feedback = useFeedback();

const { isFullscreen, isSupported, toggle } = useFullscreen();

function onToggle() {
  // Browsers reject the request inside a permission-restricted iframe: surface it instead of an unhandled rejection.
  // A capability rejection carries no AppError, so it is a plain warning rather than a presenter-routed error.
  void toggle().then(
    () => undefined,
    () => {
      feedback.message({ kind: "warning", message: t("feat.nav.fullscreenUnsupported") });
    },
  );
}
</script>

<template>
  <NButton
    v-if="isSupported"
    :aria-label="t(isFullscreen ? 'feat.nav.exitFullscreen' : 'feat.nav.enterFullscreen')"
    quaternary
    @click="onToggle"
  >
    <NIcon :size="18">
      <IconLucideMinimize v-if="isFullscreen" />
      <IconLucideMaximize v-else />
    </NIcon>
  </NButton>
</template>
