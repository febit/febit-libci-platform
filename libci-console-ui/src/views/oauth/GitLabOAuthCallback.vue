<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { GitLabOAuthState } from "@/shared/oauth/gitlab";
import {
  broadcastGitLabHandoff,
  clearOAuthState,
  loadOAuthState,
  saveDelegateTokenFromOAuth,
  setPendingQuickLink,
} from "@/shared/oauth/gitlab";
import { NResult } from "naive-ui";
import { onMounted, ref } from "vue";
import { useI18n } from "vue-i18n";
import { useRoute, useRouter } from "vue-router";
import { GitLabOAuthApi } from "@/api";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import LoadingBars from "@/shared/components/ui/LoadingBars.vue";
import { normalizeError } from "@/shared/http/error";
import { resolveErrorMessage } from "@/shared/i18n/errors";
import { logger } from "@/shared/utils/logger";
import { resolveInAppPath } from "@/shared/utils/navigation";
import { useAuthStore } from "@/stores/auth";

const route = useRoute();
const router = useRouter();
const { t } = useI18n();

const status = ref<"processing" | "handoff" | "error">("processing");
const errorMsg = ref("");

const pageTitle = computed(() => {
  if (status.value === "processing") {
    return t("feat.projectGitRepos.quickLink.callback.processing");
  }
  if (status.value === "handoff") {
    return t("feat.projectGitRepos.quickLink.callback.handoffTitle");
  }
  return t("feat.projectGitRepos.quickLink.callback.failedTitle");
});
usePageTitle(() => pageTitle.value);

// The in-page result is the only error outlet here: no toast, this tab is transient.
function fail(msg: string): void {
  status.value = "error";
  errorMsg.value = msg;
}

function closeTab(): void {
  window.close();
}

function goHome(): void {
  void router.replace({ name: "landing" });
}

async function exchange(oauth: GitLabOAuthState, code: string, state: string): Promise<void> {
  try {
    const resp = await GitLabOAuthApi.exchange({
      gitInstanceId: oauth.gitInstanceId,
      body: {
        code,
        codeVerifier: oauth.codeVerifier,
      },
    });
    const dropped = saveDelegateTokenFromOAuth(oauth.gitInstanceId, resp);
    clearOAuthState(state);
    if (dropped) {
      // Literal keys only (no concatenation): the i18n audit must see both branches.
      fail(
        dropped === "expired"
          ? t("feat.projectGitRepos.quickLink.auth.expired")
          : t("feat.projectGitRepos.quickLink.auth.scopeUpgraded"),
      );
      return;
    }
    setPendingQuickLink(oauth.gitInstanceId, oauth.projectId);
    // No project-scoped fallback: that route needs `fullPath`, which the callback payload does not carry.
    await router.replace(resolveInAppPath(oauth.returnPath) ?? { name: "landing" });
  } catch (e) {
    clearOAuthState(state);
    const err = normalizeError(e);
    fail(resolveErrorMessage(err.code, err.message || t("feat.projectGitRepos.quickLink.callback.exchangeFailed")));
  }
}

onMounted(async () => {
  logger.debug("gitlab-oauth", "Callback redirect URL", { url: window.location.href });
  const code = typeof route.query.code === "string" ? route.query.code : "";
  const state = typeof route.query.state === "string" ? route.query.state : "";
  if (!code || !state) {
    fail(t("feat.projectGitRepos.quickLink.callback.missingParams"));
    return;
  }
  const oauth = loadOAuthState(state);
  if (!oauth) {
    if (broadcastGitLabHandoff(state, code)) {
      status.value = "handoff";
      return;
    }
    fail(t("feat.projectGitRepos.quickLink.callback.handoffUnsupported"));
    return;
  }
  if (!useAuthStore().isLoggedIn) {
    clearOAuthState(state);
    fail(t("feat.projectGitRepos.quickLink.callback.signInRequired"));
    return;
  }
  await exchange(oauth, code, state);
});
</script>

<template>
  <div class="libci-standalone-page">
    <div class="libci-auth-shell libci-oauth-callback">
      <img alt="LibCI" class="libci-oauth-callback__logo" src="/logo.svg" />
      <NCard :bordered="false" class="libci-oauth-callback__card">
        <div :aria-busy="status === 'processing'" aria-live="polite">
          <div v-if="status === 'processing'" class="libci-oauth-callback__busy">
            <LoadingBars :size="28" />
            <p class="libci-oauth-callback__title">
              {{ t("feat.projectGitRepos.quickLink.callback.processing") }}
            </p>
            <p class="libci-text-note libci-text-note--flush">
              {{ t("feat.projectGitRepos.quickLink.callback.processingHint") }}
            </p>
          </div>

          <NResult
            v-else-if="status === 'handoff'"
            :description="t('feat.projectGitRepos.quickLink.callback.handoffForwarded')"
            :title="t('feat.projectGitRepos.quickLink.callback.handoffTitle')"
            status="success"
          >
            <template #footer>
              <div class="libci-oauth-callback__actions">
                <NButton type="primary" @click="closeTab">
                  {{ t("feat.projectGitRepos.quickLink.callback.closeTab") }}
                </NButton>
                <NButton quaternary @click="goHome">
                  {{ t("feat.projectGitRepos.quickLink.callback.backHome") }}
                </NButton>
              </div>
            </template>
          </NResult>

          <NResult
            v-else
            :description="errorMsg"
            :title="t('feat.projectGitRepos.quickLink.callback.failedTitle')"
            status="error"
          >
            <template #footer>
              <div class="libci-oauth-callback__actions">
                <NButton type="primary" @click="goHome">
                  {{ t("feat.projectGitRepos.quickLink.callback.backHome") }}
                </NButton>
                <NButton quaternary @click="closeTab">
                  {{ t("feat.projectGitRepos.quickLink.callback.closeTab") }}
                </NButton>
              </div>
            </template>
          </NResult>
        </div>
      </NCard>
    </div>
  </div>
</template>

<style scoped>
.libci-oauth-callback__logo {
  display: block;
  height: 64px;
  width: auto;
}

.libci-oauth-callback__card {
  width: var(--content-narrow);
  box-shadow: var(--libci-color-shadow-sm);
}

.libci-oauth-callback__busy {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
  align-items: center;
  padding: var(--space-section) 0;
  text-align: center;
}

.libci-oauth-callback__title {
  margin: 0;
  font-size: var(--text-md);
  font-weight: 600;
  color: var(--libci-color-text-primary);
}

.libci-oauth-callback__actions {
  align-items: center;
  display: flex;
  gap: var(--space-sm);
  justify-content: center;
}
</style>
