<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { CSSProperties } from "vue";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import { useRouter } from "vue-router";
import IconLucideUser from "~icons/lucide/user";

import { useThemeMode } from "@/shared/composables/useThemeMode";
import { avatarColors } from "@/shared/utils/avatarColors";
import { useAuthStore } from "@/stores/auth";
import { useUserStore } from "@/stores/user";

const { t } = useI18n();
const router = useRouter();

const userStore = useUserStore();
const authStore = useAuthStore();

const displayName = computed(() => userStore.profile?.displayName ?? userStore.profile?.username ?? "");
const handle = computed(() => userStore.profile?.username ?? authStore.username ?? "");
const isAdmin = computed(() => authStore.isAdmin);
const shownName = computed(() => displayName.value || handle.value);
const theme = useThemeMode();
const avatarStyle = computed(() => avatarColors(shownName.value, theme.value));
const coverStyle = computed<CSSProperties>(
  () =>
    ({
      "--cover-bg": avatarStyle.value.backgroundColor,
      "--cover-hue": `color-mix(in srgb, ${avatarStyle.value.backgroundColor} 68%, var(--libci-color-surface-bg))`,
    }) as CSSProperties,
);
const showHandle = computed(() => !!handle.value && handle.value !== shownName.value);

function openProfile() {
  router.push({ name: "profile" });
}
</script>

<template>
  <div class="libci-landing__hero libci-panel">
    <div :style="coverStyle" class="libci-landing__cover" />
    <div class="libci-landing__body">
      <div class="libci-landing__vcard">
        <AvatarView
          :id="userStore.profile?.id ?? 0"
          :name="shownName"
          :size="104"
          :version="userStore.profile?.avatarRevision"
          class="libci-landing__avatar"
          kind="account"
          round
        />
        <div class="libci-landing__vcard-body">
          <div class="libci-landing__name-row">
            <h2 class="libci-landing__name libci-truncate">
              {{ shownName }}
            </h2>
            <Chip :tone="isAdmin ? 'primary' : 'default'" bordered>
              {{ isAdmin ? t("feat.home.profile.admin") : t("feat.home.profile.member") }}
            </Chip>
          </div>
          <p v-if="showHandle" class="libci-landing__handle libci-truncate">@{{ handle }}</p>
        </div>
      </div>
      <div class="libci-landing__hero-actions">
        <ActionButton :icon="IconLucideUser" block size="small" type="tertiary" @click="openProfile">
          {{ t("feat.home.profile.title") }}
        </ActionButton>
      </div>
    </div>
  </div>
</template>

<style scoped>
/* overflow: hidden and zero padding let the cover bleed to the card's rounded edges. */
.libci-landing__hero {
  display: flex;
  flex-direction: column;
  padding: 0;
  overflow: hidden;
}

.libci-landing__cover {
  flex: 0 0 auto;
  height: 112px;
  background: linear-gradient(120deg, var(--cover-bg), var(--cover-hue));
}

.libci-landing__body {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-sm);
  padding: var(--space-sm);
}

.libci-landing__vcard {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-sm);
  margin-top: -52px;
  min-width: 0;
}

.libci-landing__avatar {
  flex: 0 0 auto;
  font-size: 36px;
  font-weight: 600;
  line-height: 1;
  box-shadow:
    0 0 0 3px var(--libci-color-surface-bg),
    0 0 0 4px var(--libci-color-border);
}

.libci-landing__vcard-body {
  flex: 1 1 auto;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-2);
  min-width: 0;
}

.libci-landing__name-row {
  display: flex;
  justify-content: center;
  align-items: center;
  gap: var(--space-sm);
  min-width: 0;
}

.libci-landing__name {
  flex: 0 1 auto;
  min-width: 0;
  margin: 0;
  font-size: var(--text-lg);
  font-weight: 700;
  line-height: 1.4;
  color: var(--libci-color-text-primary);
}

/* Chip's root carries the parent scope id, so no :deep is needed here. */
.libci-landing__name-row .libci-chip {
  flex: 0 0 auto;
}

.libci-landing__handle {
  margin: 0;
  text-align: center;
  font-size: var(--text-base);
  color: var(--libci-color-text-secondary);
}

/* Must stretch explicitly: the body is centered, block buttons would not fill the width. */
.libci-landing__hero-actions {
  align-self: stretch;
}
</style>
