<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DropdownOption } from "naive-ui";
import type { Component } from "vue";
import { computed, ref } from "vue";
import type { ThemeMode } from "@/shared/utils/theme";
import { applyThemeMode } from "@/shared/utils/theme";
import { useRoute, useRouter } from "vue-router";
import IconLucideCircleAlert from "~icons/lucide/circle-alert";
import IconLucideFolderGit2 from "~icons/lucide/folder-git2";
import IconLucideFolderPlus from "~icons/lucide/folder-plus";
import IconLucideHome from "~icons/lucide/home";
import IconLucideLogOut from "~icons/lucide/log-out";
import IconLucideSettings from "~icons/lucide/settings";
import IconLucideShieldAlert from "~icons/lucide/shield-alert";
import IconLucideUser from "~icons/lucide/user";
import IconSimpleIconsGithub from "~icons/simple-icons/github";
import { useCreateWizard, useLogin } from "@/composables";
import { useBus } from "@/shared/composables/useBus";
import { useFeedback } from "@/shared/composables/useFeedback";
import FullscreenToggle from "@/layouts/components/FullscreenToggle.vue";
import ProjectSwitcherPopover from "@/layouts/components/ProjectSwitcherPopover.vue";
import RecentErrorsDrawer from "@/layouts/components/RecentErrorsDrawer.vue";
import LocaleSwitch from "@/shared/components/ui/LocaleSwitch.vue";
import { renderMenuIcon } from "@/shared/components/ui/renderMenuIcon";
import { useThemeMode } from "@/shared/composables/useThemeMode";
import { useProjectScope } from "@/composables/useProjectScope";
import { useAuthStore } from "@/stores/auth";
import { usePreferencesStore } from "@/stores/preferences";
import { useProjectStore } from "@/stores/project";
import { useUserStore } from "@/stores/user";

const props = withDefaults(defineProps<{ admin?: boolean }>(), { admin: false });

const { t } = useI18n();

const router = useRouter();
const route = useRoute();
const auth = useAuthStore();
const user = useUserStore();
const preferences = usePreferencesStore();
const feedback = useFeedback();
const projectStore = useProjectStore();
const projectScope = useProjectScope();
const { logout } = useLogin();

const recentErrorsShow = ref(false);

const GITHUB_REPO = "https://github.com/febit/febit-libci-platform";

// While the next project resolves, the store still holds the old brief: hide the shell label with the page gate.
const projectName = computed(() => (!props.admin && !projectScope.resolving ? projectStore.name : null));

const atWorkbenchHome = computed(() => route.name === "landing");

const userName = computed(() => {
  if (!auth.isLoggedIn) {
    return t("cmp.topbar.notLoggedIn");
  }
  return user.profile?.displayName ?? user.profile?.username ?? auth.username ?? t("cmp.topbar.loggedIn");
});

const accountName = computed(() => user.profile?.displayName ?? user.profile?.username ?? auth.username ?? "");

function withIcon(comp: Component) {
  return renderMenuIcon(comp, 16);
}

const newOptions = computed<DropdownOption[]>(() => {
  if (!auth.isLoggedIn) {
    return [];
  }
  return [
    { label: t("cmp.topbar.action.newProject.label"), key: "project", icon: withIcon(IconLucideFolderGit2) },
    { label: t("cmp.topbar.action.newSpace.label"), key: "space", icon: withIcon(IconLucideFolderPlus) },
  ];
});

const accountOptions = computed<DropdownOption[]>(() => {
  if (!auth.isLoggedIn) {
    return [{ label: t("base.action.login.label"), key: "login", icon: withIcon(IconLucideUser) }];
  }
  const items: DropdownOption[] = [
    { label: t("cmp.topbar.profile"), key: "profile", icon: withIcon(IconLucideUser) },
    { label: t("cmp.topbar.preferences"), key: "prefs", icon: withIcon(IconLucideSettings) },
    { type: "divider", key: "d-before-switch-area" },
  ];
  const isAdminArea = props.admin;
  if (!isAdminArea) {
    items.push({
      label: t("cmp.topbar.action.backToLanding.label"),
      key: "home",
      icon: withIcon(IconLucideHome),
      disabled: atWorkbenchHome.value,
    });
  }
  if (isAdminArea) {
    items.push({
      label: t("cmp.topbar.action.backToLanding.label"),
      key: "leave-admin",
      icon: withIcon(IconLucideHome),
    });
  } else if (auth.isAdmin) {
    items.push({
      label: t("cmp.topbar.action.enterAdmin.label"),
      key: "enter-admin",
      icon: withIcon(IconLucideShieldAlert),
    });
  }
  items.push(
    { type: "divider", key: "d-before-logout" },
    { label: t("cmp.topbar.recentErrors"), key: "recent-errors", icon: withIcon(IconLucideCircleAlert) },
    { label: t("cmp.topbar.action.logout.label"), key: "logout", icon: withIcon(IconLucideLogOut) },
  );
  return items;
});

const {
  open: openWizard,
  close: closeWizard,
  isOpen: wizardOpen,
  target: wizardTarget,
  mode: wizardMode,
} = useCreateWizard();

function setWizardShow(target: "space" | "project", value: boolean): void {
  if (value) {
    openWizard({ target, mode: wizardMode.value });
  } else if (wizardTarget.value === target) {
    closeWizard();
  }
}

const spaceDrawerShow = computed({
  get: () => wizardOpen.value && wizardTarget.value === "space",
  set: v => setWizardShow("space", v),
});
const projectDrawerShow = computed({
  get: () => wizardOpen.value && wizardTarget.value === "project",
  set: v => setWizardShow("project", v),
});
const bus = useBus();

function onSpaceCreated() {
  if (wizardMode.value === "user") {
    bus.dataChange.emit("space");
  }
}

function onNew(key: string | number) {
  const mode = props.admin ? "admin" : "user";
  if (key === "space") {
    openWizard({ target: "space", mode });
  } else if (key === "project") {
    openWizard({ target: "project", mode });
  }
}

async function onAccount(key: string | number) {
  switch (key) {
    case "enter-admin":
      router.push({ name: "admin-area" });
      break;
    case "leave-admin":
    case "home":
      router.push({ name: "landing" });
      break;
    case "logout": {
      const ok = await feedback.modal({
        title: t("cmp.topbar.action.logout.label"),
        message: t("cmp.topbar.logoutMessage"),
        type: "warning",
        confirmText: t("cmp.topbar.action.logout.confirm"),
        cancelText: t("base.action.cancel.label"),
      });
      if (!ok) {
        break;
      }
      try {
        await logout();
      } catch {
        // useLogin already surfaced the error; logout() clears local state in `finally` and App.vue navigates
        // when `isLoggedIn` flips, so navigating here would race it (and drop the redirect target).
      }
      break;
    }
    case "recent-errors":
      recentErrorsShow.value = true;
      break;
    case "profile":
      router.push({ name: "profile" });
      break;
    case "prefs":
      router.push({ name: "preferences" });
      break;
    case "login":
      router.push({ name: "login" });
      break;
    default:
      break;
  }
}

function goHome() {
  router.push({ name: "landing" });
}

function onOpenGithubRepo() {
  void feedback
    .modal({
      title: t("cmp.topbar.externalLinkTitle"),
      message: t("cmp.topbar.externalLinkMessage"),
      confirmText: t("cmp.topbar.action.externalLink.confirm"),
      cancelText: t("base.action.cancel.label"),
    })
    .then(ok => {
      if (ok) {
        window.open(GITHUB_REPO, "_blank", "noopener,noreferrer");
      }
    });
}

// `data-theme` is App.vue's single resolved value; do not recompute it here.
const themeMode = useThemeMode();
const isDark = computed(() => themeMode.value === "dark");

function toggleTheme(event: MouseEvent) {
  const nextTheme: ThemeMode = isDark.value ? "light" : "dark";
  if (!document.startViewTransition) {
    preferences.setTheme(nextTheme);
    return;
  }

  const x = event.clientX;
  const y = event.clientY;
  const endRadius = Math.hypot(Math.max(x, window.innerWidth - x), Math.max(y, window.innerHeight - y));

  document.documentElement.setAttribute("data-vt-active", "");

  const transition = document.startViewTransition(() => {
    preferences.setTheme(nextTheme);
    applyThemeMode(nextTheme);
  });

  void transition.ready
    .catch(() => undefined)
    .then(() => {
      if (nextTheme === "light") {
        document.documentElement.animate(
          {
            clipPath: [`circle(0 at ${x}px ${y}px)`, `circle(${endRadius}px at ${x}px ${y}px)`],
          },
          {
            duration: 500,
            easing: "ease-in",
            fill: "both",
            pseudoElement: "::view-transition-new(root)",
          },
        );
      } else {
        document.documentElement.animate(
          {
            clipPath: [`circle(${endRadius}px at ${x}px ${y}px)`, `circle(0 at ${x}px ${y}px)`],
          },
          {
            duration: 500,
            easing: "ease-in",
            fill: "both",
            pseudoElement: "::view-transition-old(root)",
          },
        );
      }
    });

  void transition.finished
    .catch(() => undefined)
    .finally(() => {
      // Cleanup must run even when the transition is skipped, or `data-vt-active` disables later transitions.
      requestAnimationFrame(() => {
        document.documentElement.removeAttribute("data-vt-active");
      });
    });
}
</script>

<template>
  <NLayoutHeader :class="{ 'libci-topbar--admin': admin }" class="libci-topbar">
    <div class="libci-topbar__brand">
      <NButton
        :aria-label="t('cmp.topbar.action.backToLanding.label')"
        class="libci-topbar__logo"
        quaternary
        @click="goHome"
      >
        <img alt="LibCI" class="libci-topbar__logo-img" src="/logo.svg" />
      </NButton>
      <template v-if="projectName">
        <span aria-hidden="true" class="libci-topbar__sep" />
        <ProjectSwitcherPopover :project-name="projectName" />
      </template>
      <span v-if="admin" class="libci-topbar__badge">
        <NIcon :size="13"><IconLucideShieldAlert /></NIcon>
        {{ t("cmp.topbar.adminMode") }}
      </span>
    </div>
    <div class="libci-topbar__search" />
    <div class="libci-topbar__actions">
      <NDropdown v-if="auth.isLoggedIn" :options="newOptions" trigger="click" @select="onNew">
        <NButton :aria-label="t('cmp.topbar.new')" :title="t('cmp.topbar.new')" class="libci-topbar__new" quaternary>
          <NIcon :size="18">
            <IconLucidePlus />
          </NIcon>
        </NButton>
      </NDropdown>
      <NButton :aria-label="t('cmp.topbar.githubRepo')" quaternary @click="onOpenGithubRepo">
        <template #icon>
          <NIcon :size="18">
            <IconSimpleIconsGithub />
          </NIcon>
        </template>
      </NButton>
      <LocaleSwitch />
      <NButton
        :aria-label="t(isDark ? 'cmp.topbar.action.theme.light.label' : 'cmp.topbar.action.theme.dark.label')"
        quaternary
        @click="toggleTheme"
      >
        <NIcon :size="18">
          <IconLucideMoon v-if="isDark" />
          <IconLucideSun v-else />
        </NIcon>
      </NButton>
      <FullscreenToggle />
      <NDropdown :options="accountOptions" trigger="click" @select="onAccount">
        <AvatarView
          v-if="user.profile?.id != null"
          :id="user.profile.id"
          :name="accountName"
          :size="30"
          :title="userName"
          :version="user.profile.avatarRevision"
          class="libci-topbar__account"
          kind="account"
          round
        />
        <NButton v-else quaternary>
          <template #icon>
            <NIcon :size="16">
              <IconLucideUser />
            </NIcon>
          </template>
          {{ userName }}
        </NButton>
      </NDropdown>
    </div>
  </NLayoutHeader>
  <SpaceCreateDrawer v-model:show="spaceDrawerShow" :mode="wizardMode ?? 'user'" @created="onSpaceCreated" />
  <ProjectCreateDrawer v-model:show="projectDrawerShow" :mode="wizardMode ?? 'user'" />
  <RecentErrorsDrawer v-model:show="recentErrorsShow" />
</template>

<style scoped>
.libci-topbar {
  position: relative;
  z-index: var(--z-sticky);
  display: flex;
  align-items: center;
  gap: var(--space-md);
  height: var(--libci-topbar-h);
  padding: 0 var(--space-lg);
  background: var(--libci-color-topbar-bg);
  color: var(--libci-color-nav-text);
  border-bottom: 1px solid var(--libci-color-nav-border);
  box-shadow: var(--libci-color-chrome-shadow);
  animation: libci-enter-top 460ms var(--ease-standard) both;
}

.libci-topbar--admin {
  background: var(--libci-color-nav-bg-admin);
  color: var(--libci-color-nav-text-admin);
  border-bottom: 1px solid var(--libci-color-nav-border-admin);
  box-shadow: var(--libci-color-nav-shadow-admin);
}

.libci-topbar,
.libci-topbar--admin {
  backdrop-filter: var(--libci-color-topbar-blur);
}

.libci-topbar--admin .libci-topbar__logo {
  color: var(--libci-color-nav-text-admin);
}

.libci-topbar--admin .libci-topbar__logo-img {
  filter: drop-shadow(0 0 1px var(--libci-color-topbar-logo-shadow));
}

.libci-topbar--admin .libci-topbar__badge {
  color: var(--libci-color-on-fill);
  background: var(--libci-color-nav-primary-soft-admin);
  border-color: transparent;
}

.libci-topbar__brand {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
}

.libci-topbar__logo {
  display: inline-flex;
  align-items: center;
  margin: 0;
  padding: 0;
  border: none;
  background: none;
  font: inherit;
  cursor: pointer;
  color: var(--libci-color-nav-logo);
  height: auto;
  font-size: 17px;
  font-weight: 700;
  letter-spacing: 0.5px;
}

.libci-topbar__logo:hover {
  color: var(--libci-color-nav-active-text);
}

.libci-topbar__logo:hover .libci-topbar__logo-img {
  opacity: 0.75;
}

.libci-topbar__logo:focus-visible {
  box-shadow:
    0 0 0 2px var(--libci-color-surface-bg),
    0 0 0 4px var(--libci-color-focus-ring);
  border-radius: var(--radius-md);
  outline: none;
}

.libci-topbar__logo-img {
  display: block;
  height: 32px;
  width: auto;
  transition: opacity var(--transition-fast);
}

.libci-topbar__sep {
  align-self: center;
  width: 0;
  height: 18px;
  border-left: 1px solid var(--libci-color-nav-text);
  opacity: 0.4;
}

.libci-topbar--admin .libci-topbar__sep {
  border-left-color: var(--libci-color-nav-text-admin);
}

.libci-topbar__badge {
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
  font-size: var(--text-sm);
  font-weight: 500;
  padding: var(--space-2) var(--space-sm);
  border-radius: var(--radius-pill);
  color: var(--libci-color-primary);
  background: var(--libci-color-primary-soft);
  border: 1px solid transparent;
}

.libci-topbar__search {
  flex: 1;
  max-width: var(--content-card);
}

.libci-topbar__actions {
  display: flex;
  align-items: center;
  gap: var(--space-10);
  height: 100%;
  margin-left: auto;
}

.libci-topbar__actions :deep(.n-button) {
  height: 32px;
  padding: 0 var(--space-10);
  border-radius: var(--radius-md);
  border: none;
  box-shadow: none;
  background-color: transparent;
  color: var(--libci-color-nav-text);

  --n-color: transparent;
  --n-color-hover: var(--libci-color-primary-soft);
  --n-color-pressed: var(--libci-color-primary-soft);
  --n-text-color: var(--libci-color-nav-text);
  --n-text-color-hover: var(--libci-color-primary);
  --n-text-color-pressed: var(--libci-color-primary);
  --n-text-color-focus: var(--libci-color-primary);
  --n-border: none;
  --n-border-hover: none;
  --n-border-pressed: none;
  --n-border-focus: none;
}

.libci-topbar__actions :deep(.n-button:hover),
.libci-topbar__actions :deep(.n-button:focus),
.libci-topbar__actions :deep(.n-button:active) {
  background-color: var(--libci-color-primary-soft);
  color: var(--libci-color-primary);
}

.libci-topbar__account {
  align-self: center;
  cursor: pointer;
  transition: opacity var(--transition-fast) var(--ease-standard);
}

.libci-topbar__account:hover {
  opacity: 0.82;
}

.libci-topbar__account:focus-visible {
  outline: 2px solid var(--libci-color-focus-ring);
  outline-offset: 2px;
  border-radius: 50%;
}

.libci-topbar--admin .libci-topbar__actions :deep(.n-button) {
  height: 100%;
  padding: 0 var(--space-10);
  border-radius: 0;
  border: none;
  box-shadow: none;
  background-color: transparent;
  color: var(--libci-color-nav-text-admin);

  --n-color: transparent;
  --n-color-hover: var(--libci-color-nav-primary-soft-admin);
  --n-color-pressed: var(--libci-color-nav-primary-soft-admin);
  --n-color-focus: var(--libci-color-nav-primary-soft-admin);
  --n-text-color: var(--libci-color-nav-text-admin);
  --n-text-color-hover: var(--libci-color-nav-primary-admin);
  --n-text-color-pressed: var(--libci-color-nav-primary-admin);
  --n-text-color-focus: var(--libci-color-nav-primary-admin);
  --n-border: none;
  --n-border-hover: none;
  --n-border-pressed: none;
  --n-border-focus: none;
  --n-box-shadow-hover: none;
  --n-box-shadow-pressed: none;
  --n-box-shadow-focus: none;
}

.libci-topbar--admin .libci-topbar__actions :deep(.n-button:hover),
.libci-topbar--admin .libci-topbar__actions :deep(.n-button:focus),
.libci-topbar--admin .libci-topbar__actions :deep(.n-button:active) {
  background-color: var(--libci-color-nav-primary-soft-admin);
  color: var(--libci-color-nav-primary-admin);
}
</style>

<style>
/* Non-scoped: [data-theme] sits on <html>, and a scoped `:global(...)` prefix silently drops the rest of its selector. */
[data-theme="dark"] .libci-topbar--admin .libci-topbar__logo-img {
  filter: drop-shadow(var(--libci-color-glow-admin));
}

[data-theme="dark"] .libci-topbar--admin .libci-topbar__badge {
  box-shadow: var(--libci-color-glow-admin);
}

:where([data-theme="dark"]) .libci-topbar:not(.libci-topbar--admin) .libci-topbar__actions .n-button__content {
  filter: drop-shadow(var(--libci-color-glow-nav));
}
</style>
