<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { PasswordChangeForm } from "@/api/schema";
import type { AccessDecision } from "@/domain/permission";
import { dirtySaveDecision } from "@/domain/permission";
import type { FieldHints } from "@/shared/form/formSchema";
import type { AppError } from "@/shared/contract";
import { NForm, NInput, NModal } from "naive-ui";
import IconLucideCheck from "~icons/lucide/check";
import IconLucideImage from "~icons/lucide/image";
import IconLucideKeyRound from "~icons/lucide/key-round";
import IconLucidePencil from "~icons/lucide/pencil";
import IconLucideSave from "~icons/lucide/save";
import { AuthApi, UserApi } from "@/api";
import { ENUMS } from "@/components/meta/enums";
import { useFeedback } from "@/shared/composables/useFeedback";
import { NO_AUTOFILL_PASSWORD_INPUT_PROPS, useAutofillGuard } from "@/shared/form";
import { useFormAction } from "@/shared/form/useFormAction";
import { useFormModel } from "@/shared/form/useFormModel";
import { useMutation } from "@/shared/composables/useMutation";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { toUserProfile, useUserStore } from "@/stores/user";
import ProfileMfaSection from "@/views/home/components/ProfileMfaSection.vue";

const { t } = useI18n();

const user = useUserStore();
const { message, notify } = useFeedback();

usePageTitle(() => t("feat.home.profile.title"));

const profile = computed(() => user.profile);

const reloadMutation = useMutation<void, void>(
  async () => {
    const vo = await UserApi.me();
    user.setProfile(toUserProfile(vo));
  },
  { errorsToCaller: true },
);

onMounted(() => {
  if (!user.profile && reloadMutation.state.value.kind !== "loading") {
    void reloadMutation.run();
  }
});

const editing = ref(false);
const editForm = useFormModel({
  defaultValues: () => ({ displayName: "" }),
  highlightChanged: true,
});
const editDirty = computed(() => editForm.isDirty("displayName"));
const editSaveDecision = computed<AccessDecision>(() =>
  dirtySaveDecision(true, editDirty.value, t("base.action.save.tooltip")),
);

function startEdit() {
  // Reset is load: value and baseline must update together, dropping earlier validation output.
  editForm.reset({ displayName: profile.value?.displayName ?? "" });
  editing.value = true;
}

function cancelEdit() {
  editing.value = false;
}

// Templates auto-unwrap refs: the validation context must be kept as a non-ref handle.
const editValidation = editForm.validation;

function noProfileError(): AppError {
  return Object.assign(new Error(t("feat.home.profile.feedback.noProfileError.desc")), {
    code: "NO_PROFILE" as const,
    domain: "business" as const,
    severity: "error" as const,
    channel: "notify" as const,
  });
}

const editAction = useFormAction(editForm, {
  // No inline error tip is rendered for this form: let the presenter surface the failure.
  errorsToCaller: false,
  submit: async (values: { displayName: string }): Promise<void> => {
    if (profile.value?.id == null) {
      throw noProfileError();
    }
    const vo = await UserApi.update({ body: { displayName: values.displayName } });
    user.setProfile(toUserProfile(vo));
  },
  onSuccess: () => {
    editing.value = false;
    message({ kind: "success", message: t("entity.account.feedback.updated.title") });
  },
});

const showPwd = ref(false);
const { readonly: noAutofillReadonly, release: releaseAutofill } = useAutofillGuard();
const pwdForm = useFormModel({
  defaultValues: (): PasswordChangeForm & { confirmPwd: string } => ({
    oldPassword: "",
    newPassword: "",
    confirmPwd: "",
  }),
  constraints: [
    {
      id: "pwd-mismatch",
      validate: (draft): FieldHints => {
        if (draft.newPassword === draft.confirmPwd) {
          return {};
        }
        return {
          newPassword: [
            { severity: "error", message: t("feat.home.profile.feedback.pwdMismatch.desc"), source: "manual" },
          ],
        };
      },
    },
  ],
});

const personalTokens = computed(() => [profile.value?.username ?? "", profile.value?.displayName ?? ""]);

function openPwd() {
  pwdForm.reset();
  showPwd.value = true;
}

const pwdAction = useFormAction(pwdForm, {
  // The dialog renders no error tip: without this the old-password rejection would be silent.
  errorsToCaller: false,
  submit: async (payload: PasswordChangeForm): Promise<void> => AuthApi.changePassword({ body: payload }),
  build: (draft): PasswordChangeForm => ({
    oldPassword: draft.oldPassword,
    newPassword: draft.newPassword,
  }),
  onSuccess: () => {
    showPwd.value = false;
    message({ kind: "success", message: t("entity.account.feedback.passwordChanged.title") });
  },
});
// LcFormScope needs the model itself: a top-level ref would be unwrapped to the raw value.
const formHosts = {
  edit: { form: editForm },
  pwd: { form: pwdForm },
};

async function reloadProfile(): Promise<boolean> {
  const result = await reloadMutation.run();
  if (!result.ok && profile.value) {
    notify(result.error);
  }
  return result.ok;
}

const showAvatarDialog = ref(false);

// Must refetch after the optimistic local update: every avatar consumer reads the user store.
async function onAvatarApplied(version: number) {
  if (profile.value) {
    user.setProfile({ ...profile.value, avatarRevision: version });
  }
  await reloadProfile();
}

async function onAvatarRemoved() {
  if (profile.value) {
    user.setProfile({ ...profile.value, avatarRevision: 0 });
  }
  await reloadProfile();
}
</script>

<template>
  <section class="libci-page libci-page--flow profile libci-account-page libci-generic-settings">
    <PageHeader :desc="t('feat.home.profile.desc')" :title="t('feat.home.profile.title')" />

    <WidgetState
      v-if="!profile && reloadMutation.loading.value"
      :message="t('cmp.state.loading')"
      center
      kind="loading"
    />

    <WidgetState
      v-else-if="!profile"
      :error="reloadMutation.error.value"
      :kind="reloadMutation.error.value ? 'error' : 'empty'"
      :message="reloadMutation.error.value ? undefined : t('feat.home.profile.empty.noProfile')"
      :retry="reloadProfile"
      center
    />

    <template v-else>
      <section class="libci-form-section libci-form-section--row profile-overview">
        <div class="profile-overview__main">
          <AvatarView
            :id="profile.id"
            :name="profile?.displayName || profile?.username"
            :size="72"
            :version="profile?.avatarRevision"
            kind="account"
            round
          />
          <div class="profile-overview__meta">
            <h2 class="profile-overview__name">
              {{ profile?.displayName || profile?.username }}
            </h2>
            <div class="profile-overview__sub">
              {{ profile?.username }}
            </div>
          </div>
        </div>
        <div v-if="!editing" class="profile-overview__actions libci-actions">
          <ActionButton :icon="IconLucidePencil" tone="indigo" @click="startEdit">
            {{ t("feat.home.profile.editProfile") }}
          </ActionButton>
          <ActionButton :icon="IconLucideKeyRound" tone="indigo" @click="openPwd">
            {{ t("entity.account.action.changePassword.label") }}
          </ActionButton>
          <ActionButton :icon="IconLucideImage" tone="indigo" @click="showAvatarDialog = true">
            {{ t("cmp.avatar.action.change.label") }}
          </ActionButton>
        </div>
      </section>

      <template v-if="!editing">
        <section class="libci-form-section">
          <header class="libci-panel__section-title">
            <h3 class="libci-form-section__title">
              {{ t("feat.home.profile.group.account") }}
            </h3>
          </header>
          <NForm
            class="libci-form--label-left"
            label-align="left"
            label-placement="left"
            label-width="var(--form-label-width)"
          >
            <LcFormItem display>
              <template #label>
                <div class="libci-form-field-label">
                  <span>{{ t("base.props.username") }}</span>
                </div>
              </template>
              <CopyableText :value="profile.username" mono />
            </LcFormItem>
            <LcFormItem display>
              <template #label>
                <div class="libci-form-field-label">
                  <span>{{ t("entity.account.props.displayName.label") }}</span>
                </div>
              </template>
              {{ profile.displayName || "—" }}
            </LcFormItem>
            <LcFormItem display>
              <template #label>
                <div class="libci-form-field-label">
                  <span>{{ t("base.props.status") }}</span>
                </div>
              </template>
              <EnumDisplay :options="ENUMS.accountStatus" :value="profile.status" size="small" />
            </LcFormItem>
          </NForm>
        </section>

        <ProfileMfaSection :profile="profile" @changed="reloadProfile" />

        <section class="libci-form-section">
          <header class="libci-panel__section-title">
            <h3 class="libci-form-section__title">
              {{ t("feat.home.profile.group.time") }}
            </h3>
          </header>
          <NForm
            class="libci-form--label-left"
            label-align="left"
            label-placement="left"
            label-width="var(--form-label-width)"
          >
            <LcFormItem display>
              <template #label>
                <div class="libci-form-field-label">
                  <span>{{ t("base.props.createdAt") }}</span>
                </div>
              </template>
              <RelativeTime :value="profile.createdAt" />
            </LcFormItem>
            <LcFormItem display>
              <template #label>
                <div class="libci-form-field-label">
                  <span>{{ t("base.props.updatedAt") }}</span>
                </div>
              </template>
              <RelativeTime :value="profile.updatedAt" />
            </LcFormItem>
          </NForm>
        </section>
      </template>

      <section v-else class="libci-form-section">
        <header class="libci-panel__section-title">
          <h3 class="libci-form-section__title">
            {{ t("feat.home.profile.editProfile") }}
          </h3>
        </header>
        <LcFormScope :form="formHosts.edit.form">
          <NForm
            class="libci-form--label-left"
            label-align="left"
            label-placement="left"
            label-width="var(--form-label-width)"
            @submit.prevent="editAction.submit"
          >
            <LcFormItem :required="editValidation.required.includes('displayName')" path="displayName">
              <template #label>
                <div class="libci-form-field-label">
                  <span>{{ t("entity.account.props.displayName.label") }}</span>
                </div>
              </template>
              <NInput
                v-model:value="editForm.displayName"
                :placeholder="t('entity.account.props.displayName.placeholder')"
                @keydown.esc="cancelEdit"
              />
            </LcFormItem>
            <div class="libci-form__actions">
              <ActionButton tone="neutral" @click="cancelEdit">
                {{ t("base.action.cancel.label") }}
              </ActionButton>
              <ActionButton
                :access-decision="() => editSaveDecision"
                :action="editAction.submit"
                :icon="IconLucideSave"
                size="medium"
                tone="brand"
              >
                {{ t("base.action.save.label") }}
              </ActionButton>
            </div>
          </NForm>
        </LcFormScope>
      </section>
    </template>

    <NModal
      v-model:show="showPwd"
      :title="t('entity.account.action.changePassword.title')"
      preset="card"
      style="width: var(--content-card)"
    >
      <LcFormScope :form="formHosts.pwd.form">
        <NForm autocomplete="off" label-placement="top" @submit.prevent="pwdAction.submit">
          <LcFormItem :label="t('entity.account.props.oldPassword.label')" path="oldPassword">
            <NInput
              v-model:value="pwdForm.oldPassword"
              :input-props="NO_AUTOFILL_PASSWORD_INPUT_PROPS"
              :placeholder="t('entity.account.props.oldPassword.placeholder')"
              :readonly="noAutofillReadonly"
              show-password-on="click"
              type="password"
              @focus="releaseAutofill"
            />
          </LcFormItem>
          <LcFormItem :label="t('entity.account.props.newPassword.label')" flex path="newPassword">
            <NInput
              v-model:value="pwdForm.newPassword"
              :input-props="NO_AUTOFILL_PASSWORD_INPUT_PROPS"
              :placeholder="t('entity.account.props.newPassword.placeholder')"
              :readonly="noAutofillReadonly"
              show-password-on="click"
              type="password"
              @focus="releaseAutofill"
            />
            <PasswordStrength :password="pwdForm.newPassword" :personal="personalTokens" />
          </LcFormItem>
          <LcFormItem :label="t('entity.account.props.confirmPassword.label')">
            <NInput
              v-model:value="pwdForm.confirmPwd"
              :input-props="NO_AUTOFILL_PASSWORD_INPUT_PROPS"
              :placeholder="t('entity.account.props.confirmPassword.placeholder')"
              :readonly="noAutofillReadonly"
              show-password-on="click"
              type="password"
              @focus="releaseAutofill"
            />
          </LcFormItem>
          <div class="libci-form__actions libci-form__actions--dialog">
            <ActionButton
              :action="pwdAction.submit"
              :disabled="!pwdForm.oldPassword || !pwdForm.newPassword || !pwdForm.confirmPwd"
              :disabled-tooltip="t('feat.home.profile.status.pwdDisabled.tooltip')"
              :icon="IconLucideCheck"
              size="medium"
              tone="brand"
            >
              {{ t("entity.account.action.changePassword.confirm") }}
            </ActionButton>
          </div>
        </NForm>
      </LcFormScope>
    </NModal>

    <AvatarEditDrawer
      :id="profile?.id ?? 0"
      v-model:show="showAvatarDialog"
      :name="profile?.displayName || profile?.username"
      :version="profile?.avatarRevision"
      kind="account"
      @applied="onAvatarApplied"
      @removed="onAvatarRemoved"
    />
  </section>
</template>

<style scoped>
.libci-form-section--row {
  align-items: center;
  flex-direction: row;
  gap: var(--space-md);
  justify-content: space-between;
}

.profile-overview__main {
  display: flex;
  align-items: center;
  gap: var(--space-md);
}

.profile-overview__meta {
  min-width: 0;
}

.profile-overview__name {
  color: var(--libci-color-text-primary);
  font-size: var(--text-lg);
  font-weight: 600;
  margin: 0;
}

.profile-overview__sub {
  margin-top: var(--space-2);
  font-size: var(--text-base);
  color: var(--libci-color-text-tertiary);
}

.profile-overview__actions {
  margin-top: 0;
  flex-shrink: 0;
}
</style>
