<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { AvatarCrop, AvatarKind, AvatarUploadResult } from "@/api/schema/avatar";
import type { AvatarApplied } from "@/api/avatar-resource";
import { applyAvatar, hasAvatar, removeAvatar } from "@/api/avatar-resource";
import type { AppError } from "@/shared/contract";
import { VueCropper } from "cropper-next-vue";
import { NButton, NDrawer, NDrawerContent } from "naive-ui";
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideCheck from "~icons/lucide/check";
import IconLucideTrash2 from "~icons/lucide/trash-2";
import IconLucideUpload from "~icons/lucide/upload";
import IconLucideX from "~icons/lucide/x";
import { fetchAvatarMeta, fetchAvatarOriginal, uploadAvatar } from "@/api/avatar";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import WidgetState from "@/components/ui/WidgetState.vue";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";
import { normalizeError } from "@/shared/http/error";
import "cropper-next-vue/style.css";

const props = withDefaults(
  defineProps<{
    show: boolean;
    kind: AvatarKind;
    id: number;
    version?: number;
    name?: string;
    disabled?: boolean;
  }>(),
  {
    version: 0,
    name: "",
    disabled: false,
  },
);

const emit = defineEmits<{
  "update:show": [value: boolean];
  "applied": [version: number];
  "removed": [];
}>();

const { t } = useI18n();
const feedback = useFeedback();
const visible = computed({ get: () => props.show, set: v => emit("update:show", v) });

type Phase = "loading" | "empty" | "error" | "crop";

const phase = ref<Phase>("empty");
const loadError = ref<AppError | null>(null);
const uploadMutation = useMutation<File, AvatarUploadResult>(file => uploadAvatar(props.kind, props.id, file), {
  errorsToCaller: false,
  onSuccess: res => {
    restoreSeed.value = null;
    measureCropSize();
    setOriginalSource(`data:${res.masterContentType};base64,${res.masterBase64}`);
    phase.value = "crop";
  },
});
const uploading = computed(() => uploadMutation.state.value.kind === "loading");
const originalSrc = ref<string | null>(null);
const cropperRef = ref<InstanceType<typeof VueCropper> | null>(null);
const cropReloadKey = ref(0);
let session = 0;

// Must follow the host width: a smaller grid would upscale and blur the avatar.
const hostRef = ref<HTMLDivElement | null>(null);
const cropSize = ref(360);

function measureCropSize() {
  const width = hostRef.value?.clientWidth ?? 0;
  if (width > 0) {
    cropSize.value = width;
  }
}

const wrapperSize = computed(() => ({ width: cropSize.value, height: cropSize.value }));
const cropBox = computed(() => {
  const side = Math.max(200, Math.round(cropSize.value * 0.64));
  return {
    width: side,
    height: side,
  };
});

// setCropLayout/setCropAxis only accept display coordinates, so natural pixels must be mapped through the 'cover' transform.
interface RestoreSeed {
  crop: AvatarCrop;
}

const restoreSeed = ref<RestoreSeed | null>(null);

function applyRestoreCrop() {
  const seed = restoreSeed.value;
  const cropper = cropperRef.value;
  const side = cropSize.value;
  if (!seed || !cropper || side <= 0) {
    return;
  }
  const c = cropper.getCropCoordinates?.();
  if (!c) {
    return;
  }
  const { width: sw, height: sh } = c.source;
  if (sw <= 0 || sh <= 0) {
    return;
  }
  const scale = Math.max(side / sw, side / sh);
  const dispW = sw * scale;
  const dispH = sh * scale;
  const offX = (side - dispW) / 2;
  const offY = (side - dispH) / 2;
  const { x, y, w } = seed.crop;
  const size = Math.max(8, w * scale);
  const maxX = offX + dispW - size;
  const maxY = offY + dispH - size;
  const ax = Math.min(Math.max(offX + x * scale, offX), maxX);
  const ay = Math.min(Math.max(offY + y * scale, offY), maxY);
  cropper.setCropLayout?.({ width: size, height: size });
  cropper.setCropAxis?.({ x: ax, y: ay });
}

function onCropperImgLoad() {
  if (!restoreSeed.value) {
    return;
  }
  // The library re-centers the crop box on img load: restoring must wait two frames.
  requestAnimationFrame(() => requestAnimationFrame(() => applyRestoreCrop()));
}

const hasCustom = computed(() => hasAvatar(props.version));
const busy = computed(
  () =>
    uploading.value || applyMutation.state.value.kind === "loading" || removeMutation.state.value.kind === "loading",
);
const title = computed(() => (hasCustom.value ? t("cmp.avatar.adjust") : t("cmp.avatar.title")));

const PREVIEW_SIZE = 96;

interface RealtimePreview {
  w: number;
  h: number;
  url: string;
  img: { width: string; height: string; transform: string };
}

const realtime = reactive<RealtimePreview>({
  w: 0,
  h: 0,
  url: "",
  img: { width: "0px", height: "0px", transform: "" },
});
const previewScale = computed(() => (realtime.w > 0 ? PREVIEW_SIZE / realtime.w : 1));

function onRealtime(payload: RealtimePreview) {
  realtime.w = payload.w;
  realtime.h = payload.h;
  realtime.url = payload.url;
  realtime.img = payload.img;
}

function disposeOriginal() {
  if (originalSrc.value?.startsWith("blob:")) {
    URL.revokeObjectURL(originalSrc.value);
  }
}

function setOriginalSource(src: string) {
  disposeOriginal();
  originalSrc.value = src;
  cropReloadKey.value++;
  realtime.w = 0;
  realtime.h = 0;
  realtime.url = "";
}

async function startSession() {
  const s = ++session;
  setOriginalSource("");
  originalSrc.value = null;
  uploadMutation.reset();
  restoreSeed.value = null;
  if (!hasCustom.value) {
    phase.value = "empty";
    return;
  }
  phase.value = "loading";
  await new Promise(resolve => setTimeout(resolve, 360));
  if (s !== session) {
    return;
  }
  measureCropSize();
  try {
    const [original, meta] = await Promise.allSettled([
      fetchAvatarOriginal(props.kind, props.id),
      fetchAvatarMeta(props.kind, props.id),
    ]);
    if (s !== session) {
      return;
    }
    // The crop seed only restores the previous box; losing it must not discard the fetched original.
    if (original.status === "rejected") {
      throw original.reason;
    }
    restoreSeed.value = meta.status === "fulfilled" && meta.value?.crop ? { crop: meta.value.crop } : null;
    setOriginalSource(URL.createObjectURL(original.value));
    phase.value = "crop";
  } catch (e) {
    if (s !== session) {
      return;
    }
    loadError.value = normalizeError(e);
    phase.value = "error";
  }
}

watch(
  () => props.show,
  open => {
    if (open) {
      startSession();
    } else {
      session++;
      disposeOriginal();
      originalSrc.value = null;
    }
  },
);

onBeforeUnmount(() => {
  session++;
  window.removeEventListener("keydown", onKeydown);
  disposeOriginal();
});

function close() {
  emit("update:show", false);
}

const fileInput = ref<HTMLInputElement | null>(null);

function openPicker() {
  fileInput.value?.click();
}

async function onFileChange(e: Event) {
  const input = e.target as HTMLInputElement;
  const file = input.files?.[0];
  input.value = "";
  if (!file) {
    return;
  }
  await uploadMutation.run(file);
}

function toAvatarCrop(): AvatarCrop {
  const c = cropperRef.value?.getCropCoordinates?.();
  if (!c) {
    return { x: 0, y: 0, w: 0, h: 0 };
  }
  const b = c.boundingBox;
  return {
    x: Math.round(b.x),
    y: Math.round(b.y),
    w: Math.round(b.width),
    h: Math.round(b.height),
  };
}

const applyMutation = useMutation<AvatarCrop, AvatarApplied>(c => applyAvatar(props.kind, props.id, c), {
  onSuccess: data => {
    feedback.message({ kind: "success", message: t("cmp.avatar.feedback.applied.title") });
    emit("applied", data?.avatarRevision ?? 0);
    close();
  },
});
const removeMutation = useMutation<void, void>(() => removeAvatar(props.kind, props.id), {
  onSuccess: () => {
    feedback.message({ kind: "success", message: t("cmp.avatar.feedback.removed.title") });
    emit("removed");
    close();
  },
});
const applying = computed(() => applyMutation.state.value.kind === "loading");

function onKeydown(e: KeyboardEvent) {
  if (e.key !== "Enter" || !visible.value || phase.value !== "crop" || busy.value || props.disabled) {
    return;
  }
  const tag = (e.target as HTMLElement | null)?.tagName;
  if (tag === "BUTTON" || tag === "INPUT" || tag === "TEXTAREA") {
    return;
  }
  e.preventDefault();
  handleApply();
}

onMounted(() => window.addEventListener("keydown", onKeydown));

function handleApply() {
  void applyMutation.run(toAvatarCrop());
}

function handleRemove() {
  void removeMutation.run();
}
</script>

<template>
  <NDrawer v-model:show="visible" :width="440" placement="right">
    <NDrawerContent :title="title" closable>
      <div ref="hostRef" class="avatar-edit__host">
        <div v-if="phase === 'crop'" class="libci-stack">
          <VueCropper
            :key="cropReloadKey"
            ref="cropperRef"
            :center-box="true"
            :crop-aspect-ratio="1"
            :crop-box-constraints-enabled="true"
            :crop-box-resizable="true"
            :crop-layout="cropBox"
            :img="originalSrc ?? ''"
            :wrapper="wrapperSize"
            @real-time="onRealtime"
            @img-load="onCropperImgLoad"
          />
          <p class="avatar-edit__hint">
            {{ t("cmp.avatar.crop.hint") }}
          </p>
          <div class="libci-row libci-actions libci-actions--fixed">
            <div class="avatar-edit__preview">
              <div
                v-if="realtime.url"
                :style="{ width: `${realtime.w}px`, height: `${realtime.h}px`, transform: `scale(${previewScale})` }"
                class="avatar-edit__preview-inner"
              >
                <img :src="realtime.url" :style="realtime.img" alt="" />
              </div>
            </div>
            <div class="libci-col libci-row__grow avatar-edit__preview-actions">
              <NButton :disabled="disabled || busy" block tertiary @click="openPicker">
                <template #icon>
                  <IconLucideUpload />
                </template>
                {{ t("cmp.avatar.action.reupload.label") }}
              </NButton>
              <PopConfirm
                v-if="hasCustom"
                :action="async () => handleRemove()"
                :negative-text="t('cmp.avatar.action.cancel.label')"
                :title="t('cmp.avatar.action.remove.confirm')"
              >
                <template #trigger>
                  <NButton :disabled="disabled || busy" block quaternary type="error">
                    <template #icon>
                      <IconLucideTrash2 />
                    </template>
                    {{ t("cmp.avatar.action.remove.label") }}
                  </NButton>
                </template>
              </PopConfirm>
            </div>
          </div>
        </div>

        <div v-else-if="phase === 'loading'" class="avatar-edit__center">
          <WidgetState center kind="loading" />
        </div>

        <div v-else-if="phase === 'error'" class="avatar-edit__center libci-col">
          <WidgetState
            :error="loadError"
            :message="loadError ? undefined : t('cmp.avatar.feedback.loadFailed.title')"
            center
            kind="error"
          />
          <div class="libci-row libci-actions libci-actions--fixed">
            <NButton :disabled="disabled" type="primary" @click="startSession">
              {{ t("base.action.retry.label") }}
            </NButton>
            <NButton :disabled="disabled" tertiary @click="openPicker">
              <template #icon>
                <IconLucideUpload />
              </template>
              {{ t("cmp.avatar.action.upload.label") }}
            </NButton>
          </div>
        </div>

        <div v-else class="avatar-edit__center libci-col">
          <AvatarView :id="id" :kind="kind" :name="name" :size="96" :version="0" />
          <NButton :aria-busy="uploading || undefined" :disabled="busy || disabled" type="primary" @click="openPicker">
            <template #icon>
              <LoadingDotsFade v-if="uploading" />
              <IconLucideUpload v-else />
            </template>
            {{ t("cmp.avatar.action.upload.label") }}
          </NButton>
        </div>
      </div>

      <template #footer>
        <div class="libci-row libci-actions libci-actions--fixed">
          <NButton
            v-if="phase === 'crop'"
            :aria-busy="applying || undefined"
            :disabled="busy || disabled"
            type="primary"
            @click="handleApply"
          >
            <template #icon>
              <LoadingDotsFade v-if="applying" />
              <IconLucideCheck v-else />
            </template>
            {{ t("cmp.avatar.action.apply.label") }}
          </NButton>
          <div class="libci-row__grow" />
          <NButton v-if="phase === 'crop'" :disabled="busy" quaternary @click="close">
            <template #icon>
              <IconLucideX />
            </template>
            {{ t("cmp.avatar.action.cancel.label") }}
          </NButton>
        </div>
      </template>

      <input ref="fileInput" accept="image/*" style="display: none" type="file" @change="onFileChange" />
    </NDrawerContent>
  </NDrawer>
</template>

<style scoped>
.avatar-edit__host {
  width: 100%;
}

.avatar-edit__center {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-md);
  padding: var(--space-section) 0;
}

.avatar-edit__hint {
  margin: 0;
  text-align: center;
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
}

.avatar-edit__preview {
  width: 96px;
  height: 96px;
  flex: none;
  border-radius: 50%;
  overflow: hidden;
  background: var(--libci-color-bg-hover);
  box-shadow: 0 0 0 1px var(--libci-color-border);
}

.avatar-edit__preview-inner {
  transform-origin: top left;
}

.avatar-edit__preview-inner img {
  display: block;
}

.avatar-edit__preview-actions {
  align-items: stretch;
}
</style>
