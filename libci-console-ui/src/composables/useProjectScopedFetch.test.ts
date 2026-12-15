/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { RefreshOn, SourceFactory } from "@/shared/composables/useFetch";
import type { Source } from "@/shared/source";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { useProjectScopedFetch } from "@/composables";

const mocks = vi.hoisted(() => ({
  brief: { value: null as { id: number } | null },
  useFetch: vi.fn(),
}));

// brief must be a getter: a frozen snapshot would make refreshOn's source and guard one-shot and hide the refresh behavior.
vi.mock("@/composables/useProjectScope", () => ({
  useProjectScope: () => ({
    get brief() {
      return mocks.brief.value;
    },
  }),
}));

vi.mock("@/shared/composables/useFetch", () => ({
  useFetch: mocks.useFetch,
}));

interface Captured {
  factory: SourceFactory<unknown>;
  refreshOn: RefreshOn;
  opts: Record<string, unknown>;
}

function capture(): Captured {
  const [factory, opts] = mocks.useFetch.mock.calls.at(-1)! as [SourceFactory<unknown>, Record<string, unknown>];
  return { factory, opts, refreshOn: opts.refreshOn as RefreshOn };
}

describe("composables/useProjectScopedFetch (project-scoped fetching)", () => {
  beforeEach(() => {
    mocks.useFetch.mockReset();
    mocks.brief.value = null;
  });

  it("loaded project passes projectId to factory", () => {
    mocks.brief.value = { id: 42 };
    const source = { kind: "src" } as unknown as Source<unknown>;
    const factory = vi.fn(() => source);
    useProjectScopedFetch(factory);

    const captured = capture();
    expect(captured.factory({})).toBe(source);
    expect(factory).toHaveBeenCalledWith(42);
  });

  it("errorsToCaller passes through to useFetch", () => {
    useProjectScopedFetch(() => ({}) as Source<unknown>, { errorsToCaller: true });
    expect(capture().opts.errorsToCaller).toBe(true);
  });

  it("project not loaded: factory throws, useFetch turns it into error state", () => {
    const factory = vi.fn(() => ({}) as Source<unknown>);
    useProjectScopedFetch(factory);

    let thrown: unknown;
    try {
      capture().factory({});
    } catch (e) {
      thrown = e;
    }
    expect(thrown).toMatchObject({ code: "PROJECT_NOT_LOADED" });
    expect(factory).not.toHaveBeenCalled();
  });

  it("refreshOn uses brief as source and disables refresh before project ready", () => {
    mocks.brief.value = { id: 42 };
    useProjectScopedFetch(() => ({}) as Source<unknown>);
    const { refreshOn } = capture();
    const ro = refreshOn as Extract<RefreshOn, { sources: unknown }>;

    expect((ro.sources as () => unknown)()).toEqual({ id: 42 });

    mocks.brief.value = null;
    expect(ro.enabled!()).toBe(false);

    mocks.brief.value = { id: 7 };
    expect(ro.enabled!()).toBe(true);
  });
});
