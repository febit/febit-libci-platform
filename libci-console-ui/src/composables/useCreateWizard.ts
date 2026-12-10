/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { readonly, ref } from "vue";

export type CreateWizardTarget = "space" | "project";
export type CreateWizardMode = "admin" | "user";

export interface CreateWizardOptions {
  target: CreateWizardTarget;
  parentId?: number | null;
  mode?: CreateWizardMode;
}

const isOpen = ref(false);
const target = ref<CreateWizardTarget | null>(null);
const mode = ref<CreateWizardMode>("user");
const presetParentId = ref<number | undefined>(undefined);
const generation = ref(0);

export function closeCreateWizard(): void {
  generation.value += 1;
  isOpen.value = false;
}

export function useCreateWizard() {
  function open({ target: nextTarget, parentId, mode: nextMode = "user" }: CreateWizardOptions): number {
    generation.value += 1;
    target.value = nextTarget;
    mode.value = nextMode;
    presetParentId.value = parentId ?? undefined;
    isOpen.value = true;
    return generation.value;
  }

  function close(): void {
    closeCreateWizard();
  }

  function isCurrent(token: number, expectedTarget?: CreateWizardTarget): boolean {
    return token === generation.value && isOpen.value && (!expectedTarget || target.value === expectedTarget);
  }

  return {
    open,
    close,
    isCurrent,
    isOpen,
    generation: readonly(generation),
    target: readonly(target),
    mode: readonly(mode),
    presetParentId: readonly(presetParentId),
  };
}
