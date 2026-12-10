<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { NButton, NResult } from "naive-ui";
import { computed } from "vue";
import { useRouter } from "vue-router";

import { loginRoute } from "@/router/loginRoute";
import { useAuthStore } from "@/stores/auth";

const auth = useAuthStore();
const router = useRouter();
const { t } = useI18n();
const allowed = computed(() => auth.isLoggedIn);

function goLogin() {
  router.push(loginRoute(router.currentRoute.value.fullPath));
}
</script>

<template>
  <NResult
    v-if="!allowed"
    :description="t('feat.auth.sessionExpired')"
    :title="t('feat.auth.loginRequired')"
    status="403"
  >
    <template #footer>
      <NButton type="primary" @click="goLogin">
        {{ t("feat.auth.goLogin") }}
      </NButton>
    </template>
  </NResult>
  <slot v-else />
</template>
