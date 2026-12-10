/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { missingContextError } from "@/shared/http/error";
import { useI18n } from "vue-i18n";
import { GitRepoStarsApi, ProjectStarsApi } from "@/api";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";

export interface StarAccess<T> {
  starred: (target: T) => boolean;
  setStarred: (target: T, starred: boolean) => void;
  write: (target: T, next: boolean) => Promise<unknown>;
}

export interface StarToggleOptions {
  /** Success-toast i18n keys; omitted means no toast. */
  messages?: { starred: string; unstarred: string };
}

export function useStarToggle<T>(access: StarAccess<T>, opts: StarToggleOptions = {}) {
  const { t } = useI18n();
  const feedback = useFeedback();
  const mutation = useMutation<{ target: T; next: boolean }, void>(
    // `next` must be computed before the optimistic flip, or reading access.starred returns the flipped value.
    async ({ target, next }) => {
      await access.write(target, next);
    },
  );

  // Per-target, not global: a second click on a different row must not be dropped while the first write is in flight.
  const pendingTargets = new Set<T>();

  async function toggle(target: T): Promise<void> {
    if (pendingTargets.has(target)) {
      return;
    }
    pendingTargets.add(target);
    try {
      const prev = access.starred(target);
      const next = !prev;
      access.setStarred(target, next);
      const result = await mutation.run({ target, next });
      // Roll back the optimistic value; useMutation already surfaced the error.
      if (!result.ok) {
        access.setStarred(target, prev);
        return;
      }
      if (opts.messages) {
        // Explicit kind: a bare string would be downgraded to the info color by useFeedback.
        feedback.message({
          kind: "success",
          message: t(next ? opts.messages.starred : opts.messages.unstarred),
        });
      }
    } finally {
      pendingTargets.delete(target);
    }
  }

  return { toggle, loading: mutation.loading };
}

export interface ProjectStarTarget {
  id?: number | null;
  starred?: boolean;
}

export interface GitRepoStarTarget {
  id: number;
  starred?: boolean;
}

export function useProjectStar() {
  return useStarToggle<ProjectStarTarget>(
    {
      starred: p => !!p.starred,
      setStarred: (p, v) => {
        p.starred = v;
      },
      write: async (p, next) => {
        // Throw instead of returning: silence would report a false success.
        if (p.id == null) {
          throw missingContextError("project star: missing project id");
        }
        const projectId = p.id;
        if (next) {
          await ProjectStarsApi.add({ projectId });
        } else {
          await ProjectStarsApi.remove({ projectId });
        }
      },
    },
    {
      messages: {
        starred: "feat.home.projects.feedback.starred.title",
        unstarred: "feat.home.projects.feedback.unstarred.title",
      },
    },
  );
}

export function useGitRepoStar() {
  return useStarToggle<GitRepoStarTarget>(
    {
      starred: r => !!r.starred,
      setStarred: (r, v) => {
        r.starred = v;
      },
      write: async (r, next) => {
        if (next) {
          await GitRepoStarsApi.add({ repoId: String(r.id) });
        } else {
          await GitRepoStarsApi.remove({ repoId: String(r.id) });
        }
      },
    },
    {
      messages: {
        starred: "feat.home.projects.feedback.starred.title",
        unstarred: "feat.home.projects.feedback.unstarred.title",
      },
    },
  );
}
