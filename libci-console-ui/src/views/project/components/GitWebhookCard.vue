<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { AccessDecision } from "@/domain/permission";
import type {
  GitEventLogVO,
  GitRepoBrief,
  GitWebhook,
  GitWebhookTokenVO,
  KeysetPage,
  PipelineLiteVO,
  ProtectedRef,
} from "@/api/schema";
import { NAlert, NButton } from "naive-ui";
import { computed, ref, withDefaults } from "vue";
import { useRouter } from "vue-router";
import IconLucideCopy from "~icons/lucide/copy";
import IconLucidePencil from "~icons/lucide/pencil";
import IconLucidePower from "~icons/lucide/power";
import IconLucidePowerOff from "~icons/lucide/power-off";
import IconLucideRefreshCw from "~icons/lucide/refresh-cw";
import IconLucideTrash2 from "~icons/lucide/trash-2";
import IconLucideZap from "~icons/lucide/zap";
import { WebhooksApi } from "@/api";
import { useProjectScope } from "@/composables";
import { useCopyClipboard } from "@/shared/composables/useCopyClipboard";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFetch } from "@/shared/composables/useFetch";
import { useMutation } from "@/shared/composables/useMutation";
import { ENUMS } from "@/components/meta/enums";
import { splitRepoPath } from "@/domain/git-repo";
import { DEFAULT_MATCH_TYPE } from "@/domain/protected-ref";
import { ProjScope } from "@/domain/project-scopes";
import { projectPipelinePath } from "@/router/projectRoutes";
import { formatExactTime } from "@/shared/utils/time";
import { useProjectStore } from "@/stores/project";
import GitWebhookAutoConfigDialog from "@/views/project/components/GitWebhookAutoConfigDialog.vue";

defineOptions({ name: "GitWebhookCard" });

const props = withDefaults(
  defineProps<{
    integration: GitWebhook;
    repo: GitRepoBrief | null;
    readonly?: boolean;
  }>(),
  { readonly: false },
);

const emit = defineEmits<{ (e: "edit"): void; (e: "changed"): void }>();

const { t } = useI18n();
const { copy } = useCopyClipboard();
const router = useRouter();
const projectStore = useProjectStore();

const webhookId = computed(() => props.integration.webhookId);

const canAutoConfig = computed(() => {
  const repo = props.repo;
  if (!repo?.instance?.kind?.startsWith("GITEA") || !repo.instanceId) {
    return false;
  }
  const { owner, name } = splitRepoPath(repo.path);
  return !!owner && !!name;
});
const project = useProjectScope();
const writeDecision = computed<AccessDecision>(() =>
  props.readonly ? t("feat.projectGitRepoHome.archivedReadonly") : project.can(ProjScope.GitRepoManageIntegration),
);
const autoConfigDecision = computed<AccessDecision>(() =>
  props.readonly ? t("feat.projectGitRepoHome.archivedReadonly") : project.can(ProjScope.ManageSettings),
);
const showAutoConfig = ref(false);

const EVENT_PREVIEW = 3;
const EVENT_PAGE_SIZE = 20;

const events = ref<GitEventLogVO[]>([]);
const cursor = ref<string | null>(null);
const nextAfter = ref<string | null>(null);

const eventsFetch = useFetch<KeysetPage<GitEventLogVO>>(
  () =>
    WebhooksApi.events({
      webhookId: webhookId.value,
      size: EVENT_PAGE_SIZE,
      body: { beforeId: cursor.value ?? undefined },
    }),
  {
    immediate: true,
    errorsToCaller: true,
    onSuccess: page => {
      const rows = page.rows ?? [];
      events.value = cursor.value ? [...events.value, ...rows] : rows;
      nextAfter.value = (page.nextAfter as string) ?? null;
    },
  },
);
const showAllEvents = ref(false);
const visibleEvents = computed(() => (showAllEvents.value ? events.value : events.value.slice(0, EVENT_PREVIEW)));
const eventsToggleLabel = computed(() =>
  showAllEvents.value ? t("base.action.collapse.label") : t("base.action.expand.label"),
);

const hasMore = computed(() => nextAfter.value != null);
const loadingMore = computed(() => eventsFetch.loading.value && events.value.length > 0);
const eventsError = computed(() => (events.value.length === 0 ? eventsFetch.error.value : undefined));
const loadMoreError = computed(() => (events.value.length > 0 ? (eventsFetch.error.value ?? null) : null));

function loadMore(): void {
  if (nextAfter.value == null) {
    return;
  }
  cursor.value = nextAfter.value;
  void eventsFetch.run();
}

function eventHint(event: GitEventLogVO): string {
  const parts = [event.kind, event.ref, event.responseError].filter(Boolean);
  const kind = event.originalKind;
  if (kind && kind !== event.kind) {
    parts.unshift(kind);
  }
  return parts.join(" · ");
}

function openPipeline(pipeline?: PipelineLiteVO | null): void {
  const fullPath = projectStore.fullPath;
  if (fullPath && pipeline?.id != null) {
    void router.push(projectPipelinePath(fullPath, pipeline.id));
  }
}

// Shown once: the backend never returns the token again after a reload.
const freshToken = ref<string | null>(null);

async function copyAccess(): Promise<void> {
  const value = freshToken.value;
  if (!value) {
    return;
  }
  await copy(`${props.integration.url ?? ""}\n${value}`);
}

function refRules(rules: ProtectedRef[] | null | undefined): ProtectedRef[] {
  return rules ?? [];
}

function refLabel(rule: ProtectedRef): string {
  const type = ENUMS.protectedRefMatchType[rule.matchType ?? DEFAULT_MATCH_TYPE]?.label();
  return type ? `${rule.pattern} · ${type}` : (rule.pattern ?? "");
}

const { message } = useFeedback();

const toggle = useMutation<boolean, void>(
  enabled =>
    enabled ? WebhooksApi.enable({ webhookId: webhookId.value }) : WebhooksApi.disable({ webhookId: webhookId.value }),
  {
    onSuccess: (_data, enabled) => {
      message({
        kind: "success",
        message: t(enabled ? "entity.webhook.feedback.enabled.title" : "entity.webhook.feedback.disabled.title"),
      });
      emit("changed");
    },
  },
);

async function toggleEnabled(): Promise<boolean> {
  const result = await toggle.run(!props.integration.enabled);
  return result.ok;
}

const remove = useMutation<void, void>(() => WebhooksApi.deleteById({ webhookId: webhookId.value }), {
  onSuccess: () => {
    message({ kind: "success", message: t("entity.webhook.feedback.removed.title") });
    emit("changed");
  },
});

async function removeIntegration(): Promise<boolean> {
  const result = await remove.run();
  return result.ok;
}

const rotate = useMutation<void, GitWebhookTokenVO>(() => WebhooksApi.rotateToken({ webhookId: webhookId.value }), {
  onSuccess: vo => {
    freshToken.value = vo.token ?? null;
    message({ kind: "success", message: t("entity.webhook.feedback.tokenRotated.title") });
  },
});

async function rotateToken(): Promise<boolean> {
  const result = await rotate.run();
  return result.ok;
}
</script>

<template>
  <article :class="{ 'libci-integration--disabled': !integration.enabled }" class="libci-integration">
    <header class="libci-integration__head">
      <div class="libci-integration__identity">
        <EnumDisplay :options="ENUMS.enabled" :value="integration.enabled ? 'true' : 'false'" size="small" />
        <span class="libci-integration__name">
          {{ integration.name || t("entity.webhook.props.name.default") }}
        </span>
      </div>
      <div class="libci-actions libci-actions--compact">
        <ActionButton
          :access-decision="() => writeDecision"
          :action="toggleEnabled"
          :confirm="integration.enabled"
          :confirm-title="t('entity.webhook.action.disable.confirm')"
          :icon="integration.enabled ? IconLucidePower : IconLucidePowerOff"
          :label="
            integration.enabled ? t('entity.webhook.action.disable.label') : t('entity.webhook.action.enable.label')
          "
          size="small"
          tone="neutral"
        />
        <ActionButton
          :access-decision="() => writeDecision"
          :icon="IconLucidePencil"
          :tooltip="t('entity.webhook.action.edit.tooltip')"
          size="small"
          tone="info"
          @click="emit('edit')"
        />
        <ActionButton
          :access-decision="() => writeDecision"
          :action="rotateToken"
          :confirm="true"
          :confirm-title="t('entity.webhook.action.rotate.confirm')"
          :icon="IconLucideRefreshCw"
          :label="t('entity.webhook.action.rotate.label')"
          size="small"
          tone="warning"
        />
        <ActionButton
          :access-decision="() => writeDecision"
          :action="removeIntegration"
          :confirm="true"
          :confirm-title="t('entity.webhook.action.remove.confirm')"
          :icon="IconLucideTrash2"
          :tooltip="t('entity.webhook.action.remove.label')"
          size="small"
          tone="danger"
        />
      </div>
    </header>

    <dl class="libci-integration__facts">
      <div class="libci-integration__fact">
        <dt>{{ t("entity.webhook.props.events.label") }}</dt>
        <dd>
          <EnumDisplay
            v-for="e in integration.events"
            :key="e"
            :bordered="false"
            :options="ENUMS.activityWebhookEvent"
            :value="e"
            size="small"
          />
        </dd>
      </div>
      <div class="libci-integration__fact">
        <dt>{{ t("entity.webhook.props.refsInclude.label") }}</dt>
        <dd>
          <ColorTag
            v-if="!refRules(integration.refsInclude).length"
            :label="t('entity.webhook.props.refs.any.label')"
            :bordered="false"
            size="small"
          />
          <ColorTag
            v-for="r in refRules(integration.refsInclude)"
            :key="`i:${r.pattern}`"
            :label="refLabel(r)"
            :bordered="false"
            size="small"
          />
        </dd>
      </div>
      <div class="libci-integration__fact">
        <dt>{{ t("entity.webhook.props.refsExclude.label") }}</dt>
        <dd>
          <ColorTag
            v-if="!refRules(integration.refsExclude).length"
            :label="t('entity.webhook.props.refs.any.label')"
            :bordered="false"
            size="small"
          />
          <ColorTag
            v-for="r in refRules(integration.refsExclude)"
            :key="`e:${r.pattern}`"
            :label="refLabel(r)"
            :bordered="false"
            size="small"
          />
        </dd>
      </div>
    </dl>

    <section class="libci-integration__access">
      <h3 class="libci-form-section__title libci-integration__section-title">
        {{ t("feat.projectWebhook.section.credentials") }}
      </h3>
      <div class="libci-integration__access-row">
        <span class="libci-integration__access-label">{{ t("entity.webhook.props.url.label") }}</span>
        <CopyableText :value="integration.url ?? ''" class="libci-url-value" mono />
      </div>
      <!-- No "view token" action: reading the token back would widen the leak surface. -->
      <template v-if="freshToken">
        <div class="libci-integration__access-row">
          <span class="libci-integration__access-label">{{ t("entity.webhook.props.token.label") }}</span>
          <span class="libci-url-value"> {{ freshToken }} </span>
          <ActionButton
            :can="ProjScope.GitRepoManageIntegration"
            :icon="IconLucideCopy"
            :label="t('entity.webhook.action.copyAll.label')"
            can-mode="tooltip"
            size="small"
            tone="sky"
            @click="copyAccess"
          />
          <!-- Gated on manage_settings, matching the register endpoint's own permission check. -->
          <ActionButton
            v-if="canAutoConfig"
            :access-decision="() => autoConfigDecision"
            :icon="IconLucideZap"
            :label="t('feat.projectIntegrations.autoConfig.label')"
            size="small"
            tone="indigo"
            @click="showAutoConfig = true"
          />
        </div>
        <NAlert :bordered="false" class="libci-integration__hint" type="warning">
          {{ t("entity.webhook.props.token.hint") }}
        </NAlert>
      </template>
    </section>

    <section class="libci-integration__events">
      <h3 class="libci-form-section__title libci-integration__section-title">
        <span>{{ t("feat.projectWebhook.section.events") }}</span>
        <NButton v-if="events.length > EVENT_PREVIEW" size="tiny" text @click="showAllEvents = !showAllEvents">
          {{ eventsToggleLabel }}
        </NButton>
      </h3>

      <WidgetState v-if="eventsError" :error="eventsError" :retry="eventsFetch.retry" kind="error" />
      <WidgetState v-else-if="events.length === 0" :message="t('entity.gitEventLog.empty.none')" kind="empty" />
      <ul v-else class="libci-compact-list libci-compact-list--plain">
        <li
          v-for="event in visibleEvents"
          :key="event.id"
          :title="eventHint(event)"
          class="libci-compact-item libci-compact-item--readonly"
        >
          <span class="libci-integration__event-action">{{ event.kind || "—" }}</span>
          <span class="libci-compact-title libci-truncate">{{ event.ref || "—" }}</span>
          <EnumDisplay :bordered="false" :options="ENUMS.gitEventDecision" :value="event.decision" size="tiny" />
          <NButton
            v-if="event.pipeline"
            class="libci-compact-count"
            size="tiny"
            text
            @click="openPipeline(event.pipeline)"
          >
            #{{ event.pipeline.iid }}
          </NButton>
          <span class="libci-compact-time">{{ formatExactTime(event.createdAt) }}</span>
        </li>
      </ul>

      <LoadMoreBar
        v-if="showAllEvents && hasMore"
        :error="loadMoreError"
        :has-more="hasMore"
        :label="t('entity.gitEventLog.loadMore.label')"
        :loading="loadingMore"
        @load="loadMore"
      />
    </section>

    <GitWebhookAutoConfigDialog
      v-if="canAutoConfig && repo"
      v-model:show="showAutoConfig"
      :git-repo="repo"
      :webhook-url="integration.url ?? null"
    />
  </article>
</template>

<style scoped>
.libci-integration {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
  padding: var(--space-md);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-lg);
  background: var(--libci-color-surface-bg);
  transition:
    border-color var(--transition-fast) ease,
    box-shadow var(--transition-fast) ease;
}

.libci-integration:hover {
  border-color: var(--libci-color-primary);
  box-shadow: var(--libci-color-shadow-sm);
}

/* Dim the content area only: the header's enable button must stay legible and clickable. */
.libci-integration--disabled {
  border-left: 3px solid var(--libci-color-text-tertiary);
}

.libci-integration--disabled .libci-integration__facts,
.libci-integration--disabled .libci-integration__access,
.libci-integration--disabled .libci-integration__events {
  opacity: 0.6;
  filter: grayscale(0.7);
}

.libci-integration__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-sm);
  flex-wrap: wrap;
}

.libci-integration__identity {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  min-width: 0;
}

.libci-integration__name {
  font-size: var(--text-15);
  font-weight: 600;
  color: var(--libci-color-text-primary);
}

.libci-integration__facts {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  margin: 0;
}

.libci-integration__fact {
  display: flex;
  align-items: baseline;
  gap: var(--space-sm);
}

.libci-integration__fact dt,
.libci-integration__access-label {
  flex: 0 0 76px;
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
}

.libci-integration__fact dd {
  display: flex;
  align-items: center;
  gap: var(--space-xs);
  flex-wrap: wrap;
  margin: 0;
  min-width: 0;
}

.libci-integration__access,
.libci-integration__events {
  border-top: 1px solid var(--libci-color-border);
  padding-top: var(--space-md);
}

.libci-integration__section-title {
  align-items: center;
  display: flex;
  gap: var(--space-sm);
  justify-content: space-between;
  margin: 0 0 var(--space-sm);
}

.libci-integration__access-row {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  margin-top: var(--space-xs);
}

.libci-integration__hint {
  margin: var(--space-xs) 0 0;
}

.libci-integration__event-action {
  flex: 0 0 72px;
  font-size: var(--text-sm);
  color: var(--libci-color-text-secondary);
}
</style>
