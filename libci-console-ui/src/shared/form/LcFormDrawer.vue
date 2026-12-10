<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script generic="T = Record<string, unknown>" lang="ts" setup>
import type { FormModel } from "@/shared/form/useFormModel";
import { LC_FORM_HIGHLIGHT_CHANGED_KEY } from "@/shared/form/useFormModel";
import type { AppError } from "@/shared/contract";
import { NDrawer, NDrawerContent } from "naive-ui";
import { computed, provide, watch } from "vue";

const props = withDefaults(
  defineProps<{
    title?: string;
    width?: number;
    guardClose?: boolean;
    closable?: boolean;
    nativeScrollbar?: boolean;
    bodyContentClass?: string;
    /** One short, actionable footer note: why the primary action is blocked, or what is selected. */
    hint?: string;
    error?: AppError;
    form?: FormModel<T>;
    /** `isStale()` turns true once a newer open (or a close) superseded this load; async loads must check it before writing. */
    load?: (ctx: { isStale: () => boolean }) => void | Promise<void>;
  }>(),
  {
    title: "",
    width: 520,
    closable: true,
    guardClose: false,
    nativeScrollbar: true,
    bodyContentClass: "libci-drawer-body libci-status-fade-in",
    hint: undefined,
    error: undefined,
  },
);

const emit = defineEmits<{
  (e: "close"): void;
  (e: "close-guard", done: (allow: boolean) => void): void;
}>();

const show = defineModel<boolean>("show", { required: true });

provide(LC_FORM_HIGHLIGHT_CHANGED_KEY, true);

const hasTitle = computed(() => (props.title ?? "").length > 0);

// Opening while the previous load is still in flight must not let the older response win: queue the loads and
// skip the ones that a newer open already superseded.
let loadQueue: Promise<void> = Promise.resolve();
let loadToken = 0;

watch(show, shown => {
  if (!shown) {
    // Closing invalidates queued loads: running them after the user left would write into a closed drawer.
    loadToken++;
    return;
  }
  const token = ++loadToken;
  loadQueue = loadQueue
    .catch(() => undefined)
    .then(async () => {
      if (token !== loadToken) {
        return;
      }
      await props.load?.({ isStale: () => token !== loadToken });
    });
});

function requestClose() {
  if (!props.guardClose) {
    show.value = false;
    emit("close");
    return;
  }
  emit("close-guard", (allow: boolean) => {
    if (allow) {
      show.value = false;
      emit("close");
    }
  });
}

function onUpdateShow(next: boolean) {
  if (next) {
    show.value = true;
    return;
  }
  requestClose();
}
</script>

<template>
  <NDrawer :default-width="width" :show="show" placement="right" resizable @update:show="onUpdateShow">
    <NDrawerContent
      :body-content-class="bodyContentClass"
      :closable="closable"
      :native-scrollbar="nativeScrollbar"
      :title="hasTitle ? title : undefined"
    >
      <template v-if="$slots.header" #header>
        <slot name="header" />
      </template>
      <LcFormDraftRestoreBar v-if="form?.draft" :api="form.draft" />
      <slot />
      <template v-if="$slots.footer || hint || error" #footer>
        <div class="libci-drawer-footer-wrap">
          <LcFormErrorTip v-if="error" :error="error" />
          <div class="libci-drawer-footer-row">
            <div v-if="hint" class="libci-drawer-footer-hint" role="status">
              {{ hint }}
            </div>
            <div class="libci-drawer-footer-actions">
              <slot name="footer" />
            </div>
          </div>
        </div>
      </template>
    </NDrawerContent>
  </NDrawer>
</template>

<style scoped>
/* The error tip's root is a child component root and carries this scope id, hence no `:deep`. */
.libci-drawer-footer-wrap {
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
  width: 100%;
}

.libci-drawer-footer-wrap .libci-form-error-tip {
  margin-bottom: 0;
  width: 100%;
}

.libci-drawer-footer-row {
  align-items: center;
  display: flex;
  gap: var(--space-sm);
  width: 100%;
}

.libci-drawer-footer-hint {
  color: var(--libci-color-text-tertiary);
  flex: 1 1 auto;
  font-size: var(--text-sm);
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.libci-drawer-footer-actions {
  align-items: center;
  display: flex;
  gap: var(--space-sm);
  justify-content: flex-end;
  margin-left: auto;
}
</style>
