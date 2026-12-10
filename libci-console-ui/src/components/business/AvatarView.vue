<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { AvatarKind } from "@/api/schema/avatar";
import { NAvatar } from "naive-ui";

import { computed, ref, watch } from "vue";
import { avatarTier, hasAvatar, loadAvatarSrc } from "@/api/avatar-resource";
import { useThemeMode } from "@/shared/composables/useThemeMode";
import { avatarColors, avatarText } from "@/shared/utils/avatarColors";

const props = withDefaults(
  defineProps<{
    name?: string | null;
    kind?: AvatarKind;
    id?: number;
    version?: number;
    /** External URL fallback (legacy records only); never overrides a versioned avatar. */
    avatar?: string | null;
    size?: number;
    round?: boolean;
    radius?: number;
    bordered?: boolean;
    lazy?: boolean;
  }>(),
  {
    name: "",
    size: 24,
    round: false,
    bordered: true,
    lazy: false,
  },
);

const name = computed(() => (props.name ?? "").trim());
const fallback = computed(() => avatarText(name.value));
const theme = useThemeMode();
const colors = computed(() => avatarColors(name.value || fallback.value, theme.value));
// version > 0 is the only truth for "has a custom avatar"; an explicit avatar URL never overrides it.
const hasCustom = computed(() => hasAvatar(props.version));
const tier = computed(() => avatarTier(props.size));

// Avatar reads need the auth header and <img> cannot send one, so versioned avatars must load as a blob URL.
const resolvedSrc = ref<string | null>(null);
// Marks a failed external URL so the letter fallback renders; versioned avatars never set it.
const externalError = ref(false);
const src = computed(() => (externalError.value ? undefined : (resolvedSrc.value ?? (props.avatar || undefined))));

function onImgError() {
  if (!resolvedSrc.value) {
    externalError.value = true;
  }
}

const versionedKey = computed(() =>
  hasCustom.value && props.kind && props.id != null
    ? `${props.kind}:${props.id}:${props.version ?? 0}:${tier.value}`
    : null,
);

watch(
  () => [props.kind, props.id, props.version, tier.value] as const,
  async () => {
    resolvedSrc.value = null;
    if (!hasCustom.value || !props.kind || props.id == null) {
      return;
    }
    const key = versionedKey.value;
    if (key == null) {
      return;
    }
    const objectUrl = await loadAvatarSrc(props.kind, props.id, props.version, tier.value);
    if (key !== versionedKey.value) {
      return;
    }
    resolvedSrc.value = objectUrl ?? null;
  },
  { immediate: true },
);

watch(
  () => props.avatar,
  () => {
    externalError.value = false;
  },
);

const letterFontSize = computed(() => Math.max(10, Math.round(props.size * 0.42)));

const radius = computed(() => {
  if (props.round) {
    return undefined;
  }
  if (props.radius != null) {
    return props.radius;
  }
  return Math.min(6, Math.max(4, Math.round(props.size * 0.16)));
});

const rootStyle = computed(() => ({
  color: colors.value.color,
  backgroundColor: colors.value.backgroundColor,
  flex: "none",
  fontWeight: 600,
  letterSpacing: "0.02em",
  borderRadius: radius.value != null ? `${radius.value}px` : undefined,
  boxShadow: props.bordered ? "0 0 0 1px var(--libci-color-border)" : undefined,
}));
</script>

<template>
  <NAvatar
    :alt="name || undefined"
    :aria-label="name || undefined"
    :font-size="letterFontSize"
    :lazy="lazy"
    :round="round"
    :size="size"
    :src="src"
    :style="rootStyle"
    object-fit="cover"
    @error="onImgError"
  >
    <template v-if="!src">
      {{ fallback }}
    </template>
  </NAvatar>
</template>
