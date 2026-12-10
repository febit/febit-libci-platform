<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SelectOption, SelectRenderTag } from "naive-ui";
import { NSelect, NTag, NText } from "naive-ui";
import type { AccountKind, AccountPublicVO, AccountStatus } from "@/api/schema";
import type { SourceFactory } from "@/shared/composables/useFetch";
import { readyData, useFetch } from "@/shared/composables/useFetch";
import { computed, h, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import { AccountsApi, AdminAccountsApi } from "@/api";
import { useAccountBriefStore } from "@/stores/accountBrief";
import { ENUMS } from "@/components/meta/enums";
import LcInlineError from "@/shared/components/ui/LcInlineError.vue";
import SelectEmpty from "@/shared/components/ui/SelectEmpty.vue";
import { toIdList } from "@/shared/utils/ids";

type AccountOption = SelectOption & { raw: AccountPublicVO };

type UserSelectMode = "admin" | "user";

const props = withDefaults(
  defineProps<{
    mode: UserSelectMode;
    modelValue?: number | number[] | null;
    multiple?: boolean;
    readonly?: boolean;
    disabled?: boolean;
    placeholder?: string;
    clearable?: boolean;
    name?: string;
  }>(),
  {
    modelValue: null,
    multiple: false,
    readonly: false,
    disabled: false,
    clearable: false,
    name: undefined,
  },
);

const emit = defineEmits<{ (e: "update:modelValue", v: number | number[] | null): void }>();
const { t } = useI18n();

const query = ref("");

const effectiveDisabled = computed(() => props.disabled || props.readonly);

const accountSource: SourceFactory<AccountPublicVO[]> = ({ query }) =>
  (props.mode === "admin" ? AdminAccountsApi.search : AccountsApi.search)({ body: { q: query ?? "" } }).map(
    page => page.rows,
  );

const fetch = useFetch<AccountPublicVO[]>(({ query: q, signal }) => accountSource({ query: q, signal }), {
  errorsToCaller: true,
});

watchDebounced(
  query,
  q => {
    // Clearing the keyword must restore the unfiltered list, or stale results sit under a "type to search" hint.
    void fetch.run({ query: q.trim() ? q : "" });
  },
  { debounce: 300 },
);

const loading = computed(() => fetch.state.value.kind === "loading");
const errorId = computed(() => (fetch.error.value ? `user-select-${props.name ?? "err"}` : undefined));
const emptyHint = computed(() => {
  const state = fetch.state.value;
  if (state.kind === "empty") {
    return t("cmp.userSelect.emptyNoMatch");
  }
  if (!query.value.trim()) {
    return t("cmp.userSelect.minCharsHint");
  }
  return "";
});

const options = computed<AccountOption[]>(() =>
  (readyData(fetch.state.value) ?? []).map(account => ({
    value: account.id,
    label: account.displayName || account.username,
    raw: account,
  })),
);

const accountBriefs = useAccountBriefStore();

watch(
  options,
  opts => {
    for (const option of opts) {
      accountBriefs.seed(option.raw);
    }
  },
  { immediate: true },
);

watch(
  () => {
    const ids = new Set<number>();
    for (const option of options.value) {
      if (option.raw.id != null) {
        ids.add(option.raw.id);
      }
    }
    for (const id of toIdList(props.modelValue)) {
      ids.add(id);
    }
    return [...ids];
  },
  ids => {
    void accountBriefs.ensure(ids);
  },
  { immediate: true },
);

function kindLabel(kind?: string): string | null {
  if (!kind) {
    return null;
  }
  const item = ENUMS.accountKind[kind as AccountKind];
  return item ? item.label() : kind;
}

function describeAccount(info: AccountPublicVO): string {
  const parts = [info.username];
  if (info.displayName) {
    parts.push(info.displayName);
  }
  if (info.status !== undefined) {
    parts.push(ENUMS.accountStatus[info.status as AccountStatus].label());
  }
  const k = kindLabel(info.kind);
  if (k) {
    parts.push(k);
  }
  return parts.filter(Boolean).join("，");
}

function avatarNode(info: AccountPublicVO, size: number | "small" = "small", tag = false): import("vue").VNode {
  const px = size === "small" ? 22 : size;
  const avatar = h(AvatarView, {
    kind: "account",
    id: info.id,
    version: info.avatarRevision,
    name: info.username,
    size: px,
    round: true,
  });
  if (info.status === undefined) {
    return avatar;
  }
  const badge = h("span", {
    class: ["libci-user-option__badge", info.status === "ACTIVE" ? "libci-is-enabled" : "libci-is-disabled"],
  });
  return h("span", { class: tag ? "libci-user-select-tag__avatar" : "libci-user-option__avatar-wrap" }, [
    avatar,
    badge,
  ]);
}

function isSelected(value: number): boolean {
  return toIdList(props.modelValue).map(Number).includes(Number(value));
}

function renderLabel(option?: SelectOption): import("vue").VNodeChild {
  if (!option) {
    return "";
  }
  const id = ((option as AccountOption).raw?.id ?? (option.value as number)) as number;
  const shown = resolveShown(option);
  return h("span", { "class": "libci-user-option", "aria-label": describeAccount(shown) }, [
    avatarNode(shown),
    h("span", { class: "libci-user-option__name" }, shown.username),
    shown.displayName
      ? h(NText, { depth: 3, tag: "div", class: "libci-user-option__display" }, () => shown.displayName)
      : null,
    props.multiple && isSelected(id) ? h("span", { class: "libci-user-option__check" }, "✓") : null,
  ]);
}

function resolveShown(option: SelectOption): AccountPublicVO {
  const raw = (option as AccountOption).raw;
  const id = raw?.id ?? (option.value as number);
  const info = accountBriefs.byId(id);
  return {
    id,
    username: info?.username ?? raw?.username ?? String(option.value),
    displayName: info?.displayName ?? raw?.displayName,
    avatarRevision: info?.avatarRevision ?? raw?.avatarRevision ?? 0,
    status: info?.status ?? raw?.status,
    kind: info?.kind ?? raw?.kind,
  };
}

const renderSingleSelectTag: SelectRenderTag = ({ option }) => {
  const shown = resolveShown(option);
  return h("span", { "class": "libci-user-select-tag", "aria-label": describeAccount(shown) }, [
    avatarNode(shown, 22, true),
    h("span", { class: "libci-user-select-tag__name" }, shown.username),
  ]);
};

const renderMultipleSelectTag: SelectRenderTag = ({ option, handleClose }) => {
  const shown = resolveShown(option);
  return h(
    NTag,
    {
      closable: true,
      class: "libci-user-select-tag",
      onClose: (e: MouseEvent) => {
        e.stopPropagation();
        handleClose();
      },
    },
    {
      default: () => [avatarNode(shown, 22, true), h("span", { class: "libci-user-select-tag__name" }, shown.username)],
    },
  );
};

function onSearch(value: string) {
  query.value = value;
}

function normalize(v: unknown): number | number[] | null {
  if (props.multiple) {
    return Array.isArray(v) ? v.map(x => Number(x)) : [];
  }
  return v == null ? null : Number(v);
}

function onUpdate(v: unknown) {
  emit("update:modelValue", normalize(v));
}
</script>

<template>
  <span :class="{ 'is-readonly': props.readonly }" class="libci-user-select">
    <NSelect
      :aria-describedby="errorId"
      :aria-invalid="fetch.error.value ? 'true' : undefined"
      :clearable="clearable"
      :disabled="effectiveDisabled"
      :max-tag-count="multiple ? 5 : undefined"
      :multiple="multiple"
      :options="options"
      :placeholder="placeholder || t('cmp.userSelect.placeholder')"
      :render-label="renderLabel"
      :render-tag="props.multiple ? renderMultipleSelectTag : renderSingleSelectTag"
      :value="modelValue"
      filterable
      remote
      @search="onSearch"
      @update:value="onUpdate"
    >
      <template #empty>
        <SelectEmpty :loading="loading" :message="emptyHint" />
      </template>
    </NSelect>
    <span v-if="props.readonly" aria-hidden="true" class="libci-user-select__lock">
      <svg fill="currentColor" height="14" viewBox="0 0 24 24" width="14">
        <path
          d="M12 1a5 5 0 0 0-5 5v3H6a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-9a2 2 0 0 0-2-2h-1V6a5 5 0 0 0-5-5zm3 8H9V6a3 3 0 0 1 6 0v3z"
        />
      </svg>
    </span>
    <LcInlineError v-if="fetch.error.value" :id="errorId" :error="fetch.error.value" :retry="fetch.retry" />
  </span>
</template>

<style scoped>
.libci-user-select {
  position: relative;
  display: inline-flex;
  flex-direction: column;
  gap: var(--space-xs);
  width: 100%;
}

.libci-user-select__lock {
  position: absolute;
  top: var(--space-10);
  right: var(--space-10);
  display: inline-flex;
  color: var(--libci-color-text-tertiary);
  pointer-events: none;
}
</style>

<style>
.libci-user-option {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  line-height: 1.4;
}

.libci-user-option__avatar-wrap {
  position: relative;
  display: inline-flex;
  flex: none;
}

.libci-user-option__badge {
  position: absolute;
  right: -1px;
  bottom: -1px;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  border: 1px solid var(--libci-color-bg);
}

.libci-user-option__badge.libci-is-enabled {
  background: var(--libci-color-success);
}

.libci-user-option__badge.libci-is-disabled {
  background: var(--libci-color-text-tertiary);
}

.libci-user-option__name {
  color: var(--libci-color-text-primary);
  font-size: var(--text-md);
  font-weight: 500;
}

.libci-user-option__display {
  font-size: var(--text-sm);
}

.libci-user-option__kind {
  margin-left: var(--space-2);
}

.libci-user-option__check {
  margin-left: auto;
  color: var(--libci-color-success);
  font-weight: 700;
}

.libci-user-select-tag {
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
}

.libci-user-select-tag__avatar {
  position: relative;
  display: inline-flex;
  flex: none;
  align-items: center;
  line-height: 1;
}

.libci-user-select-tag__avatar .libci-user-option__badge {
  width: 7px;
  height: 7px;
  right: -1px;
  bottom: -1px;
}

.libci-user-select-tag__name {
  font-size: var(--text-md);
}
</style>
