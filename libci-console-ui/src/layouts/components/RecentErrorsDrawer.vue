<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { NDrawer } from "naive-ui";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideX from "~icons/lucide/x";
import { resolveErrorMessage } from "@/shared/i18n/errors";
import { ERROR_LOG_LIMIT, useErrorLogStore } from "@/stores/errorLog";

const { t } = useI18n();

const errorLog = useErrorLogStore();

const show = defineModel<boolean>("show", { required: true });

const isEmpty = computed(() => errorLog.items.length === 0);

function clear() {
  errorLog.clear();
}
</script>

<template>
  <NDrawer v-model:show="show" :width="400" class="libci-recent-errors-drawer-host" placement="right">
    <div class="libci-recent-errors-drawer">
      <div class="libci-recent-errors-drawer__head">
        <span class="libci-recent-errors-drawer__heading">
          <span class="libci-recent-errors-drawer__title">{{ t("cmp.recentErrors.title") }}</span>
          <span class="libci-recent-errors-drawer__count">{{ errorLog.items.length }} / {{ ERROR_LOG_LIMIT }}</span>
        </span>
        <NButton
          :aria-label="t('base.action.close.tooltip')"
          class="libci-icon-button libci-recent-errors-drawer__close"
          quaternary
          @click="show = false"
        >
          <IconLucideX :size="16" />
        </NButton>
      </div>
      <div class="libci-recent-errors-drawer__toolbar">
        <span class="libci-recent-errors-drawer__hint">
          {{ t("cmp.recentErrors.hint", { n: ERROR_LOG_LIMIT }) }}
        </span>
        <NButton :disabled="isEmpty" size="tiny" text type="primary" @click="clear">
          {{ t("cmp.recentErrors.action.clear.label") }}
        </NButton>
      </div>

      <WidgetState
        v-if="isEmpty"
        :message="t('cmp.recentErrors.empty')"
        center
        class="libci-recent-errors-drawer__empty"
        kind="empty"
      />
      <div v-else class="libci-recent-errors-drawer__list">
        <div
          v-for="item in errorLog.items"
          :key="item.id"
          :class="`libci-recent-errors-drawer__row--${item.kind}`"
          class="libci-recent-errors-drawer__row"
        >
          <NButton
            :aria-label="t('base.action.remove.label')"
            class="libci-icon-button libci-recent-errors-drawer__dismiss"
            quaternary
            @click="errorLog.dismiss(item.id)"
          >
            <IconLucideX :size="14" />
          </NButton>
          <div class="libci-recent-errors-drawer__main">
            <div class="libci-recent-errors-drawer__line">
              <span class="libci-recent-errors-drawer__msg">{{ resolveErrorMessage(item.code, item.message) }}</span>
              <span class="libci-recent-errors-drawer__time"><RelativeTime :value="item.at" /></span>
            </div>
            <div class="libci-recent-errors-drawer__row-meta">
              <span class="libci-recent-errors-drawer__code">{{ item.code }}</span>
              <span v-if="item.requestId" class="libci-recent-errors-drawer__rid">
                <span class="libci-recent-errors-drawer__rid-label">{{ t("cmp.recentErrors.requestId") }}</span>
                <CopyableText :value="item.requestId" mono />
              </span>
            </div>
          </div>
        </div>
      </div>
    </div>
  </NDrawer>
</template>

<!-- NDrawer content is teleported to body, so scoped styles do not apply: these styles must stay global -->
<style>
.libci-recent-errors-drawer {
  display: flex;
  flex-direction: column;
  box-sizing: border-box;
  height: 100%;
  background: var(--libci-color-surface-bg);
}

.libci-recent-errors-drawer__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-sm);
  padding: var(--space-lg);
  border-bottom: 1px solid var(--libci-color-border);
}

.libci-recent-errors-drawer__heading {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  min-width: 0;
}

.libci-recent-errors-drawer__title {
  font-size: var(--text-15);
  font-weight: 600;
  color: var(--libci-color-text-primary);
}

.libci-recent-errors-drawer__count {
  padding: 0 var(--space-sm);
  border-radius: var(--radius-pill);
  background: var(--libci-color-surface-muted);
  color: var(--libci-color-text-tertiary);
  font-family: var(--font-mono);
  font-size: var(--text-xs);
  line-height: 18px;
  white-space: nowrap;
}

.libci-recent-errors-drawer__close.n-button {
  height: 28px;
  width: 28px;
}

.libci-recent-errors-drawer__toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-sm);
  padding: var(--space-md) var(--space-lg);
  border-bottom: 1px solid var(--libci-color-border);
}

.libci-recent-errors-drawer__hint {
  flex: 1;
  font-size: var(--text-sm);
  line-height: 18px;
  color: var(--libci-color-text-tertiary);
}

.libci-recent-errors-drawer__empty {
  flex: 1;
}

.libci-recent-errors-drawer__list {
  flex: 1;
  overflow-y: auto;
  padding-bottom: var(--space-sm);
}

.libci-recent-errors-drawer__row {
  position: relative;
  display: flex;
  align-items: center;
  padding: var(--space-md) var(--space-lg) var(--space-md) calc(var(--space-lg) + 4px);
  transition: background var(--transition-fast);
}

.libci-recent-errors-drawer__row:not(:last-child) {
  border-bottom: 1px solid var(--libci-color-border);
}

.libci-recent-errors-drawer__row:hover {
  background: var(--libci-color-bg-hover);
}

.libci-recent-errors-drawer__row::before {
  position: absolute;
  top: var(--space-sm);
  bottom: var(--space-sm);
  left: 0;
  width: 3px;
  border-radius: var(--radius-pill);
  content: "";
}

.libci-recent-errors-drawer__row--error::before {
  background: linear-gradient(180deg, var(--libci-color-danger), var(--libci-color-danger-hover));
}

.libci-recent-errors-drawer__row--warning::before {
  background: linear-gradient(180deg, var(--libci-color-warning), var(--libci-color-warning-hover));
}

.libci-recent-errors-drawer__dismiss.n-button {
  position: absolute;
  top: var(--space-md);
  right: var(--space-md);
  width: 22px;
  height: 22px;
  opacity: 0;
  transition: opacity var(--transition-fast) var(--ease-standard);
}

.libci-recent-errors-drawer__row:hover .libci-recent-errors-drawer__dismiss,
.libci-recent-errors-drawer__dismiss:focus-visible {
  opacity: 1;
}

.libci-recent-errors-drawer__main {
  flex: 1;
  min-width: 0;
}

.libci-recent-errors-drawer__line {
  display: flex;
  align-items: baseline;
  gap: var(--space-sm);
  padding-right: 28px;
}

.libci-recent-errors-drawer__row-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--space-sm);
  margin-top: var(--space-xs);
  min-width: 0;
}

.libci-recent-errors-drawer__msg {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  font-size: var(--text-base);
  line-height: 20px;
  color: var(--libci-color-text-primary);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.libci-recent-errors-drawer__time {
  flex-shrink: 0;
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
}

.libci-recent-errors-drawer__code {
  padding: 0 var(--space-6);
  font-family: var(--font-mono);
  font-size: var(--text-xs);
  line-height: 18px;
  color: var(--libci-color-text-secondary);
  background: var(--libci-color-surface-muted);
  border-radius: var(--radius-pill);
}

.libci-recent-errors-drawer__rid {
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
  min-width: 0;
}

.libci-recent-errors-drawer__rid-label {
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
}

.libci-recent-errors-drawer__rid .libci-copyable {
  max-width: 220px;
  font-size: var(--text-sm);
}
</style>
