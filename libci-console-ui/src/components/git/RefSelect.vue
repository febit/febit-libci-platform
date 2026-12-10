<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { GitRefKind, GitRefVO, GitRepoBrief } from "@/api/schema";
import type { DropdownOption, SelectOption, SelectRenderTag } from "naive-ui";
import { NButton, NDropdown, NInputGroup, NSelect } from "naive-ui";
import type { Component, VNodeChild } from "vue";
import { computed, h, ref, watch } from "vue";
import { useDebounceFn } from "@vueuse/core";
import IconLucideCheck from "~icons/lucide/check";
import IconLucideChevronDown from "~icons/lucide/chevron-down";
import IconLucideDatabase from "~icons/lucide/database";
import IconLucideGitBranch from "~icons/lucide/git-branch";
import IconLucideGitCommit from "~icons/lucide/git-commit";
import IconLucideTag from "~icons/lucide/tag";
import { useI18n } from "vue-i18n";
import { GitRepoRefApi, GitReposApi } from "@/api";
import { gitInstanceKindMeta } from "@/components/meta/enums";
import { SHORT_SHA_LENGTH } from "@/domain/git-commit";
import Chip from "@/shared/components/ui/Chip.vue";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";
import SelectEmpty from "@/shared/components/ui/SelectEmpty.vue";
import { fromPromise } from "@/shared/source";
import type { RefSource } from "@/domain/git-ref";
import { fullRefOf, gitDataSourceOf, refCommitShaOf, refLabelOf } from "@/domain/git-ref";
import { refIconOf } from "@/components/meta/gitRef";
import { useFetch } from "@/shared/composables/useFetch";

defineOptions({ name: "RefSelect" });

const DIVIDER_VALUE = "__libci_ref_select_divider__";

const props = withDefaults(
  defineProps<{
    modelValue?: string | null;
    repoId?: string | null;
    placeholder?: string;
    disabled?: boolean;
    clearable?: boolean;
    size?: "small" | "medium" | "large";
    /** Initial data source: `local` reads the cached `git_ref` table, `remote` pulls live from the Git host. */
    source?: RefSource;
  }>(),
  {
    modelValue: null,
    repoId: null,
    placeholder: undefined,
    disabled: false,
    clearable: true,
    size: "medium",
    source: "local",
  },
);

const emit = defineEmits<{
  (e: "update:modelValue", v: string | null): void;
  (e: "select", option: GitRefVO | null): void;
}>();

const { t } = useI18n();

interface RefOption extends SelectOption {
  raw?: GitRefVO;
}

const keyword = ref("");
const menuOpen = ref(false);
// The `source` prop seeds the dropdown; runtime changes stay local to this select.
const selectedSource = ref<RefSource>(props.source);
const selectedKind = ref<GitRefKind>("BRANCH");

const repoFetch = useFetch<GitRepoBrief>(() => GitReposApi.find({ repoId: props.repoId ?? "" }));
const repo = computed(() => {
  const data = repoFetch.lastData.value;
  return data && String(data.id) === String(props.repoId) ? data : null;
});
watch(
  () => props.repoId,
  id => {
    if (id) {
      void repoFetch.run({});
    }
  },
  { immediate: true },
);

const remoteMeta = computed(() => gitInstanceKindMeta(repo.value?.instance?.kind));
const sourceOptions = computed<DropdownOption[]>(() => [
  { label: t("cmp.refSelect.source.local"), key: "local" },
  { label: t("cmp.refSelect.source.remote"), key: "remote" },
]);
const kindOptions = computed<DropdownOption[]>(() => [
  { label: t("cmp.refSelect.kind.branch"), key: "BRANCH" },
  { label: t("cmp.refSelect.kind.tag"), key: "TAG" },
]);

const sourceLabel = computed(() =>
  selectedSource.value === "local" ? t("cmp.refSelect.source.local") : t("cmp.refSelect.source.remote"),
);
const kindLabel = computed(() =>
  selectedKind.value === "TAG" ? t("cmp.refSelect.kind.tag") : t("cmp.refSelect.kind.branch"),
);
const sourceTitle = computed(() => `${t("cmp.refSelect.source.label")}: ${sourceLabel.value}`);
const kindTitle = computed(() => `${t("cmp.refSelect.kind.label")}: ${kindLabel.value}`);

const sourceToggleIcon = computed(() =>
  selectedSource.value === "remote" ? remoteMeta.value.icon : IconLucideDatabase,
);
const sourceToggleIconColor = computed(() =>
  selectedSource.value === "remote" ? remoteMeta.value.iconColor : undefined,
);
const kindToggleIcon = computed(() => (selectedKind.value === "TAG" ? IconLucideTag : IconLucideGitBranch));

function renderToggleOptionIcon(icon: Component, active: boolean, color?: string): VNodeChild {
  return h("span", { class: "libci-ref-menu-icon", style: color ? { color } : undefined }, [
    h(icon, { size: 15 }),
    active ? h(IconLucideCheck, { size: 10, class: "libci-ref-menu-icon__check" }) : null,
  ]);
}

function renderSourceIcon(option: DropdownOption): VNodeChild {
  const remote = option.key === "remote";
  return renderToggleOptionIcon(
    remote ? remoteMeta.value.icon : IconLucideDatabase,
    selectedSource.value === option.key,
    remote ? remoteMeta.value.iconColor : undefined,
  );
}

function renderKindIcon(option: DropdownOption): VNodeChild {
  return renderToggleOptionIcon(
    option.key === "TAG" ? IconLucideTag : IconLucideGitBranch,
    selectedKind.value === option.key,
  );
}

function onSourceSelect(value: string | number): void {
  if (value === "local" || value === "remote") {
    selectedSource.value = value;
  }
}

function onKindSelect(value: string | number): void {
  if (value === "BRANCH" || value === "TAG") {
    selectedKind.value = value;
  }
}

watch(
  () => props.source,
  v => {
    if (v) {
      selectedSource.value = v;
    }
  },
);

function loadRefs(query: string): Promise<GitRefVO[]> {
  const repoId = props.repoId ?? "";
  if (!repoId) {
    return Promise.resolve([]);
  }
  return fromPromise(
    GitRepoRefApi.list({
      repoId,
      limit: 30,
      body: {
        source: gitDataSourceOf(selectedSource.value),
        kind: selectedKind.value,
        q: query.trim() || null,
      },
    }),
  ).map(result => result.rows);
}

const fetch = useFetch<GitRefVO[]>(ctx => fromPromise(loadRefs(ctx.query ?? "")), { errorsToCaller: true });
const emptyMessage = computed(() => {
  if (fetch.error.value) {
    return fetch.error.value.message;
  }
  return keyword.value.trim() ? t("cmp.refSelect.empty.noMatch") : undefined;
});
const runSearch = useDebounceFn((value: string) => {
  if (props.repoId) {
    void fetch.run({ query: value });
  }
}, 250);

function search(value: string): void {
  keyword.value = value;
  void runSearch(value);
}

function onShowUpdate(show: boolean): void {
  menuOpen.value = show;
}

watch(
  [() => props.repoId, selectedSource, selectedKind],
  () => {
    runSearch.cancel();
    if (props.repoId) {
      void fetch.run({ query: keyword.value });
    }
  },
  { immediate: true },
);

function refValueOf(r: GitRefVO): string {
  return fullRefOf(r.kind ?? "BRANCH", r.name ?? "");
}

const options = computed<RefOption[]>(() => {
  const fetched = (fetch.lastData.value ?? []).map<RefOption>(r => ({
    label: r.name ?? "",
    value: refValueOf(r),
    raw: r,
  }));
  const selected = props.modelValue;
  if (!selected || selected === DIVIDER_VALUE) {
    return fetched;
  }
  const pinned = fetched.find(option => option.value === selected) ?? {
    label: refLabelOf(selected),
    value: selected,
  };
  return [
    pinned,
    {
      label: "",
      value: DIVIDER_VALUE,
      disabled: true,
      render: () => h("div", { class: "libci-ref-select__divider", role: "separator" }),
    },
    ...fetched.filter(option => option.value !== selected),
  ];
});

// Teleported nodes carry no scope id: keep .libci-ref-option global.
function renderLabel(option?: SelectOption): VNodeChild {
  const raw = (option as RefOption | undefined)?.raw;
  const value = String(option?.value ?? "");
  const sha = refCommitShaOf(raw);
  return h("span", { class: "libci-ref-option" }, [
    h(
      Chip,
      { icon: refIconOf(value), round: false, size: "tiny", title: value },
      { default: () => String(option?.label ?? refLabelOf(value)) },
    ),
    sha
      ? h(
          Chip,
          { icon: IconLucideGitCommit, mono: true, round: false, size: "tiny", title: sha },
          { default: () => sha.slice(0, SHORT_SHA_LENGTH) },
        )
      : null,
  ]);
}

const renderTag: SelectRenderTag = ({ option }) => renderLabel(option);

function onUpdate(value: string | null): void {
  emit("update:modelValue", value);
  const raw = options.value.find(option => option.value === value && !option.disabled)?.raw ?? null;
  emit("select", raw);
}
</script>

<template>
  <span :aria-busy="fetch.loading.value" class="libci-ref-select">
    <NInputGroup class="libci-ref-select__group">
      <NSelect
        :clearable="clearable"
        :disabled="disabled || !repoId"
        :filter="() => true"
        :options="options"
        :placeholder="placeholder || t('cmp.refSelect.placeholder')"
        :render-label="renderLabel"
        :render-tag="renderTag"
        :size="size"
        :value="modelValue"
        class="libci-ref-select__select"
        filterable
        tag
        @search="search"
        @update:show="onShowUpdate"
        @update:value="onUpdate"
      >
        <template #empty>
          <SelectEmpty :loading="fetch.loading.value" :message="emptyMessage" />
        </template>
        <template #arrow>
          <LoadingDotsFade v-if="fetch.loading.value" :size="14" />
          <IconLucideChevronDown
            v-else
            :class="{ 'libci-ref-select__arrow--open': menuOpen }"
            :size="14"
            class="libci-ref-select__arrow"
          />
        </template>
      </NSelect>
      <NDropdown
        :disabled="disabled || !repoId"
        :options="sourceOptions"
        :render-icon="renderSourceIcon"
        placement="bottom-end"
        trigger="click"
        @select="onSourceSelect"
      >
        <NButton
          :aria-label="sourceTitle"
          :disabled="disabled || !repoId"
          :size="size"
          :title="sourceTitle"
          class="libci-ref-select__toggle"
        >
          <template #icon>
            <component
              :is="sourceToggleIcon"
              :size="15"
              :style="sourceToggleIconColor ? { color: sourceToggleIconColor } : undefined"
            />
          </template>
        </NButton>
      </NDropdown>
      <NDropdown
        :disabled="disabled || !repoId"
        :options="kindOptions"
        :render-icon="renderKindIcon"
        placement="bottom-end"
        trigger="click"
        @select="onKindSelect"
      >
        <NButton
          :aria-label="kindTitle"
          :disabled="disabled || !repoId"
          :size="size"
          :title="kindTitle"
          class="libci-ref-select__toggle"
        >
          <template #icon>
            <component :is="kindToggleIcon" :size="15" />
          </template>
        </NButton>
      </NDropdown>
    </NInputGroup>
  </span>
</template>

<style scoped>
.libci-ref-select {
  display: inline-flex;
  width: 100%;
}

.libci-ref-select__group {
  width: 100%;
}

.libci-ref-select__select {
  flex: 1;
  min-width: 0;
}

.libci-ref-select__arrow {
  transition: transform var(--transition-base);
}

.libci-ref-select__arrow--open {
  transform: rotate(180deg);
}

.libci-ref-select__toggle {
  flex: none;
  min-width: 0;
  padding-inline: var(--space-10);
}
</style>

<style>
.libci-ref-option {
  display: inline-flex;
  align-items: center;
  gap: var(--space-6);
  min-width: 0;
}

.libci-ref-select__divider {
  height: 1px;
  margin: var(--space-6) 0;
  background: var(--libci-color-border);
}

.libci-ref-menu-icon {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 16px;
  height: 16px;
}

.libci-ref-menu-icon__check {
  position: absolute;
  right: -4px;
  bottom: -4px;
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: var(--libci-color-surface-bg);
  color: var(--libci-color-primary);
}
</style>
