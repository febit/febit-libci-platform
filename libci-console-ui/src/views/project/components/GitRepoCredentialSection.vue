<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { GitRepoCloneCredSlice } from "./quickLinkForm";
import { credState, emptyPasswordCredential, emptySshKeyCredential } from "./gitRepoCredentialForm";
import type { GitRepoBrief } from "@/api/schema";
import { NButton, NInput } from "naive-ui";
import { computed, h } from "vue";
import { useI18n } from "vue-i18n";
import IconLucidePencil from "~icons/lucide/pencil";
import IconLucideTrash from "~icons/lucide/trash-2";
import IconLucideUndo from "~icons/lucide/undo-2";
import {
  injectFormValue,
  NO_AUTOFILL_INPUT_PROPS,
  NO_AUTOFILL_PASSWORD_INPUT_PROPS,
  useAutofillGuard,
} from "@/shared/form";
import { enumLabel, ENUMS } from "@/components/meta/enums";
import { quickLinkKindOf } from "@/domain/git-repo";

const props = defineProps<{
  mode: "create" | "edit";
  repo?: GitRepoBrief | null;
  readonly?: boolean;
}>();
const { t } = useI18n();

const model = injectFormValue<GitRepoCloneCredSlice>();
const form = computed(() => model.value);

// Credential fields must opt out of autofill: injected values read as user edits and pollute the draft.
const { readonly: noAutofillReadonly, release: releaseAutofill } = useAutofillGuard();

const sshNeeded = computed(() => !!(form.value.urlSsh && String(form.value.urlSsh).trim()));
const pwdNeeded = computed(
  () =>
    !!(form.value.urlHttp && String(form.value.urlHttp).trim())
    || !!(form.value.urlHttps && String(form.value.urlHttps).trim()),
);
const pwdUrl = computed(() => form.value.urlHttps || form.value.urlHttp || "");
const pwdType = computed(() => (form.value.urlHttps ? "https" : "http"));

const isEdit = computed(() => props.mode === "edit");

const sshConfigured = computed(() => props.repo?.sshKeyCredential != null);
const pwdConfigured = computed(() => props.repo?.passwordCredential != null);
const sshKeyType = computed(() => props.repo?.sshKeyCredential?.type ?? "");
const sshKeyTypeLabel = computed(() => enumLabel(ENUMS.sshKeyAlgorithm, sshKeyType.value));
const serverUsername = computed(() => props.repo?.passwordCredential?.username ?? "");
// GitLab quick connect stores a project access token in the clone credential; its `oauth2` username is not an account.
const gitLabTokenConfigured = computed(
  () =>
    pwdConfigured.value
    && quickLinkKindOf(props.repo?.instance?.kind) === "gitlab"
    && (!!props.repo?.passwordCredential?.issuedAt || !!props.repo?.passwordCredential?.expiresAt),
);

const sshState = computed(() => credState(form.value.sshMode, isEdit.value));
const pwdState = computed(() => credState(form.value.passwordMode, isEdit.value));

// SSH secrets are never shown: "set" means re-entering everything.
function startEditSsh() {
  form.value.sshKeyCredential = emptySshKeyCredential();
  form.value.sshMode = "set";
}

function removeSsh() {
  form.value.sshKeyCredential = emptySshKeyCredential();
  form.value.sshMode = "clear";
}

function discardSsh() {
  form.value.sshKeyCredential = emptySshKeyCredential();
  form.value.sshMode = undefined;
}

function startEditPwd() {
  form.value.passwordCredential = emptyPasswordCredential(serverUsername.value);
  form.value.passwordMode = "set";
}

function removePwd() {
  form.value.passwordCredential = emptyPasswordCredential();
  form.value.passwordMode = "clear";
}

function discardPwd() {
  form.value.passwordCredential = emptyPasswordCredential(serverUsername.value);
  form.value.passwordMode = undefined;
}
</script>

<template>
  <p class="libci-cred-hint">
    {{ t("feat.projectGitRepos.credential.hint") }}
  </p>

  <template v-if="sshNeeded">
    <div class="libci-cred-card">
      <header class="libci-cred-card__head">
        <EnumDisplay :bordered="false" :options="ENUMS.gitCloneType" round size="small" value="ssh" />
        <CopyableText :value="form.urlSsh" class="libci-url-value libci-cred-card__url" mono />

        <template v-if="sshState === 'view'">
          <NButton
            :disabled="readonly"
            :render-icon="() => h(IconLucidePencil)"
            size="small"
            tertiary
            @click="startEditSsh"
          >
            {{ sshConfigured ? t("base.action.edit.label") : t("feat.projectGitRepos.credential.addSsh") }}
          </NButton>
          <PopConfirm
            v-if="sshConfigured"
            :action="async () => removeSsh()"
            :title="t('feat.projectGitRepos.credential.sshRemoveConfirm')"
          >
            <template #trigger>
              <NButton :disabled="readonly" :render-icon="() => h(IconLucideTrash)" size="small" tertiary type="error">
                {{ t("base.action.delete.label") }}
              </NButton>
            </template>
          </PopConfirm>
        </template>
        <NButton
          v-else-if="isEdit && sshState === 'edit'"
          :disabled="readonly"
          size="small"
          tertiary
          @click="discardSsh"
        >
          {{ t("feat.projectGitRepos.credential.discard") }}
        </NButton>
        <NButton
          v-else-if="sshState === 'removed'"
          :disabled="readonly"
          :render-icon="() => h(IconLucideUndo)"
          size="small"
          tertiary
          @click="discardSsh"
        >
          {{ t("feat.projectGitRepos.credential.undo") }}
        </NButton>
      </header>

      <p v-if="sshState === 'view'" class="libci-cred-summary">
        {{
          sshConfigured
            ? sshKeyTypeLabel
              ? t("feat.projectGitRepos.credential.sshConfigured", { type: sshKeyTypeLabel })
              : t("feat.projectGitRepos.credential.sshConfiguredNoType")
            : t("feat.projectGitRepos.credential.notConfigured")
        }}
      </p>
      <p v-else-if="sshState === 'removed'" class="libci-cred-pending">
        {{ t("feat.projectGitRepos.credential.pendingRemove") }}
      </p>
      <template v-else>
        <p v-if="isEdit" class="libci-cred-reenter">
          {{ t("feat.projectGitRepos.credential.reenterSecret") }}
        </p>
        <LcFormItem
          :label="t('entity.gitRepo.props.sshKeyCredential.privateKey.label')"
          :required="true"
          path="sshKeyCredential.privateKey"
        >
          <NInput
            v-model:value="form.sshKeyCredential.privateKey"
            :autosize="{ minRows: 4, maxRows: 10 }"
            :disabled="readonly"
            :input-props="NO_AUTOFILL_INPUT_PROPS"
            :placeholder="t('entity.gitRepo.props.sshKeyCredential.privateKey.placeholder')"
            :readonly="noAutofillReadonly"
            type="textarea"
            @focus="releaseAutofill"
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
          />
        </LcFormItem>
      </template>
    </div>
  </template>

  <template v-if="pwdNeeded">
    <div class="libci-cred-card">
      <header class="libci-cred-card__head">
        <EnumDisplay :bordered="false" :options="ENUMS.gitCloneType" :value="pwdType" round size="small" />
        <CopyableText :value="pwdUrl" class="libci-url-value libci-cred-card__url" mono />

        <template v-if="pwdState === 'view'">
          <NButton
            :disabled="readonly"
            :render-icon="() => h(IconLucidePencil)"
            size="small"
            tertiary
            @click="startEditPwd"
          >
            {{ pwdConfigured ? t("base.action.edit.label") : t("feat.projectGitRepos.credential.addPwd") }}
          </NButton>
          <PopConfirm
            v-if="pwdConfigured"
            :action="async () => removePwd()"
            :title="t('feat.projectGitRepos.credential.pwdRemoveConfirm')"
          >
            <template #trigger>
              <NButton :disabled="readonly" :render-icon="() => h(IconLucideTrash)" size="small" tertiary type="error">
                {{ t("base.action.delete.label") }}
              </NButton>
            </template>
          </PopConfirm>
        </template>
        <NButton
          v-else-if="isEdit && pwdState === 'edit'"
          :disabled="readonly"
          size="small"
          tertiary
          @click="discardPwd"
        >
          {{ t("feat.projectGitRepos.credential.discard") }}
        </NButton>
        <NButton
          v-else-if="pwdState === 'removed'"
          :disabled="readonly"
          :render-icon="() => h(IconLucideUndo)"
          size="small"
          tertiary
          @click="discardPwd"
        >
          {{ t("feat.projectGitRepos.credential.undo") }}
        </NButton>
      </header>

      <p v-if="pwdState === 'view'" class="libci-cred-summary">
        {{
          pwdConfigured
            ? gitLabTokenConfigured
              ? t("feat.projectGitRepos.credential.tokenConfigured")
              : t("feat.projectGitRepos.credential.pwdConfigured", { username: serverUsername })
            : t("feat.projectGitRepos.credential.notConfigured")
        }}
      </p>
      <p v-else-if="pwdState === 'removed'" class="libci-cred-pending">
        {{ t("feat.projectGitRepos.credential.pendingRemove") }}
      </p>
      <template v-else>
        <p v-if="isEdit" class="libci-cred-reenter">
          {{ t("feat.projectGitRepos.credential.reenterSecret") }}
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
          />
        </LcFormItem>
      </template>
    </div>
  </template>

  <p v-if="!sshNeeded && !pwdNeeded" class="libci-text-note libci-text-note--flush">
    {{ t("feat.projectGitRepos.credential.none") }}
  </p>
</template>

<style scoped>
.libci-cred-hint,
.libci-cred-reenter {
  margin: 0 0 var(--space-md);
  font-size: var(--text-sm);
  line-height: 1.6;
  color: var(--libci-color-text-tertiary);
}

.libci-cred-card {
  padding: var(--space-md);
  margin-bottom: var(--space-md);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-xl);
  background: var(--libci-color-surface-bg);
}

.libci-cred-card__head {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  margin-bottom: var(--space-md);
}

.libci-cred-card__url {
  font-family: var(--font-mono);
}

.libci-cred-summary {
  margin: 0;
  font-size: var(--text-base);
  color: var(--libci-color-text-secondary);
}

.libci-cred-pending {
  margin: 0;
  font-size: var(--text-base);
  color: var(--libci-color-danger);
}
</style>
