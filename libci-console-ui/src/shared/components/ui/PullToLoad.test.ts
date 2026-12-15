/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// A page fetch in flight during refresh() must be dropped: its rows were paginated against the old window.
import { flushPromises, mount } from "@vue/test-utils";
import { describe, expect, it } from "vitest";
import i18n from "@/shared/i18n";

// jsdom 未实现 matchMedia；vueuc 的 VirtualList 在 setup 期间调用它，缺失会令组件构造抛错
if (!window.matchMedia) {
  window.matchMedia = (query: string) =>
    ({
      matches: false,
      media: query,
      onchange: null,
      addListener: () => {},
      removeListener: () => {},
      addEventListener: () => {},
      removeEventListener: () => {},
      dispatchEvent: () => false,
    }) as unknown as MediaQueryList;
}

interface Row {
  id: number;
}

interface Deferred<T> {
  promise: Promise<T>;
  resolve: (value: T) => void;
}

function deferred<T>(): Deferred<T> {
  let resolve!: (value: T) => void;
  const promise = new Promise<T>(res => {
    resolve = res;
  });
  return { promise, resolve };
}

function exposed(wrapper: ReturnType<typeof mount>) {
  return wrapper.vm as unknown as {
    rows: Row[];
    loading: boolean;
    refresh: () => Promise<void>;
    loadNewer: () => Promise<boolean>;
    loadOlder: () => Promise<boolean>;
  };
}

function mountList(fetches: { initial: Deferred<Row[]>; older?: Deferred<Row[]>; newer?: Deferred<Row[]> }) {
  // A generic SFC cannot infer TRow at the mount site: cast the props once here.
  return mount(PullToLoad, {
    global: { plugins: [i18n] },
    props: {
      fetchInitial: () => fetches.initial.promise,
      fetchNewer: () => fetches.newer?.promise ?? Promise.resolve([]),
      fetchOlder: fetches.older ? () => fetches.older!.promise : undefined,
      keyOf: (row: Row) => row.id,
      immediate: false,
    } as never,
  });
}

describe("shared/components/ui/PullToLoad (pagination concurrency)", () => {
  it("stale pages during refresh are dropped", async () => {
    const initial = deferred<Row[]>();
    const older = deferred<Row[]>();
    const wrapper = mountList({ initial, older });
    const list = exposed(wrapper);

    const paging = list.loadOlder();
    const refreshing = list.refresh();
    initial.resolve([{ id: 100 }, { id: 99 }]);
    await refreshing;
    expect(list.rows.map(r => r.id)).toEqual([100, 99]);

    // Belongs to the previous window: must not touch rows.
    older.resolve([{ id: 1 }, { id: 2 }]);
    await expect(paging).resolves.toBe(false);
    expect(list.rows.map(r => r.id)).toEqual([100, 99]);
  });

  it("newer pages during refresh are also dropped", async () => {
    const initial = deferred<Row[]>();
    const newer = deferred<Row[]>();
    const wrapper = mountList({ initial, newer });
    const list = exposed(wrapper);

    const paging = list.loadNewer();
    const refreshing = list.refresh();
    initial.resolve([{ id: 100 }]);
    await refreshing;

    newer.resolve([{ id: 200 }]);
    await expect(paging).resolves.toBe(false);
    expect(list.rows.map(r => r.id)).toEqual([100]);
  });

  it("normal pagination still appends/prepends", async () => {
    const initial = deferred<Row[]>();
    const older = deferred<Row[]>();
    const newer = deferred<Row[]>();
    const wrapper = mountList({ initial, older, newer });
    const list = exposed(wrapper);

    const refreshing = list.refresh();
    initial.resolve([{ id: 100 }]);
    await refreshing;

    const pagingOlder = list.loadOlder();
    older.resolve([{ id: 99 }]);
    await expect(pagingOlder).resolves.toBe(true);
    expect(list.rows.map(r => r.id)).toEqual([100, 99]);

    const pagingNewer = list.loadNewer();
    newer.resolve([{ id: 101 }, { id: 100 }]);
    await expect(pagingNewer).resolves.toBe(true);
    // dedupe on prepend: 101 is new, 100 already exists
    // dedupe on prepend: 101 is new, 100 already exists
    expect(list.rows.map(r => r.id)).toEqual([101, 100, 99]);
  });

  it("refresh during loading queues a rerun", async () => {
    const first = deferred<Row[]>();
    const second = deferred<Row[]>();
    let calls = 0;
    const wrapper = mount(PullToLoad, {
      global: { plugins: [i18n] },
      props: {
        fetchInitial: () => (++calls === 1 ? first.promise : second.promise),
        fetchNewer: () => Promise.resolve([]),
        keyOf: (row: Row) => row.id,
        immediate: false,
      } as never,
    });
    const list = exposed(wrapper);

    const initial = list.refresh();
    // Tab / project switch while the first window is still in flight.
    const queued = list.refresh();
    first.resolve([{ id: 1 }]);
    await Promise.all([initial, queued]);
    await flushPromises();
    expect(calls).toBe(2);

    second.resolve([{ id: 2 }]);
    await flushPromises();
    expect(list.rows.map(r => r.id)).toEqual([2]);
  });
});
