<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { GitRepoCloneCredSlice } from "./quickLinkForm";
import { emptyPasswordCredential, emptySshKeyCredential } from "./gitRepoCredentialForm";
import type { GitRepoBrief } from "@/api/schema";
import { NButton, NInput } from "naive-ui";
import { computed, h, watch } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideTrash from "~icons/lucide/trash-2";
import {
  injectFormValue,
  NO_AUTOFILL_INPUT_PROPS,
  NO_AUTOFILL_PASSWORD_INPUT_PROPS,
  useAutofillGuard,
} from "@/shared/form";
import { enumLabel, ENUMS } from "@/components/meta/enums";
import { quickLinkKindOf } from "@/domain/git-repo";

const props = withDefaults(
  defineProps<{
    repo?: GitRepoBrief | null;
    readonly?: boolean;
  }>(),
  { repo: null, readonly: false },
);
const { t } = useI18n();

const model = injectFormValue<GitRepoCloneCredSlice>();
const form = computed(() => model.value);

const { readonly: noAutofillReadonly, release: releaseAutofill } = useAutofillGuard();

const sshAddress = computed(() => !!form.value.urlSsh?.trim());
const pwdAddress = computed(() => !!form.value.urlHttps?.trim() || !!form.value.urlHttp?.trim());
const sshMode = computed(() => form.value.sshMode);
const pwdMode = computed(() => form.value.passwordMode);

const sshConfigured = computed(() => props.repo?.sshKeyCredential != null);
const pwdConfigured = computed(() => props.repo?.passwordCredential != null);
const sshKeyTypeLabel = computed(() => enumLabel(ENUMS.sshKeyAlgorithm, props.repo?.sshKeyCredential?.type ?? ""));
const serverUsername = computed(() => props.repo?.passwordCredential?.username ?? "");
const gitLabTokenConfigured = computed(
  () =>
    pwdConfigured.value
    && quickLinkKindOf(props.repo?.instance?.kind) === "gitlab"
    && (!!props.repo?.passwordCredential?.issuedAt || !!props.repo?.passwordCredential?.expiresAt),
);

function setSsh(): void {
  const { privateKey, passphrase } = form.value.sshKeyCredential;
  form.value.sshMode = privateKey || passphrase ? "set" : undefined;
}

function setPwd(): void {
  const { username, password } = form.value.passwordCredential;
  form.value.passwordMode = username || password ? "set" : undefined;
}

watch(sshAddress, present => {
  if (!present) {
    form.value.sshKeyCredential = emptySshKeyCredential();
    form.value.sshMode = undefined;
  }
});

watch(pwdAddress, present => {
  if (!present) {
    form.value.passwordCredential = emptyPasswordCredential(serverUsername.value);
    form.value.passwordMode = undefined;
  }
});

function clearSsh(): void {
  form.value.sshKeyCredential = emptySshKeyCredential();
  form.value.sshMode = "clear";
}

function clearPwd(): void {
  form.value.passwordCredential = emptyPasswordCredential();
  form.value.passwordMode = "clear";
}

function undoSsh(): void {
  form.value.sshKeyCredential = emptySshKeyCredential();
  form.value.sshMode = undefined;
}

function undoPwd(): void {
  form.value.passwordCredential = emptyPasswordCredential(serverUsername.value);
  form.value.passwordMode = undefined;
}
</script>

<template>
  <div class="libci-clone-cred-grid">
    <section class="libci-clone-cred-card">
      <LcFormItem :label="t('entity.gitRepo.props.urlSsh.label')" path="urlSsh">
        <NInput
          v-model:value="form.urlSsh"
          :disabled="readonly"
          :input-props="NO_AUTOFILL_INPUT_PROPS"
          :placeholder="t('entity.gitRepo.props.cloneUrl.placeholder')"
        />
      </LcFormItem>
      <template v-if="sshAddress">
        <div class="libci-clone-cred-card__cred">
          <header class="libci-clone-cred-card__cred-head">
            <span>{{ t("feat.projectGitRepos.credential.sshTitle") }}</span>
            <NButton v-if="sshMode === 'clear'" :disabled="readonly" size="small" tertiary @click="undoSsh">
              {{ t("feat.projectGitRepos.credential.undo") }}
            </NButton>
            <PopConfirm
              v-else-if="sshConfigured"
              :action="async () => clearSsh()"
              :title="t('feat.projectGitRepos.credential.sshRemoveConfirm')"
            >
              <template #trigger>
                <NButton
                  :disabled="readonly"
                  :render-icon="() => h(IconLucideTrash)"
                  size="small"
                  tertiary
                  type="error"
                >
                  {{ t("base.action.delete.label") }}
                </NButton>
              </template>
            </PopConfirm>
          </header>
          <p v-if="sshMode === 'clear'" class="libci-cred-pending">
            {{ t("feat.projectGitRepos.credential.pendingRemove") }}
          </p>
          <template v-else>
            <p v-if="sshConfigured" class="libci-cred-summary">
              {{
                sshKeyTypeLabel
                  ? t("feat.projectGitRepos.credential.sshConfigured", { type: sshKeyTypeLabel })
                  : t("feat.projectGitRepos.credential.sshConfiguredNoType")
              }}
            </p>
            <LcFormItem
              :label="t('entity.gitRepo.props.sshKeyCredential.privateKey.label')"
              :required="true"
              path="sshKeyCredential.privateKey"
            >
              <NInput
                v-model:value="form.sshKeyCredential.privateKey"
                :autosize="{ minRows: 4, maxRows: 8 }"
                :disabled="readonly"
                :input-props="NO_AUTOFILL_INPUT_PROPS"
                :placeholder="t('entity.gitRepo.props.sshKeyCredential.privateKey.placeholder')"
                :readonly="noAutofillReadonly"
                type="textarea"
                @focus="releaseAutofill"
                @update:value="setSsh"
              />
            </LcFormItem>
            <LcFormItem
              :label="t('entity.gitRepo.props.sshKeyCredential.passphrase.label')"
              path="sshKeyCredential.passphrase"
            >
              <NInput
                v-model:value="form.sshKeyCredential.passphrase"
                :disabled="readonly"
                :input-props="NO_AUTOFILL_PASSWORD_INPUT_PROPS"
                :placeholder="t('entity.gitRepo.props.sshKeyCredential.passphrase.placeholder')"
                :readonly="noAutofillReadonly"
                show-password-on="click"
                type="password"
                @focus="releaseAutofill"
                @update:value="setSsh"
              />
            </LcFormItem>
          </template>
        </div>
      </template>
    </section>

    <section class="libci-clone-cred-card">
      <LcFormItem :label="t('entity.gitRepo.props.urlHttps.label')" path="urlHttps">
        <NInput
          v-model:value="form.urlHttps"
          :disabled="readonly"
          :input-props="NO_AUTOFILL_INPUT_PROPS"
          :placeholder="t('entity.gitRepo.props.cloneUrl.placeholder')"
        />
      </LcFormItem>
      <LcFormItem :label="t('entity.gitRepo.props.urlHttp.label')" path="urlHttp">
        <NInput
          v-model:value="form.urlHttp"
          :disabled="readonly"
          :input-props="NO_AUTOFILL_INPUT_PROPS"
          :placeholder="t('entity.gitRepo.props.cloneUrl.placeholder')"
        />
      </LcFormItem>
      <template v-if="pwdAddress">
        <div class="libci-clone-cred-card__cred">
          <header class="libci-clone-cred-card__cred-head">
            <span>{{ t("feat.projectGitRepos.credential.passwordTitle") }}</span>
            <NButton v-if="pwdMode === 'clear'" :disabled="readonly" size="small" tertiary @click="undoPwd">
              {{ t("feat.projectGitRepos.credential.undo") }}
            </NButton>
            <PopConfirm
              v-else-if="pwdConfigured"
              :action="async () => clearPwd()"
              :title="t('feat.projectGitRepos.credential.pwdRemoveConfirm')"
            >
              <template #trigger>
                <NButton
                  :disabled="readonly"
                  :render-icon="() => h(IconLucideTrash)"
                  size="small"
                  tertiary
                  type="error"
                >
                  {{ t("base.action.delete.label") }}
                </NButton>
              </template>
            </PopConfirm>
          </header>
          <p v-if="pwdMode === 'clear'" class="libci-cred-pending">
            {{ t("feat.projectGitRepos.credential.pendingRemove") }}
          </p>
          <template v-else>
            <p v-if="pwdConfigured" class="libci-cred-summary">
              {{
                gitLabTokenConfigured
                  ? t("feat.projectGitRepos.credential.tokenConfigured")
                  : t("feat.projectGitRepos.credential.pwdConfigured", { username: serverUsername })
              }}
            </p>
            <LcFormItem
              :label="t('entity.gitRepo.props.passwordCredential.username.label')"
              :required="true"
              path="passwordCredential.username"
            >
              <NInput
                v-model:value="form.passwordCredential.username"
                :disabled="readonly"
                :input-props="NO_AUTOFILL_INPUT_PROPS"
                :placeholder="t('entity.gitRepo.props.passwordCredential.username.label')"
                :readonly="noAutofillReadonly"
                @focus="releaseAutofill"
                @update:value="setPwd"
              />
            </LcFormItem>
            <LcFormItem
              :label="t('entity.gitRepo.props.passwordCredential.password.label')"
              :required="true"
              path="passwordCredential.password"
            >
              <NInput
                v-model:value="form.passwordCredential.password"
                :disabled="readonly"
                :input-props="NO_AUTOFILL_PASSWORD_INPUT_PROPS"
                :placeholder="t('entity.gitRepo.props.passwordCredential.password.placeholder')"
                :readonly="noAutofillReadonly"
                show-password-on="click"
                type="password"
                @focus="releaseAutofill"
                @update:value="setPwd"
              />
            </LcFormItem>
          </template>
        </div>
      </template>
    </section>
  </div>
</template>

<style scoped>
.libci-clone-cred-grid {
  display: grid;
  gap: var(--space-md);
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.libci-clone-cred-card {
  padding: var(--space-md);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-xl);
  background: var(--libci-color-surface-bg);
}

.libci-clone-cred-card__cred {
  padding-top: var(--space-md);
  margin-top: var(--space-md);
  border-top: 1px solid var(--libci-color-border);
}

.libci-clone-cred-card__cred-head {
  align-items: center;
  display: flex;
  gap: var(--space-sm);
  justify-content: space-between;
  margin-bottom: var(--space-sm);
  color: var(--libci-color-text-primary);
  font-size: var(--text-base);
  font-weight: 600;
}

.libci-cred-summary {
  margin: 0 0 var(--space-sm);
  color: var(--libci-color-text-secondary);
  font-size: var(--text-base);
}

.libci-cred-pending {
  margin: 0;
  color: var(--libci-color-danger);
  font-size: var(--text-base);
}
</style>
