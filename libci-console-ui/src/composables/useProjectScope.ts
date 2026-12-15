/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectVO } from "@/api/schema";
import type { AppError } from "@/shared/contract";
import type { MemberCode } from "@/domain/permission";
import { roleToCode, toProjMemberCodes } from "@/domain/permission";
import { computed, onScopeDispose, reactive, ref, watch } from "vue";
import { useRoute } from "vue-router";
import { ProjectMembershipsApi, ProjectsApi } from "@/api";
import { notifyError } from "@/shared/composables/useFeedback";
import { normalizeError } from "@/shared/http/error";
import { PROJECT_FULL_PATH_PARAM } from "@/router/projectRoutes";
import { usePermissionStore } from "@/stores/permission";
import { useProjectStore } from "@/stores/project";

// Singleton guard: only the first caller orchestrates, otherwise every page caller would add its own watch and requests.
interface ProjectScopeOrchestrator {
  stop: () => void;
}

let orchestrator: ProjectScopeOrchestrator | null = null;
// Module-level: the orchestrator is a singleton, so every consumer must observe the same flags.
const resolving = ref(false);
const error = ref<AppError | null>(null);

function isProjectNotFound(failure: AppError): boolean {
  return failure.code === "CONSOLE_PROJECT_NOT_FOUND" || failure.httpStatus === 404;
}

export function resetProjectScope(): void {
  orchestrator?.stop();
  error.value = null;
}

export interface ProjectScopeApi {
  resolving: boolean;
  brief: ProjectVO | null;
  can: (code: MemberCode) => boolean;
  error: AppError | null;
  notFound: boolean;
}

export function useProjectScope(): ProjectScopeApi {
  const projectStore = useProjectStore();
  const permission = usePermissionStore();
  const route = useRoute();

  const brief = computed<ProjectVO | null>(() => projectStore.brief);

  function can(code: MemberCode): boolean {
    return permission.canInProject(projectStore.projectId, code);
  }

  if (!orchestrator) {
    const routeFullPath = computed(() => String(route.params[PROJECT_FULL_PATH_PARAM] ?? ""));
    // Only the codes this project added are removed on leaving: a stale entry snapshot would also drop
    // account-level permissions granted while the project was open.
    let addedCodes: MemberCode[] = [];
    // Race guard: only the latest request may commit; teardown sets -1 to invalidate in-flight requests.
    let requestSeq = 0;

    function restoreAddedCodes() {
      if (!addedCodes.length) {
        return;
      }
      const drop = new Set(addedCodes);
      permission.setCodes([...permission.codes].filter(c => !drop.has(c)));
      addedCodes = [];
    }

    const stopWatch = watch(
      routeFullPath,
      async fullPath => {
        if (!fullPath) {
          return;
        }
        restoreAddedCodes();
        error.value = null;
        resolving.value = true;
        const seq = ++requestSeq;
        try {
          const b = await ProjectsApi.getByFullPath({ fullPath });
          // Superseded: not even the store may be written, or the old brief overwrites the new one.
          if (seq !== requestSeq) {
            return;
          }
          projectStore.initFromRoute(b);
          try {
            const membership = await ProjectMembershipsApi.myMembership({ id: String(b.id) });
            if (seq !== requestSeq) {
              return;
            }
            const projCodes = toProjMemberCodes(membership.accesses ?? []);
            // Union, never "the last role": the backend grants every role's accesses, and `roles` is sorted by enum order.
            for (const role of membership.roles ?? []) {
              projCodes.push(roleToCode(role));
            }
            const before = new Set(permission.codes);
            permission.setCodes([...permission.codes, ...projCodes]);
            addedCodes = [...permission.codes].filter(c => !before.has(c));
          } catch (e) {
            if (seq === requestSeq) {
              notifyError(e);
              // The brief is valid: keep it so project data still loads; `can` fails closed without project codes.
            }
          }
        } catch (e) {
          // A superseded request's error says nothing about the current project: drop it.
          if (seq === requestSeq) {
            const failure = normalizeError(e);
            error.value = failure;
            // 404 is presented inline by the project shell; toasting it as well would be a second exit.
            if (!isProjectNotFound(failure)) {
              notifyError(failure);
            }
            // Never leave the previous project's brief under the failed project's URL.
            projectStore.reset();
          }
        } finally {
          if (seq === requestSeq) {
            resolving.value = false;
          }
        }
      },
      { immediate: true },
    );

    function stop() {
      requestSeq = -1;
      // Nobody will commit the in-flight request now; leave consumers stuck in the resolving state otherwise.
      resolving.value = false;
      restoreAddedCodes();
      stopWatch();
      orchestrator = null;
    }

    orchestrator = { stop };
    onScopeDispose(stop);
  }

  return reactive({
    resolving,
    brief,
    can,
    error,
    notFound: computed(() => error.value != null && isProjectNotFound(error.value)),
  });
}

// HMR: the old module's route watch may still be alive, so both would orchestrate.
if (import.meta.hot) {
  import.meta.hot.dispose(() => resetProjectScope());
}
