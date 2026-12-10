<!--
  Copyright 2026-present febit.org (support@febit.org)
  SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { UserProfile } from "@/stores/user";
import IconLucideShieldCheck from "~icons/lucide/shield-check";
import IconLucideShieldOff from "~icons/lucide/shield-off";
import { useFeedback } from "@/shared/composables/useFeedback";
import ProfileMfaModal from "@/views/home/components/ProfileMfaModal.vue";

defineOptions({ name: "ProfileMfaSection" });

defineProps<{ profile: UserProfile }>();
const emit = defineEmits<{ (e: "changed"): void }>();
const { t } = useI18n();
const { message } = useFeedback();

const showEnroll = ref(false);
const showDisable = ref(false);

function onChanged(messageText: string) {
  message({ kind: "success", message: messageText });
  emit("changed");
}
</script>

<template>
  <section class="libci-form-section">
    <header class="libci-panel__section-title">
      <h3 class="libci-form-section__title">
        {{ t("feat.home.profile.group.security") }}
      </h3>
    </header>

    <div class="profile-mfa">
      <div class="profile-mfa__main">
        <div class="profile-mfa__title">
          <span>{{ t("feat.home.profile.mfa.statusLabel") }}</span>
          <span :class="profile.mfaEnabled ? 'is-on' : 'is-off'" class="profile-mfa__badge">
            <span class="profile-mfa__dot" />
            {{ profile.mfaEnabled ? t("feat.home.profile.mfa.enabled") : t("feat.home.profile.mfa.disabled") }}
          </span>
        </div>
        <p class="profile-mfa__desc">
          {{ t("feat.home.profile.mfa.desc") }}
        </p>
        <p v-if="profile.mfaEnabled && profile.mfaEnrolledAt" class="profile-mfa__meta">
          <span>{{ t("feat.home.profile.mfa.enrolledAt") }}</span>
          <RelativeTime :value="profile.mfaEnrolledAt" />
        </p>
        <p class="profile-mfa__meta">
          <span>{{ t("entity.account.props.lastLoginAt.label") }}</span>
          <RelativeTime v-if="profile.lastLoginAt" :value="profile.lastLoginAt" />
          <span v-else>—</span>
        </p>
        <p class="profile-mfa__meta">
          <span>{{ t("entity.account.props.lastLoginIp.label") }}</span>
          <span>{{ profile.lastLoginIp || "—" }}</span>
        </p>
      </div>

      <div class="profile-mfa__action">
        <ActionButton v-if="profile.mfaEnabled" :icon="IconLucideShieldOff" tone="danger" @click="showDisable = true">
          {{ t("feat.home.profile.mfa.disableLabel") }}
        </ActionButton>
        <ActionButton v-else :icon="IconLucideShieldCheck" tone="lime" @click="showEnroll = true">
          {{ t("feat.home.profile.mfa.enable") }}
        </ActionButton>
      </div>
    </div>

    <ProfileMfaModal
      v-model:show="showEnroll"
      mode="enable"
      @done="onChanged(t('feat.home.profile.mfa.feedback.enabled.title'))"
    />
    <ProfileMfaModal
      v-model:show="showDisable"
      mode="disable"
      @done="onChanged(t('feat.home.profile.mfa.feedback.disabled.title'))"
    />
  </section>
</template>

<style scoped>
.profile-mfa {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-lg);
  flex-wrap: wrap;
}

.profile-mfa__main {
  display: flex;
  flex: 1;
  min-width: 0;
  flex-direction: column;
  gap: var(--space-xs);
}

.profile-mfa__title {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  font-size: var(--text-md);
  font-weight: 600;
  color: var(--libci-color-text-primary);
}

.profile-mfa__badge {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  padding: 0 var(--space-sm);
  border-radius: var(--radius-pill);
  font-size: var(--text-xs);
  font-weight: 500;
  line-height: 1.7;
}

.profile-mfa__badge.is-on {
  color: var(--libci-color-success-pressed);
  background: var(--libci-color-success-bg);
}

.profile-mfa__badge.is-off {
  color: var(--libci-color-text-tertiary);
  background: var(--libci-color-surface-muted);
}

.profile-mfa__dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex-shrink: 0;
  background: currentcolor;
}

.profile-mfa__desc {
  margin: 0;
  font-size: var(--text-sm);
  line-height: 1.6;
  color: var(--libci-color-text-tertiary);
}

.profile-mfa__meta {
  display: flex;
  align-items: baseline;
  gap: var(--space-xs);
  margin: 0;
  font-size: var(--text-xs);
  color: var(--libci-color-text-tertiary);
}

.profile-mfa__action {
  flex-shrink: 0;
}
</style>
