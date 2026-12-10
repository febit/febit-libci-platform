<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { StageDisplay } from "@/api/schema";
import { computed } from "vue";
import { useThemeMode } from "@/shared/composables/useThemeMode";
import { AVATAR_PALETTES } from "@/shared/utils/avatarColors";
import { tagColors } from "@/shared/utils/tagColors";

defineOptions({ name: "StageSteps" });

const themeMode = useThemeMode();
const STAGE_BASE_COLORS = [0, 6, 3, 12, 10, 9].map(
  i => AVATAR_PALETTES.light[i]?.backgroundColor ?? AVATAR_PALETTES.light[0].backgroundColor,
);

function stageColorStyle(index: number) {
  const base = STAGE_BASE_COLORS[index % STAGE_BASE_COLORS.length] ?? AVATAR_PALETTES.light[0].backgroundColor;
  const { bg, color, border } = tagColors(base, themeMode.value);
  return { "--stage-bg": bg, "--stage-fg": color, "--stage-border": border };
}

const props = withDefaults(
  defineProps<{
    stages: Array<{ name: string; active?: boolean }> | StageDisplay[];
    current?: number | null;
    maxVisible?: number;
    around?: number;
  }>(),
  { current: null, maxVisible: 4, around: 2 },
);

const currentIndex = computed<number | null>(() => {
  const byActive = props.stages.findIndex(s => s.active);
  if (byActive >= 0) {
    return byActive;
  }
  if (props.current != null) {
    return Math.max(0, Math.min(props.current, props.stages.length - 1));
  }
  return null;
});

const range = computed(() => {
  const len = props.stages.length;
  const cur = currentIndex.value;
  if (len === 0) {
    return {
      start: 0,
      end: -1,
      ellipsisHead: false,
      ellipsisTail: false,
    };
  }
  if (cur == null) {
    const end = Math.min(len, props.maxVisible) - 1;
    return {
      start: 0,
      end,
      ellipsisHead: false,
      ellipsisTail: end < len - 1,
    };
  }
  const start = Math.max(0, cur - props.around);
  const end = Math.min(len - 1, cur + props.around);
  return {
    start,
    end,
    ellipsisHead: start > 0,
    ellipsisTail: end < len - 1,
  };
});

const items = computed(() => {
  const { start, end, ellipsisHead, ellipsisTail } = range.value;
  const len = props.stages.length;
  const cur = currentIndex.value;
  const list: Array<{
    key: string;
    type: "stage" | "ellipsis" | "extra";
    name?: string;
    isCurrent?: boolean;
    colorStyle?: ReturnType<typeof stageColorStyle>;
  }> = [];
  if (ellipsisHead) {
    list.push({ key: "head", type: "ellipsis" });
  }
  for (let i = start; i <= end; i++) {
    const s = props.stages[i];
    if (!s) {
      continue;
    }
    list.push({
      key: `s${i}`,
      type: "stage",
      name: s.name,
      isCurrent: i === cur,
      colorStyle: stageColorStyle(i),
    });
  }
  if (ellipsisTail) {
    list.push(
      cur == null ? { key: "tail", type: "extra", name: `+${len - end - 1}` } : { key: "tail", type: "ellipsis" },
    );
  }
  return list;
});
</script>

<template>
  <span class="libci-stage-steps">
    <template v-for="(item, i) in items" :key="item.key">
      <IconLucideChevronRight v-if="i > 0" :size="14" class="libci-stage-steps__arrow" />
      <span
        v-if="item.type === 'stage'"
        :class="{ 'is-current': item.isCurrent }"
        :style="item.colorStyle"
        class="libci-stage-steps__step"
        >{{ item.name }}</span
      >
      <span v-else class="libci-stage-steps__omit">{{ item.type === "extra" ? item.name : "…" }}</span>
    </template>
  </span>
</template>

<style scoped>
.libci-stage-steps {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-xs);
  min-width: 0;
}

.libci-stage-steps__step {
  padding: 1px var(--space-sm);
  border-radius: var(--radius-md);
  background: var(--stage-bg, var(--libci-color-surface-muted));
  box-shadow: inset 0 0 0 1px var(--stage-border, transparent);
  color: var(--stage-fg, var(--libci-color-text-secondary));
  font-size: var(--text-sm);
  line-height: 1.7;
  white-space: nowrap;
}

.libci-stage-steps__step.is-current {
  box-shadow: inset 0 0 0 1.5px var(--libci-color-primary);
  font-weight: 600;
}

.libci-stage-steps__omit {
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-sm);
  line-height: 1.7;
  white-space: nowrap;
}

.libci-stage-steps__arrow {
  flex-shrink: 0;
  color: var(--libci-color-text-tertiary);
}
</style>
