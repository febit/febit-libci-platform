<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { ProjectRole } from "@/api/schema";
import type { CodeNode, DevkitPermApi } from "@/devkit/codeTree";
import { buildPermissionTree, provideDevkitPerm } from "@/devkit/codeTree";
import type { MemberCode } from "@/domain/permission";
import { memberCode } from "@/domain/permission";
import { NIcon } from "naive-ui";
import { computed, ref, watch } from "vue";
import { useLogin } from "@/composables";
import { useCopyClipboard } from "@/shared/composables/useCopyClipboard";
import { useFeedback } from "@/shared/composables/useFeedback";

import { devkitEnabled } from "@/config/env";
import CodeTreeNode from "@/devkit/components/CodeTreeNode.vue";
import { PERMISSION_CATALOG } from "@/devkit/permissionCatalog";
import type { RequestRecord } from "@/devkit/requestStats";
import { avgDurationMs, clearRequestStats, endpointRanking, requestStats } from "@/devkit/requestStats";
import { AdminScope } from "@/domain/admin-scopes";
import { ENUMS } from "@/components/meta/enums";
import { useAuthStore } from "@/stores/auth";
import { loadSessionContext } from "@/stores/bootstrapSession";
import { usePermissionStore } from "@/stores/permission";
import { useProjectStore } from "@/stores/project";
import { useRealtimeStore } from "@/stores/realtime";

type RequestVisualStatus = "canceled" | "ok" | "failed";

function requestStatusOf(r: RequestRecord): RequestVisualStatus {
  if (r.canceled) {
    return "canceled";
  }
  return r.ok ? "ok" : "failed";
}

const REQUEST_STATUS_CLASS: Record<RequestVisualStatus, string> = {
  canceled: "",
  ok: "libci-is-on",
  failed: "libci-is-off",
};

function requestStatusClass(r: RequestRecord): string {
  return REQUEST_STATUS_CLASS[requestStatusOf(r)];
}

function requestStatusLabel(r: RequestRecord): string {
  if (r.canceled) {
    return "Canceled";
  }
  return String(r.status || "ERR");
}

const enabled = devkitEnabled;
const open = ref(false);

const menuOpen = ref(false);
const activeTab = ref<"perm" | "identity" | "requests" | "session">("perm");

function openFeature(name: typeof activeTab.value) {
  activeTab.value = name;
  open.value = true;
  menuOpen.value = false;
}

const auth = useAuthStore();
const permission = usePermissionStore();
const projectStore = useProjectStore();
const realtime = useRealtimeStore();
const feedback = useFeedback();

const originalCodes = ref<Set<MemberCode>>(new Set());
const originalReadonly = ref(permission.readonly);
const originalRoleGradient = ref(permission.roleGradient);
let baselineCaptured = false;

function captureBaseline(): void {
  if (baselineCaptured) {
    return;
  }
  originalCodes.value = new Set(permission.codes);
  originalReadonly.value = permission.readonly;
  originalRoleGradient.value = permission.roleGradient;
  baselineCaptured = true;
}

watch(
  () => open.value,
  v => {
    if (v) {
      captureBaseline();
    }
  },
);
// A different account must not inherit the previous session's dev-simulation baseline.
watch(
  () => auth.token,
  () => {
    baselineCaptured = false;
    originalCodes.value = new Set();
    originalReadonly.value = false;
    originalRoleGradient.value = null;
  },
);

const ownedStrings = computed(() => [...permission.codes].map(String));
const tree = computed(() => buildPermissionTree(PERMISSION_CATALOG, ownedStrings.value));

function allLeafPathsOf(nodes: CodeNode[]): string[] {
  const out: string[] = [];
  const walk = (list: CodeNode[]) => {
    for (const n of list) {
      out.push(...n.leaves);
      walk(n.children);
    }
  };
  walk(nodes);
  return [...new Set(out)];
}

const allLeafPaths = computed(() => allLeafPathsOf(tree.value));

function allBranchPathsOf(nodes: CodeNode[]): string[] {
  const out: string[] = [];
  const walk = (list: CodeNode[]) => {
    for (const n of list) {
      if (n.children.length > 0) {
        out.push(n.path);
        walk(n.children);
      }
    }
  };
  walk(nodes);
  return out;
}

function grant(code: string) {
  const next = new Set(permission.codes);
  next.add(memberCode(code));
  permission.setCodes(next);
  permission.setReadonly(false);
}

function revoke(code: string) {
  const next = new Set(permission.codes);
  next.delete(memberCode(code));
  permission.setCodes(next);
}

function setMany(codes: string[], on: boolean) {
  for (const c of codes) {
    if (on) {
      grant(c);
    } else {
      revoke(c);
    }
  }
}

function isOwned(code: string): boolean {
  return permission.codes.has(memberCode(code));
}

function isOriginallyOwned(code: string): boolean {
  return originalCodes.value.has(memberCode(code));
}

const expandedPaths = ref<Set<string>>(new Set());

function isExpanded(path: string): boolean {
  return expandedPaths.value.has(path);
}

function toggleExpand(path: string) {
  const next = new Set(expandedPaths.value);
  if (next.has(path)) {
    next.delete(path);
  } else {
    next.add(path);
  }
  expandedPaths.value = next;
}

const api: DevkitPermApi = {
  isOwned,
  isOriginallyOwned,
  grant,
  revoke,
  setMany,
  isExpanded,
  toggleExpand,
};
provideDevkitPerm(api);

function selectAll() {
  setMany(allLeafPaths.value, true);
}

function selectNone() {
  setMany(allLeafPaths.value, false);
}

function restore() {
  permission.setCodes(new Set(originalCodes.value));
  permission.setReadonly(originalReadonly.value);
  permission.setRoleGradient(originalRoleGradient.value);
  feedback.notify({ kind: "success", message: "Restored to permissions at panel open" });
}

function expandAll() {
  expandedPaths.value = new Set(allBranchPathsOf(tree.value));
}

function collapseAll() {
  expandedPaths.value = new Set();
}

const customCode = ref("");

function addCustom() {
  const c = customCode.value.trim();
  if (!c) {
    return;
  }
  grant(c);
  feedback.notify({ kind: "info", message: `Granted custom code ${c}` });
  customCode.value = "";
}

const isAdminGranted = computed(() => auth.isAdmin);

function setAdminGranted(on: boolean) {
  if (on) {
    grant(AdminScope.PlatformAdmin);
    feedback.notify({ kind: "success", message: "Promoted to Admin" });
  } else {
    revoke(AdminScope.PlatformAdmin);
    feedback.notify({ kind: "info", message: "Revoked Admin promotion" });
  }
}

const simRole = ref<ProjectRole>("OWNER");

function applyRoleSim() {
  const scopeId = projectStore.projectId != null ? String(projectStore.projectId) : "this";
  permission.setRoleGradient({ domain: "project", scopeId, role: simRole.value });
  feedback.notify({ kind: "success", message: `Simulated project role ${simRole.value} (scopeId=${scopeId})` });
}

function clearRoleSim() {
  permission.setRoleGradient(null);
  feedback.notify({ kind: "info", message: "Cleared role-gradient simulation" });
}

function fmtMs(ms: number): string {
  return ms >= 1000 ? `${(ms / 1000).toFixed(1)}s` : `${ms}ms`;
}

function fmtTime(at: number): string {
  return new Date(at).toLocaleTimeString();
}

function confirmClearStats() {
  clearRequestStats();
  feedback.notify({ kind: "info", message: "Request stats cleared" });
}

const tokenPreview = computed(() =>
  auth.token ? `${auth.token.slice(0, 16)}${auth.token.length > 16 ? "…" : ""}` : "(empty)",
);
const expireText = computed(() =>
  auth.expireAt == null ? "Never expires (dev fake token)" : new Date(auth.expireAt).toLocaleString(),
);

const clipboard = useCopyClipboard();

async function copyToken(): Promise<void> {
  await clipboard.copy(auth.token ?? undefined);
}

async function reloadPerms() {
  try {
    await loadSessionContext();
    feedback.notify({ kind: "success", message: "Reloaded permissions / profile" });
  } catch (e) {
    feedback.notify({ kind: "error", message: `Refresh failed: ${String(e)}` });
  }
}

function confirmLogout() {
  void feedback
    .modal({
      title: "Sign out",
      message: "Devkit: confirm ending the current session?",
      confirmText: "Sign out",
      cancelText: "Cancel",
    })
    .then(async ok => {
      if (!ok) {
        return;
      }
      try {
        await useLogin().logout();
      } catch {
        // App.vue navigates when isLoggedIn flips; the error was already surfaced by useLogin.
      }
    })
    .catch(() => undefined);
}
</script>

<template>
  <div v-if="enabled" class="devkit">
    <transition name="libci-devkit-pop">
      <section v-if="open" class="libci-devkit__panel" data-test="devkit-panel">
        <header class="libci-devkit__header">
          <span class="libci-devkit__title">Devkit</span>
          <span class="libci-devkit__hint">Dev tool</span>
          <NButton class="libci-devkit__close" text @click="open = false"> ✕</NButton>
        </header>

        <NTabs v-model:value="activeTab" class="libci-devkit__tabs" size="small" type="line">
          <NTabPane name="perm" tab="I Can">
            <div class="libci-devkit__toolbar">
              <NButton size="tiny" @click="selectAll"> Select all</NButton>
              <NButton size="tiny" @click="selectNone"> Clear</NButton>
              <NButton size="tiny" @click="restore"> Restore</NButton>
              <NButton size="tiny" @click="expandAll"> Expand</NButton>
              <NButton size="tiny" @click="collapseAll"> Collapse</NButton>
            </div>
            <p class="libci-devkit__note">
              Manually grant member capability codes (tree split by <code>:</code>). <code>this</code> stands for the
              current space/project and resolves the same as <code>projectContext</code>; checking
              <code>perm:libci:any:admin</code> also promotes Admin.
            </p>
            <div class="libci-devkit__tree">
              <CodeTreeNode v-for="node in tree" :key="node.path || node.segment" :node="node" />
            </div>
            <div class="libci-devkit__custom">
              <NInput
                v-model:value="customCode"
                placeholder="Custom code, e.g. project:123:delete"
                size="tiny"
                @keyup.enter="addCustom"
              />
              <NButton size="tiny" type="primary" @click="addCustom"> Add</NButton>
            </div>
          </NTabPane>

          <NTabPane name="identity" tab="Identity">
            <div class="libci-devkit__row">
              <span>Promote to Admin (perm:libci:any:admin)</span>
              <NSwitch :round="false" :value="isAdminGranted" @update:value="setAdminGranted" />
            </div>
            <div class="libci-devkit__row">
              <span>Simulate read-only (403 feedback)</span>
              <NSwitch
                :round="false"
                :value="permission.readonly"
                @update:value="(v: boolean) => permission.setReadonly(v)"
              />
            </div>
            <NDivider title-placement="left"> Role-gradient simulation (roleAtLeast / roleIs)</NDivider>
            <div class="libci-devkit__row libci-devkit__row--wrap">
              <EnumSelect
                :model-value="simRole"
                :options="ENUMS.projectRole"
                style="width: 120px"
                @update:model-value="(v: unknown) => (simRole = v as ProjectRole)"
              />
              <NButton size="tiny" type="primary" @click="applyRoleSim"> Apply</NButton>
              <NButton size="tiny" @click="clearRoleSim"> Clear</NButton>
            </div>
            <p class="libci-devkit__note">
              scopeId uses the current project id; falls back to <code>this</code> when no project is open.
            </p>
          </NTabPane>

          <NTabPane name="requests" tab="Requests">
            <div class="libci-devkit__stats">
              <div class="libci-devkit__stat">
                <span class="libci-devkit__stat-num">{{ requestStats.total }}</span>
                <span class="libci-devkit__stat-label">Total</span>
              </div>
              <div class="libci-devkit__stat">
                <span class="libci-devkit__stat-num libci-is-on">{{ requestStats.success }}</span>
                <span class="libci-devkit__stat-label">Success</span>
              </div>
              <div class="libci-devkit__stat">
                <span class="libci-devkit__stat-num libci-is-off">{{ requestStats.error }}</span>
                <span class="libci-devkit__stat-label">Failed</span>
              </div>
              <div class="libci-devkit__stat">
                <span class="libci-devkit__stat-num">{{ requestStats.canceled }}</span>
                <span class="libci-devkit__stat-label">Cancel</span>
              </div>
              <div class="libci-devkit__stat">
                <span class="libci-devkit__stat-num">{{ requestStats.inflight }}</span>
                <span class="libci-devkit__stat-label">In flight</span>
              </div>
              <div class="libci-devkit__stat">
                <span class="libci-devkit__stat-num">{{ fmtMs(avgDurationMs) }}</span>
                <span class="libci-devkit__stat-label">Avg duration</span>
              </div>
            </div>
            <div class="libci-devkit__toolbar">
              <NButton size="tiny" @click="confirmClearStats"> Clear</NButton>
            </div>

            <NDivider title-placement="left"> Endpoint aggregation (by count)</NDivider>
            <p v-if="endpointRanking.length === 0" class="libci-devkit__note">No request records yet.</p>
            <ul v-else class="libci-devkit__req-list">
              <li v-for="s in endpointRanking" :key="s.key" class="libci-devkit__req-row">
                <code class="libci-devkit__req-url libci-truncate">{{ s.key }}</code>
                <span class="libci-devkit__req-meta">
                  ×{{ s.count }}
                  <span v-if="s.errors > 0" class="libci-is-off">failed {{ s.errors }}</span>
                  {{ fmtMs(Math.round(s.totalMs / s.count)) }}
                </span>
              </li>
            </ul>

            <NDivider title-placement="left"> Recent requests</NDivider>
            <ul class="libci-devkit__req-list">
              <li v-for="r in requestStats.records" :key="r.id" class="libci-devkit__req-row">
                <span :class="requestStatusClass(r)" class="libci-devkit__req-status">
                  {{ requestStatusLabel(r) }}
                </span>
                <code class="libci-devkit__req-url libci-truncate">{{ r.method }} {{ r.url }}</code>
                <span class="libci-devkit__req-meta">{{ fmtMs(r.du) }} · {{ fmtTime(r.at) }}</span>
              </li>
            </ul>
          </NTabPane>

          <NTabPane name="session" tab="Session">
            <dl class="libci-devkit__kv">
              <dt>Token</dt>
              <dd>
                <code>{{ tokenPreview }}</code>
                <NButton size="tiny" text type="primary" @click="copyToken"> Copy</NButton>
              </dd>
              <dt>Expiry</dt>
              <dd>{{ expireText }}</dd>
              <dt>isAdmin</dt>
              <dd :class="{ 'libci-is-on': auth.isAdmin }">
                {{ auth.isAdmin ? "Yes" : "No" }}
              </dd>
              <dt>isExpired</dt>
              <dd :class="{ 'libci-is-on': auth.isExpired }">
                {{ auth.isExpired ? "Yes" : "No" }}
              </dd>
              <dt>Read-only</dt>
              <dd :class="{ 'libci-is-on': permission.readonly }">
                {{ permission.readonly ? "Yes" : "No" }}
              </dd>
              <dt>Realtime</dt>
              <dd :class="realtime.status === 'connected' ? 'libci-is-on' : 'libci-is-off'">
                {{ realtime.status === "connected" ? "Connected" : "Disconnected" }}
                <NButton size="tiny" text type="primary" @click="realtime.connect()"> Reconnect</NButton>
              </dd>
            </dl>
            <div class="libci-devkit__toolbar">
              <NButton size="tiny" @click="reloadPerms"> Reload permissions</NButton>
              <NButton size="tiny" type="error" @click="confirmLogout"> Sign out</NButton>
            </div>
          </NTabPane>
        </NTabs>
      </section>
    </transition>

    <NFloatButton
      :show-menu="menuOpen"
      :title="menuOpen ? 'Collapse Devkit' : 'Open Devkit'"
      bottom="20"
      data-test="devkit-fab"
      menu-trigger="click"
      position="fixed"
      right="20"
      @update:show-menu="menuOpen = $event"
    >
      <template #default>
        <NIcon :size="20">
          <IconLucideWrench />
        </NIcon>
      </template>
      <template #menu>
        <NFloatButton title="I Can" @click="openFeature('perm')">
          <template #default>
            <NIcon :size="18">
              <IconLucideKey />
            </NIcon>
          </template>
        </NFloatButton>
        <NFloatButton title="Identity" @click="openFeature('identity')">
          <template #default>
            <NIcon :size="18">
              <IconLucideUser />
            </NIcon>
          </template>
        </NFloatButton>
        <NFloatButton title="Requests" @click="openFeature('requests')">
          <template #default>
            <NIcon :size="18">
              <IconLucideBarChart3 />
            </NIcon>
          </template>
        </NFloatButton>
        <NFloatButton title="Session" @click="openFeature('session')">
          <template #default>
            <NIcon :size="18">
              <IconLucideMessageCircle />
            </NIcon>
          </template>
        </NFloatButton>
      </template>
    </NFloatButton>
  </div>
</template>

<style scoped>
.libci-devkit__panel {
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
  min-height: 0;
  position: fixed;
  right: 20px;
  bottom: 74px;
  z-index: var(--z-devkit);
  width: var(--content-narrow);
  max-height: 78vh;
  background: var(--libci-color-bg-elevated);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-lg);
  box-shadow: var(--libci-color-shadow-sm);
  overflow: hidden;
}

.libci-devkit__header {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  padding: var(--space-sm) var(--space-md);
  background: var(--libci-color-nav-bg);
  color: var(--libci-color-text-primary);
}

.libci-devkit__title {
  font-weight: 700;
}

.libci-devkit__hint {
  font-size: var(--text-xs);
  opacity: 0.7;
  flex: 1;
}

.libci-devkit__close {
  border: none;
  background: transparent;
  color: var(--libci-color-text-primary);
  cursor: pointer;
  font-size: var(--text-md);
}

.libci-devkit__tabs {
  padding: 0 var(--space-sm) var(--space-sm);
  overflow: auto;
}

.libci-devkit__toolbar {
  align-items: center;
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-6);
  margin: var(--space-sm) 0;
}

.libci-devkit__note {
  font-size: var(--text-xs);
  color: var(--libci-color-text-tertiary);
  line-height: 1.5;
  margin: var(--space-xs) 0 var(--space-sm);
}

.libci-devkit__note code,
.libci-devkit__kv code {
  font-family: var(--font-mono);
  background: var(--libci-color-bg-hover);
  padding: 0 3px;
  border-radius: var(--radius-sm);
}

.libci-devkit__tree {
  max-height: 38vh;
  overflow: auto;
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-md);
  padding: var(--space-6);
}

.libci-devkit__custom {
  align-items: center;
  display: flex;
  gap: var(--space-6);
  margin-top: var(--space-sm);
}

.libci-devkit__row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-sm);
  padding: var(--space-6) 0;
  font-size: var(--text-base);
}

.libci-devkit__row--wrap {
  justify-content: flex-start;
}

.libci-devkit__kv {
  margin: 0;
  font-size: var(--text-sm);
}

.libci-devkit__kv dt {
  color: var(--libci-color-text-tertiary);
  margin-top: var(--space-6);
}

.libci-devkit__kv dd {
  margin: var(--space-2) 0 0;
  display: flex;
  align-items: center;
  gap: var(--space-sm);
}

.libci-devkit__kv dd.libci-is-on {
  color: var(--libci-color-success);
}

.libci-devkit__kv dd.libci-is-off {
  color: var(--libci-color-danger);
}

.libci-devkit__stats {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: var(--space-6);
  margin: var(--space-sm) 0;
}

.libci-devkit__stat {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-2);
  padding: var(--space-6) var(--space-xs);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-md);
}

.libci-devkit__stat-num {
  font-size: var(--text-15);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.libci-devkit__stat-label {
  font-size: var(--text-xs);
  color: var(--libci-color-text-tertiary);
}

.libci-devkit__req-list {
  list-style: none;
  margin: 0;
  padding: 0;
  max-height: 22vh;
  overflow: auto;
  font-size: var(--text-sm);
}

.libci-devkit__req-row {
  display: flex;
  align-items: center;
  gap: var(--space-6);
  padding: 3px 0;
  border-bottom: 1px dashed var(--libci-color-border);
}

.libci-devkit__req-status {
  flex: none;
  min-width: 34px;
  text-align: center;
  font-variant-numeric: tabular-nums;
  color: var(--libci-color-text-tertiary);
}

.libci-devkit__req-url {
  flex: 1;
  min-width: 0;
  font-family: var(--font-mono);
}

.libci-devkit__req-meta {
  flex: none;
  color: var(--libci-color-text-tertiary);
  display: inline-flex;
  gap: var(--space-6);
  font-variant-numeric: tabular-nums;
}

.libci-is-on {
  color: var(--libci-color-success);
}

.libci-is-off {
  color: var(--libci-color-danger);
}

.libci-devkit-pop-enter-active,
.libci-devkit-pop-leave-active {
  transition:
    opacity var(--transition-fast) ease,
    transform var(--transition-fast) ease;
}

.libci-devkit-pop-enter-from,
.libci-devkit-pop-leave-to {
  opacity: 0;
  transform: translateY(8px);
}
</style>
