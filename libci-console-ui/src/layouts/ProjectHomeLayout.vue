<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { MenuOption } from "naive-ui";
import { NResult } from "naive-ui";
import type { Component } from "vue";
import { computed } from "vue";
import type { MemberCode } from "@/domain/permission";
import { filterByPermission } from "@/domain/permission";
import { useRoute, useRouter } from "vue-router";
import IconLucideActivity from "~icons/lucide/activity";
import IconLucideFolderGit2 from "~icons/lucide/folder-git-2";
import IconLucideFolderSearch from "~icons/lucide/folder-search";
import IconLucideLayers from "~icons/lucide/layers";
import IconLucideLayoutDashboard from "~icons/lucide/layout-dashboard";
import IconLucideListChecks from "~icons/lucide/list-checks";
import IconLucideServer from "~icons/lucide/server";
import IconLucideSettings from "~icons/lucide/settings";
import IconLucideUsers from "~icons/lucide/users";
import IconLucideVariable from "~icons/lucide/variable";
import IconLucideWaypoints from "~icons/lucide/waypoints";
import ActionButton from "@/components/ui/ActionButton.vue";
import { useProjectScope } from "@/composables";
import { projectRouteNameOf, projectSectionPath } from "@/router/projectRoutes";
import { ProjScope } from "@/domain/project-scopes";
import AppSidebar from "@/layouts/components/AppSidebar.vue";
import AppTopBar from "@/layouts/components/AppTopBar.vue";
import AuthGate from "@/layouts/components/AuthGate.vue";
import { renderMenuIcon } from "@/shared/components/ui/renderMenuIcon";
import { useAccessStore } from "@/stores/access";

const { t } = useI18n();

const route = useRoute();
const router = useRouter();

const scope = useProjectScope();

interface NavItem {
  labelKey: string;
  key: string;
  code: MemberCode;
  icon: Component;
  /** Path segment under `/-`; empty for the overview. */
  section: string;
  /** Route names lighting this entry up; a detail page belongs to its list. Defaults to `project-<section>`. */
  activeRouteNames?: readonly string[];
}

const navGroups: { items: NavItem[] }[] = [
  {
    items: [
      {
        labelKey: "feat.nav.projectOverview",
        key: "overview",
        code: ProjScope.View,
        icon: IconLucideLayoutDashboard,
        section: "",
      },
      {
        labelKey: "feat.nav.gitRepos",
        key: "git-repos",
        code: ProjScope.GitRepoView,
        icon: IconLucideFolderGit2,
        section: "git-repos",
        activeRouteNames: ["git-repos", "git-repo"],
      },
    ],
  },
  {
    items: [
      {
        labelKey: "feat.nav.pipelines",
        key: "pipelines",
        code: ProjScope.PipelineView,
        icon: IconLucideWaypoints,
        section: "pipelines",
        activeRouteNames: ["pipelines", "pipeline"],
      },
      {
        labelKey: "base.props.job",
        key: "jobs",
        code: ProjScope.JobView,
        icon: IconLucideListChecks,
        section: "jobs",
      },
      {
        labelKey: "feat.nav.runners",
        key: "runners",
        code: ProjScope.RunnerView,
        icon: IconLucideServer,
        section: "runners",
      },
    ],
  },
  {
    items: [
      {
        labelKey: "base.props.namespaces",
        key: "ci-var-namespaces",
        code: ProjScope.View,
        icon: IconLucideLayers,
        section: "ci-var-namespaces",
      },
      {
        labelKey: "feat.nav.ciVariables",
        key: "ci-variables",
        code: ProjScope.View,
        icon: IconLucideVariable,
        section: "ci-variables",
      },
      {
        labelKey: "feat.nav.activity",
        key: "activities",
        code: ProjScope.View,
        icon: IconLucideActivity,
        section: "activities",
      },
      {
        labelKey: "feat.nav.members",
        key: "members",
        code: ProjScope.View,
        icon: IconLucideUsers,
        section: "members",
      },
      {
        labelKey: "feat.nav.settings",
        key: "settings",
        code: ProjScope.View,
        icon: IconLucideSettings,
        section: "settings",
      },
    ],
  },
];

const menuOptions = computed<MenuOption[]>(() => {
  const can = useAccessStore().can;
  const groups = navGroups.map(g => filterByPermission(g.items, it => it.code, can)).filter(g => g.length > 0);
  return groups.flatMap((group, gi) => {
    const items: MenuOption[] = group.map(it => ({
      label: t(it.labelKey),
      key: it.key,
      icon: renderMenuIcon(it.icon),
    }));
    return gi < groups.length - 1 ? [...items, { type: "divider", key: `divider-${gi}` }] : items;
  });
});

const activeKey = computed(() => {
  const name = String(route.name ?? "");
  return navGroups
    .flatMap(g => g.items)
    .find(it => (it.activeRouteNames ?? [projectRouteNameOf(it.section)]).includes(name))?.key;
});

function onSelect(key: string | number) {
  const item = navGroups.flatMap(g => g.items).find(it => it.key === key);
  // The target owns the project path: a click during the resolving window is ignored, not guessed.
  // `brief` still holds the previous project until the new one resolves, so `resolving` must gate this too.
  const fullPath = scope.brief?.fullPath;
  if (!item || !fullPath || scope.resolving) {
    return;
  }
  void router.push(projectSectionPath(fullPath, item.section));
}

function goHome() {
  return router.push({ name: "landing" });
}
</script>

<template>
  <div class="libci-project-layout libci-app-shell">
    <AppTopBar />
    <NLayout class="libci-shell" :has-sider="!scope.notFound">
      <AppSidebar
        v-if="!scope.notFound"
        :active-key="activeKey"
        :menu-options="menuOptions"
        :title="t('base.props.project')"
        @select="onSelect"
      />
      <NLayoutContent class="libci-main-content">
        <AuthGate>
          <div class="libci-route-view">
            <div v-if="scope.resolving" class="libci-project-loading" data-test="project-loading">
              {{ t("cmp.state.loading") }}
            </div>
            <div v-else-if="scope.notFound" class="libci-project-missing" data-test="project-not-found">
              <NResult
                class="libci-project-missing__result"
                status="404"
                :title="t('feat.projectHome.notFoundTitle')"
                :description="t('feat.projectHome.notFound')"
              >
                <template #icon>
                  <span class="libci-project-missing__icon">
                    <IconLucideFolderSearch />
                  </span>
                </template>
                <template #footer>
                  <ActionButton :action="goHome" :label="t('feat.nav.landing')" type="primary" />
                </template>
              </NResult>
            </div>
            <router-view v-else v-slot="{ Component: View }">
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
.libci-project-layout > .libci-shell {
  flex: 1 1 auto;
  min-height: 0;
}

.libci-project-loading {
  color: var(--libci-color-text-primary);
  opacity: 0.5;
  padding: var(--space-section);
}

.libci-project-missing {
  align-items: center;
  display: flex;
  flex: 1;
  justify-content: center;
  padding: var(--space-48) var(--space-section);
}

.libci-project-missing__result {
  max-width: 640px;
}

.libci-project-missing__icon {
  display: inline-flex;
}

.libci-project-missing__icon :deep(svg) {
  height: 96px;
  width: 96px;
}
</style>
