<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script generic="T extends { id: number; name?: string | null }" lang="ts" setup>
import type { DropdownOption } from "naive-ui";
import { NBreadcrumb, NBreadcrumbItem, NDropdown } from "naive-ui";
import type { SpaceNode } from "@/domain/space-tree";
import { computed, h, ref } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideHome from "~icons/lucide/home";

const props = withDefaults(
  defineProps<{
    tree: SpaceNode<T>[];
    selectedId?: number | null;
    homeLabel?: string;
    ariaLabel?: string;
  }>(),
  {
    selectedId: null,
    homeLabel: "",
    ariaLabel: "",
  },
);

const emit = defineEmits<{ select: [id: number | null] }>();
const { t } = useI18n();

const homeText = computed(() => props.homeLabel || t("feat.home.projects.allSpaces"));
const labelText = computed(() => props.ariaLabel || t("feat.home.projects.spaceTree"));

function toDropdownOptions(nodes: SpaceNode<T>[]): DropdownOption[] {
  return nodes.map(n => {
    const children = n.children?.length ? toDropdownOptions(n.children) : undefined;
    return {
      label: n.name ?? "",
      key: String(n.id),
      children,
    };
  });
}

const homeOptions = computed<DropdownOption[]>(() => [
  { label: homeText.value, key: "all" },
  ...toDropdownOptions(props.tree),
]);

function nodeOptions(node: SpaceNode<T>): DropdownOption[] {
  return toDropdownOptions(node.children ?? []);
}

const chain = computed(() => {
  if (props.selectedId == null) {
    return [];
  }
  const dfs = (nodes: SpaceNode<T>[], trail: SpaceNode<T>[]): SpaceNode<T>[] | null => {
    for (const n of nodes) {
      const next = [...trail, n];
      if (n.id === props.selectedId) {
        return next;
      }
      const hit = n.children?.length ? dfs(n.children, next) : null;
      if (hit) {
        return hit;
      }
    }
    return null;
  };
  return dfs(props.tree, []) ?? [];
});

const shownKey = ref<number | "all" | null>(null);

function toggleShow(key: number | "all") {
  shownKey.value = shownKey.value === key ? null : key;
}

function onTriggerKeydown(event: KeyboardEvent, key: number | "all"): void {
  if (event.key === "Enter" || event.key === " ") {
    event.preventDefault();
    toggleShow(key);
  }
}

function hideShow() {
  shownKey.value = null;
}

function onSelect(key: string | number) {
  hideShow();
  emit("select", key === "all" ? null : Number(key));
}

// Every option label is clickable: a parent with children must be selectable too, not just expandable.
function renderLabel(option: DropdownOption) {
  return h(
    "span",
    {
      class: "libci-space-pathbar__option",
      onClick: (e: MouseEvent) => {
        e.stopPropagation();
        onSelect(option.key as string | number);
      },
    },
    option.label as string,
  );
}
</script>

<template>
  <nav :aria-label="labelText" class="libci-space-pathbar">
    <NBreadcrumb separator="›">
      <NBreadcrumbItem>
        <NDropdown
          :options="homeOptions"
          :render-label="renderLabel"
          :show="shownKey === 'all'"
          trigger="click"
          @select="onSelect"
          @update:show="
            v => {
              if (!v) hideShow();
            }
          "
        >
          <span
            :class="{ 'is-current': selectedId == null }"
            class="libci-space-pathbar__trigger libci-truncate"
            role="button"
            tabindex="0"
            @click="toggleShow('all')"
            @keydown="onTriggerKeydown($event, 'all')"
          >
            <IconLucideHome />
            {{ homeText }}
          </span>
        </NDropdown>
      </NBreadcrumbItem>
      <NBreadcrumbItem v-for="seg in chain" :key="seg.id">
        <NDropdown
          :disabled="!nodeOptions(seg).length"
          :options="nodeOptions(seg)"
          :render-label="renderLabel"
          :show="shownKey === seg.id"
          trigger="click"
          @select="onSelect"
          @update:show="
            v => {
              if (!v) hideShow();
            }
          "
        >
          <span
            :class="{ 'is-current': seg.id === selectedId }"
            class="libci-space-pathbar__trigger libci-truncate"
            role="button"
            tabindex="0"
            @click="toggleShow(seg.id)"
            @keydown="onTriggerKeydown($event, seg.id)"
          >
            {{ seg.name }}
          </span>
        </NDropdown>
      </NBreadcrumbItem>
    </NBreadcrumb>
  </nav>
</template>

<style scoped>
.libci-space-pathbar {
  display: flex;
  align-items: center;
  min-width: 0;
}

/* Naive breadcrumb is nav > .n-breadcrumb > ul > li; both must be flex, or an icon-first segment sinks below text-only ones. */
.libci-space-pathbar :deep(.n-breadcrumb) {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
}

.libci-space-pathbar :deep(.n-breadcrumb ul) {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
}

.libci-space-pathbar :deep(.n-breadcrumb-item) {
  display: inline-flex;
  align-items: center;
}

.libci-space-pathbar :deep(.n-breadcrumb-item .n-breadcrumb-separator) {
  margin: 0 var(--space-6);
}

.libci-space-pathbar__trigger {
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
  height: 24px;
  max-width: 200px;
  padding: 0 var(--space-6);
  border-radius: var(--radius-md);
  color: var(--libci-color-text-secondary);
  font-size: var(--text-base);
  line-height: 1;
  cursor: pointer;
  transition:
    color var(--transition-fast),
    background var(--transition-fast);
}

.libci-space-pathbar__trigger svg {
  flex: none;
  width: 14px;
  height: 14px;
}

.libci-space-pathbar__trigger:hover {
  color: var(--libci-color-primary);
  background: var(--libci-color-bg-subtle);
}

.libci-space-pathbar__trigger.is-current {
  color: var(--libci-color-text-primary);
  font-weight: 600;
}
</style>

<!-- Dropdown options rendered by renderLabel are teleported to body, so scoped styles do not apply -->
<style>
.libci-space-pathbar__option {
  display: inline-block;
  width: 100%;
  cursor: pointer;
}
</style>
