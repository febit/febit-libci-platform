<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
defineProps<{
  label: string;
  wide?: boolean;
}>();

defineEmits<{
  (e: "click", ev: MouseEvent): void;
}>();
</script>

<template>
  <NButton :class="['libci-cta-card', { 'libci-cta-card--wide': wide }]" quaternary @click="$emit('click', $event)">
    <span class="libci-cta-card__icon">
      <slot name="icon" />
    </span>
    <span class="libci-cta-card__text">
      <span class="libci-cta-card__text-inner">
        <span class="libci-cta-card__label">{{ label }}</span>
      </span>
    </span>
  </NButton>
</template>

<style scoped>
.libci-cta-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--space-xs);
  padding: var(--space-md);
  width: 100%;
  height: 100%;
  min-height: 132px;
  border: 1px dashed var(--libci-color-border-hover);
  border-radius: var(--radius-lg);
  background: transparent;
  color: var(--libci-color-text-secondary);
  font: inherit;
  text-align: center;
  cursor: pointer;
  transition:
    border-color var(--transition-base) var(--ease-standard),
    background-color var(--transition-base) var(--ease-standard),
    color var(--transition-base) var(--ease-standard);
}

/* NButton wraps the default slot in __content, so the layout must be set on that wrapper. */
.libci-cta-card :deep(.n-button__content) {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--space-xs);
  width: 100%;
  height: 100%;
}

.libci-cta-card:hover,
.libci-cta-card:focus-visible,
.n-popover-trigger:hover .libci-cta-card {
  border-color: var(--libci-color-primary);
  background: var(--libci-color-primary-alpha);
  color: var(--libci-color-primary);
}

.libci-cta-card__icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 52px;
  height: 52px;
  border-radius: 50%;
  background: transparent;
  color: color-mix(in srgb, var(--libci-color-text-tertiary) 70%, transparent);
  transform: translateY(0);
  transition:
    transform var(--transition-base) var(--ease-standard),
    background-color var(--transition-base) var(--ease-standard),
    color var(--transition-base) var(--ease-standard);
}

.libci-cta-card__icon svg {
  width: 26px;
  height: 26px;
}

/* The NPopover trigger must be covered too: hovering the wrapper must highlight as well. */
.libci-cta-card:hover .libci-cta-card__icon,
.libci-cta-card:focus-visible .libci-cta-card__icon,
.n-popover-trigger:hover .libci-cta-card__icon {
  width: 40px;
  height: 40px;
  transform: translateY(-4px);
  background: var(--libci-color-primary-soft);
  color: var(--libci-color-primary);
}

.libci-cta-card:hover .libci-cta-card__icon svg,
.libci-cta-card:focus-visible .libci-cta-card__icon svg,
.n-popover-trigger:hover .libci-cta-card__icon svg {
  width: 20px;
  height: 20px;
}

/* The 0fr->1fr row animates the height: the child needs min-height:0 to shrink. */
.libci-cta-card__text {
  display: grid;
  grid-template-rows: 0fr;
  opacity: 0;
  transform: translateY(4px);
  transition:
    grid-template-rows var(--transition-base) var(--ease-standard),
    opacity var(--transition-base) var(--ease-standard),
    transform var(--transition-base) var(--ease-standard);
}

.libci-cta-card__text-inner {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  min-height: 0;
  overflow: hidden;
}

.libci-cta-card:hover .libci-cta-card__text,
.libci-cta-card:focus-visible .libci-cta-card__text {
  grid-template-rows: 1fr;
  opacity: 1;
  transform: translateY(0);
}

.libci-cta-card__label {
  font-size: var(--text-15);
  font-weight: 600;
}

/* Touch devices have no hover: the label and lit icon must always show. */
@media (hover: none) {
  .libci-cta-card__text {
    grid-template-rows: 1fr;
    opacity: 1;
    transform: none;
  }

  .libci-cta-card__icon {
    background: var(--libci-color-primary-soft);
    color: var(--libci-color-primary);
  }
}

/* Wide variant: must stay declared last to win over the card-form rules above at equal specificity. */
.libci-cta-card--wide {
  padding: var(--space-xs) var(--space-md);
  min-height: 36px;
  opacity: 0.75;
  text-align: left;
}

.libci-cta-card--wide :deep(.n-button__content) {
  flex-direction: row;
  align-items: center;
  justify-content: center;
  gap: var(--space-6);
}

.libci-cta-card--wide .libci-cta-card__icon {
  flex: 0 0 auto;
  width: 28px;
  height: 28px;
  transform: none;
}

.libci-cta-card--wide .libci-cta-card__icon svg {
  width: 14px;
  height: 14px;
}

.libci-cta-card--wide .libci-cta-card__text {
  grid-template-rows: 1fr;
  opacity: 1;
  transform: none;
}

.libci-cta-card--wide .libci-cta-card__label {
  font-size: var(--text-sm);
  font-weight: 500;
}

.libci-cta-card--wide:hover,
.libci-cta-card--wide:focus-visible,
.n-popover-trigger:hover .libci-cta-card--wide {
  opacity: 1;
}

.libci-cta-card--wide:hover .libci-cta-card__icon,
.libci-cta-card--wide:focus-visible .libci-cta-card__icon,
.n-popover-trigger:hover .libci-cta-card--wide .libci-cta-card__icon {
  width: 28px;
  height: 28px;
  transform: none;
  background: var(--libci-color-primary-soft);
  color: var(--libci-color-primary);
}

.libci-cta-card--wide:hover .libci-cta-card__icon svg,
.libci-cta-card--wide:focus-visible .libci-cta-card__icon svg,
.n-popover-trigger:hover .libci-cta-card--wide .libci-cta-card__icon svg {
  width: 14px;
  height: 14px;
}
</style>
