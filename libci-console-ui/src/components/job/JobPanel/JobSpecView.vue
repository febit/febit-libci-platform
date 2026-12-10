<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { JobSpec } from "@/api/schema";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideAlertTriangle from "~icons/lucide/alert-triangle";
import IconLucideBox from "~icons/lucide/box";
import IconLucideClock from "~icons/lucide/clock";
import IconLucideDatabase from "~icons/lucide/database";
import IconLucideFileText from "~icons/lucide/file-text";
import IconLucideFingerprint from "~icons/lucide/fingerprint";
import IconLucideGitBranch from "~icons/lucide/git-branch";
import IconLucideKeyRound from "~icons/lucide/key-round";
import IconLucideListChecks from "~icons/lucide/list-checks";
import IconLucideMapPin from "~icons/lucide/map-pin";
import IconLucidePackage from "~icons/lucide/package";
import IconLucidePercent from "~icons/lucide/percent";
import IconLucidePlay from "~icons/lucide/play";
import IconLucideRocket from "~icons/lucide/rocket";
import IconLucideServer from "~icons/lucide/server";
import IconLucideShieldCheck from "~icons/lucide/shield-check";
import IconLucideSplit from "~icons/lucide/split";
import IconLucideTag from "~icons/lucide/tag";
import IconLucideWorkflow from "~icons/lucide/workflow";
import { asList, asRecord, asText, varValueText } from "@/domain/job-spec";
import hljs from "@/shared/utils/highlight";
import JobSpecParallelView from "./JobSpecParallelView.vue";
import JobSpecRulesView from "./JobSpecRulesView.vue";
import { whenIcon } from "./whenMeta";

const props = defineProps<{ spec: JobSpec }>();

const { t } = useI18n();

const WHEN_LABELS: Record<string, { label: string; desc: string; tone: "on" | "info" | "warn" | "off" }> = {
  on_success: {
    label: t("entity.jobSpec.props.when.onSuccess.label"),
    desc: t("entity.jobSpec.props.when.onSuccess.desc"),
    tone: "on",
  },
  on_failure: {
    label: t("entity.jobSpec.props.when.onFailure.label"),
    desc: t("entity.jobSpec.props.when.onFailure.desc"),
    tone: "warn",
  },
  always: {
    label: t("entity.jobSpec.props.when.always.label"),
    desc: t("entity.jobSpec.props.when.always.desc"),
    tone: "on",
  },
  manual: {
    label: t("entity.jobSpec.props.when.manual.label"),
    desc: t("entity.jobSpec.props.when.manual.desc"),
    tone: "info",
  },
  delayed: {
    label: t("entity.jobSpec.props.when.delayed.label"),
    desc: t("entity.jobSpec.props.when.delayed.desc"),
    tone: "info",
  },
  never: {
    label: t("entity.jobSpec.props.when.never.label"),
    desc: t("entity.jobSpec.props.when.never.desc"),
    tone: "off",
  },
};

function whenInfo(when: unknown): { label: string; desc: string; tone: string } {
  const key = typeof when === "string" ? when : "";
  const known = WHEN_LABELS[key];
  if (known) {
    return known;
  }
  if (key) {
    return { label: key, desc: "", tone: "on" };
  }
  return {
    label: t("entity.jobSpec.props.when.default.label"),
    desc: t("entity.jobSpec.props.when.default.desc"),
    tone: "on",
  };
}

const ENV_ACTION: Record<string, string> = {
  prepare: t("entity.jobSpec.props.environment.prepare.label"),
  start: t("entity.jobSpec.props.environment.start.label"),
  stop: t("entity.jobSpec.props.environment.stop.label"),
};

function envActionLabel(action: unknown): string {
  const key = asText(action);
  return ENV_ACTION[key] ?? key;
}

const CACHE_POLICY: Record<string, string> = {
  "pull": t("entity.jobSpec.props.cache.pull.label"),
  "push": t("entity.jobSpec.props.cache.push.label"),
  "pull-push": t("entity.jobSpec.props.cache.pullPush.label"),
};

function cachePolicyLabel(policy: unknown): string {
  const key = asText(policy);
  return CACHE_POLICY[key] ?? key;
}

function secretType(secret: unknown): string {
  const payload = asRecord(secret);
  if (!payload) {
    return "?";
  }
  return Object.keys(payload)[0] ?? "?";
}

function secretDetail(secret: unknown): string {
  const kind = secretType(secret);
  const payload = asRecord(secret)?.[kind] as Record<string, unknown> | undefined;
  if (kind === "VAULT") {
    return `engine=${asText(payload?.engine)}  path=${asText(payload?.path)}  field=${asText(payload?.field)}`;
  }
  if (kind === "FILE") {
    return `url=${asText(payload?.url)}`;
  }
  return Object.entries(asRecord(secret) ?? {})
    .map(([key, value]) => `${key}=${asText(value)}`)
    .join("  ");
}

function highlightShell(code: string): string {
  return hljs.highlight(code, { language: "bash" }).value;
}

function depLabel(dependency: unknown): string {
  return typeof dependency === "string" ? dependency : asText(asRecord(dependency)?.job ?? dependency);
}

function depNoArtifacts(dependency: unknown): boolean {
  return asRecord(dependency)?.artifacts === false;
}

const tags = computed(() => asList(props.spec.tags));
const imageName = computed<string | null>(() => {
  const image = props.spec.image as { name?: string } | string | undefined;
  if (!image) {
    return null;
  }
  return typeof image === "string" ? image : (image.name ?? null);
});
const imageEntrypoint = computed<string | null>(() => {
  const image = props.spec.image as { entrypoint?: string[] } | undefined;
  return image && Array.isArray(image.entrypoint) ? image.entrypoint.join(" ") : null;
});
const servicesList = computed<{ name?: string; alias?: string; command?: unknown }[]>(() =>
  Array.isArray(props.spec.services)
    ? (props.spec.services as { name?: string; alias?: string; command?: unknown }[])
    : [],
);

const timeout = computed(() => props.spec.timeout);
const variables = computed(() => props.spec.variables as Record<string, unknown> | undefined);
const hooks = computed(() => props.spec.hooks);

const when = computed(() => props.spec.when);
const allowFailure = computed(() => props.spec.allow_failure);
const allowFailureOn = computed(() => {
  const value = allowFailure.value;
  return typeof value === "boolean" ? value : (value?.value ?? false);
});
const allowFailureCodes = computed(() => {
  const value = allowFailure.value;
  if (value && typeof value === "object" && Array.isArray(value.exit_codes)) {
    return value.exit_codes;
  }
  return [];
});

const retry = computed(() => props.spec.retry);
const dependencies = computed(() => {
  const deps = props.spec.dependencies as unknown[] | undefined;
  if (Array.isArray(deps) && deps.length) {
    return deps;
  }
  const needs = props.spec.needs as unknown[] | undefined;
  return Array.isArray(needs) && needs.length ? needs : undefined;
});
const parallel = computed(() => props.spec.parallel);
const rules = computed(() => props.spec.rules);
const interruptible = computed(() => props.spec.interruptible);
const manualConfirmation = computed(() => props.spec.manual_confirmation);
const resourceGroup = computed(() => props.spec.resource_group);
const startIn = computed(() => props.spec.start_in);

const environment = computed(() => props.spec.environment);
const envObj = computed<JobSpec.Env | null>(() => {
  const env = props.spec.environment;
  return env && typeof env === "object" ? env : null;
});

const artifacts = computed(() => props.spec.artifacts);
const cache = computed(() => props.spec.cache);
const release = computed(() => props.spec.release);
const trigger = computed(() => props.spec.trigger);
const secrets = computed(() => props.spec.secrets);
const pages = computed(() => props.spec.pages);
const idTokens = computed(() => props.spec.id_tokens);
const coverage = computed(() => props.spec.coverage);

const scriptSections = [
  { label: t("entity.jobSpec.props.beforeScript.label"), key: "before_script" },
  { label: t("entity.jobSpec.props.script.label"), key: "script" },
  { label: t("entity.jobSpec.props.afterScript.label"), key: "after_script" },
] as const;

function hasSection(key: (typeof scriptSections)[number]["key"]): boolean {
  const section = props.spec[key];
  return Array.isArray(section) && section.length > 0;
}

const hasScripts = computed(() => scriptSections.some(section => hasSection(section.key)));
const activeScriptSections = computed(() => scriptSections.filter(section => hasSection(section.key)));

function present(v: unknown): boolean {
  if (v == null) {
    return false;
  }
  if (Array.isArray(v)) {
    return v.length > 0;
  }
  if (typeof v === "object") {
    return Object.keys(v as object).length > 0;
  }
  return true;
}

const executionKeys = ["tags", "image", "services", "timeout", "variables", "hooks"] as (keyof JobSpec)[];
const flowKeys = [
  "when",
  "allow_failure",
  "retry",
  "dependencies",
  "needs",
  "parallel",
  "rules",
  "interruptible",
  "manual_confirmation",
  "resource_group",
  "start_in",
] as (keyof JobSpec)[];
const deliveryKeys = [
  "environment",
  "artifacts",
  "cache",
  "release",
  "trigger",
  "secrets",
  "pages",
  "id_tokens",
  "coverage",
] as (keyof JobSpec)[];

function countGroup(keys: readonly (keyof JobSpec)[], scripts = false): number {
  let n = keys.reduce((acc, k) => acc + (present(props.spec[k]) ? 1 : 0), 0);
  if (scripts && hasScripts.value) {
    n += 1;
  }
  return n;
}

const execCount = computed(() => countGroup(executionKeys, true));
const flowCount = computed(() => countGroup(flowKeys));
const deliveryCount = computed(() => countGroup(deliveryKeys));
</script>

<template>
  <div class="libci-job-spec-visual">
    <NCollapse :default-expanded-names="['execution', 'flow', 'delivery']" class="libci-job-spec-view-collapse">
      <NCollapseItem class="libci-job-spec-view-item libci-job-spec-view-item--exec" name="execution">
        <template #header>
          <div class="libci-job-spec-view-header">
            <span class="libci-job-spec-view-title">
              <NIcon class="libci-job-spec-view-group-icon"><IconLucidePlay /></NIcon>
              {{ t("entity.jobSpec.section.exec.label") }}
            </span>
            <span class="libci-job-spec-view-subtitle">{{ t("entity.jobSpec.section.exec.sub.label") }}</span>
          </div>
        </template>
        <template #header-extra>
          <span class="libci-job-spec-view-count">{{ execCount }}</span>
        </template>

        <div class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >image<i :data-cap="t('entity.jobSpec.props.image.label')" class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <NIcon class="libci-job-spec-view-value-icon">
              <IconLucideBox />
            </NIcon>
            <template v-if="typeof spec.image === 'string'">
              <ColorTag :label="spec.image" :bordered="false" strong />
            </template>
            <template v-else-if="imageName">
              <ColorTag :label="imageName" :bordered="false" strong />
              <code v-if="imageEntrypoint" class="libci-code-inline">entrypoint：{{ imageEntrypoint }}</code>
            </template>
            <span v-else class="libci-job-spec-view-empty">{{ t("entity.jobSpec.empty.notSpecified") }}</span>
          </div>
        </div>

        <div v-if="servicesList.length" class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >services<i :data-cap="t('entity.jobSpec.props.services.label')" class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <NIcon class="libci-job-spec-view-value-icon">
              <IconLucideServer />
            </NIcon>
            <div v-for="s in servicesList" :key="asText(s.name)" class="libci-job-spec-view-service">
              <ColorTag :label="asText(s.name)" :bordered="false" size="small" />
              <span v-if="s.alias" class="libci-job-spec-view-service-meta"
                >{{ t("entity.jobPlan.props.alias.label") }} {{ asText(s.alias) }}</span
              >
              <code v-if="s.command" class="libci-code-inline">{{ asList(s.command).join(" ") }}</code>
            </div>
          </div>
        </div>

        <div class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >timeout<i :data-cap="t('entity.jobSpec.props.timeout.label')" class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <NIcon class="libci-job-spec-view-value-icon">
              <IconLucideClock />
            </NIcon>
            <span v-if="timeout != null" class="libci-job-spec-view-emphasis">{{ asText(timeout) }}</span>
            <span v-else class="libci-job-spec-view-empty">{{ t("entity.jobSpec.empty.notSpecified") }}</span>
          </div>
        </div>

        <div class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >variables<i :data-cap="t('entity.jobSpec.props.variables.label')" class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <template v-if="variables && Object.keys(variables).length">
              <div v-for="[k, v] in Object.entries(variables)" :key="k" class="libci-job-spec-view-var">
                <code class="libci-job-spec-view-var-name">{{ k }}</code>
                <span v-if="typeof v !== 'object' || v === null" class="libci-job-spec-view-var-value">{{
                  asText(v)
                }}</span>
                <code v-else class="libci-code-inline libci-job-spec-view-var-json">{{ varValueText(v) }}</code>
              </div>
            </template>
            <span v-else class="libci-job-spec-view-empty">{{ t("entity.jobSpec.empty.notSpecified") }}</span>
          </div>
        </div>

        <div class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >scripts<i :data-cap="t('entity.jobSpec.props.scripts.label')" class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <template v-if="activeScriptSections.length">
              <div v-for="s in activeScriptSections" :key="s.key" class="libci-job-spec-view-script">
                <div class="libci-job-spec-view-script-head">
                  <span class="libci-job-spec-view-script-dot" />
                  {{ s.label }}
                </div>
                <pre
                  class="libci-job-spec-view-code hljs"
                  v-html="highlightShell((spec[s.key] as string[]).join('\n'))"
                />
              </div>
            </template>
            <span v-else class="libci-job-spec-view-empty">{{ t("entity.jobSpec.empty.notSpecified") }}</span>
          </div>
        </div>

        <div v-if="hooks?.pre_get_sources_script?.length" class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label">pre_get_sources_script</span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <pre
              class="libci-job-spec-view-code hljs"
              v-html="highlightShell(hooks.pre_get_sources_script.join('\n'))"
            />
          </div>
        </div>
      </NCollapseItem>

      <NCollapseItem class="libci-job-spec-view-item libci-job-spec-view-item--flow" name="flow">
        <template #header>
          <div class="libci-job-spec-view-header">
            <span class="libci-job-spec-view-title">
              <NIcon class="libci-job-spec-view-group-icon"><IconLucideWorkflow /></NIcon>
              {{ t("entity.jobSpec.section.flow.label") }}
            </span>
            <span class="libci-job-spec-view-subtitle">{{ t("entity.jobSpec.section.flow.sub.label") }}</span>
          </div>
        </template>
        <template #header-extra>
          <span class="libci-job-spec-view-count">{{ flowCount }}</span>
        </template>

        <div class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >tags<i :data-cap="t('entity.jobSpec.props.tags.label')" class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <template v-if="tags.length">
              <ColorTag
                v-for="tag in tags"
                :key="tag"
                :label="tag"
                :bordered="false"
                class="libci-job-spec-view-tag-key"
                size="small"
              />
            </template>
            <span v-else class="libci-job-spec-view-empty">{{ t("entity.jobSpec.empty.notSpecified") }}</span>
          </div>
        </div>

        <div class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >when<i v-if="whenInfo(when).desc" :data-cap="whenInfo(when).desc" class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <template v-if="when != null">
              <span :class="`libci-bool-chip--${whenInfo(when).tone}`" class="libci-bool-chip libci-job-spec-view-bool">
                <NIcon :size="13"><component :is="whenIcon(when)" /></NIcon>
                {{ whenInfo(when).label }}
              </span>
            </template>
            <span v-else class="libci-job-spec-view-empty">{{
              t("entity.jobSpec.props.when.notSpecified.label")
            }}</span>
          </div>
        </div>

        <div class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label">allow_failure</span>
          <div class="libci-job-spec-view-value">
            <NTooltip v-if="allowFailure != null" trigger="hover">
              <template #trigger>
                <span
                  :class="allowFailureOn ? 'libci-bool-chip--warn' : 'libci-bool-chip--off'"
                  class="libci-bool-chip libci-job-spec-view-bool"
                >
                  <NIcon :size="13"
                    ><IconLucideAlertTriangle v-if="allowFailureOn" /><IconLucideShieldCheck v-else
                  /></NIcon>
                  {{
                    allowFailureOn
                      ? t("entity.jobSpec.props.allowFailure.label")
                      : t("feat.jobSpecView.hint.blockPipeline")
                  }}
                </span>
              </template>
              {{
                allowFailureOn
                  ? t("entity.jobSpec.props.allowFailure.noBreak.label")
                  : t("entity.jobSpec.props.allowFailure.break.label")
              }}
              <template v-if="allowFailureCodes.length">
                {{
                  t("entity.jobSpec.props.allowFailure.exitCodesIgnored.label", { codes: allowFailureCodes.join(", ") })
                }}
              </template>
            </NTooltip>
            <span v-else class="libci-job-spec-view-empty">{{ t("entity.jobSpec.empty.notSpecified") }}</span>
          </div>
        </div>

        <div class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label">retry</span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <template v-if="retry">
              <div class="libci-job-spec-view-emphasis">
                {{ t("entity.jobSpec.props.retryMax.label", { n: retry.max ?? 0 }) }}
              </div>
              <div v-if="retry.when?.length" class="libci-job-spec-view-sub">
                <span class="libci-job-spec-view-sub-label">{{
                  t("entity.jobSpec.props.trigger.condition.label")
                }}</span>
                <ColorTag v-for="w in retry.when" :key="w" :label="w" :bordered="false" size="small" />
              </div>
              <div v-if="retry.exit_codes?.length" class="libci-job-spec-view-sub">
                <span class="libci-job-spec-view-sub-label">{{ t("entity.jobAttempt.props.exitCode.label") }}</span>
                <span>{{ retry.exit_codes.join(", ") }}</span>
              </div>
            </template>
            <span v-else class="libci-job-spec-view-empty">{{ t("entity.jobSpec.empty.notSpecified") }}</span>
          </div>
        </div>

        <div class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >needs / dependencies<i
              :data-cap="t('entity.jobSpec.props.needs.label')"
              class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <template v-if="dependencies?.length">
              <ColorTag
                v-for="d in dependencies"
                :key="depLabel(d)"
                :label="depLabel(d)"
                :bordered="false"
                class="libci-job-spec-view-dep"
                size="small"
              >
                {{ depLabel(d) }}
                <span v-if="depNoArtifacts(d)" class="libci-job-spec-view-dep-note">{{
                  t("feat.jobSpecView.hint.noArtifacts")
                }}</span>
              </ColorTag>
            </template>
            <span v-else class="libci-job-spec-view-empty">{{ t("entity.jobSpec.empty.notSpecified") }}</span>
          </div>
        </div>

        <div v-if="parallel" class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label">parallel</span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <NIcon class="libci-job-spec-view-value-icon">
              <IconLucideSplit />
            </NIcon>
            <JobSpecParallelView :parallel="parallel" />
          </div>
        </div>

        <div v-if="rules" class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label">rules</span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <NIcon class="libci-job-spec-view-value-icon">
              <IconLucideListChecks />
            </NIcon>
            <JobSpecRulesView :rules="rules" />
          </div>
        </div>

        <div v-if="startIn != null" class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >start_in<i :data-cap="t('entity.jobSpec.props.startIn.label')" class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <span class="libci-job-spec-view-emphasis">{{ asText(startIn) }}</span>
          </div>
        </div>

        <div v-if="interruptible != null" class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label">interruptible</span>
          <div class="libci-job-spec-view-value">
            <span
              :class="interruptible ? 'libci-bool-chip--on' : 'libci-bool-chip--off'"
              class="libci-bool-chip libci-job-spec-view-bool"
            >
              {{ interruptible ? t("entity.jobSpec.props.interruptible.label") : t("base.props.no") }}
            </span>
          </div>
        </div>

        <div v-if="manualConfirmation != null" class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label">manual_confirmation</span>
          <div class="libci-job-spec-view-value">
            <span
              :class="manualConfirmation ? 'libci-bool-chip--info' : 'libci-bool-chip--off'"
              class="libci-bool-chip libci-job-spec-view-bool"
            >
              {{ manualConfirmation ? t("entity.job.status.manualConfirm.label") : t("base.props.no") }}
            </span>
          </div>
        </div>

        <div v-if="resourceGroup" class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >resource_group<i
              :data-cap="t('entity.jobSpec.props.resourceGroup.label')"
              class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <span class="libci-job-spec-view-emphasis">{{ asText(resourceGroup) }}</span>
          </div>
        </div>
      </NCollapseItem>

      <NCollapseItem class="libci-job-spec-view-item libci-job-spec-view-item--delivery" name="delivery">
        <template #header>
          <div class="libci-job-spec-view-header">
            <span class="libci-job-spec-view-title">
              <NIcon class="libci-job-spec-view-group-icon"><IconLucideRocket /></NIcon>
              {{ t("entity.jobSpec.section.delivery.label") }}
            </span>
            <span class="libci-job-spec-view-subtitle">{{ t("entity.jobSpec.section.delivery.sub.label") }}</span>
          </div>
        </template>
        <template #header-extra>
          <span class="libci-job-spec-view-count">{{ deliveryCount }}</span>
        </template>

        <div class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >environment<i :data-cap="t('entity.jobSpec.props.environment.label')" class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <NIcon class="libci-job-spec-view-value-icon">
              <IconLucideMapPin />
            </NIcon>
            <template v-if="typeof environment === 'string'">
              <ColorTag :label="environment" :bordered="false" strong />
            </template>
            <template v-else-if="envObj">
              <div class="libci-job-spec-view-sub">
                <span class="libci-job-spec-view-sub-label">{{
                  t("entity.jobSpec.props.environment.name.label")
                }}</span>
                <ColorTag :label="asText(envObj.name)" :bordered="false" strong />
              </div>
              <div v-if="envObj.url" class="libci-job-spec-view-sub">
                <span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.environment.url.label") }}</span
                ><code class="libci-code-inline">{{ asText(envObj.url) }}</code>
              </div>
              <div v-if="envObj.action" class="libci-job-spec-view-sub">
                <span class="libci-job-spec-view-sub-label">{{
                  t("entity.jobSpec.props.environment.action.label")
                }}</span>
                <NTag :bordered="false" size="small" type="success">
                  {{ envActionLabel(envObj.action) }}
                </NTag>
              </div>
              <div v-if="envObj.on_stop" class="libci-job-spec-view-sub">
                <span class="libci-job-spec-view-sub-label">{{
                  t("entity.jobSpec.props.environment.stopTask.label")
                }}</span
                ><code class="libci-code-inline">{{ asText(envObj.on_stop) }}</code>
              </div>
              <div v-if="envObj.auto_stop_in" class="libci-job-spec-view-sub">
                <span class="libci-job-spec-view-sub-label">{{ t("base.props.autoStop") }}</span
                ><span>{{ asText(envObj.auto_stop_in) }}</span>
              </div>
              <div v-if="envObj.deployment_tier" class="libci-job-spec-view-sub">
                <span class="libci-job-spec-view-sub-label">{{ t("base.props.tier") }}</span>
                <ColorTag :label="asText(envObj.deployment_tier)" :bordered="false" size="small" />
              </div>
            </template>
            <span v-else class="libci-job-spec-view-empty">{{ t("entity.jobSpec.empty.notSpecified") }}</span>
          </div>
        </div>

        <div v-if="artifacts" class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >artifacts<i :data-cap="t('entity.jobSpec.props.artifacts.label')" class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <NIcon class="libci-job-spec-view-value-icon">
              <IconLucidePackage />
            </NIcon>
            <div v-if="asRecord(artifacts)?.paths" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.artifacts.paths.label") }}</span>
              <ColorTag
                v-for="p in asList(asRecord(artifacts)?.paths)"
                :key="p"
                :label="p"
                :bordered="false"
                size="small"
              />
            </div>
            <div v-if="asRecord(artifacts)?.exclude" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.artifacts.exclude.label") }}</span>
              <ColorTag
                v-for="p in asList(asRecord(artifacts)?.exclude)"
                :key="p"
                :label="p"
                :bordered="false"
                size="small"
              />
            </div>
            <div v-if="asRecord(artifacts)?.reports" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.artifacts.reports.label") }}</span>
              <ColorTag
                v-for="p in asList(asRecord(artifacts)?.reports)"
                :key="p"
                :label="p"
                :bordered="false"
                size="small"
              />
            </div>
            <div v-if="asRecord(artifacts)?.expire_in" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.artifacts.expire.label") }}</span
              ><span>{{ asText(asRecord(artifacts)?.expire_in) }}</span>
            </div>
            <div v-if="asRecord(artifacts)?.when" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{
                t("entity.jobSpec.props.artifacts.collectWhen.label")
              }}</span
              ><span>{{ asText(asRecord(artifacts)?.when) }}</span>
            </div>
            <div v-if="asRecord(artifacts)?.name" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{
                t("entity.jobSpec.props.artifacts.archiveName.label")
              }}</span
              ><span>{{ asText(asRecord(artifacts)?.name) }}</span>
            </div>
            <div v-if="asRecord(artifacts)?.untracked === true" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.untrackedFiles.label") }}</span
              ><span>{{ t("entity.job.props.included.label") }}</span>
            </div>
            <div v-if="asRecord(artifacts)?.public === false" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("base.props.visibility") }}</span
              ><span>{{ t("feat.jobSpecView.hint.membersOnly") }}</span>
            </div>
          </div>
        </div>

        <div v-if="cache" class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >cache<i :data-cap="t('entity.jobSpec.props.cache.label')" class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <NIcon class="libci-job-spec-view-value-icon">
              <IconLucideDatabase />
            </NIcon>
            <div v-if="asRecord(cache)?.paths" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.cache.paths.label") }}</span>
              <ColorTag
                v-for="p in asList(asRecord(cache)?.paths)"
                :key="p"
                :label="p"
                :bordered="false"
                size="small"
              />
            </div>
            <div v-if="asRecord(cache)?.key" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.cache.key.label") }}</span>
              <code class="libci-code-inline">{{ asText(asRecord(cache)?.key) }}</code>
            </div>
            <div v-if="asRecord(cache)?.policy" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.cache.policy.label") }}</span>
              <ColorTag :label="cachePolicyLabel(asRecord(cache)?.policy)" :bordered="false" size="small" />
            </div>
            <div v-if="asRecord(cache)?.when" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.cache.when.label") }}</span
              ><span>{{ asText(asRecord(cache)?.when) }}</span>
            </div>
            <div v-if="asRecord(cache)?.untracked === true" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.untrackedFiles.label") }}</span
              ><span>{{ t("entity.job.props.included.label") }}</span>
            </div>
          </div>
        </div>

        <div v-if="release" class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >release<i :data-cap="t('entity.jobSpec.props.release.label')" class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <NIcon class="libci-job-spec-view-value-icon">
              <IconLucideTag />
            </NIcon>
            <div v-if="asRecord(release)?.tag_name" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.release.tag.label") }}</span>
              <ColorTag :label="asText(asRecord(release)?.tag_name)" :bordered="false" strong />
            </div>
            <div v-if="asRecord(release)?.name" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("base.props.name") }}</span
              ><span>{{ asText(asRecord(release)?.name) }}</span>
            </div>
            <div v-if="asRecord(release)?.description" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{
                t("entity.jobSpec.props.release.description.label")
              }}</span
              ><span>{{ asText(asRecord(release)?.description) }}</span>
            </div>
            <div v-if="asRecord(release)?.ref" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.release.ref.label") }}</span
              ><span>{{ asText(asRecord(release)?.ref) }}</span>
            </div>
            <div v-if="asRecord(release)?.milestones" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{
                t("entity.jobSpec.props.release.milestones.label")
              }}</span>
              <ColorTag
                v-for="m in asList(asRecord(release)?.milestones)"
                :key="m"
                :label="m"
                :bordered="false"
                size="small"
              />
            </div>
          </div>
        </div>

        <div v-if="trigger" class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >trigger<i :data-cap="t('entity.jobSpec.props.trigger.label')" class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <NIcon class="libci-job-spec-view-value-icon">
              <IconLucideGitBranch />
            </NIcon>
            <div v-if="asRecord(trigger)?.project" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.trigger.project.label") }}</span
              ><code class="libci-code-inline">{{ asText(asRecord(trigger)?.project) }}</code>
            </div>
            <div v-if="asRecord(trigger)?.branch" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.trigger.branch.label") }}</span
              ><span>{{ asText(asRecord(trigger)?.branch) }}</span>
            </div>
            <div v-if="asRecord(trigger)?.strategy" class="libci-job-spec-view-sub">
              <span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.trigger.strategy.label") }}</span
              ><span>{{ asText(asRecord(trigger)?.strategy) }}</span>
            </div>
          </div>
        </div>

        <div v-if="secrets" class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >secrets<i :data-cap="t('entity.jobSpec.props.secrets.label')" class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <NIcon class="libci-job-spec-view-value-icon">
              <IconLucideKeyRound />
            </NIcon>
            <div
              v-for="[name, val] in Object.entries(asRecord(secrets) ?? {})"
              :key="name"
              class="libci-job-spec-view-secret"
            >
              <code class="libci-job-spec-view-var-name">{{ name }}</code>
              <NTag :bordered="false" size="small" type="warning">
                {{ secretType(val) }}
              </NTag>
              <code class="libci-code-inline">{{ secretDetail(val) }}</code>
            </div>
          </div>
        </div>

        <div v-if="pages" class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label">pages</span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <NIcon class="libci-job-spec-view-value-icon">
              <IconLucideFileText />
            </NIcon>
            <span>{{ t("entity.jobSpec.props.pages.publish.label") }}</span>
            <span v-if="asRecord(spec.pages)?.path_prefix" class="libci-job-spec-view-sub"
              ><span class="libci-job-spec-view-sub-label">{{ t("entity.jobSpec.props.pages.pathPrefix.label") }}</span
              ><code class="libci-code-inline">{{ asText(asRecord(spec.pages)?.path_prefix) }}</code></span
            >
          </div>
        </div>

        <div v-if="idTokens" class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >id_tokens<i :data-cap="t('entity.jobSpec.props.idTokens.label')" class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <NIcon class="libci-job-spec-view-value-icon">
              <IconLucideFingerprint />
            </NIcon>
            <div
              v-for="[name, val] in Object.entries(asRecord(idTokens) ?? {})"
              :key="name"
              class="libci-job-spec-view-secret"
            >
              <code class="libci-job-spec-view-var-name">{{ name }}</code>
              <span class="libci-job-spec-view-sub-label">aud</span>
              <code class="libci-code-inline">{{ asText(asRecord(val)?.aud) }}</code>
            </div>
          </div>
        </div>

        <div v-if="coverage" class="libci-job-spec-view-row">
          <span class="libci-job-spec-view-label"
            >coverage<i :data-cap="t('entity.jobSpec.props.coverage.label')" class="libci-job-spec-view-caption"
          /></span>
          <div class="libci-job-spec-view-value libci-job-spec-view-value--block">
            <NIcon class="libci-job-spec-view-value-icon">
              <IconLucidePercent />
            </NIcon>
            <code class="libci-code-inline">{{ asText(coverage) }}</code>
          </div>
        </div>
      </NCollapseItem>
    </NCollapse>
  </div>
</template>

<style scoped>
.libci-job-spec-visual {
  padding: var(--space-md) var(--space-md);
}

.libci-job-spec-visual :deep(.n-tag) {
  border-radius: var(--radius-sm);
}

.libci-job-spec-view-collapse :deep(.n-collapse-item) {
  margin-bottom: var(--space-sm);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-md);
  overflow: hidden;
  background: var(--libci-color-bg-elevated);
  box-shadow: var(--libci-color-shadow-sm);

  --n-arrow-color: var(--jsv-accent);
}

.libci-job-spec-view-collapse :deep(.n-collapse-item):last-child {
  margin-bottom: 0;
}

.libci-job-spec-view-collapse :deep(.n-collapse-item__header) {
  position: relative;
  min-height: 38px;
  padding: var(--space-sm) var(--space-md) var(--space-sm) var(--space-sm);
  font-size: var(--text-base);
  font-weight: 600;
  background: var(--jsv-accent-soft);
  border-left: 3px solid var(--jsv-accent);
  border-bottom: 1px solid transparent;
  transition: filter var(--transition-base) var(--ease-standard);
}

.libci-job-spec-view-collapse :deep(.n-collapse-item:first-child > .n-collapse-item__header) {
  padding-top: var(--space-sm);
}

.libci-job-spec-view-collapse :deep(.n-collapse-item__header:hover) {
  filter: brightness(0.98);
}

.libci-job-spec-view-collapse :deep(.n-collapse-item--active) .n-collapse-item__header {
  border-bottom-color: var(--libci-color-border);
  border-bottom-left-radius: 0;
}

.libci-job-spec-view-collapse :deep(.n-collapse-item__content-inner) {
  padding: var(--space-xs) var(--space-md) var(--space-md);
}

.libci-job-spec-view-item--exec {
  --jsv-accent: var(--libci-color-primary);
  --jsv-accent-soft: var(--libci-color-primary-soft);
  --n-arrow-color: var(--libci-color-primary);
}

.libci-job-spec-view-item--flow {
  --jsv-accent: var(--libci-color-info);
  --jsv-accent-soft: var(--libci-color-info-bg);
  --n-arrow-color: var(--libci-color-info);
}

.libci-job-spec-view-item--delivery {
  --jsv-accent: var(--libci-color-success);
  --jsv-accent-soft: var(--libci-color-success-bg);
  --n-arrow-color: var(--libci-color-success);
}

.libci-job-spec-view-title {
  display: inline-flex;
  align-items: center;
  gap: var(--space-sm);
  color: var(--libci-color-text-primary);
}

.libci-job-spec-view-group-icon {
  flex: none;
  font-size: var(--text-15);
  color: var(--jsv-accent);
}

.libci-job-spec-view-header {
  display: flex;
  flex-flow: row wrap;
  align-items: center;
  gap: var(--space-sm);
  min-width: 0;
}

.libci-job-spec-view-subtitle {
  font-size: var(--text-xs);
  font-weight: 400;
  color: var(--libci-color-text-tertiary);
  letter-spacing: 0.01em;
}

.libci-job-spec-view-subtitle::before {
  content: "·";
  margin-right: var(--space-sm);
  color: var(--libci-color-text-tertiary);
}

.libci-job-spec-view-value-icon {
  flex: none;
  line-height: 20px;
  font-size: var(--text-md);
  color: var(--jsv-accent);
  opacity: 0.85;
}

.libci-job-spec-view-value--block:has(.libci-job-spec-view-value-icon) {
  display: grid;
  grid-template-columns: 16px minmax(0, 1fr);
  column-gap: var(--space-sm);
  align-items: start;
}

.libci-job-spec-view-value--block:has(.libci-job-spec-view-value-icon) > .libci-job-spec-view-value-icon {
  grid-column: 1;
  grid-row: 1;
  align-self: start;
  margin-top: 1px;
}

.libci-job-spec-view-value--block:has(.libci-job-spec-view-value-icon) > :not(.libci-job-spec-view-value-icon) {
  grid-column: 2;
  min-width: 0;
  justify-self: start;
}

.libci-job-spec-view-value--block:has(.libci-job-spec-view-value-icon) > .libci-job-spec-view-sub,
.libci-job-spec-view-value--block:has(.libci-job-spec-view-value-icon) > .libci-job-spec-view-code,
.libci-job-spec-view-value--block:has(.libci-job-spec-view-value-icon) > .libci-job-spec-view-script,
.libci-job-spec-view-value--block:has(.libci-job-spec-view-value-icon) > .libci-job-spec-view-var,
.libci-job-spec-view-value--block:has(.libci-job-spec-view-value-icon) > .libci-job-spec-view-secret,
.libci-job-spec-view-value--block:has(.libci-job-spec-view-value-icon) > .libci-job-spec-view-service {
  justify-self: stretch;
  width: 100%;
}

.libci-job-spec-view-count {
  min-width: 18px;
  padding: 0 var(--space-6);
  height: 18px;
  line-height: 18px;
  text-align: center;
  font-size: var(--text-xs);
  font-weight: 600;
  color: var(--jsv-accent);
  background: var(--libci-color-bg-elevated);
  border: 1px solid var(--jsv-accent-soft);
  border-radius: var(--radius-pill);
}

.libci-job-spec-view-row {
  display: flex;
  align-items: flex-start;
  gap: var(--space-lg);
  padding: var(--space-sm) var(--space-xs);
  border-bottom: 1px solid var(--libci-color-border);
  transition: background-color var(--transition-base) var(--ease-standard);
}

.libci-job-spec-view-row:last-child {
  border-bottom: none;
}

.libci-job-spec-view-row:hover {
  background: var(--libci-color-surface-muted);
}

.libci-job-spec-view-label {
  position: relative;
  flex: 0 0 124px;
  color: var(--libci-color-text-secondary);
  font-family: var(--font-mono);
  font-size: var(--text-sm);
  font-weight: 500;
  line-height: 22px;
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
  padding-top: 1px;
  overflow-wrap: break-word;
}

.libci-job-spec-view-value {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-xs) var(--space-sm);
  font-size: var(--text-base);
  line-height: 22px;
}

.libci-job-spec-view-value--block {
  flex-direction: column;
  align-items: flex-start;
  gap: var(--space-xs);
  line-height: normal;
}

.libci-job-spec-view-value--block > .libci-job-spec-view-sub,
.libci-job-spec-view-value--block > .libci-job-spec-view-code,
.libci-job-spec-view-value--block > .libci-job-spec-view-script,
.libci-job-spec-view-value--block > .libci-job-spec-view-var,
.libci-job-spec-view-value--block > .libci-job-spec-view-secret,
.libci-job-spec-view-value--block > .libci-job-spec-view-service {
  width: 100%;
}

.libci-job-spec-view-empty {
  color: var(--libci-color-text-tertiary);
  font-style: italic;
  font-size: var(--text-sm);
}

.libci-job-spec-view-emphasis {
  color: var(--libci-color-text-primary);
  font-weight: 600;
  font-size: var(--text-base);
  align-self: flex-start;
}

.libci-job-spec-view-caption {
  position: relative;
  flex: none;
  margin-left: var(--space-2);
  display: inline-flex;
  align-items: center;
  cursor: help;
}

.libci-job-spec-view-caption::before {
  content: "?";
  flex: none;
  width: 13px;
  height: 13px;
  border: 1px solid var(--libci-color-text-tertiary);
  border-radius: 50%;
  font-size: var(--text-10);
  font-style: normal;
  font-weight: 700;
  line-height: 11px;
  text-align: center;
  color: var(--libci-color-text-tertiary);
}

.libci-job-spec-view-caption::after {
  content: attr(data-cap);
  position: absolute;
  left: 0;
  top: calc(100% + 5px);
  z-index: 3;
  width: max-content;
  max-width: 260px;
  padding: var(--space-6) var(--space-sm);
  background: var(--libci-color-bg-elevated);
  color: var(--libci-color-text-secondary);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-sm);
  box-shadow: var(--libci-color-shadow-sm);
  font-size: var(--text-sm);
  font-weight: 400;
  line-height: 1.5;
  white-space: normal;
  overflow-wrap: break-word;
  opacity: 0;
  visibility: hidden;
  transform: translateY(-2px);
  transition:
    opacity var(--transition-fast) var(--ease-standard),
    transform var(--transition-fast) var(--ease-standard),
    visibility var(--transition-fast);
  pointer-events: none;
}

.libci-job-spec-view-caption:hover::after,
.libci-job-spec-view-caption:focus-within::after {
  opacity: 1;
  visibility: visible;
  transform: translateY(0);
}

.libci-job-spec-view-sub {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: var(--space-xs) var(--space-sm);
}

.libci-job-spec-view-sub-label {
  flex: none;
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-sm);
  font-family: var(--font-mono);
  white-space: nowrap;
}

.libci-job-spec-view-var {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: var(--space-2) var(--space-sm);
  padding: var(--space-2) 0;
  border-bottom: 1px dashed var(--libci-color-border);
}

.libci-job-spec-view-var:last-child {
  border-bottom: none;
}

.libci-job-spec-view-var-name {
  flex: none;
  color: var(--libci-json-key);
  font-size: var(--text-sm);
  font-weight: 600;
}

.libci-job-spec-view-var-value {
  min-width: 0;
  color: var(--libci-color-text-primary);
  word-break: break-all;
}

.libci-job-spec-view-var-json {
  flex-basis: 100%;
}

.libci-job-spec-view-service,
.libci-job-spec-view-secret {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-6);
  padding: 1px 0;
}

.libci-job-spec-view-service-meta {
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-sm);
}

.libci-job-spec-view-bool {
  align-self: flex-start;
  cursor: default;
  gap: var(--space-xs);
}

.libci-job-spec-view-dep {
  margin: 1px 0;
}

.libci-job-spec-view-dep-note {
  margin-left: var(--space-xs);
  font-size: var(--text-xs);
  color: var(--libci-color-text-tertiary);
}

.libci-job-spec-view-tag-key {
  font-family: var(--font-mono);
}

.libci-job-spec-view-script {
  margin-bottom: var(--space-sm);
}

.libci-job-spec-view-script:last-child {
  margin-bottom: 0;
}

.libci-job-spec-view-script-head {
  display: inline-flex;
  align-items: center;
  gap: var(--space-6);
  font-size: var(--text-sm);
  font-weight: 600;
  color: var(--libci-color-text-secondary);
  margin-bottom: var(--space-xs);
}

.libci-job-spec-view-script-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--libci-color-primary);
}

.libci-job-spec-view-code {
  margin: 0;
  padding: var(--space-sm) var(--space-md);
  background: var(--libci-color-surface-muted);
  border: 1px solid var(--libci-color-border);
  border-left: 3px solid var(--libci-color-primary);
  border-radius: var(--radius-md);
  font-family: var(--font-mono);
  font-size: var(--text-sm);
  line-height: 1.55;
  white-space: pre-wrap;
  overflow-wrap: break-word;
  max-height: 320px;
  overflow: auto;
}
</style>
