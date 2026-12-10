<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { RunnerTokenVO } from "@/api/schema";
import { NAlert, NInput, NModal, NTabPane, NTabs } from "naive-ui";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideCheck from "~icons/lucide/check";
import IconLucideCopy from "~icons/lucide/copy";
import IconLucideExternalLink from "~icons/lucide/external-link";
import { useCopyClipboard } from "@/shared/composables/useCopyClipboard";
import LcInlineError from "@/shared/components/ui/LcInlineError.vue";
import { formatExactTime } from "@/shared/utils/time";
import { buildRegisterCommand, buildTomlSnippet } from "./runnerTokenSnippets";

const props = defineProps<{
  token?: RunnerTokenVO | null;
  error?: string;
  runnerName?: string;
}>();
const show = defineModel<boolean>("show", { required: true });
const { t } = useI18n();

const clipboard = useCopyClipboard();

async function copy(text: string | undefined) {
  await clipboard.copy(text, t("entity.runner.feedback.copied.title"));
}

const tokenValue = computed(() => props.token?.token ?? "");
const snippetContext = computed(() => ({
  token: props.token,
  runnerName: props.runnerName,
  origin: window.location.origin,
}));
const registerCommand = computed(() => buildRegisterCommand(snippetContext.value));
const tomlSnippet = computed(() => buildTomlSnippet(snippetContext.value));
</script>

<template>
  <NModal
    v-model:show="show"
    :title="t('entity.runner.props.token.title')"
    preset="card"
    style="width: min(720px, 92vw)"
  >
    <template v-if="token">
      <NAlert :bordered="false" class="libci-runner-token__hint" type="warning">
        {{ t("entity.runner.props.token.hint") }}
      </NAlert>
      <p v-if="token.tokenExpiresAt" class="libci-text-note">
        {{ t("entity.runner.props.validUntil.label") }}{{ formatExactTime(token.tokenExpiresAt) }}
      </p>
      <NTabs animated type="line">
        <NTabPane :tab="t('entity.runner.props.token.tab.command.label')" name="command">
          <div class="libci-runner-snippet">
            <CodeBlock :code="registerCommand" label="bash" language="bash" />
            <a
              class="libci-runner-snippet__doc"
              href="https://docs.gitlab.com/runner/register/#register-with-a-runner-authentication-token"
              rel="noopener"
              target="_blank"
            >
              <IconLucideExternalLink />
              {{ t("entity.runner.props.token.tab.command.doc") }}
            </a>
          </div>
        </NTabPane>
        <NTabPane :tab="t('entity.runner.props.token.tab.toml.label')" name="toml">
          <div class="libci-runner-snippet">
            <CodeBlock :code="tomlSnippet" label="toml" language="toml" />
            <a
              class="libci-runner-snippet__doc"
              href="https://docs.gitlab.com/runner/configuration/advanced-configuration/"
              rel="noopener"
              target="_blank"
            >
              <IconLucideExternalLink />
              {{ t("entity.runner.props.token.tab.toml.doc") }}
            </a>
          </div>
        </NTabPane>
        <NTabPane :tab="t('entity.runner.props.token.tab.raw.label')" name="raw">
          <div class="libci-runner-token">
            <NInput :value="token.token" class="libci-runner-token__value" readonly />
            <ActionButton :icon="IconLucideCopy" tone="info" @click="copy(tokenValue)">
              {{ t("entity.runner.action.copy.label") }}
            </ActionButton>
          </div>
        </NTabPane>
      </NTabs>
    </template>
    <LcInlineError v-else-if="error" :message="error" />
    <div v-else class="libci-text-note">
      {{ t("entity.runner.props.generating.label") }}
    </div>
    <template #footer>
      <ActionButton :icon="IconLucideCheck" size="medium" tone="neutral" @click="show = false">
        {{ t("entity.runner.props.gotIt.label") }}
      </ActionButton>
    </template>
  </NModal>
</template>

<style scoped>
.libci-runner-token__hint {
  margin-bottom: var(--space-sm);
}

.libci-runner-token {
  align-items: center;
  display: flex;
  gap: var(--space-sm);
}

.libci-runner-token :deep(.n-input) {
  flex: 1;
}

.libci-runner-token :deep(.libci-runner-token__value.n-input) {
  background: var(--libci-color-bg-muted);
}

.libci-runner-snippet {
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
}

.libci-runner-snippet__doc {
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
  font-size: var(--text-sm);
  color: var(--libci-color-text-primary);
  text-decoration: none;
}

.libci-runner-snippet__doc:hover {
  color: var(--libci-color-primary);
  text-decoration: underline;
}
</style>
