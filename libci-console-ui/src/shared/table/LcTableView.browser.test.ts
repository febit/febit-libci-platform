/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { VueWrapper } from "@vue/test-utils";
import { flushPromises, mount } from "@vue/test-utils";
import type { DataTableColumns } from "naive-ui";
import { createPinia } from "pinia";
import { afterEach, describe, expect, it } from "vitest";
import i18n from "@/shared/i18n";
import { fromPromise } from "@/shared/source";
import LcTableView from "@/shared/table/LcTableView.vue";
import { useListTableSource } from "@/shared/table/source";
import "@/styles/tokens.css";
import "@/styles/global.css";

interface Row {
  id: number;
  name: string;
}

const ROWS: Row[] = Array.from({ length: 30 }, (_, i) => ({ id: i + 1, name: `row-${i + 1}` }));

const COLUMNS: DataTableColumns<Row> = [
  { title: "ID", key: "id", width: 80 },
  { title: "Name", key: "name", width: 200 },
];

interface Hosted {
  host: HTMLElement;
  wrapper: VueWrapper;
}

const mounted: Hosted[] = [];

function mountInFlexHost(height: number): Hosted {
  const host = document.createElement("div");
  host.style.cssText = `display:flex;flex-direction:column;height:${height}px`;
  document.body.appendChild(host);

  const wrapper = mount(LcTableView<Row, Record<string, unknown>>, {
    props: {
      source: useListTableSource<Row>({ rowKey: "id", fetch: () => fromPromise(Promise.resolve(ROWS)) }),
      columns: COLUMNS,
    },
    global: { plugins: [createPinia(), i18n] },
  });
  host.appendChild(wrapper.element as HTMLElement);

  const hosted = { host, wrapper };
  mounted.push(hosted);
  return hosted;
}

async function settleLayout(): Promise<void> {
  await flushPromises();
  for (let i = 0; i < 2; i++) {
    await new Promise<void>(resolve => requestAnimationFrame(() => resolve()));
  }
}

afterEach(() => {
  for (const { wrapper, host } of mounted.splice(0)) {
    wrapper.unmount();
    host.remove();
  }
});

describe("shared/table/LcTableView layout guards (real browser)", () => {
  it("view fills host height in flex column", async () => {
    const { host } = mountInFlexHost(400);
    await settleLayout();

    const view = host.querySelector<HTMLElement>(".libci-table-view")!;
    expect(host.clientHeight).toBe(400);
    expect(view.clientHeight).toBeGreaterThan(0);
    expect(Math.abs(view.clientHeight - host.clientHeight)).toBeLessThanOrEqual(1);
  });

  it("table stretches beyond header without exceeding host", async () => {
    const { host } = mountInFlexHost(400);
    await settleLayout();

    const table = host.querySelector<HTMLElement>(".n-data-table")!;
    expect(table.clientHeight).toBeGreaterThan(100);
    expect(table.getBoundingClientRect().height).toBeLessThanOrEqual(host.clientHeight + 1);
  });

  it("overflow stays inside table, host not stretched", async () => {
    const { host } = mountInFlexHost(320);
    await settleLayout();

    const rows = host.querySelectorAll<HTMLElement>(".n-data-table-tbody .n-data-table-tr");
    expect(rows.length).toBeGreaterThanOrEqual(ROWS.length);

    const first = rows[0]!.getBoundingClientRect();
    const last = rows[rows.length - 1]!.getBoundingClientRect();
    const contentHeight = last.bottom - first.top;
    expect(contentHeight).toBeGreaterThan(host.clientHeight);

    expect(host.scrollHeight).toBeLessThanOrEqual(host.clientHeight + 1);
  });

  it("sorted column uses soft background, keeps cell border", async () => {
    const host = document.createElement("div");
    host.className = "libci-app";
    document.body.appendChild(host);

    const wrapper = mount(LcTableView<Row, Record<string, unknown>>, {
      props: {
        source: useListTableSource<Row>({
          rowKey: "id",
          initialSort: ["id"],
          fetch: () => fromPromise(Promise.resolve(ROWS)),
        }),
        columns: [{ title: "ID", key: "id", width: 80, sorter: true }],
      },
      global: { plugins: [createPinia(), i18n] },
    });
    host.appendChild(wrapper.element as HTMLElement);
    mounted.push({ host, wrapper });
    await settleLayout();
    await new Promise<void>(resolve => setTimeout(resolve, 250));

    const probe = document.createElement("div");
    probe.style.backgroundColor = "var(--libci-color-bg-hover)";
    probe.style.borderBottom = "1px solid var(--libci-color-border-soft)";
    host.appendChild(probe);
    const probeStyle = getComputedStyle(probe);
    const softBackground = probeStyle.backgroundColor;
    const softBorder = probeStyle.borderBottomColor;
    probe.remove();

    const sortedTh = host.querySelector<HTMLElement>(".n-data-table-th--sorting")!;
    const sortedTd = host.querySelector<HTMLElement>(".n-data-table-td--sorting")!;
    const softToken = getComputedStyle(document.documentElement).getPropertyValue("--libci-color-bg-hover").trim();
    expect(getComputedStyle(sortedTh).getPropertyValue("--n-merged-th-color-sorting").trim()).toBe(softToken);
    expect(getComputedStyle(sortedTd).backgroundColor).toBe(softBackground);
    expect(getComputedStyle(sortedTd).borderBottomColor).toBe(softBorder);
  });
});
