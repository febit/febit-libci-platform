<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { GitRepoCloneCredSlice } from "./quickLinkForm";
import { NButton, NInput } from "naive-ui";
import { computed, h, nextTick, onMounted, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import IconLucidePencil from "~icons/lucide/pencil";
import IconLucidePlus from "~icons/lucide/plus";
import IconLucideTrash from "~icons/lucide/trash-2";
import { injectFormValue, NO_AUTOFILL_INPUT_PROPS } from "@/shared/form";
import { ENUMS } from "@/components/meta/enums";

type CloneType = keyof typeof ENUMS.gitCloneType;

defineProps<{ readonly?: boolean }>();
const { t } = useI18n();

const model = injectFormValue<GitRepoCloneCredSlice>();
const form = computed(() => model.value);

function detectType(raw: string): CloneType | null {
  const u = raw.trim().toLowerCase();
  if (u.startsWith("ssh://")) {
    return "ssh";
  }
  if (/^[^@\s/]+@[^:\s/]+:/.test(u)) {
    return "ssh";
  } // user@host:path
  if (u.startsWith("https://")) {
    return "https";
  }
  if (u.startsWith("http://")) {
    return "http";
  }
  return null;
}

function formatErrorOf(type: CloneType, raw: string): string | null {
  const u = raw.trim();
  if (type === "ssh") {
    if (/^[^@\s/]+@[^:\s/]+:[\w./~-]+$/.test(u) || /^ssh:\/\/[^/\s]+/.test(u)) {
      return null;
    }
  } else if (/^https?:\/\/[^/\s]+/.test(u)) {
    return null;
  }
  return t("entity.gitRepo.props.cloneUrl.formatError");
}

interface Item {
  key: number;
  type: CloneType;
  url: string;
}

let seq = 0;
const items = ref<Item[]>([]);

function syncFromForm() {
  const list: Item[] = [];
  const src: [CloneType, string | null | undefined][] = [
    ["ssh", form.value.urlSsh],
    ["http", form.value.urlHttp],
    ["https", form.value.urlHttps],
  ];
  for (const [type, url] of src) {
    if (url && url.trim()) {
      list.push({ key: ++seq, type, url: url.trim() });
    }
  }
  items.value = list;
}

// The guard must stay: our own write would retrigger syncFromForm and lose edit state.
let guarding = false;

function writeBack() {
  guarding = true;
  const byType: Record<CloneType, string | null | undefined> = { ssh: undefined, http: undefined, https: undefined };
  for (const it of items.value) {
    byType[it.type] = it.url;
  }
  form.value.urlSsh = byType.ssh;
  form.value.urlHttp = byType.http;
  form.value.urlHttps = byType.https;
  nextTick(() => {
    guarding = false;
  });
}

watch(
  () => [form.value.urlSsh, form.value.urlHttp, form.value.urlHttps],
  () => {
    if (!guarding) {
      syncFromForm();
    }
  },
);

const newUrl = ref("");
const newError = ref<string | null>(null);
const overwriteAddShow = ref(false);
const overwriteAdd = ref<{ type: CloneType; url: string } | null>(null);

function onAdd() {
  newError.value = null;
  const raw = newUrl.value.trim();
  if (!raw) {
    return;
  }
  const type = detectType(raw);
  if (!type) {
    newError.value = t("entity.gitRepo.props.cloneUrl.prefixError");
    return;
  }
  const fmt = formatErrorOf(type, raw);
  if (fmt) {
    newError.value = fmt;
    return;
  }
  const exist = items.value.find(i => i.type === type);
  if (exist) {
    overwriteAdd.value = { type, url: raw };
    overwriteAddShow.value = true;
    return;
  }
  items.value.push({ key: ++seq, type, url: raw });
  newUrl.value = "";
  writeBack();
}

function confirmOverwriteAdd() {
  if (!overwriteAdd.value) {
    return;
  }
  const { type, url } = overwriteAdd.value;
  const it = items.value.find(i => i.type === type);
  if (it) {
    it.url = url;
  }
  overwriteAdd.value = null;
  newUrl.value = "";
  writeBack();
}

const editingKey = ref<number | null>(null);
const draft = ref("");
const editError = ref<string | null>(null);
const overwriteEditShow = ref(false);
const overwriteEdit = ref<{ key: number; type: CloneType; url: string } | null>(null);

function startEdit(it: Item) {
  editingKey.value = it.key;
  draft.value = it.url;
  editError.value = null;
}

function cancelEdit() {
  editingKey.value = null;
  draft.value = "";
  editError.value = null;
  overwriteEditShow.value = false;
  overwriteEdit.value = null;
}

function commitEdit(it: Item) {
  editError.value = null;
  const raw = draft.value.trim();
  if (!raw) {
    cancelEdit();
    return;
  }
  const type = detectType(raw);
  if (!type) {
    editError.value = t("entity.gitRepo.props.cloneUrl.prefixError");
    return;
  }
  const fmt = formatErrorOf(type, raw);
  if (fmt) {
    editError.value = fmt;
    return;
  }
  if (type !== it.type) {
    const clash = items.value.find(i => i.type === type && i.key !== it.key);
    if (clash) {
      overwriteEdit.value = { key: it.key, type, url: raw };
      overwriteEditShow.value = true;
      return;
    }
  }
  it.type = type;
  it.url = raw;
  editingKey.value = null;
  draft.value = "";
  writeBack();
}

function confirmOverwriteEdit() {
  if (!overwriteEdit.value) {
    return;
  }
  const { key, type, url } = overwriteEdit.value;
  const target = items.value.find(i => i.type === type && i.key !== key);
  if (target) {
    target.url = url;
  }
  items.value = items.value.filter(i => i.key !== key);
  overwriteEdit.value = null;
  editingKey.value = null;
  draft.value = "";
  writeBack();
}

function removeItem(it: Item) {
  items.value = items.value.filter(i => i.key !== it.key);
  writeBack();
}

onMounted(syncFromForm);
</script>

<template>
  <ul class="libci-clone-list">
    <li v-for="it in items" :key="it.key" class="libci-clone-item">
      <EnumDisplay :bordered="false" :options="ENUMS.gitCloneType" :value="it.type" round size="small" />
      <template v-if="editingKey === it.key">
        <!-- Esc must stop here, or it closes the repo-import drawer and drops the form. -->
        <PopConfirm
          v-model:show="overwriteEditShow"
          :action="async () => confirmOverwriteEdit()"
          :title="t('entity.gitRepo.props.cloneUrl.overwrite')"
          manual
          type="primary"
        >
          <template #trigger>
            <NInput
              v-model:value="draft"
              :input-props="NO_AUTOFILL_INPUT_PROPS"
              :placeholder="t('entity.gitRepo.props.cloneUrl.placeholder')"
              class="libci-clone-edit"
              @keydown.esc.stop.prevent="cancelEdit()"
              @keyup.enter="commitEdit(it)"
            />
          </template>
        </PopConfirm>
        <span v-if="editError" class="libci-clone-err">{{ editError }}</span>
        <NButton size="small" tertiary @click="cancelEdit()">
          {{ t("base.action.cancel.label") }}
        </NButton>
      </template>
      <template v-else>
        <CopyableText :value="it.url" class="libci-clone-url" mono />
        <template v-if="!readonly">
          <NButton :render-icon="() => h(IconLucidePencil)" size="small" tertiary @click="startEdit(it)">
            {{ t("base.action.edit.label") }}
          </NButton>
          <PopConfirm
            :action="async () => removeItem(it)"
            :title="t('entity.gitRepo.props.cloneUrl.removeConfirm', { url: it.url })"
          >
            <template #trigger>
              <NButton :render-icon="() => h(IconLucideTrash)" size="small" tertiary type="error">
                {{ t("base.action.delete.label") }}
              </NButton>
            </template>
          </PopConfirm>
        </template>
      </template>
    </li>
  </ul>

  <template v-if="!readonly">
    <div class="libci-clone-add">
      <NInput
        v-model:value="newUrl"
        :input-props="NO_AUTOFILL_INPUT_PROPS"
        :placeholder="t('entity.gitRepo.props.cloneUrl.placeholder')"
        @keyup.enter="onAdd"
      />
      <PopConfirm
        v-model:show="overwriteAddShow"
        :action="async () => confirmOverwriteAdd()"
        :title="t('entity.gitRepo.props.cloneUrl.overwrite')"
        manual
        type="primary"
      >
        <template #trigger>
          <NButton :render-icon="() => h(IconLucidePlus)" type="primary" @click="onAdd">
            {{ t("entity.gitRepo.props.cloneUrl.add") }}
          </NButton>
        </template>
      </PopConfirm>
    </div>
    <span v-if="newError" class="libci-clone-err">{{ newError }}</span>
  </template>
</template>

<style scoped>
.libci-clone-list {
  list-style: none;
  margin: 0 0 var(--space-sm);
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
}

.libci-clone-item {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  flex-wrap: wrap;
}

.libci-clone-url {
  flex: 1 1 240px;
  min-width: 0;
  overflow-wrap: anywhere;
  font-family: var(--font-mono);
  font-size: var(--text-base);
  color: var(--libci-color-text-primary);
}

.libci-clone-edit {
  flex: 1 1 240px;
  min-width: 0;
}

.libci-clone-add {
  display: flex;
  gap: var(--space-sm);
  align-items: center;
}

.libci-clone-add .n-input {
  flex: 1 1 auto;
}

.libci-clone-err {
  display: block;
  width: 100%;
  color: var(--libci-color-danger);
  font-size: var(--text-sm);
}
</style>
