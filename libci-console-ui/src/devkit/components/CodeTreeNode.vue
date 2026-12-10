<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { CodeNode } from "@/devkit/codeTree";
import { useDevkitPerm } from "@/devkit/codeTree";
import { computed } from "vue";

const props = defineProps<{ node: CodeNode }>();

const maybeApi = useDevkitPerm();
if (!maybeApi) {
  throw new Error("DevkitPerm provider is missing");
}
const api = maybeApi;

const checkedCount = computed(() => props.node.leaves.filter(p => api.isOwned(p)).length);
// Computed: the parent rebuilds the tree on every permission change, so a setup-time snapshot goes stale.
const total = computed(() => props.node.leaves.length);
const allChecked = computed(() => total.value > 0 && checkedCount.value === total.value);
const someChecked = computed(() => checkedCount.value > 0 && !allChecked.value);

const thisOwned = computed(() => props.node.isLeaf && api.isOwned(props.node.path));
const originallyOwned = computed(() => props.node.isLeaf && api.isOriginallyOwned(props.node.path));
const newlyAdded = computed(() => props.node.isLeaf && thisOwned.value && !originallyOwned.value);
const removed = computed(() => props.node.isLeaf && !thisOwned.value && originallyOwned.value);

function toggle(checked: boolean) {
  if (props.node.isLeaf) {
    if (checked) {
      api.grant(props.node.path);
    } else {
      api.revoke(props.node.path);
    }
  } else {
    api.setMany(props.node.leaves, checked);
  }
}
</script>

<template>
  <div :class="{ 'libci-code-node--branch': !node.isLeaf }" class="code-node">
    <div class="libci-code-node__row">
      <NButton
        v-if="!node.isLeaf"
        :aria-expanded="api.isExpanded(node.path)"
        class="libci-code-node__caret"
        text
        @click="api.toggleExpand(node.path)"
      >
        {{ api.isExpanded(node.path) ? "▾" : "▸" }}
      </NButton>
      <span v-else class="libci-code-node__caret libci-code-node__caret--leaf" />

      <NCheckbox
        :checked="node.isLeaf ? thisOwned : allChecked"
        :indeterminate="!node.isLeaf && someChecked"
        class="libci-code-node__check"
        @update:checked="toggle"
      />
      <span class="libci-code-node__seg">{{ node.segment }}</span>

      <span v-if="newlyAdded" class="libci-code-node__tag libci-code-node__tag--add">+新增</span>
      <span v-else-if="removed" class="libci-code-node__tag libci-code-node__tag--rem">已移除</span>
      <span v-else-if="originallyOwned" class="libci-code-node__tag libci-code-node__tag--orig">原本已拥有</span>
    </div>

    <div v-if="!node.isLeaf && api.isExpanded(node.path)" class="libci-code-node__children">
      <CodeTreeNode v-for="child in node.children" :key="child.path || child.segment" :node="child" />
    </div>
  </div>
</template>

<style scoped>
.libci-code-node__row {
  display: flex;
  align-items: center;
  gap: var(--space-xs);
  padding: var(--space-2) 0;
}

.libci-code-node__caret {
  width: 16px;
  height: 16px;
  min-height: 16px;
  flex: 0 0 16px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: none;
  background: transparent;
  color: var(--libci-color-text-tertiary);
  cursor: pointer;
  font-size: var(--text-10);
  line-height: 1;
  padding: 0;
}

.libci-code-node__caret--leaf {
  cursor: default;
}

.libci-code-node__check {
  flex: 0 0 auto;
}

.libci-code-node__seg {
  font-family: var(--font-mono);
  font-size: var(--text-sm);
  color: var(--libci-color-text-secondary);
}

.libci-code-node--branch > .libci-code-node__row > .libci-code-node__seg {
  font-weight: 600;
  color: var(--libci-color-text-primary);
}

.libci-code-node__children {
  padding-left: var(--space-20);
  border-left: 1px solid var(--libci-color-border);
  margin-left: var(--space-sm);
}

.libci-code-node__tag {
  font-size: var(--text-10);
  padding: 0 var(--space-6);
  border-radius: var(--radius-xs);
  line-height: 16px;
  white-space: nowrap;
}

.libci-code-node__tag--orig {
  color: var(--libci-color-info);
  background: var(--libci-color-info-bg);
}

.libci-code-node__tag--add {
  color: var(--libci-color-success);
  background: var(--libci-color-success-bg);
}

.libci-code-node__tag--rem {
  color: var(--libci-color-danger);
  background: var(--libci-color-danger-bg);
  text-decoration: line-through;
}
</style>
