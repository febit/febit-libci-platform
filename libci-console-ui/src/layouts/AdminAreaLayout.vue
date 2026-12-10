<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { MenuOption } from "naive-ui";
import type { Component } from "vue";
import { computed, onUnmounted } from "vue";
import { useRoute, useRouter } from "vue-router";
import type { RouteName } from "@/router/typed-router";
import IconLucideBox from "~icons/lucide/box";
import IconLucideBoxes from "~icons/lucide/boxes";
import IconLucideFileClock from "~icons/lucide/file-clock";
import IconLucideInfinity from "~icons/lucide/infinity";
import IconLucideKeyRound from "~icons/lucide/key-round";
import IconLucideLayoutDashboard from "~icons/lucide/layout-dashboard";
import IconLucideListChecks from "~icons/lucide/list-checks";
import IconLucideServer from "~icons/lucide/server";
import IconLucideShieldCheck from "~icons/lucide/shield-check";
import IconLucideUser from "~icons/lucide/user";
import IconLucideVariable from "~icons/lucide/variable";
import IconLucideWaypoints from "~icons/lucide/waypoints";
import IconSimpleIconsGit from "~icons/simple-icons/git";

import AppSidebar from "@/layouts/components/AppSidebar.vue";
import AppTopBar from "@/layouts/components/AppTopBar.vue";
import AuthGate from "@/layouts/components/AuthGate.vue";
import { renderMenuIcon } from "@/shared/components/ui/renderMenuIcon";
import { useAdminStore } from "@/stores/admin";
import { useAuthStore } from "@/stores/auth";

const { t } = useI18n();

const admin = useAdminStore();
const auth = useAuthStore();
const router = useRouter();
const route = useRoute();

// Enter during setup: child views run their setup before the parent's onMounted and would see `entered === false`.
admin.enter();
onUnmounted(() => admin.leave());

interface AdminSidebarItem {
  labelKey: string;
  /** Named route of the section page; the URL shape stays in `router/`. */
  name: RouteName;
  icon: Component;
}

const navGroups: AdminSidebarItem[][] = [
  [{ labelKey: "feat.nav.platformOverview", name: "admin-area", icon: IconLucideLayoutDashboard }],
  [
    { labelKey: "feat.nav.projectSpaces", name: "admin-space", icon: IconLucideBoxes },
    { labelKey: "base.props.project", name: "admin-projects", icon: IconLucideBox },
    { labelKey: "feat.nav.gitInstances", name: "admin-git-instances", icon: IconSimpleIconsGit },
    {
      labelKey: "feat.nav.gitRepos",
      name: "admin-git-repos",
      icon: IconSimpleIconsGit,
    },
    { labelKey: "feat.nav.systemRunners", name: "admin-runners", icon: IconLucideServer },
    {
      labelKey: "feat.nav.systemVariables",
      name: "admin-system-variables",
      icon: IconLucideVariable,
    },
  ],
  [
    {
      labelKey: "feat.nav.pipelines",
      name: "admin-pipelines",
      icon: IconLucideWaypoints,
    },
    {
      labelKey: "base.props.job",
      name: "admin-jobs",
      icon: IconLucideListChecks,
    },
    { labelKey: "feat.nav.holdoutPipelines", name: "admin-holdouts", icon: IconLucideInfinity },
  ],
  [
    { labelKey: "feat.accountList.title", name: "admin-accounts", icon: IconLucideUser },
    { labelKey: "feat.nav.permissions", name: "admin-permissions", icon: IconLucideShieldCheck },
    {
      labelKey: "feat.nav.issuedCredentials",
      name: "admin-issued-credentials",
      icon: IconLucideKeyRound,
    },
    { labelKey: "feat.nav.auditLog", name: "admin-audit", icon: IconLucideFileClock },
    { labelKey: "feat.nav.systemInfo", name: "admin-system-info", icon: IconLucideServer },
  ],
];

const navItems: AdminSidebarItem[] = navGroups.flat();

const menuOptions = computed<MenuOption[]>(() => {
  if (!auth.canAccessAdmin) {
    return [];
  }
  return navGroups.flatMap((g, gi) => {
    const items: MenuOption[] = g.map(it => ({
      label: t(it.labelKey),
      key: it.name,
      icon: renderMenuIcon(it.icon),
    }));
    return gi < navGroups.length - 1 ? [...items, { type: "divider", key: `divider-${gi}` }] : items;
  });
});

// Derive from the route itself: a hand-written query must not highlight the wrong item.
const activeKey = computed(() => navItems.find(it => it.name === route.name)?.name);

function onSelect(key: string | number) {
  const name = navItems.find(it => it.name === key)?.name;
  if (name) {
    // A named push drops the previous page's filters: copying them fabricates a filter out of nowhere.
    void router.push({ name });
  }
}
</script>

<template>
  <div class="libci-admin-layout libci-app-shell">
    <AppTopBar admin />
    <NLayout class="libci-shell libci-admin" has-sider>
      <AppSidebar
        :active-key="activeKey"
        :menu-options="menuOptions"
        :title="t('cmp.topbar.adminMode')"
        @select="onSelect"
      />
      <NLayoutContent class="libci-main-content">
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
      </NLayoutContent>
    </NLayout>
  </div>
</template>

<style scoped>
.libci-admin-layout > .libci-shell {
  flex: 1 1 auto;
  min-height: 0;
}

.libci-admin-layout > .libci-shell.libci-admin {
  box-shadow: inset 0 0 0 2px var(--libci-color-nav-bg-admin);
}
</style>
