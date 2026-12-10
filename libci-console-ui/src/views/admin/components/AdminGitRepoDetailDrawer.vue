<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { GitRepoAdminVO } from "@/api/schema";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import ActorTag from "@/components/business/ActorTag.vue";
import GitInstanceDisplay from "@/components/git/GitInstanceDisplay.vue";
import { ENUMS } from "@/components/meta/enums";
import ProjectDisplay from "@/components/project/ProjectDisplay.vue";
import LcFormDrawer from "@/shared/form/LcFormDrawer.vue";

defineOptions({ name: "AdminGitRepoDetailDrawer" });

const props = defineProps<{
  repo: GitRepoAdminVO | null;
}>();
const show = defineModel<boolean>("show", { required: true });

const { t } = useI18n();

const title = computed(() => {
  const label = props.repo?.name?.trim() || props.repo?.path || "—";
  return t("feat.gitRepoAdminList.detail.title", { name: label });
});
</script>

<template>
  <LcFormDrawer v-model:show="show" :title="title" :width="760">
    <div v-if="props.repo">
      <DescGroup :columns="2" :title="t('feat.gitRepoAdminList.detail.sections.overview')">
        <NDescriptionsItem :label="t('base.props.id')">
          <CopyableText :value="String(props.repo.id)" mono />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.path')" :span="2">
          <CopyableText :tooltip="t('entity.gitRepo.action.copyPath.label')" :value="props.repo.path" mono />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.project')">
          <ProjectDisplay :fallback-id="props.repo.projectId" :project="props.repo.project" />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.instance')">
          <GitInstanceDisplay :fallback-id="props.repo.instanceId" :instance="props.repo.instance" />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.description')" :span="2">
          {{ props.repo.description ?? "—" }}
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.gitRepo.props.cmdbUid.label')">
          <CopyableText v-if="props.repo.cmdbUid" :value="props.repo.cmdbUid" mono />
          <span v-else>—</span>
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.defaultBranch')">
          {{ props.repo.defaultBranch ?? "—" }}
        </NDescriptionsItem>
      </DescGroup>

      <DescGroup :columns="2" :title="t('feat.gitRepoAdminList.detail.sections.source')">
        <NDescriptionsItem :label="t('entity.gitRepo.props.sourceAttrs.gitRepoId.label')">
          <CopyableText v-if="props.repo.sourceRepoId != null" :value="String(props.repo.sourceRepoId)" mono />
          <span v-else>—</span>
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.gitRepo.props.sourceAttrs.namespaceId.label')">
          <CopyableText
            v-if="props.repo.namespaceId != null"
            :tooltip="props.repo.namespacePath ?? undefined"
            :value="String(props.repo.namespaceId)"
            mono
          />
          <span v-else>—</span>
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.gitRepo.props.sourceAttrs.rootNamespaceId.label')">
          <CopyableText
            v-if="props.repo.rootNamespaceId != null"
            :tooltip="props.repo.rootNamespacePath ?? undefined"
            :value="String(props.repo.rootNamespaceId)"
            mono
          />
          <span v-else>—</span>
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.gitRepo.props.sourceAttrs.orgId.label')">
          <CopyableText
            v-if="props.repo.orgId != null"
            :tooltip="props.repo.orgPath ?? undefined"
            :value="String(props.repo.orgId)"
            mono
          />
          <span v-else>—</span>
        </NDescriptionsItem>
      </DescGroup>

      <DescGroup :columns="2" :title="t('feat.gitRepoAdminList.detail.sections.urls')">
        <NDescriptionsItem :label="t('feat.gitRepoAdminList.detail.urlHome')" :span="2">
          <CopyableText :href="props.repo.homeUrl ?? undefined" :value="props.repo.homeUrl ?? ''" />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('feat.gitRepoAdminList.detail.urlSsh')" :span="2">
          <CopyableText :value="props.repo.urlSsh ?? ''" />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('feat.gitRepoAdminList.detail.urlHttp')" :span="2">
          <CopyableText :href="props.repo.urlHttp ?? undefined" :value="props.repo.urlHttp ?? ''" />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('feat.gitRepoAdminList.detail.urlHttps')" :span="2">
          <CopyableText :href="props.repo.urlHttps ?? undefined" :value="props.repo.urlHttps ?? ''" />
        </NDescriptionsItem>
      </DescGroup>

      <DescGroup :columns="2" :title="t('feat.gitRepoAdminList.detail.sections.lifecycle')">
        <NDescriptionsItem :label="t('base.props.archived')">
          <EnumDisplay :options="ENUMS.archived" :value="props.repo.archived ?? false" size="small" />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.deleted')">
          <EnumDisplay :options="ENUMS.deleted" :value="props.repo.deletedAt != null" size="small" />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.createdBy')">
          <ActorTag :identity="props.repo.createdBy" />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.createdAt')">
          <RelativeTime :value="props.repo.createdAt" />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.updatedBy')">
          <ActorTag :identity="props.repo.updatedBy" />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.updatedAt')">
          <RelativeTime :value="props.repo.updatedAt" />
        </NDescriptionsItem>
        <template v-if="props.repo.deletedAt">
          <NDescriptionsItem :label="t('base.props.deletedBy')">
            <ActorTag :identity="props.repo.deletedBy" />
          </NDescriptionsItem>
          <NDescriptionsItem :label="t('base.props.deletedAt')">
            <RelativeTime :value="props.repo.deletedAt" />
          </NDescriptionsItem>
        </template>
      </DescGroup>
    </div>
  </LcFormDrawer>
</template>
