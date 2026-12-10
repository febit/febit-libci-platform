<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { InputInst } from "naive-ui";
import { computed, onMounted, provide, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { useLogin } from "@/composables";
import { isDev } from "@/config/env";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";
import LocaleSwitch from "@/shared/components/ui/LocaleSwitch.vue";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { useThemeMode } from "@/shared/composables/useThemeMode";
import LcFormErrorTip from "@/shared/form/LcFormErrorTip.vue";
import LcFormItem from "@/shared/form/LcFormItem.vue";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { logger } from "@/shared/utils/logger";
import { resolveInAppPath } from "@/shared/utils/navigation";
import { usePreferencesStore } from "@/stores/preferences";
import { loginSchema } from "@/validation";
import LoginMfaStep from "@/views/auth/components/LoginMfaStep.vue";

interface LoginForm {
  username: string;
  password: string;
  remember: boolean;
}

// NInput forwards input-props to the native input: password managers need the autofill hints.
const USERNAME_INPUT_PROPS = { autocomplete: "username", name: "username" };
const PASSWORD_INPUT_PROPS = { autocomplete: "current-password", name: "password" };
const FLOW_PATHS = [
  "M8 34 H136 L164 62 H286 L314 34 H412",
  "M8 76 H80 L108 48 H214 L242 76 H412",
  "M8 118 H154 L182 90 H316 L344 118 H412",
] as const;
const FLOW_NODES = [
  { x: 164, y: 62, r: 4, live: false },
  { x: 108, y: 48, r: 4, live: false },
  { x: 182, y: 90, r: 4, live: true },
  { x: 314, y: 34, r: 3, live: false },
  { x: 242, y: 76, r: 3, live: false },
  { x: 344, y: 118, r: 3, live: false },
] as const;

const router = useRouter();
const route = useRoute();
const { t } = useI18n();
usePageTitle(() => t("base.action.login.label"));
const preferences = usePreferencesStore();
const themeMode = useThemeMode();
const { state, mfaChallenge, login, loginMfa, cancelMfa, quickLogin } = useLogin({ errorsToCaller: true });

const form = useFormModel<LoginForm>({
  defaultValues: () => ({ username: "", password: "", remember: true }),
  schema: loginSchema,
});
const { validation: formValidation } = form;
provide(LC_FORM_MODEL_KEY, form);

const quickUsername = ref("admin");
const usernameRef = ref<InputInst | null>(null);
const flowEngaged = ref(false);

const loading = computed(() => state.value.kind === "loading");
const loginError = computed(() => (state.value.kind === "error" ? state.value.error : null));
const subtitle = computed(() =>
  mfaChallenge.value ? t("feat.auth.mfa.subtitle", { name: mfaChallenge.value.displayName }) : t("feat.auth.subtitle"),
);
const showQuickLogin = computed(() => isDev && !mfaChallenge.value);

const isDark = computed(() => themeMode.value === "dark");
const themeLabel = computed(() =>
  t(isDark.value ? "cmp.topbar.action.theme.light.label" : "cmp.topbar.action.theme.dark.label"),
);

onMounted(() => usernameRef.value?.focus());

function toggleTheme() {
  preferences.setTheme(isDark.value ? "light" : "dark");
}

function engageFlow() {
  flowEngaged.value = true;
}

async function runSignIn(pending: Promise<void>): Promise<void> {
  await pending;
  if (state.value.kind !== "success") {
    return;
  }
  const target = resolveInAppPath(route.query.redirect) ?? "/";
  logger.debug("auth", "Signed in, leaving the login page", { target });
  await router.replace(target);
}

async function onSubmit() {
  if (!formValidation.validate()) {
    return;
  }
  await runSignIn(login(form.value.username, form.value.password, form.value.remember));
}

async function onQuickLogin() {
  if (!quickUsername.value) {
    return;
  }
  await runSignIn(quickLogin(quickUsername.value, true, form.value.remember));
}

async function onMfaSubmit(code: string) {
  await runSignIn(loginMfa(code));
}
</script>

<template>
  <main class="libci-login libci-auth-shell">
    <div aria-hidden="true" class="libci-login__backdrop"></div>

    <div class="libci-login__prefs">
      <LocaleSwitch button-class="libci-icon-button" placement="bottom-end" />
      <NButton :aria-label="themeLabel" :title="themeLabel" class="libci-icon-button" quaternary @click="toggleTheme">
        <NIcon :size="18">
          <IconLucideMoon v-if="isDark" />
          <IconLucideSun v-else />
        </NIcon>
      </NButton>
    </div>

    <div :class="{ 'is-engaged': flowEngaged, 'libci-login__frame--dev': showQuickLogin }" class="libci-login__frame">
      <section class="libci-login__showcase">
        <div class="libci-login__brand">
          <span class="libci-login__logo-frame">
            <img alt="LibCI" class="libci-login__logo" src="/logo.svg" />
          </span>
          <p class="libci-login__tagline">
            {{ t("feat.auth.brandSub") }}
          </p>
        </div>

        <div aria-hidden="true" class="libci-login__flow">
          <svg fill="none" viewBox="0 0 420 150">
            <path v-for="d in FLOW_PATHS" :key="`rail-${d}`" :d="d" class="libci-login__flow-rail" />
            <path
              v-for="(d, i) in FLOW_PATHS"
              :key="`signal-${d}`"
              :class="i ? `libci-login__flow-signal--${i + 1}` : undefined"
              :d="d"
              class="libci-login__flow-signal"
              pathLength="100"
            />
            <circle
              v-for="node in FLOW_NODES"
              :key="`${node.x}-${node.y}`"
              :class="{ 'is-live': node.live }"
              :cx="node.x"
              :cy="node.y"
              :r="node.r"
            />
          </svg>
        </div>

        <span aria-hidden="true" class="libci-login__watermark">LibCI</span>
      </section>

      <NCard :bordered="false" class="libci-login__card">
        <template #header>
          <h1 class="libci-login__title">
            {{ t("base.action.login.label") }}
          </h1>
          <p class="libci-login__subtitle">
            {{ subtitle }}
          </p>
        </template>

        <NForm v-if="!mfaChallenge" label-placement="top" @submit.prevent="onSubmit">
          <LcFormErrorTip v-if="loginError" :error="loginError" />
          <LcFormItem :label="t('base.props.username')" :show-feedback="true" path="username">
            <NInput
              ref="usernameRef"
              v-model:value="form.username"
              :input-props="USERNAME_INPUT_PROPS"
              :placeholder="t('feat.auth.props.username.placeholder')"
              data-test="login-username"
              size="large"
              @input="engageFlow"
            />
          </LcFormItem>
          <LcFormItem :label="t('feat.auth.props.password.label')" :show-feedback="true" path="password">
            <NInput
              v-model:value="form.password"
              :input-props="PASSWORD_INPUT_PROPS"
              :placeholder="t('feat.auth.props.password.placeholder')"
              data-test="login-password"
              show-password-on="click"
              size="large"
              type="password"
              @input="engageFlow"
            />
          </LcFormItem>
          <NCheckbox v-model:checked="form.remember" class="libci-login__remember" data-test="login-remember">
            {{ t("feat.auth.remember") }}
          </NCheckbox>
          <NButton
            :aria-busy="loading || undefined"
            attr-type="submit"
            block
            data-test="login-submit"
            size="large"
            type="primary"
          >
            <template v-if="loading" #icon>
              <LoadingDotsFade :size="18" />
            </template>
            {{ t("base.action.login.label") }}
          </NButton>
        </NForm>

        <LoginMfaStep v-else :error="loginError" :loading="loading" @back="cancelMfa" @submit="onMfaSubmit" />

        <section v-if="showQuickLogin" class="libci-login__dev">
          <div class="libci-login__dev-head">
            <span class="libci-login__dev-title">{{ t("feat.auth.devEnv") }}</span>
            <span class="libci-login__dev-hint">{{ t("feat.auth.devEnvHint") }}</span>
          </div>
          <NForm @submit.prevent="onQuickLogin">
            <div class="libci-login__dev-row">
              <NInput
                v-model:value="quickUsername"
                :placeholder="t('feat.auth.props.quickLogin.placeholder')"
                class="libci-login__dev-input"
                data-test="quick-login-username"
                @input="engageFlow"
              />
              <NButton
                :aria-busy="loading || undefined"
                :disabled="!quickUsername"
                attr-type="submit"
                data-test="quick-login-submit"
              >
                <template v-if="loading" #icon>
                  <LoadingDotsFade />
                </template>
                {{ t("feat.auth.props.quickLogin.label") }}
              </NButton>
            </div>
          </NForm>
        </section>
      </NCard>
    </div>
  </main>
</template>

<style scoped>
/* Brand surface whitelist: literal canvas ramps and local rise/signal keyframes are intentional here. */
.libci-login {
  --login-canvas:
    radial-gradient(
      880px 520px at 84% -12%,
      color-mix(in srgb, var(--libci-color-primary) 12%, transparent),
      transparent 68%
    ),
    radial-gradient(
      720px 480px at -10% 108%,
      color-mix(in srgb, var(--libci-color-info) 12%, transparent),
      transparent 66%
    ),
    linear-gradient(155deg, #f6f8fc, #e6ebf5 62%, #f4f7fc);
  --login-flow: rgb(47 106 240 / 38%);
  --login-frame-shadow: 0 28px 70px -34px rgb(30 41 75 / 45%), 0 0 0 6px rgb(255 255 255 / 45%);
  --login-grid: rgb(47 106 240 / 5%);
  --login-prefs-hover: color-mix(in srgb, var(--libci-color-primary) 10%, transparent);
  --login-prefs-pressed: color-mix(in srgb, var(--libci-color-primary) 16%, transparent);
  --login-showcase:
    radial-gradient(
      420px 320px at 110% 12%,
      color-mix(in srgb, var(--libci-color-info) 18%, transparent),
      transparent 72%
    ),
    linear-gradient(
      160deg,
      color-mix(in srgb, var(--libci-color-primary) 7%, var(--libci-color-surface-bg)),
      var(--libci-color-surface-muted)
    );
  --login-watermark: rgb(47 106 240 / 7%);

  position: relative;
  width: min(100%, 1000px);
}

.libci-login__backdrop {
  background: var(--login-canvas);
  inset: 0;
  position: fixed;
  z-index: 0;
}

/* The grid is fixed to the viewport because the 1280px canvas can scroll horizontally. */
.libci-login__backdrop::before {
  background-image:
    linear-gradient(var(--login-grid) 1px, transparent 1px),
    linear-gradient(90deg, var(--login-grid) 1px, transparent 1px);
  background-size: 56px 56px;
  content: "";
  inset: 0;
  mask-image: linear-gradient(180deg, transparent, #000 14%, #000 86%, transparent);
  position: absolute;
}

.libci-login__prefs {
  align-items: center;
  display: flex;
  gap: var(--space-2);
  position: fixed;
  right: var(--space-section);
  top: var(--space-section);
  z-index: 2;
}

/* .libci-icon-button owns the bare state; only the login corner's translucent hover differs. */
.libci-login__prefs :deep(.n-button) {
  --n-color-focus: var(--login-prefs-hover) !important;
  --n-color-hover: var(--login-prefs-hover) !important;
  --n-color-pressed: var(--login-prefs-pressed) !important;
  --n-text-color: var(--libci-color-text-primary) !important;
}

.libci-login__frame {
  animation: libci-status-fade-in 0.4s var(--ease-standard) both;
  background: var(--libci-color-surface-bg);
  border: 1px solid var(--libci-color-border);
  border-radius: 12px;
  box-shadow: var(--login-frame-shadow);
  display: grid;
  grid-template-columns: minmax(0, 1fr) var(--content-card);
  min-height: 480px;
  overflow: hidden;
  position: relative;
  width: 100%;
  z-index: 1;
}

.libci-login__frame--dev {
  min-height: 560px;
}

.libci-login__showcase {
  animation: libci-login-rise 0.55s var(--ease-standard) 80ms both;
  background: var(--login-showcase);
  border-right: 1px solid var(--libci-color-border);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  padding: 74px 40px 106px;
  position: relative;
}

.libci-login__frame--dev .libci-login__showcase {
  padding-bottom: 140px;
  padding-top: 115px;
}

.libci-login__logo-frame {
  align-items: center;
  background: var(--libci-color-surface-bg);
  border: 1px solid var(--libci-color-border);
  border-radius: 14px;
  box-shadow: var(--libci-color-shadow-md);
  display: inline-flex;
  height: 76px;
  justify-content: center;
  width: 76px;
}

.libci-login__logo {
  display: block;
  height: 52px;
  width: auto;
}

.libci-login__tagline {
  color: var(--libci-color-text-secondary);
  font-size: var(--text-lg);
  letter-spacing: 0.04em;
  margin: var(--space-20) 0 0;
}

/* The showcase's bottom padding reserves the watermark band; auto margin keeps the flow clear of it. */
.libci-login__flow {
  color: var(--login-flow);
  margin-top: auto;
  width: 100%;
}

.libci-login__flow svg {
  display: block;
  height: auto;
  width: 100%;
}

.libci-login__flow-rail {
  stroke: currentcolor;
  stroke-width: 1;
}

.libci-login__flow-signal {
  animation: libci-login-signal 4.8s linear infinite;
  opacity: 0.35;
  stroke: var(--libci-color-primary);
  stroke-dasharray: 8 120;
  stroke-dashoffset: 128;
  stroke-width: 1.5;
  transition: opacity var(--transition-base) var(--ease-standard);
}

.libci-login__flow-signal--2 {
  animation-delay: -1.6s;
}

.libci-login__flow-signal--3 {
  animation-delay: -3.2s;
}

.libci-login__flow:hover .libci-login__flow-signal,
.libci-login__frame.is-engaged .libci-login__flow-signal {
  animation-duration: 2.4s;
  opacity: 1;
}

.libci-login__flow circle {
  fill: var(--libci-color-surface-bg);
  stroke: currentcolor;
  stroke-width: 1.5;
  transform-box: fill-box;
  transform-origin: center;
  transition:
    fill var(--transition-base) var(--ease-standard),
    stroke var(--transition-base) var(--ease-standard),
    transform var(--transition-base) var(--ease-standard);
}

.libci-login__flow circle:hover {
  fill: var(--libci-color-primary);
  stroke: var(--libci-color-primary);
  transform: scale(1.5);
}

.libci-login__flow .is-live {
  animation: libci-status-breathe 2.4s ease-in-out infinite;
  fill: var(--libci-color-primary);
  stroke: var(--libci-color-primary);
}

.libci-login__watermark {
  bottom: 12px;
  color: var(--login-watermark);
  font-family: "Helvetica Neue", "PingFang SC", "Microsoft YaHei", var(--font-sans);
  font-size: 104px;
  font-weight: 600;
  letter-spacing: -0.05em;
  line-height: 1;
  position: absolute;
  right: 28px;
  user-select: none;
}

.libci-login__card {
  --n-border-radius: 0;
  --n-padding-bottom: 40px;
  --n-padding-left: 40px;
  --n-padding-top: 40px;

  animation: libci-login-rise 0.55s var(--ease-standard) 160ms both;
  border: 0;
  box-shadow: none;
  display: flex;
  flex-direction: column;
  min-height: 100%;
}

.libci-login__card::before {
  background: var(--libci-color-primary);
  content: "";
  height: 2px;
  left: 40px;
  position: absolute;
  top: 0;
  width: 56px;
}

.libci-login__card :deep(.n-card-header) {
  margin-top: auto;
  padding-bottom: var(--space-lg);
}

.libci-login__card :deep(.n-card-content) {
  flex: 0 0 auto;
  margin-bottom: auto;
}

.libci-login__card :deep(.n-form-item) {
  margin-bottom: var(--space-md);
}

.libci-login__card :deep(.n-form-item-feedback-wrapper) {
  min-height: 0;
}

.libci-login__title {
  color: var(--libci-color-text-primary);
  font-size: var(--text-26);
  font-weight: 600;
  letter-spacing: -0.02em;
  line-height: 1.25;
  margin: 0;
}

.libci-login__subtitle {
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-base);
  font-weight: 400;
  margin: var(--space-2) 0 0;
}

.libci-login__remember {
  margin-bottom: var(--space-lg);
}

.libci-login__dev {
  border-top: 1px solid var(--libci-color-border);
  margin-top: var(--space-md);
  padding-top: var(--space-md);
  width: 100%;
}

.libci-login__dev-head {
  align-items: baseline;
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-6);
  margin-bottom: var(--space-xs);
}

.libci-login__dev-title {
  color: var(--libci-color-text-secondary);
  font-size: var(--text-sm);
  font-weight: 600;
}

.libci-login__dev-hint {
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-xs);
}

.libci-login__dev-row {
  align-items: center;
  display: flex;
  gap: var(--space-sm);
}

.libci-login__dev-input {
  flex: 1;
  min-width: 0;
}

@keyframes libci-login-rise {
  from {
    opacity: 0;
    transform: translateY(14px);
  }

  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@keyframes libci-login-signal {
  to {
    stroke-dashoffset: -8;
  }
}
</style>

<style>
/* Dark counterpart of the brand-surface whitelist above. */
[data-theme="dark"] .libci-login {
  --login-canvas:
    radial-gradient(880px 520px at 84% -12%, rgb(47 106 240 / 18%), transparent 68%),
    radial-gradient(720px 480px at -10% 108%, rgb(6 182 212 / 14%), transparent 66%),
    linear-gradient(155deg, #171d29, #0f131c 62%, #161c28);
  --login-flow: rgb(131 173 248 / 48%);
  --login-frame-shadow: 0 28px 70px -34px rgb(0 0 0 / 70%), 0 0 0 6px rgb(255 255 255 / 3%);
  --login-grid: rgb(148 180 255 / 6%);
  --login-prefs-hover: rgb(255 255 255 / 10%);
  --login-prefs-pressed: rgb(255 255 255 / 16%);
  --login-showcase:
    radial-gradient(420px 320px at 110% 12%, rgb(34 211 238 / 12%), transparent 72%),
    linear-gradient(160deg, #222c3d, #131923);
  --login-watermark: rgb(131 173 248 / 10%);
}
</style>
