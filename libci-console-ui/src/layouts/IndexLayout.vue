<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { useRoute } from "vue-router";

import AppTopBar from "@/layouts/components/AppTopBar.vue";
import AuthGate from "@/layouts/components/AuthGate.vue";

const route = useRoute();
</script>

<template>
  <!-- Root must be a real element: Transition hooks only walk the element root chain (AuthGate's root is a slot). -->
  <div class="libci-dashboard libci-app-shell">
    <AppTopBar />
    <div class="libci-dashboard__body">
      <AuthGate>
        <div class="libci-route-view">
          <router-view v-slot="{ Component: View }">
            <transition mode="out-in" name="slide-fade-up">
              <div v-if="View" :key="route.path" class="libci-route-view">
                <component :is="View" />
              </div>
            </transition>
          </router-view>
        </div>
      </AuthGate>
    </div>
  </div>
</template>

<style scoped>
.libci-dashboard__body {
  flex: 1;
  min-height: 0;
  overflow: auto;
}
</style>
