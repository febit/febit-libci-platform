<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script generic="T extends ProjectSpaceVO" lang="ts" setup>
import type { TreeOption } from "naive-ui";
import { NTreeSelect } from "naive-ui";
import type { ProjectSpaceVO } from "@/api/schema";
import type { SourceFactory } from "@/shared/composables/useFetch";
import { readyData, useFetch } from "@/shared/composables/useFetch";
import type { Source } from "@/shared/source";
import { computed, h, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import { AdminProjectSpacesApi, ProjectSpacesApi } from "@/api";
import { buildSpaceTree, matchSpaceNode } from "@/domain/space-tree";
import LcInlineError from "@/shared/components/ui/LcInlineError.vue";
import SelectEmpty from "@/shared/components/ui/SelectEmpty.vue";

type SpaceNode = TreeOption & { raw: T };

type SpaceTreeMode = "admin" | "user";

const props = withDefaults(
  defineProps<{
    mode: SpaceTreeMode;
    modelValue?: number | null;
    placeholder?: string;
    disabled?: boolean;
    clearable?: boolean;
    name?: string;
    nodeDisabled?: (node: T) => boolean;
  }>(),
  {
    modelValue: null,
    disabled: false,
    clearable: true,
    name: undefined,
    nodeDisabled: undefined,
  },
);

const emit = defineEmits<{
  (e: "update:modelValue", v: number | null): void;
  /** `select` emits the raw node (null on clear), not its id. */
  (e: "select", node: T | null): void;
}>();
const { t } = useI18n();

// Admin / User 两套空间 API 的 list 返回并非 Source 形态，统一桥接为列表源
function toSpaceSource(): Source<T[]> {
  const list = props.mode === "admin" ? AdminProjectSpacesApi.list({}) : ProjectSpacesApi.list({});
  return list as unknown as Source<T[]>;
}

const spaceSource: SourceFactory<T[]> = toSpaceSource;

const fetch = useFetch<T[]>(spaceSource, { errorsToCaller: true, immediate: true });

const data = computed<T[]>(() => readyData(fetch.state.value) ?? []);

const byId = computed<Map<number, T>>(() => {
  const map = new Map<number, T>();
  data.value.forEach(n => map.set(n.id, n));
  return map;
});

const treeOptions = computed<SpaceNode[]>(() =>
  buildSpaceTree(
    data.value.map(raw => ({ id: raw.id, parentId: raw.parentId, key: raw.id, label: raw.fullPath, raw })),
  ),
);

const loading = computed(() => fetch.state.value.kind === "loading");
const errorId = computed(() => (fetch.error.value ? `space-tree-select-${props.name ?? "err"}` : undefined));

const expandedKeys = ref<Array<number | string>>([]);

function onExpandedKeys(keys: Array<number | string>): void {
  expandedKeys.value = keys;
}

const expandableKeys = computed<Array<number | string>>(() => {
  const collect = (nodes: SpaceNode[]): Array<number | string> => {
    const out: Array<number | string> = [];
    for (const n of nodes) {
      const children = n.children as SpaceNode[] | undefined;
      if (children && children.length) {
        if (n.key != null) {
          out.push(n.key);
        }
        out.push(...collect(children));
      }
    }
    return out;
  };
  return collect(treeOptions.value);
});
let knownExpandable: Array<number | string> = [];
watch(expandableKeys, keys => {
  // Expand nodes that just appeared, but never re-open what the user collapsed.
  const known = new Set(knownExpandable);
  knownExpandable = keys;
  const added = keys.filter(k => !known.has(k));
  if (added.length) {
    expandedKeys.value = [...new Set([...expandedKeys.value, ...added])];
  }
});

function expandAll(): void {
  expandedKeys.value = expandableKeys.value;
}

function collapseAll(): void {
  expandedKeys.value = [];
}

function renderLabel(info: { option: TreeOption }): import("vue").VNode {
  const raw = (info.option as SpaceNode).raw;
  return h("div", { class: "libci-space-tree-node" }, [
    h("span", { class: "libci-space-tree-node__name libci-truncate" }, raw.name ?? raw.fullPath),
    h("span", { class: "libci-space-tree-node__path libci-truncate" }, raw.fullPath),
  ]);
}

function filterNode(pattern: string, option: TreeOption): boolean {
  if (!pattern) {
    return true;
  }
  const raw = (option as SpaceNode).raw;
  return matchSpaceNode(raw, pattern);
}

function nodeOf(id: number | null): T | null {
  return id == null ? null : (byId.value.get(id) ?? null);
}

function onUpdate(v: number | null): void {
  emit("update:modelValue", v);
  emit("select", nodeOf(v));
}

watch([() => props.modelValue, byId], ([v]) => emit("select", nodeOf(v)));

function treeNodeDisabled(option: TreeOption): boolean {
  if (!props.nodeDisabled) {
    return false;
  }
  return props.nodeDisabled((option as SpaceNode).raw);
}
</script>

<template>
  <span class="libci-space-tree-select">
    <NTreeSelect
      :aria-describedby="errorId"
      :aria-invalid="fetch.error.value ? 'true' : undefined"
      :clearable="clearable"
      :disabled="disabled"
      :expanded-keys="expandedKeys"
      :filter="filterNode"
      :node-disabled="treeNodeDisabled"
      :options="treeOptions as TreeOption[]"
      :placeholder="placeholder || t('cmp.selects.spacePlaceholder')"
      :render-label="renderLabel"
      :value="modelValue"
      filterable
      @update:value="onUpdate"
      @update:expanded-keys="onExpandedKeys"
    >
      <template #empty>
        <SelectEmpty :loading="loading" />
      </template>
      <template #action>
        <div class="libci-space-tree-select__action">
          <NButton size="tiny" text type="primary" @click="expandAll">{{
            t("cmp.selects.action.expandAll.label")
          }}</NButton>
          <NButton size="tiny" text @click="collapseAll">{{ t("base.action.collapseAll.label") }}</NButton>
        </div>
      </template>
    </NTreeSelect>
    <LcInlineError v-if="fetch.error.value" :id="errorId" :error="fetch.error.value" :retry="fetch.retry" />
  </span>
</template>

<style scoped>
.libci-space-tree-select {
  display: inline-flex;
  flex-direction: column;
  gap: var(--space-xs);
  width: 100%;
}
</style>

<style>
.libci-space-tree-node {
  display: flex;
  flex-direction: row;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-md);
  flex: 1 1 auto;
  width: 100%;
  min-width: 0;
  line-height: 1.4;
}

.libci-space-tree-node__name {
  flex: 0 0 auto;
  min-width: 0;
  color: var(--libci-color-text-primary);
  font-size: var(--text-md);
}

.libci-space-tree-node__path {
  flex: 1 1 auto;
  min-width: 0;
  color: var(--libci-color-text-tertiary);
  opacity: 0.7;
  font-size: var(--text-sm);
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  text-align: right;
}

.libci-space-tree-select__action {
  align-items: center;
  display: flex;
  justify-content: flex-end;
  gap: var(--space-md);
  padding: var(--space-xs) 0 var(--space-2);
}
</style>
