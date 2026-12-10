<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { ActorType, AvatarKind } from "@/api/schema";
import { NButton } from "naive-ui";
import { computed, onMounted, watch } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideX from "~icons/lucide/x";
import { useAccountBriefStore } from "@/stores/accountBrief";
import { actorScopeOf } from "@/domain/actor";
import { actorBadgeOf, actorTypeBadgeOf } from "@/components/meta/actor";

const props = withDefaults(
  defineProps<{
    /** Identity string (`*_by` / `triggered_by`), the source of the scope badge. */
    identity?: string | null;
    /** Resolved display name (`*_byName`); falls back to the identity when absent. */
    name?: string | null;
    /** Fallback when no identity string (`actor_ref`) is supplied: derive the badge from `actor_type`. */
    actorType?: ActorType | null;
    /** Account id: resolves the display name from the account brief cache and enables a versioned avatar. */
    id?: number | null;
    kind?: AvatarKind;
    avatarVersion?: number;
    size?: number;
    avatar?: boolean;
    badge?: boolean;
    closable?: boolean;
  }>(),
  { size: 20, avatar: true, badge: true, closable: false },
);

const emit = defineEmits<{ (e: "close"): void }>();
const { t } = useI18n();
const accountBriefs = useAccountBriefStore();

const account = computed(() => accountBriefs.byId(props.id));
const label = computed(() => (props.name ?? "").trim() || account.value?.displayName || account.value?.username || "");

onMounted(() => {
  if (props.id != null) {
    void accountBriefs.ensure([props.id]);
  }
});
watch(
  () => props.id,
  id => {
    if (id != null) {
      void accountBriefs.ensure([id]);
    }
  },
);
const chip = computed(() => {
  if (!props.badge) {
    return null;
  }
  return actorBadgeOf(actorScopeOf(props.identity)) ?? actorTypeBadgeOf(props.actorType);
});
</script>

<template>
  <span :title="label || '—'" class="libci-actor-tag">
    <AvatarView
      v-if="avatar"
      :id="id ?? undefined"
      :kind="kind"
      :name="label || identity || ''"
      :size="size"
      :version="avatarVersion ?? account?.avatarRevision"
      round
    />
    <span v-if="label" class="libci-actor-tag__name libci-truncate">{{ label }}</span>
    <Chip v-if="chip" :color="chip.color" size="tiny">{{ t(chip.labelKey) }}</Chip>
    <NButton v-if="closable" :aria-label="t('base.action.remove.label')" quaternary size="tiny" @click="emit('close')">
      <template #icon>
        <IconLucideX :size="12" />
      </template>
    </NButton>
  </span>
</template>

<style scoped>
.libci-actor-tag {
  display: inline-flex;
  align-items: center;
  gap: var(--space-6);
  min-width: 0;
  user-select: none;
}

.libci-actor-tag__name {
  min-width: 0;
}
</style>
