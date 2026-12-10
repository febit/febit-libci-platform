<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type {
  GitInstanceAdminInput,
  GitInstanceAdminVO,
  GitInstanceKind,
  GitInstanceOauthInput,
  GitInstanceQuickLinkConfigInput,
  GitInstanceUpdateForm,
} from "@/api/schema";
import type { AppError } from "@/shared/contract";
import type { InputInst } from "naive-ui";
import { NAlert, NButton, NForm, NInput, NTabPane, NTabs } from "naive-ui";
import { computed, nextTick, ref } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideCircleCheck from "~icons/lucide/circle-check";
import IconLucideCircleX from "~icons/lucide/circle-x";
import IconLucideSave from "~icons/lucide/save";
import IconLucideTrash2 from "~icons/lucide/trash2";
import IconLucideZap from "~icons/lucide/zap";
import { AdminGitInstancesApi } from "@/api";
import type { GitInstanceEditTab } from "@/composables/useGitInstanceFlow";
import { useGitInstanceFlow } from "@/composables/useGitInstanceFlow";
import { quickLinkKindOf } from "@/domain/git-repo";
import CopyableText from "@/shared/components/ui/CopyableText.vue";
import LoadingBars from "@/shared/components/ui/LoadingBars.vue";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFetch } from "@/shared/composables/useFetch";
import { useFormAction } from "@/shared/form/useFormAction";
import { useFormModel } from "@/shared/form/useFormModel";
import { useMutation } from "@/shared/composables/useMutation";
import { ENUMS } from "@/components/meta/enums";
import { NO_AUTOFILL_INPUT_PROPS, NO_AUTOFILL_PASSWORD_INPUT_PROPS, useAutofillGuard } from "@/shared/form";
import { missingContextError } from "@/shared/http/error";
import { AdminScope } from "@/domain/admin-scopes";
import {
  gitInstanceAdminSchema,
  gitInstanceBasicSchema,
  gitInstanceOauthSchema,
  gitInstanceQuickLinkSchema,
} from "@/validation";

defineOptions({ name: "AdminGitInstanceEditDrawer" });

type Tab = GitInstanceEditTab;

interface BasicForm {
  name: string;
  description: string | null;
  webBaseUrl: string | null;
  apiBaseUrl: string | null;
  repoBaseUrlHttp: string | null;
  repoBaseUrlHttps: string | null;
  repoBaseUrlSsh: string | null;
  cmdbUid: string | null;
}

interface AdminForm {
  username: string;
  accessToken: string;
}

interface OauthForm {
  clientId: string;
  clientSecret: string;
}

interface QuickLinkForm {
  usernamePrefix: string;
  emailSuffix: string;
}

const props = defineProps<{ instance: GitInstanceAdminVO | null; fromCreate?: boolean }>();
const emit = defineEmits<{ (e: "saved"): void; (e: "flowCompleted"): void }>();
const show = defineModel<boolean>("show", { required: true });
const { message } = useFeedback();
const { t } = useI18n();

// Secrets here are autofilled by a "login form" heuristic: must be blocked.
const { readonly: noAutofillReadonly, release: releaseAutofill } = useAutofillGuard();

const tab = ref<Tab>("basic");
const current = ref<GitInstanceAdminVO | null>(null);
const kind = computed<GitInstanceKind | "">(() => current.value?.kind ?? props.instance?.kind ?? "");
const flow = useGitInstanceFlow(kind);
const isGitLab = computed(() => quickLinkKindOf(kind.value || null) === "gitlab");

function emptyBasicForm(): BasicForm {
  return {
    name: "",
    description: null,
    webBaseUrl: null,
    apiBaseUrl: null,
    repoBaseUrlHttp: null,
    repoBaseUrlHttps: null,
    repoBaseUrlSsh: null,
    cmdbUid: null,
  };
}

function toBasicForm(vo: GitInstanceAdminVO): BasicForm {
  return {
    name: vo.name ?? "",
    description: vo.description ?? null,
    webBaseUrl: vo.baseUrls.web ?? null,
    apiBaseUrl: vo.baseUrls.api ?? null,
    repoBaseUrlHttp: vo.baseUrls.repoHttp ?? null,
    repoBaseUrlHttps: vo.baseUrls.repoHttps ?? null,
    repoBaseUrlSsh: vo.baseUrls.repoSsh ?? null,
    cmdbUid: vo.cmdbUid ?? null,
  };
}

function emptyAdminForm(): AdminForm {
  return { username: "", accessToken: "" };
}

function toAdminForm(vo: GitInstanceAdminVO): AdminForm {
  return {
    username: vo.adminCredential?.username ?? "",
    accessToken: "",
  };
}

function emptyOauthForm(): OauthForm {
  return { clientId: "", clientSecret: "" };
}

function toOauthForm(vo: GitInstanceAdminVO): OauthForm {
  return {
    clientId: vo.oauthCredential?.clientId ?? "",
    clientSecret: "",
  };
}

function emptyQuickLinkForm(): QuickLinkForm {
  return { usernamePrefix: "", emailSuffix: "" };
}

function toQuickLinkForm(vo: GitInstanceAdminVO): QuickLinkForm {
  return {
    usernamePrefix: vo.quickLinkConfig?.giteaBot?.usernamePrefix ?? "",
    emailSuffix: vo.quickLinkConfig?.giteaBot?.emailSuffix ?? "",
  };
}

const draftId = () => `git-instance:${props.instance?.id ?? "new"}`;

const basicForm = useFormModel<BasicForm>({
  defaultValues: emptyBasicForm,
  schema: gitInstanceBasicSchema,
  draft: { featureKey: "admin-git-instance", id: () => `${draftId()}:basic` },
});
const adminForm = useFormModel<AdminForm>({
  defaultValues: emptyAdminForm,
  schema: gitInstanceAdminSchema,
  draft: { featureKey: "admin-git-instance", id: () => `${draftId()}:admin`, sensitiveKeys: ["accessToken"] },
});
const oauthForm = useFormModel<OauthForm>({
  defaultValues: emptyOauthForm,
  schema: gitInstanceOauthSchema,
  draft: { featureKey: "admin-git-instance", id: () => `${draftId()}:oauth`, sensitiveKeys: ["clientSecret"] },
});
const quickLinkForm = useFormModel<QuickLinkForm>({
  defaultValues: emptyQuickLinkForm,
  schema: gitInstanceQuickLinkSchema,
  draft: { featureKey: "admin-git-instance", id: () => `${draftId()}:quick-link` },
});

const scopeHosts = {
  basic: basicForm,
  admin: adminForm,
  oauth: oauthForm,
  quickLink: quickLinkForm,
};

function requireInstanceId(): string {
  const id = current.value?.id ?? props.instance?.id;
  if (id == null) {
    throw missingContextError("git instance edit drawer: missing instance id");
  }
  return String(id);
}

const fetch = useFetch<GitInstanceAdminVO>(() => AdminGitInstancesApi.find({ id: String(props.instance?.id ?? "") }), {
  errorsToCaller: true,
});

function savedFeedback(next?: { label?: string; finish?: boolean }) {
  if (!props.fromCreate || !next) {
    message({ kind: "success", message: t("feat.gitInstanceEdit.feedback.updated.title") });
    return;
  }
  message({
    kind: "success",
    message: next.finish
      ? t("feat.gitInstanceEdit.feedback.readyToEnable.title")
      : t("feat.gitInstanceEdit.feedback.savedNext.title", { next: next.label ?? "" }),
  });
}

const basicAction = useFormAction<BasicForm, GitInstanceUpdateForm, GitInstanceAdminVO>(basicForm, {
  build: f => ({
    name: f.name,
    description: f.description ?? undefined,
    baseUrls: {
      web: f.webBaseUrl ?? undefined,
      api: f.apiBaseUrl ?? undefined,
      repoHttp: f.repoBaseUrlHttp ?? undefined,
      repoHttps: f.repoBaseUrlHttps ?? undefined,
      repoSsh: f.repoBaseUrlSsh ?? undefined,
    },
    cmdbUid: f.cmdbUid ?? undefined,
  }),
  submit: body => AdminGitInstancesApi.update({ id: requireInstanceId(), body }),
  onSuccess: vo => {
    current.value = vo;
    basicAction.reset(toBasicForm(vo));
    const savedNext = flow.value.nextTabAfter("basic");
    if (props.fromCreate && savedNext) {
      void goToStep(savedNext);
    }
    emit("saved");
    savedFeedback({ label: t(`feat.gitInstanceEdit.tab.${savedNext ?? "oauth"}`) });
  },
});

const adminAction = useFormAction<AdminForm, GitInstanceAdminInput, GitInstanceAdminVO>(adminForm, {
  build: f => ({
    username: f.username,
    accessToken: f.accessToken || undefined,
  }),
  submit: body => AdminGitInstancesApi.setAdminCredential({ id: requireInstanceId(), body }),
  onSuccess: vo => {
    current.value = vo;
    adminAction.reset(toAdminForm(vo));
    if (props.fromCreate) {
      void goToStep("oauth");
    }
    emit("saved");
    savedFeedback({ label: t("feat.gitInstanceEdit.tab.oauth") });
  },
});

const adminClear = useMutation<void, GitInstanceAdminVO | undefined>(
  async () => {
    await AdminGitInstancesApi.clearAdminCredential({ id: requireInstanceId() });
    return fetch.run();
  },
  {
    errorsToCaller: true,
    onSuccess: vo => {
      if (!vo) {
        return;
      }
      current.value = vo;
      adminAction.reset(toAdminForm(vo));
      emit("saved");
      savedFeedback();
    },
  },
);

const oauthAction = useFormAction<OauthForm, GitInstanceOauthInput, GitInstanceAdminVO>(oauthForm, {
  build: f => ({
    clientId: f.clientId || undefined,
    clientSecret: f.clientSecret || undefined,
  }),
  submit: body => AdminGitInstancesApi.setOauthCredential({ id: requireInstanceId(), body }),
  onSuccess: vo => {
    current.value = vo;
    oauthAction.reset(toOauthForm(vo));
    const savedNext = flow.value.nextTabAfter("oauth");
    if (props.fromCreate && savedNext) {
      void goToStep(savedNext);
    }
    emit("saved");
    savedFeedback(savedNext ? { label: t(`feat.gitInstanceEdit.tab.${savedNext}`) } : { finish: true });
  },
});

const oauthClear = useMutation<void, GitInstanceAdminVO | undefined>(
  async () => {
    await AdminGitInstancesApi.clearOauthCredential({ id: requireInstanceId() });
    return fetch.run();
  },
  {
    errorsToCaller: true,
    onSuccess: vo => {
      if (!vo) {
        return;
      }
      current.value = vo;
      oauthAction.reset(toOauthForm(vo));
      emit("saved");
      savedFeedback();
    },
  },
);

const quickLinkAction = useFormAction<QuickLinkForm, GitInstanceQuickLinkConfigInput, GitInstanceAdminVO>(
  quickLinkForm,
  {
    build: f => ({
      giteaBot: {
        usernamePrefix: f.usernamePrefix || undefined,
        emailSuffix: f.emailSuffix || undefined,
      },
    }),
    submit: body => AdminGitInstancesApi.setQuickLinkConfig({ id: requireInstanceId(), body }),
    onSuccess: vo => {
      current.value = vo;
      quickLinkAction.reset(toQuickLinkForm(vo));
      emit("saved");
      if (props.fromCreate) {
        emit("flowCompleted");
      }
      savedFeedback({ finish: true });
    },
  },
);

const quickToggle = useMutation<{ id: string; enabled: boolean }, void>(
  ({ id, enabled }) =>
    enabled ? AdminGitInstancesApi.enableQuickLink({ id }) : AdminGitInstancesApi.disableQuickLink({ id }),
  {
    errorsToCaller: true,
    onSuccess: (_data, { enabled }) => {
      if (current.value) {
        current.value = { ...current.value, quickLinkEnabled: enabled };
      }
      emit("saved");
      message({
        kind: "success",
        message: t(
          enabled
            ? "entity.gitInstance.feedback.quickLinkEnabled.title"
            : "entity.gitInstance.feedback.quickLinkDisabled.title",
        ),
      });
    },
  },
);

function toggleQuickLink(enabled: boolean) {
  return async (): Promise<boolean> => {
    const result = await quickToggle.run({ id: requireInstanceId(), enabled });
    return result.ok;
  };
}

async function load(ctx?: { isStale: () => boolean }) {
  const vo = await fetch.run();
  if (vo == null || ctx?.isStale()) {
    return;
  }
  current.value = vo;
  tab.value = "basic";
  basicAction.reset(toBasicForm(vo));
  adminAction.reset(toAdminForm(vo));
  oauthAction.reset(toOauthForm(vo));
  quickLinkAction.reset(toQuickLinkForm(vo));
}

function saveAdmin(): Promise<boolean> {
  return adminAction.submit();
}

function saveOauth(): Promise<boolean> {
  return oauthAction.submit();
}

function saveQuickLink(): Promise<boolean> {
  return quickLinkAction.submit();
}

function clearAdmin(): Promise<boolean> {
  return adminClear.run(undefined).then(r => r.ok);
}

function clearOauth(): Promise<boolean> {
  return oauthClear.run(undefined).then(r => r.ok);
}

const oauthConfigured = computed(() => !!current.value?.oauthCredential?.clientSecretConfigured);
const oauthRedirectUri = computed(
  () => current.value?.oauthCredential?.redirectUri ?? props.instance?.oauthCredential?.redirectUri ?? "",
);
const quickLinkEnabled = computed(() => !!current.value?.quickLinkEnabled);
const quickLinkReady = computed(() => !!current.value?.quickLinkReady);
const oauthReady = computed(
  () => !!current.value?.oauthCredential?.clientId && !!current.value?.oauthCredential?.clientSecretConfigured,
);
const adminReady = computed(() => !!current.value?.adminCredential?.accessTokenConfigured);
const botReady = computed(
  () =>
    !!current.value?.quickLinkConfig?.giteaBot?.usernamePrefix
    && !!current.value?.quickLinkConfig?.giteaBot?.emailSuffix,
);
const oauthDetail = computed(() => current.value?.oauthCredential?.clientId ?? "");
const adminDetail = computed(() => current.value?.adminCredential?.username ?? "");
const botDetail = computed(() => current.value?.quickLinkConfig?.giteaBot?.usernamePrefix ?? "");
const botPrefixLocked = computed(() => !!current.value?.quickLinkConfig?.giteaBot?.usernamePrefix);
const botEmailSuffixLocked = computed(() => !!current.value?.quickLinkConfig?.giteaBot?.emailSuffix);
const botSection = ref<HTMLElement | null>(null);
const adminUsernameInput = ref<InputInst | null>(null);
const oauthClientIdInput = ref<InputInst | null>(null);
const botPrefixInput = ref<InputInst | null>(null);

async function goToStep(next: Tab): Promise<void> {
  tab.value = next;
  await nextTick();
  if (next === "admin") {
    adminUsernameInput.value?.focus();
  } else if (next === "oauth") {
    oauthClientIdInput.value?.focus();
  } else if (next === "quickLink") {
    botPrefixInput.value?.focus();
  }
}

async function focusBotNaming(): Promise<void> {
  await goToStep("quickLink");
  botSection.value?.scrollIntoView({ block: "center" });
}

const infoOnlyQuickLink = computed(() => tab.value === "quickLink" && !flow.value.includes("admin"));

async function finishQuickLink(): Promise<boolean> {
  emit("flowCompleted");
  savedFeedback({ finish: true });
  return true;
}

const activeSave = computed(() => {
  if (infoOnlyQuickLink.value) {
    return props.fromCreate ? finishQuickLink : undefined;
  }
  switch (tab.value) {
    case "basic":
      return basicAction.submit;
    case "admin":
      return saveAdmin;
    case "oauth":
      return saveOauth;
    case "quickLink":
      return saveQuickLink;
    default:
      return undefined;
  }
});
const title = computed(() =>
  t("feat.gitInstanceEdit.title", { slug: current.value?.slug ?? props.instance?.slug ?? "—" }),
);
const slug = computed(() => current.value?.slug ?? props.instance?.slug ?? "");

const tabLabels = computed<Record<Tab, string>>(() => ({
  basic: t("feat.gitInstanceEdit.tab.basic"),
  admin: t("feat.gitInstanceEdit.tab.admin"),
  oauth: t("feat.gitInstanceEdit.tab.oauth"),
  quickLink: t("feat.gitInstanceEdit.tab.quickLink"),
}));

function tabLabel(name: Tab): string {
  const label = tabLabels.value[name];
  return props.fromCreate ? `${flow.value.tabs.indexOf(name) + 1}. ${label}` : label;
}

const isLastTab = computed(() => tab.value === flow.value.tabs[flow.value.tabs.length - 1]);
const footerLabel = computed(() => {
  if (!props.fromCreate) {
    return t("base.action.save.label");
  }
  return isLastTab.value
    ? t("feat.gitInstanceEdit.action.finish.label")
    : t("feat.gitInstanceEdit.action.saveNext.label");
});
const footerIcon = computed(() => (props.fromCreate && isLastTab.value ? IconLucideCircleCheck : IconLucideSave));

const submitError = computed<AppError | undefined>(
  () =>
    fetch.error.value
    ?? basicAction.error.value
    ?? adminAction.error.value
    ?? adminClear.error.value
    ?? oauthAction.error.value
    ?? oauthClear.error.value
    ?? quickLinkAction.error.value
    ?? quickToggle.error.value,
);
</script>

<template>
  <LcFormDrawer v-model:show="show" :error="submitError" :load="load" :title="title" :width="600">
    <LoadingBars v-if="fetch.loading.value" />

    <NTabs v-model:value="tab" type="line">
      <NTabPane :tab="tabLabel('basic')" name="basic">
        <LcFormDraftRestoreBar :api="scopeHosts.basic.draft" />
        <NAlert v-if="fromCreate" :bordered="false" class="libci-drawer-notice" type="info">
          {{ t("feat.gitInstanceEdit.hint.afterCreate") }}
        </NAlert>
        <NForm class="libci-form-sections" label-placement="top" @submit.prevent="basicAction.submit">
          <LcFormScope :form="scopeHosts.basic">
            <section class="libci-form-section">
              <LcFormItem :label="t('entity.gitInstance.props.kind.label')">
                <EnumDisplay :options="ENUMS.gitInstanceKind" :value="kind" size="small" />
              </LcFormItem>
              <LcFormItem :label="t('base.props.name')" path="name">
                <NInput v-model:value="basicForm.name" :placeholder="t('entity.gitInstance.props.name.placeholder')" />
              </LcFormItem>
              <LcFormItem :label="t('base.props.slug')">
                <NInput :value="slug" disabled />
              </LcFormItem>
              <LcFormItem :label="t('base.props.description')" path="description">
                <NInput v-model:value="basicForm.description" :autosize="{ minRows: 2, maxRows: 4 }" type="textarea" />
              </LcFormItem>
              <LcFormItem :label="t('entity.gitInstance.props.cmdbUid.label')" path="cmdbUid">
                <NInput
                  v-model:value="basicForm.cmdbUid"
                  :placeholder="t('entity.gitInstance.props.cmdbUid.placeholder')"
                />
              </LcFormItem>
            </section>
            <section class="libci-form-section">
              <h3 class="libci-form-section__title">
                {{ t("feat.gitInstanceEdit.accessTitle") }}
              </h3>
              <LcFormItem :label="t('entity.gitInstance.props.webBaseUrl.label')" path="webBaseUrl">
                <NInput
                  v-model:value="basicForm.webBaseUrl"
                  :placeholder="t('entity.gitInstance.props.webBaseUrl.placeholder')"
                />
              </LcFormItem>
              <LcFormItem :label="t('entity.gitInstance.props.apiBaseUrl.label')" path="apiBaseUrl">
                <NInput
                  v-model:value="basicForm.apiBaseUrl"
                  :placeholder="t('entity.gitInstance.props.apiBaseUrl.placeholder')"
                />
              </LcFormItem>
              <LcFormItem :label="t('entity.gitInstance.props.repoBaseUrlHttp.label')" path="repoBaseUrlHttp">
                <NInput
                  v-model:value="basicForm.repoBaseUrlHttp"
                  :placeholder="t('entity.gitInstance.props.repoBaseUrlHttp.placeholder')"
                />
              </LcFormItem>
              <LcFormItem :label="t('entity.gitInstance.props.repoBaseUrlHttps.label')" path="repoBaseUrlHttps">
                <NInput
                  v-model:value="basicForm.repoBaseUrlHttps"
                  :placeholder="t('entity.gitInstance.props.repoBaseUrlHttps.placeholder')"
                />
              </LcFormItem>
              <LcFormItem :label="t('entity.gitInstance.props.repoBaseUrlSsh.label')" path="repoBaseUrlSsh">
                <NInput
                  v-model:value="basicForm.repoBaseUrlSsh"
                  :placeholder="t('entity.gitInstance.props.repoBaseUrlSsh.placeholder')"
                />
              </LcFormItem>
            </section>
          </LcFormScope>
        </NForm>
      </NTabPane>

      <NTabPane v-if="flow.includes('admin')" :tab="tabLabel('admin')" name="admin">
        <LcFormDraftRestoreBar :api="scopeHosts.admin.draft" />
        <NAlert :bordered="false" class="libci-drawer-notice" type="warning">
          {{ t("feat.gitInstance.quickLinkConfig.section.adminTokenHint") }}
        </NAlert>
        <NForm autocomplete="off" class="libci-form-sections" label-placement="top" @submit.prevent="saveAdmin">
          <LcFormScope :form="scopeHosts.admin">
            <section class="libci-form-section">
              <LcFormItem
                :label="t('entity.gitInstance.props.quickLinkConfig.props.adminUsername.label')"
                path="username"
                required
              >
                <NInput
                  ref="adminUsernameInput"
                  v-model:value="adminForm.username"
                  :input-props="NO_AUTOFILL_INPUT_PROPS"
                  :placeholder="t('entity.gitInstance.props.quickLinkConfig.props.adminUsername.placeholder')"
                  :readonly="noAutofillReadonly"
                  @focus="releaseAutofill"
                />
              </LcFormItem>
              <LcFormItem flex path="accessToken">
                <template #label>
                  <div class="libci-form-field-label">
                    <span>{{ t("entity.gitInstance.props.quickLinkConfig.props.adminAccessToken.label") }}</span>
                    <small>
                      {{
                        adminReady
                          ? t("entity.gitInstance.props.quickLinkConfig.props.adminAccessToken.configured")
                          : t("entity.gitInstance.props.quickLinkConfig.props.adminAccessToken.unset")
                      }}
                    </small>
                  </div>
                </template>
                <NInput
                  v-model:value="adminForm.accessToken"
                  :input-props="NO_AUTOFILL_PASSWORD_INPUT_PROPS"
                  :placeholder="t('entity.gitInstance.props.quickLinkConfig.props.adminAccessToken.placeholder')"
                  :readonly="noAutofillReadonly"
                  show-password-toggle
                  type="password"
                  @focus="releaseAutofill"
                />
              </LcFormItem>
              <div class="libci-form-section__actions">
                <ActionButton
                  v-if="adminReady && !quickLinkEnabled"
                  :action="clearAdmin"
                  :confirm="true"
                  :confirm-title="t('entity.gitInstance.action.clearAdminCredential.confirm')"
                  :icon="IconLucideTrash2"
                  size="small"
                  tone="warning"
                >
                  {{ t("base.action.remove.label") }}
                </ActionButton>
              </div>
            </section>
          </LcFormScope>
        </NForm>
      </NTabPane>

      <NTabPane :tab="tabLabel('oauth')" name="oauth">
        <LcFormDraftRestoreBar :api="scopeHosts.oauth.draft" />
        <NAlert v-if="isGitLab" :bordered="false" class="libci-drawer-notice" type="warning">
          {{ t("feat.gitInstance.quickLinkConfig.section.gitlabScopeHint") }}
        </NAlert>
        <div v-if="oauthRedirectUri" class="libci-oauth-callback">
          <div class="libci-oauth-callback__label">
            {{ t("entity.gitInstance.props.quickLinkConfig.props.redirectUri.label") }}
          </div>
          <CopyableText :value="oauthRedirectUri" mono wrap />
          <div class="libci-oauth-callback__hint">
            {{ t("entity.gitInstance.props.quickLinkConfig.props.redirectUri.hint") }}
          </div>
        </div>
        <NForm autocomplete="off" class="libci-form-sections" label-placement="top" @submit.prevent="saveOauth">
          <LcFormScope :form="scopeHosts.oauth">
            <section class="libci-form-section">
              <LcFormItem :label="t('entity.gitInstance.props.quickLinkConfig.props.clientId.label')" path="clientId">
                <NInput
                  ref="oauthClientIdInput"
                  v-model:value="oauthForm.clientId"
                  :input-props="NO_AUTOFILL_INPUT_PROPS"
                  :placeholder="t('entity.gitInstance.props.quickLinkConfig.props.clientId.placeholder')"
                  :readonly="noAutofillReadonly"
                  @focus="releaseAutofill"
                />
              </LcFormItem>
              <LcFormItem flex path="clientSecret">
                <template #label>
                  <div class="libci-form-field-label">
                    <span>{{ t("entity.gitInstance.props.quickLinkConfig.props.clientSecret.label") }}</span>
                    <small>
                      {{
                        oauthConfigured
                          ? t("entity.gitInstance.props.quickLinkConfig.props.clientSecret.configured")
                          : t("entity.gitInstance.props.quickLinkConfig.props.clientSecret.unset")
                      }}
                    </small>
                  </div>
                </template>
                <NInput
                  v-model:value="oauthForm.clientSecret"
                  :input-props="NO_AUTOFILL_PASSWORD_INPUT_PROPS"
                  :placeholder="t('entity.gitInstance.props.quickLinkConfig.props.clientSecret.placeholder')"
                  :readonly="noAutofillReadonly"
                  show-password-toggle
                  type="password"
                  @focus="releaseAutofill"
                />
              </LcFormItem>
              <div class="libci-form-section__actions">
                <ActionButton
                  v-if="oauthConfigured && !quickLinkEnabled"
                  :action="clearOauth"
                  :confirm="true"
                  :confirm-title="t('entity.gitInstance.action.clearOauthCredential.confirm')"
                  :icon="IconLucideTrash2"
                  size="small"
                  tone="warning"
                >
                  {{ t("base.action.remove.label") }}
                </ActionButton>
              </div>
            </section>
          </LcFormScope>
        </NForm>
      </NTabPane>

      <NTabPane v-if="flow.includes('quickLink')" :tab="tabLabel('quickLink')" name="quickLink">
        <LcFormDraftRestoreBar v-if="flow.includes('admin')" :api="scopeHosts.quickLink.draft" />
        <NAlert :bordered="false" class="libci-drawer-notice" type="info">
          {{ t("feat.gitInstance.quickLinkConfig.section.hint") }}
        </NAlert>
        <NForm class="libci-form-sections" label-placement="top" @submit.prevent="saveQuickLink">
          <LcFormScope :form="scopeHosts.quickLink">
            <section class="libci-form-section">
              <h3 class="libci-form-section__title">
                {{ t("feat.gitInstance.quickLinkConfig.readiness.title") }}
              </h3>
              <NButton block class="libci-prereq-row" quaternary size="small" @click="tab = 'oauth'">
                <template #icon>
                  <IconLucideCircleCheck v-if="oauthReady" :size="16" class="libci-prereq-icon--done" />
                  <IconLucideCircleX v-else :size="16" class="libci-prereq-icon--todo" />
                </template>
                <span class="libci-row libci-row__grow">
                  <span>{{ t("feat.gitInstance.quickLinkConfig.section.oauth") }}</span>
                  <small class="libci-prereq-detail">
                    {{
                      oauthReady
                        ? t("feat.gitInstance.quickLinkConfig.readiness.app", { clientId: oauthDetail })
                        : t("feat.gitInstance.quickLinkConfig.readiness.missing")
                    }}
                  </small>
                </span>
              </NButton>
              <NButton
                v-if="flow.includes('admin')"
                block
                class="libci-prereq-row"
                quaternary
                size="small"
                @click="tab = 'admin'"
              >
                <template #icon>
                  <IconLucideCircleCheck v-if="adminReady" :size="16" class="libci-prereq-icon--done" />
                  <IconLucideCircleX v-else :size="16" class="libci-prereq-icon--todo" />
                </template>
                <span class="libci-row libci-row__grow">
                  <span>{{ t("feat.gitInstance.quickLinkConfig.section.admin") }}</span>
                  <small class="libci-prereq-detail">
                    {{
                      adminReady
                        ? t("feat.gitInstance.quickLinkConfig.readiness.owner", { owner: adminDetail })
                        : t("feat.gitInstance.quickLinkConfig.readiness.missing")
                    }}
                  </small>
                </span>
              </NButton>
              <NButton
                v-if="flow.includes('admin')"
                block
                class="libci-prereq-row"
                quaternary
                size="small"
                @click="focusBotNaming"
              >
                <template #icon>
                  <IconLucideCircleCheck v-if="botReady" :size="16" class="libci-prereq-icon--done" />
                  <IconLucideCircleX v-else :size="16" class="libci-prereq-icon--todo" />
                </template>
                <span class="libci-row libci-row__grow">
                  <span>{{ t("feat.gitInstance.quickLinkConfig.section.bot") }}</span>
                  <small class="libci-prereq-detail">
                    {{
                      botReady
                        ? t("feat.gitInstance.quickLinkConfig.readiness.prefix", { prefix: botDetail })
                        : t("feat.gitInstance.quickLinkConfig.readiness.missing")
                    }}
                  </small>
                </span>
              </NButton>
            </section>
            <section v-if="flow.includes('admin')" ref="botSection" class="libci-form-section">
              <h3 class="libci-form-section__title">
                {{ t("feat.gitInstance.quickLinkConfig.section.bot") }}
              </h3>
              <NAlert :bordered="false" class="libci-drawer-notice" type="info">
                {{ t("feat.gitInstance.quickLinkConfig.section.botImmutableHint") }}
              </NAlert>
              <LcFormItem
                :label="t('entity.gitInstance.props.quickLinkConfig.props.botUsernamePrefix.label')"
                path="usernamePrefix"
              >
                <NInput
                  ref="botPrefixInput"
                  v-model:value="quickLinkForm.usernamePrefix"
                  :placeholder="t('entity.gitInstance.props.quickLinkConfig.props.botUsernamePrefix.placeholder')"
                  :disabled="botPrefixLocked"
                />
              </LcFormItem>
              <LcFormItem
                :label="t('entity.gitInstance.props.quickLinkConfig.props.botEmailSuffix.label')"
                path="emailSuffix"
              >
                <NInput
                  v-model:value="quickLinkForm.emailSuffix"
                  :placeholder="t('entity.gitInstance.props.quickLinkConfig.props.botEmailSuffix.placeholder')"
                  :disabled="botEmailSuffixLocked"
                />
              </LcFormItem>
            </section>
          </LcFormScope>
        </NForm>
      </NTabPane>
    </NTabs>

    <template #footer>
      <ActionButton
        :action="toggleQuickLink(!quickLinkEnabled)"
        :can="AdminScope.GitInstancesManage"
        :confirm="true"
        :confirm-title="
          t(
            quickLinkEnabled
              ? 'entity.gitInstance.action.quickLinkDisable.confirm'
              : 'entity.gitInstance.action.quickLinkEnable.confirm',
          )
        "
        :disabled="!quickLinkEnabled && !quickLinkReady"
        :disabled-tooltip="t('entity.gitInstance.action.quickLinkEnable.hint')"
        :icon="IconLucideZap"
        size="medium"
        type="tertiary"
      >
        {{
          t(
            quickLinkEnabled
              ? "entity.gitInstance.action.quickLinkDisable.label"
              : "entity.gitInstance.action.quickLinkEnable.label",
          )
        }}
      </ActionButton>
      <ActionButton v-if="activeSave" :action="activeSave" :icon="footerIcon" size="medium" tone="brand">
        {{ footerLabel }}
      </ActionButton>
    </template>
  </LcFormDrawer>
</template>

<style scoped>
.libci-drawer-notice {
  margin-bottom: var(--space-md);
}

.libci-oauth-callback {
  background: var(--libci-color-primary-alpha);
  border: 1px solid var(--libci-color-primary-alpha-border);
  border-left: 3px solid var(--libci-color-primary-text);
  border-radius: 6px;
  margin-bottom: var(--space-md);
  padding: var(--space-10);
}

.libci-oauth-callback__label {
  color: var(--libci-color-text-primary);
  font-size: var(--text-sm);
  font-weight: 600;
  margin-bottom: var(--space-6);
}

.libci-oauth-callback__hint {
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-sm);
  margin-top: var(--space-6);
}

.libci-prereq-row.n-button {
  align-items: center;
  display: inline-flex;
  justify-content: flex-start;
  text-align: left;
}

.libci-prereq-row :deep(.n-button__content) {
  flex: 1;
}

.libci-prereq-icon--done {
  color: var(--libci-color-success);
}

.libci-prereq-icon--todo {
  color: var(--libci-color-text-tertiary);
}

.libci-prereq-detail {
  color: var(--libci-color-text-tertiary);
  flex: 1 1 auto;
  font-size: var(--text-sm);
  line-height: 1.5;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
