<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { Component, FunctionalComponent, VNode } from "vue";
import { computed, h, onUnmounted, ref, useAttrs, useSlots } from "vue";
import type { AccessDecision, AdminCode, MemberCode } from "@/domain/permission";

import type { ActionHandler, AppError } from "@/shared/contract";
import { NButton, NIcon, NTooltip } from "naive-ui";
import { useI18n } from "vue-i18n";
import IconLucideCheck from "~icons/lucide/check";
import { useFeedback } from "@/shared/composables/useFeedback";
import LcInlineError from "@/shared/components/ui/LcInlineError.vue";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";
import { normalizeError, withRetryAction } from "@/shared/http/error";
import { isActionFailure } from "@/shared/utils/actionResult";
import { STATUS_COLORS } from "@/shared/utils/statusColors";
import { readableFill, tagColors } from "@/shared/utils/tagColors";
import { useAccessStore } from "@/stores/access";

export type ActionTone =
  | "success" // Completion / social invite
  | "emerald" // Success / healthy / verified
  | "lime" // Enable / activate / start
  | "teal" // Run / debug / experimental
  | "info" // Information / view / details
  | "sky" // Launch / navigate / go
  | "brand" // Primary brand / primary action
  | "indigo" // Open / secondary navigation
  | "upgrade" // Upgrade / elevate / authorize
  | "purple" // Advanced / exclusive
  | "fuchsia" // Highlight / featured
  | "pink" // Like / favorite
  | "rose" // Follow / bookmark
  | "danger" // Danger / destructive / delete
  | "orange" // Speed up / advanced / promote
  | "warning" // Caution / risky promotion
  | "gold" // Honor / star / gold bookmark
  | "neutral" // Neutral / light secondary action
  | "graphite";

// Fragment root: attrs are not inherited automatically, hence inheritAttrs: false + manual forwarding.
defineOptions({ inheritAttrs: false });

const props = withDefaults(
  defineProps<{
    label?: string;
    type?: "default" | "primary" | "warning" | "error" | "success" | "info" | "tertiary";
    tone?: ActionTone;
    size?: "tiny" | "small" | "medium" | "large";
    icon?: Component;
    action?: ActionHandler;
    onClick?: () => void;
    confirm?: boolean;
    confirmTitle?: string;
    confirmText?: string;
    dashed?: boolean;
    can?: string | MemberCode | AdminCode | (MemberCode | AdminCode)[];
    canAny?: boolean;
    canMode?: "hide" | "tooltip";
    disabled?: boolean;
    disabledTooltip?: string;
    tooltip?: string;
    quiet?: boolean;
    accessDecision?: AccessDecision | (() => AccessDecision);
    ariaLabel?: string;
    block?: boolean;
    errorsToCaller?: boolean;
  }>(),
  {
    label: undefined,
    type: "default",
    tone: undefined,
    size: undefined,
    icon: undefined,
    action: undefined,
    onClick: undefined,
    confirm: false,
    confirmTitle: undefined,
    confirmText: undefined,
    dashed: false,
    can: undefined,
    canAny: false,
    canMode: "hide",
    disabled: false,
    disabledTooltip: undefined,
    tooltip: undefined,
    quiet: false,
    ariaLabel: undefined,
    block: false,
    errorsToCaller: true,
    accessDecision: undefined,
  },
);

const emit = defineEmits<{ (e: "done"): void }>();

const ACTION_TONES: Record<ActionTone, string> = {
  success: STATUS_COLORS.success,
  emerald: "#10b981",
  lime: "#84cc16",
  teal: "#14b8a6",
  info: STATUS_COLORS.info,
  sky: "#0ea5e9",
  brand: "#3b82f6",
  indigo: "#6366f1",
  upgrade: "#8b5cf6",
  purple: "#a855f7",
  fuchsia: "#d946ef",
  pink: "#ec4899",
  rose: "#f43f5e",
  danger: STATUS_COLORS.danger,
  orange: "#f97316",
  warning: STATUS_COLORS.warning,
  gold: "#eab308",
  neutral: STATUS_COLORS.neutral,
  graphite: "#475569",
};

const TONE_STYLES = Object.fromEntries(
  (Object.entries(ACTION_TONES) as Array<[ActionTone, string]>).map(([tone, fill]) => [
    tone,
    { ...readableFill(fill), quietDark: tagColors(fill, "dark").color },
  ]),
) as Record<ActionTone, ReturnType<typeof readableFill> & { quietDark: string }>;

const TONE_CONFIRM_TYPE: Record<ActionTone, "error" | "warning" | "primary" | "success" | "info" | "default"> = {
  success: "success",
  emerald: "success",
  lime: "success",
  teal: "success",
  info: "info",
  sky: "info",
  brand: "primary",
  indigo: "primary",
  upgrade: "primary",
  purple: "primary",
  fuchsia: "primary",
  pink: "primary",
  rose: "primary",
  danger: "error",
  orange: "warning",
  warning: "warning",
  gold: "warning",
  neutral: "default",
  graphite: "default",
};

const attrs = useAttrs();

const { t } = useI18n();

const slots = useSlots();

const canAllowed = computed(() => {
  if (props.can == null) {
    return true;
  }
  const codes = Array.isArray(props.can) ? props.can : [props.can];
  const check = (c: string) => useAccessStore().can(c);
  return props.canAny ? codes.some(check) : codes.every(check);
});

const decisionVal = computed<AccessDecision | undefined>(() =>
  typeof props.accessDecision === "function" ? props.accessDecision() : props.accessDecision,
);
const usingDecision = computed(() => decisionVal.value !== undefined);

const isDisabled = computed(() => {
  if (usingDecision.value) {
    // access-decision owns the permission verdict; `disabled` is the caller's own state and must stay orthogonal, or it fails silently.
    return typeof decisionVal.value === "string" || props.disabled;
  }
  return props.disabled || !canAllowed.value;
});

const shouldHide = computed(() => {
  if (usingDecision.value) {
    return decisionVal.value === false;
  }
  return !canAllowed.value && props.canMode === "hide" && !props.disabled;
});
const resolvedDisabledTooltip = computed(() => {
  if (usingDecision.value) {
    const v = decisionVal.value as boolean | string;
    const denied = typeof v === "string" ? v : undefined;
    return denied ?? (props.disabled ? props.disabledTooltip : undefined);
  }
  return props.disabledTooltip ?? (isDisabled.value && !canAllowed.value ? t("base.status.noPermission") : undefined);
});

const fallbackAria = computed(() => props.ariaLabel ?? props.tooltip ?? props.confirmTitle);

const hasAsync = !!props.action;

const loading = ref(false);
const justSucceeded = ref(false);
let successTimer: number | undefined;

function flashSuccess() {
  justSucceeded.value = true;
  if (successTimer) {
    window.clearTimeout(successTimer);
  }
  successTimer = window.setTimeout(() => {
    justSucceeded.value = false;
  }, 1200);
}

onUnmounted(() => {
  if (successTimer) {
    window.clearTimeout(successTimer);
  }
});
const error = ref<AppError | undefined>(undefined);

async function executeAction(): Promise<boolean> {
  try {
    const result = await props.action?.();
    return !isActionFailure(result);
  } catch (e) {
    const presentable = withRetryAction(normalizeError(e), () => void onAsyncClick());
    if (props.errorsToCaller) {
      error.value = presentable;
    } else {
      useFeedback().notify(presentable);
    }
    return false;
  }
}

async function onAsyncClick() {
  if (!props.action) {
    return;
  }
  // One action per click: `loading` only renders state, so a second click would start a parallel run.
  if (loading.value) {
    return;
  }
  loading.value = true;
  error.value = undefined;
  const ok = await executeAction();
  loading.value = false;
  if (!ok) {
    return;
  }
  flashSuccess();
  emit("done");
}

function renderLabel(): unknown {
  return slots.default?.() ?? props.label;
}

/**
 * The icon slot is owned by the component: `icon` prop or `#icon` slot both land here, and loading / success states
 * replace them (Naive would swap the slot for its own circular spinner instead).
 */
function renderIcon(spinning: boolean): VNode {
  if (spinning) {
    return h(NIcon, { size: 16 }, { default: () => h(LoadingDotsFade) });
  }
  if (justSucceeded.value) {
    return h(NIcon, { size: 16, class: "libci-action-btn__check" }, { default: () => h(IconLucideCheck) });
  }
  return h(NIcon, { size: 16 }, { default: () => slots.icon?.() ?? h(props.icon as Component) });
}

function buildButton(opts: { onClick: () => void; loading?: boolean }): VNode {
  const spinning = opts.loading ?? false;
  const useIcon = !!props.icon || !!slots.icon;
  const useLabel = !!(props.label || slots.default);
  // A labeled button keeps its own text; only icon-only tone buttons may go ghost, where the icon carries the meaning.
  const ghost = props.quiet || !useLabel;
  const classes = ["libci-action-btn"];
  if (props.quiet) {
    classes.push("libci-action-btn--quiet");
  }
  if (props.tone && ghost) {
    classes.push("libci-action-btn--toned");
  }
  if (justSucceeded.value) {
    classes.push("libci-action-btn--ok");
  }
  const btnProps: Record<string, unknown> = {
    class: classes,
    size: props.size,
    type: props.type,
    block: props.block,
    dashed: props.dashed,
    disabled: isDisabled.value || spinning,
    onClick: (e: MouseEvent) => {
      e.stopPropagation();
      opts.onClick();
    },
  };
  if (spinning) {
    btnProps["aria-busy"] = true;
  }
  if (props.tone) {
    const style = TONE_STYLES[props.tone];
    if (ghost) {
      btnProps.type = "tertiary";
      btnProps.style = {
        "--libci-action-quiet-color": style.fill,
        "--libci-action-quiet-color-dark": style.quietDark,
      };
    } else {
      btnProps.type = "default";
      btnProps.color = style.fill;
      btnProps.textColor = style.text;
      btnProps.style = {
        "--n-border": "1px solid transparent",
        "--n-border-hover": "1px solid transparent",
        "--n-border-pressed": "1px solid transparent",
        "--n-border-focus": "1px solid transparent",
        "--libci-action-quiet-color": style.fill,
      };
    }
  }
  if (useIcon && !useLabel) {
    btnProps["aria-label"] = fallbackAria.value;
  }
  // Must forward undeclared NButton props: on the fragment root they trigger "Extraneous non-props attributes".
  const merged: Record<string, unknown> = { ...attrs, ...btnProps };
  const extraClass = (attrs as Record<string, unknown>).class;
  if (extraClass != null && btnProps.class != null) {
    merged.class = [extraClass, btnProps.class];
  }
  return h(NButton, merged, {
    default: useLabel ? () => renderLabel() : undefined,
    icon: useIcon || spinning ? () => renderIcon(spinning) : undefined,
  });
}

const bubbleConfirm = computed(() => props.confirm === true && !!props.action);
const tip = computed(() => (isDisabled.value ? resolvedDisabledTooltip.value : undefined) ?? props.tooltip);

const Btn: FunctionalComponent<{ loading?: boolean; onClick?: () => void }> = _p =>
  buildButton({
    onClick: _p.onClick ?? (() => {}),
    loading: _p.loading,
  });

const AsyncBtn: FunctionalComponent = () => {
  const err = error.value;
  return h("span", { class: "libci-async-btn" }, [
    buildButton({ onClick: onAsyncClick, loading: loading.value }),
    err ? h(LcInlineError, { error: err, retry: () => void onAsyncClick() }) : null,
  ]);
};

const ConfirmBtn: FunctionalComponent = () => {
  // bubbleConfirm guarantees action in the confirm branch; TS does not narrow inside closures, so fall back.
  const confirmAction = props.action ?? (() => Promise.resolve());
  return h(
    PopConfirm,
    {
      type: props.tone ? TONE_CONFIRM_TYPE[props.tone] : props.type,
      title: props.confirmTitle,
      positiveText: props.confirmText,
      action: confirmAction,
      disabled: isDisabled.value,
      disabledTooltip: resolvedDisabledTooltip.value,
      tooltip: tip.value,
    },
    { trigger: () => h(Btn) },
  );
};

type RenderMode = "confirm" | "async" | "sync";
const renderMode = computed<RenderMode>(() => {
  if (bubbleConfirm.value) {
    return "confirm";
  }
  if (hasAsync) {
    return "async";
  }
  return "sync";
});
</script>

<template>
  <template v-if="!shouldHide">
    <ConfirmBtn v-if="renderMode === 'confirm'" />

    <NTooltip v-else-if="renderMode === 'async' && tip" trigger="hover">
      <template #trigger>
        <AsyncBtn />
      </template>
      {{ tip }}
    </NTooltip>

    <AsyncBtn v-else-if="renderMode === 'async'" />

    <NTooltip v-else-if="tip" trigger="hover">
      <template #trigger>
        <Btn :on-click="() => props.onClick?.()" />
      </template>
      {{ tip }}
    </NTooltip>

    <Btn v-else :on-click="() => props.onClick?.()" />
  </template>
</template>

<style scoped>
.libci-async-btn {
  display: inline-flex;
  flex-direction: column;
  gap: var(--space-xs);
}

.libci-action-btn__check {
  color: var(--libci-color-success);
  animation: libci-status-pop 0.35s cubic-bezier(0.34, 1.56, 0.64, 1);
}

.libci-action-btn--ok {
  animation: libci-status-pop 0.35s cubic-bezier(0.34, 1.56, 0.64, 1);
}
</style>

<style>
/* NButton wraps the label in __content; its icon is a sibling, so align the label box explicitly. */
.libci-action-btn > .n-button__content {
  align-items: center;
  display: flex;
}

/* Quiet tone buttons carry meaning in the icon instead of a solid fill, so dense rows stay calm. */
.libci-action-btn--quiet.n-button,
.libci-actions--compact .libci-action-btn--toned.n-button,
.libci-actions--quiet .libci-action-btn--toned.n-button {
  background: transparent;
  box-shadow: none;

  --n-color: transparent;
  --n-color-hover: transparent;
  --n-color-pressed: transparent;
  --n-color-focus: transparent;
  --n-border: transparent;
  --n-border-hover: transparent;
  --n-border-pressed: transparent;
  --n-border-focus: transparent;
}

.libci-action-btn--quiet.n-button > .n-button__icon,
.libci-actions--compact .libci-action-btn--toned.n-button > .n-button__icon,
.libci-actions--quiet .libci-action-btn--toned.n-button > .n-button__icon {
  color: var(--libci-action-quiet-color);
}

[data-theme="dark"] .libci-action-btn--quiet.n-button > .n-button__icon,
[data-theme="dark"] .libci-actions--compact .libci-action-btn--toned.n-button > .n-button__icon,
[data-theme="dark"] .libci-actions--quiet .libci-action-btn--toned.n-button > .n-button__icon {
  color: var(--libci-action-quiet-color-dark);
}

.libci-action-btn--quiet.n-button:not(.n-button--disabled):hover,
.libci-actions--compact .libci-action-btn--toned.n-button:not(.n-button--disabled):hover,
.libci-actions--quiet .libci-action-btn--toned.n-button:not(.n-button--disabled):hover {
  background: color-mix(in srgb, var(--libci-action-quiet-color) 12%, transparent);

  --n-color-hover: color-mix(in srgb, var(--libci-action-quiet-color) 12%, transparent);
}

.libci-action-btn--quiet.n-button:focus-visible,
.libci-actions--compact .libci-action-btn--toned.n-button:focus-visible,
.libci-actions--quiet .libci-action-btn--toned.n-button:focus-visible {
  box-shadow:
    0 0 0 2px var(--libci-color-surface-bg),
    0 0 0 4px var(--libci-color-focus-ring);
  outline: none;
}
</style>
