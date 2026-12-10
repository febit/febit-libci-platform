<!-- Project-page permission gating sample using generated project scope constants. -->
<script lang="ts" setup>
import { useI18n } from "vue-i18n";
import { useProjectScope } from "@/composables";
import { ProjScope } from "@/domain/project-scopes";

const { t } = useI18n();
const project = useProjectScope();

const canManageSettings = project.can(ProjScope.ManageSettings);
const canDeleteProject = project.can(ProjScope.Delete);
</script>

<template>
  <div v-if="canManageSettings">
    <ActionButton :can="ProjScope.ManageSettings" tone="brand">
      {{ t("base.action.save.label") }}
    </ActionButton>
  </div>

  <div v-if="canDeleteProject" v-can="ProjScope.Delete">
    {{ t("feat.xxx.permission.deleteOnly") }}
  </div>
</template>
