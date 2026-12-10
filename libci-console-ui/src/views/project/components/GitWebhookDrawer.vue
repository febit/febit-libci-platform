<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type {
  GitEventKind,
  GitWebhook,
  GitWebhookConfigVO,
  GitWebhookCreateForm,
  GitWebhookPreviewVO,
  GitWebhookUpdateForm,
  ProtectedRef,
} from "@/api/schema";
import type { FieldRule } from "@/validation";
import { gitWebhookSchema, requiredValue } from "@/validation";
import { useDebounceFn } from "@vueuse/core";
import { NAlert, NCheckbox, NCheckboxGroup, NCollapse, NCollapseItem, NForm, NInput, NSwitch } from "naive-ui";
import { computed, provide, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import IconLucidePlus from "~icons/lucide/plus";
import IconLucideSave from "~icons/lucide/save";
import { GitWebhooksApi, WebhooksApi } from "@/api";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFetch } from "@/shared/composables/useFetch";
import { useFormAction } from "@/shared/form/useFormAction";
import { DEFAULT_MATCH_TYPE, protectedRefPatternProblem } from "@/domain/protected-ref";
import { eventBoxesOf, WEBHOOK_EVENT_OPTIONS, withEventBoxes } from "@/domain/webhook-events";
import RefRuleHint from "@/components/business/RefRuleHint.vue";
import LcInlineError from "@/shared/components/ui/LcInlineError.vue";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";
import { missingContextError } from "@/shared/http/error";
import { fromPromise } from "@/shared/source";

defineOptions({ name: "GitWebhookDrawer" });

const props = withDefaults(
  defineProps<{
    repoId: string | null;
    repoName: string | null;
    webhookId?: number | null;
  }>(),
  { webhookId: null },
);

const emit = defineEmits<{ (e: "saved"): void }>();

const show = defineModel<boolean>("show", { required: true });

const { t } = useI18n();
const { message } = useFeedback();

interface RefRule {
  pattern: string;
  matchType: ProtectedRef["matchType"];
}

interface WebhookForm {
  repoId: string | null;
  name: string;
  enabled: boolean;
  events: GitEventKind[];
  refsInclude: RefRule[];
  refsExclude: RefRule[];
}

function emptyRefRule(): RefRule {
  return { pattern: "", matchType: DEFAULT_MATCH_TYPE };
}

function defaultForm(): WebhookForm {
  return {
    repoId: null,
    name: "",
    enabled: true,
    events: ["push"],
    refsInclude: [emptyRefRule()],
    refsExclude: [emptyRefRule()],
  };
}

function parseRefs(v: ProtectedRef[] | null | undefined): RefRule[] {
  if (!v?.length) {
    return [emptyRefRule()];
  }
  return v.map(r => ({ pattern: r.pattern ?? "", matchType: r.matchType ?? DEFAULT_MATCH_TYPE }));
}

function toRefs(rules: RefRule[]): ProtectedRef[] {
  return rules.filter(r => r.pattern.trim()).map(r => ({ pattern: r.pattern, matchType: r.matchType }));
}

function toForm(w: GitWebhook): WebhookForm {
  return {
    repoId: props.repoId,
    name: w.name ?? "",
    enabled: w.enabled ?? true,
    events: (w.events ?? []) as GitEventKind[],
    refsInclude: parseRefs(w.refsInclude),
    refsExclude: parseRefs(w.refsExclude),
  };
}

const isCreate = computed(() => props.webhookId == null);

// Must stay declared before the form model: the draft id reads it.
const targetId = ref<number | null>(null);

// The backend stores the pattern verbatim, so an edge space silently never matches; regex validity is the backend's.
const refsRule: FieldRule = {
  required: false,
  validate: value => {
    if (!Array.isArray(value)) {
      return undefined;
    }
    for (const rule of value as RefRule[]) {
      if (protectedRefPatternProblem(rule) === "edge-space") {
        return t("validation.protectedRef.edgeSpace");
      }
    }
    return undefined;
  },
};

const form = useFormModel<WebhookForm>({
  defaultValues: defaultForm,
  schema: {
    ...gitWebhookSchema,
    repoId: [requiredValue("base.props.gitRepo")],
    refsInclude: [refsRule],
    refsExclude: [refsRule],
  },
  draft: {
    featureKey: "project-webhook",
    // The repo part must stay: it keeps creation drafts from leaking across repos.
    id: () => `${props.repoId ?? "any"}:${targetId.value ?? "new"}`,
  },
});
provide(LC_FORM_MODEL_KEY, form);

const eventBoxes = computed<(string | number)[] | null>({
  get: () => eventBoxesOf(form.value.events),
  set: raw => {
    form.value.events = withEventBoxes(form.value.events, raw ?? []);
  },
});

const entityFetch = useFetch<GitWebhook>(() => fromPromise(WebhooksApi.get({ webhookId: props.webhookId ?? 0 })), {
  immediate: false,
  errorsToCaller: true,
  onSuccess: target => {
    targetId.value = target.webhookId;
    action.reset(toForm(target));
  },
});
const loading = computed(() => entityFetch.loading.value);
const loadError = computed(() => entityFetch.error.value);

function loadEntity(): Promise<unknown> {
  targetId.value = null;
  if (isCreate.value) {
    action.reset({ ...defaultForm(), repoId: props.repoId });
    return Promise.resolve();
  }
  return entityFetch.run();
}

function load(ctx?: { isStale: () => boolean }): Promise<void> {
  return loadEntity()
    .then(() => {
      if (ctx?.isStale()) {
        return undefined;
      }
      return refreshPreview();
    })
    .then(() => undefined);
}

const action = useFormAction<WebhookForm, GitWebhookCreateForm | GitWebhookUpdateForm, GitWebhook | GitWebhookConfigVO>(
  form,
  {
    submit: async vars => {
      if (isCreate.value) {
        return GitWebhooksApi.create({
          // The locked repo must win over the form / draft value.
          repoId: props.repoId ?? form.value.repoId ?? "",
          body: vars as GitWebhookCreateForm,
        });
      }
      if (targetId.value == null) {
        // The button is disabled in this state, but a stray submit must fail loudly instead of calling the update endpoint.
        throw missingContextError("webhook update: missing webhookId");
      }
      return WebhooksApi.update({
        webhookId: targetId.value,
        body: vars as GitWebhookUpdateForm,
      });
    },
    build: (d): GitWebhookCreateForm | GitWebhookUpdateForm => {
      const base: GitWebhookUpdateForm = {
        name: d.name,
        events: d.events,
        refsInclude: toRefs(d.refsInclude),
        refsExclude: toRefs(d.refsExclude),
      };
      return isCreate.value ? ({ ...base, enabled: d.enabled } as GitWebhookCreateForm) : base;
    },
    onSuccess: () => {
      message({ kind: "success", message: t("entity.webhook.feedback.saved.title") });
      show.value = false;
      emit("saved");
    },
  },
);

const previewRef = ref("refs/heads/main");

// The backend applies the rules (AntPathMatcher semantics); re-deriving them here would drift.
const previewFetch = useFetch<GitWebhookPreviewVO>(
  () =>
    fromPromise(
      GitWebhooksApi.preview({
        repoId: props.repoId ?? "",
        body: {
          refsInclude: toRefs(form.value.refsInclude),
          refsExclude: toRefs(form.value.refsExclude),
          ref: previewRef.value.trim(),
        },
      }),
    ),
  { errorsToCaller: true, immediate: false },
);

/** `idle`: nothing to show yet (no ref typed); `loading` / `failed` are states of the request itself. */
type PreviewState = "invalid" | "include" | "exclude" | "none" | "loading" | "failed" | "idle";

const previewResult = computed<PreviewState>(() => {
  if (!previewRef.value.trim()) {
    return "idle";
  }
  if (previewFetch.error.value) {
    return "failed";
  }
  const vo = previewFetch.lastData.value;
  if (!vo) {
    return previewFetch.loading.value ? "loading" : "idle";
  }
  if (vo.invalidRegex) {
    return "invalid";
  }
  if (vo.result === "EXCLUDE") {
    return "exclude";
  }
  return vo.result === "INCLUDE" ? "include" : "none";
});

const refreshPreview = useDebounceFn(() => {
  if (!props.repoId || !previewRef.value.trim()) {
    return;
  }
  void previewFetch.run();
}, 200);

watch([previewRef, () => form.value.refsInclude, () => form.value.refsExclude], () => void refreshPreview(), {
  deep: true,
});

const hosts = { form };
</script>

<template>
  <LcFormDrawer
    v-model:show="show"
    :error="action.error.value"
    :form="hosts.form"
    :load="load"
    :title="t('feat.projectWebhook.title')"
    :width="720"
  >
    <WidgetState v-if="loading" kind="loading" />

    <WidgetState v-else-if="loadError" :error="loadError" :retry="loadEntity" kind="error" />

    <NForm v-else :show-feedback="false" class="libci-form-sections" label-placement="top">
      <section class="libci-form-section">
        <LcFormItem :label="t('base.props.gitRepo')" path="repoId">
          <CopyableText v-if="props.repoId" :value="props.repoName || props.repoId" />
          <GitRepoSelect
            v-else
            v-model="form.repoId"
            :placeholder="t('entity.pipeline.props.gitRepo.placeholder')"
            size="small"
          />
        </LcFormItem>

        <LcFormItem :label="t('entity.webhook.props.name.label')" path="name">
          <NInput v-model:value="form.name" :placeholder="t('entity.webhook.props.name.placeholder')" size="small" />
        </LcFormItem>

        <LcFormItem v-if="isCreate" :label="t('entity.webhook.props.enabled.label')">
          <NSwitch v-model:value="form.enabled" :round="false" />
        </LcFormItem>
      </section>

      <section class="libci-form-section">
        <h3 class="libci-form-section__title">
          {{ t("entity.webhook.props.events.label") }}
        </h3>
        <NCheckboxGroup v-model:value="eventBoxes">
          <div class="libci-grid">
            <NCheckbox v-for="opt in WEBHOOK_EVENT_OPTIONS" :key="opt.value" :value="opt.value">
              {{ t(opt.label) }}
            </NCheckbox>
          </div>
        </NCheckboxGroup>
        <p v-if="!form.enabled" class="libci-form-hint" role="status">
          {{ t("entity.webhook.status.stopped.desc") }}
        </p>
      </section>

      <section class="libci-form-section">
        <h3 class="libci-form-section__title">
          {{ t("entity.webhook.props.refs.label") }}
        </h3>
        <RefRuleHint />
        <!-- The test panel is collapsed by default: an invalid regex must still be visible before saving. -->
        <LcInlineError
          v-if="previewResult === 'invalid'"
          :message="t('feat.projectWebhook.test.preview.invalid.desc')"
        />
        <LcFormItem :label="t('entity.webhook.props.refsInclude.label')" path="refsInclude">
          <BranchMatchInput
            v-model="form.refsInclude"
            :add-label="t('entity.webhook.action.addRef.label')"
            :placeholder="t('entity.webhook.props.refs.placeholder')"
          />
        </LcFormItem>

        <LcFormItem :label="t('entity.webhook.props.refsExclude.label')" path="refsExclude">
          <BranchMatchInput
            v-model="form.refsExclude"
            :add-label="t('entity.webhook.action.addRef.label')"
            :placeholder="t('entity.webhook.props.refs.placeholder')"
          />
        </LcFormItem>

        <NCollapse :default-expanded-names="[]" class="libci-webhook__test" display-directive="show">
          <NCollapseItem :title="t('entity.webhook.action.test.label')" name="test">
            <div class="libci-stack">
              <NInput
                v-model:value="previewRef"
                :placeholder="t('feat.projectWebhook.test.preview.placeholder')"
                size="small"
              />
              <span v-if="previewResult === 'loading'" class="libci-row libci-form-hint" role="status">
                <LoadingDotsFade :size="14" />
                {{ t("feat.projectWebhook.test.preview.loading") }}
              </span>
              <LcInlineError
                v-else-if="previewResult === 'failed'"
                :error="previewFetch.error.value"
                :retry="previewFetch.retry"
              />
              <NAlert
                v-else-if="previewResult === 'include'"
                :bordered="false"
                :title="t('feat.projectWebhook.test.preview.include.desc')"
                type="success"
              />
              <NAlert
                v-else-if="previewResult === 'exclude'"
                :bordered="false"
                :title="t('feat.projectWebhook.test.preview.exclude.desc')"
                type="warning"
              />
              <!-- `invalid` is surfaced above the fields: this panel is collapsed by default. -->
              <NAlert
                v-else-if="previewResult === 'none'"
                :bordered="false"
                :title="t('feat.projectWebhook.test.preview.none.desc')"
                type="success"
              />
            </div>
          </NCollapseItem>
        </NCollapse>
      </section>
    </NForm>

    <template #footer>
      <ActionButton
        :action="action.submit"
        :disabled="!!loadError || (!isCreate && targetId == null)"
        :icon="isCreate ? IconLucidePlus : IconLucideSave"
        :label="t('entity.webhook.action.save.label')"
        size="medium"
        tone="brand"
      />
    </template>
  </LcFormDrawer>
</template>

<style scoped>
.libci-webhook__test {
  margin-top: var(--space-md);
  border: none;
}
</style>
