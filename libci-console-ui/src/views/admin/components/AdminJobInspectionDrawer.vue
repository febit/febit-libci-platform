<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { JobAdminVO } from "@/api/schema";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import { adminDownloadArtifact, AdminJobsApi } from "@/api";
import JobPanel from "@/components/job/JobPanel/index.vue";
import type { JobPanelPorts } from "@/components/job/JobPanel/ports";
import { AdminScope } from "@/domain/admin-scopes";
import { toJobVO } from "@/domain/admin-job";
import { adminJobTraceSource } from "@/domain/admin-job-trace-source";
import LcFormDrawer from "@/shared/form/LcFormDrawer.vue";

defineOptions({ name: "AdminJobInspectionDrawer" });

const props = defineProps<{ job: JobAdminVO | null }>();
const show = defineModel<boolean>("show", { required: true });
const emit = defineEmits<{ (e: "changed"): void }>();
const { t } = useI18n();

const jobVO = computed(() => (props.job ? toJobVO(props.job) : null));
const title = computed(() => {
  const job = props.job;
  if (!job) {
    return t("feat.jobAdminList.drawer.title", { name: "—" });
  }
  const label = job.name?.trim() || `#${job.iid ?? job.id}`;
  const attempt = job.latestAttempt?.attempt;
  const suffix = attempt != null ? ` · #${attempt}` : "";
  return t("feat.jobAdminList.drawer.title", { name: `${label}${suffix}` });
});

const ports: JobPanelPorts = {
  loaders: {
    plan: id => AdminJobsApi.plan({ jobId: id }),
    vars: id => AdminJobsApi.vars({ jobId: id }),
    attempts: jobId => AdminJobsApi.attempts({ jobId }),
    artifacts: (jobId, attempt) => AdminJobsApi.artifacts({ jobId, attempt }),
  },
  actions: {
    retry: (job, attempt) => {
      if (job.id == null) {
        return Promise.reject(new Error("Missing job id"));
      }
      return AdminJobsApi.retry({ jobId: job.id, attempt }).then(() => undefined);
    },
    cancel: (job, attempt) => {
      if (job.id == null) {
        return Promise.reject(new Error("Missing job id"));
      }
      return AdminJobsApi.cancel({ jobId: job.id, attempt }).then(() => undefined);
    },
  },
  traceSource: adminJobTraceSource,
  downloadArtifact: adminDownloadArtifact,
  canControl: [AdminScope.PlatformAdmin, AdminScope.PlatformMaintenance],
};
</script>

<template>
  <LcFormDrawer v-model:show="show" :title="title" :width="1100">
    <div class="libci-admin-job-panel-host">
      <JobPanel
        v-if="jobVO"
        :hide-head-identity="true"
        :job="jobVO"
        :ports="ports"
        :show-manual-actions="false"
        @changed="emit('changed')"
      />
    </div>
  </LcFormDrawer>
</template>

<style scoped>
.libci-admin-job-panel-host {
  height: 100%;
  min-height: 0;
}
</style>
