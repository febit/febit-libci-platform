/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { RouteLocationNormalized, RouteLocationRaw, RouteRecordRaw } from "vue-router";
import { createRouter, createWebHistory } from "vue-router";
import { getActivePinia } from "pinia";

import { DEFAULT_TITLE } from "@/shared/composables/usePageTitle";
import { loginRoute } from "@/router/loginRoute";
import { PROJECT_BASE, PROJECT_FULL_PATH_PARAM, projectGitRepoPath } from "@/router/projectRoutes";
import { logger } from "@/shared/utils/logger";
import { SIGN_IN_PREFIX } from "@/shared/utils/navigation";
import { useAdminStore } from "@/stores/admin";
import { useAuthStore } from "@/stores/auth";
import { bootstrapSession } from "@/stores/bootstrapSession";
import { useProjectStore } from "@/stores/project";

export const ADMIN_BASE = "/admin";

const routes: RouteRecordRaw[] = [
  {
    path: SIGN_IN_PREFIX,
    component: () => import("@/layouts/LoginLayout.vue"),
    children: [{ path: "", name: "login", component: () => import("@/views/auth/LoginPage.vue") }],
  },
  {
    path: "/",
    component: () => import("@/layouts/IndexLayout.vue"),
    children: [
      { path: "", name: "landing", component: () => import("@/views/home/Landing/index.vue") },
      { path: "-/profile", name: "profile", component: () => import("@/views/home/Profile.vue") },
      {
        path: "-/preferences",
        name: "preferences",
        component: () => import("@/views/home/Preferences.vue"),
      },
    ],
  },
  {
    path: `${PROJECT_BASE}/:${PROJECT_FULL_PATH_PARAM}(.*)/-`,
    component: () => import("@/layouts/ProjectHomeLayout.vue"),
    children: [
      { path: "", name: "home", component: () => import("@/views/project/Home/index.vue") },
      { path: "jobs", name: "jobs", component: () => import("@/views/project/Jobs.vue") },
      {
        path: "activities",
        name: "activities",
        component: () => import("@/views/project/Activities/index.vue"),
      },
      {
        path: "ci-var-namespaces",
        name: "ci-var-namespaces",
        component: () => import("@/views/project/CiVarNamespaces.vue"),
      },
      { path: "pipelines", name: "pipelines", component: () => import("@/views/project/Pipelines.vue") },
      {
        path: "pipelines/:pipelineId",
        name: "pipeline",
        component: () => import("@/views/project/Pipeline.vue"),
      },
      { path: "git-repos", name: "git-repos", component: () => import("@/views/project/GitRepos.vue") },
      {
        // Legacy deep link: the tab must land in the query.
        path: "git-repos/:gitRepoId/:tab",
        redirect: to => ({
          path: projectGitRepoPath(String(to.params[PROJECT_FULL_PATH_PARAM]), String(to.params.gitRepoId)),
          query: { tab: String(to.params.tab) },
        }),
      },
      {
        path: "git-repos/:gitRepoId",
        name: "git-repo",
        component: () => import("@/views/project/GitRepoHome/index.vue"),
      },
      { path: "ci-variables", name: "ci-variables", component: () => import("@/views/project/CiVariables.vue") },
      { path: "members", name: "members", component: () => import("@/views/project/Members.vue") },
      { path: "runners", name: "runners", component: () => import("@/views/project/Runners.vue") },
      { path: "settings", name: "settings", component: () => import("@/views/project/ProjectSettings.vue") },
    ],
  },
  {
    path: ADMIN_BASE,
    component: () => import("@/layouts/AdminAreaLayout.vue"),
    meta: { admin: true },
    children: [
      { path: "", name: "admin-area", component: () => import("@/views/admin/AdminArea/index.vue") },
      {
        path: "-/audit",
        name: "admin-audit",
        component: () => import("@/views/admin/Audit/index.vue"),
      },
      {
        path: "-/spaces",
        name: "admin-space",
        component: () => import("@/views/admin/ProjectSpaces.vue"),
      },
      {
        path: "-/accounts",
        name: "admin-accounts",
        component: () => import("@/views/admin/Accounts.vue"),
      },
      {
        path: "-/permissions",
        name: "admin-permissions",
        component: () => import("@/views/admin/AccountPermissions.vue"),
      },
      {
        path: "-/git-instances",
        name: "admin-git-instances",
        component: () => import("@/views/admin/GitInstances.vue"),
      },
      {
        path: "-/runners",
        name: "admin-runners",
        component: () => import("@/views/admin/SystemRunners.vue"),
      },
      {
        path: "-/sys-vars",
        name: "admin-system-variables",
        component: () => import("@/views/admin/SystemVariables.vue"),
      },
      {
        path: "-/system",
        name: "admin-system-info",
        component: () => import("@/views/admin/SystemInfo.vue"),
      },
      {
        path: "-/projects",
        name: "admin-projects",
        component: () => import("@/views/admin/Projects.vue"),
      },
      {
        path: "-/git-repos",
        name: "admin-git-repos",
        component: () => import("@/views/admin/GitRepos.vue"),
      },
      {
        path: "-/pipelines",
        name: "admin-pipelines",
        component: () => import("@/views/admin/Pipelines.vue"),
      },
      {
        path: "-/jobs",
        name: "admin-jobs",
        component: () => import("@/views/admin/Jobs.vue"),
      },
      {
        path: "-/issued-credentials",
        name: "admin-issued-credentials",
        component: () => import("@/views/admin/IssuedCredentials.vue"),
      },
      {
        path: "-/holdouts",
        name: "admin-holdouts",
        component: () => import("@/views/admin/Holdouts.vue"),
      },
    ],
  },
  {
    path: "/-/oauth/gitea/callback",
    name: "gitea-oauth-callback",
    meta: { anonymous: true },
    component: () => import("@/views/oauth/GiteaOAuthCallback.vue"),
  },
  {
    path: "/-/oauth/gitlab/callback",
    name: "gitlab-oauth-callback",
    meta: { anonymous: true },
    component: () => import("@/views/oauth/GitLabOAuthCallback.vue"),
  },
  { path: "/:pathMatch(.*)*", redirect: { name: "landing" } },
];

export const router = createRouter({
  history: createWebHistory(),
  routes,
});

type AuthStore = ReturnType<typeof useAuthStore>;

async function settleSession(auth: AuthStore): Promise<void> {
  if (auth.isExpired) {
    logger.warn("router", "Session expired, clearing sign-in state", { username: auth.username });
    auth.logout();
  }
  if (auth.isLoggedIn && !auth.initialized) {
    await bootstrapSession();
  }
}

function requireLogin(to: RouteLocationNormalized, auth: AuthStore): RouteLocationRaw | true {
  if (to.meta.anonymous || to.name === "login" || auth.isLoggedIn) {
    return true;
  }
  logger.warn("router", "Not signed in, redirecting to the login page", { to: to.fullPath });
  return loginRoute(to.fullPath);
}

function requireAdmin(to: RouteLocationNormalized, auth: AuthStore): RouteLocationRaw | true {
  if (!to.meta.admin || auth.canAccessAdmin) {
    return true;
  }
  logger.warn("router", "Blocked a non-admin from an admin route", { to: to.fullPath, username: auth.username });
  return { name: "landing" };
}

function leaveInactiveScopes(to: RouteLocationNormalized): void {
  if (!getActivePinia()) {
    return;
  }
  if (!to.path.startsWith(`${PROJECT_BASE}/`)) {
    useProjectStore().reset();
  }
  if (to.path !== ADMIN_BASE && !to.path.startsWith(`${ADMIN_BASE}/`)) {
    const admin = useAdminStore();
    if (admin.entered) {
      admin.leave();
    }
  }
}

// A callback tab must never rewrite the shared auth key: a stale local snapshot there logs out the opener.
let isOAuthCallbackTab = false;

router.beforeEach(async to => {
  const auth = useAuthStore();
  if (to.meta.anonymous) {
    isOAuthCallbackTab = true;
    auth.persistEnabled = false;
  }
  if (!isOAuthCallbackTab) {
    await settleSession(auth);
  }

  const loginGate = requireLogin(to, auth);
  if (loginGate !== true) {
    return loginGate;
  }

  const adminGate = requireAdmin(to, auth);
  if (adminGate !== true) {
    return adminGate;
  }

  leaveInactiveScopes(to);
  return true;
});

router.afterEach(() => {
  document.title = DEFAULT_TITLE;
});

// A deploy replaces the chunk files: a stale page cannot load the next route and would otherwise appear dead.
router.onError(error => {
  if (typeof window === "undefined") {
    return;
  }
  if (/dynamically imported module|ChunkLoadError|Importing a module script failed/i.test(String(error))) {
    window.location.reload();
  }
});

export default router;
