/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it, vi } from "vitest";
import { effectScope } from "vue";
import { readSource, walkSource } from "../../test/scan";
import { useBus } from "./useBus";

function withScope<T>(fn: () => T): T {
  const scope = effectScope();
  let result!: T;
  scope.run(() => {
    result = fn();
  });
  return result;
}

describe("useBus (cross-scope dataChange event bus)", () => {
  it("emit notifies subscribed topics, void topic passes no payload", () => {
    const { dataChange } = useBus();
    const onSpace = vi.fn();
    const onProject = vi.fn();
    withScope(() => dataChange.on("space", onSpace));
    withScope(() => dataChange.on("project", onProject));

    dataChange.emit("space");
    expect(onSpace).toHaveBeenCalledTimes(1);
    expect(onSpace).toHaveBeenCalledWith(undefined);
    expect(onProject).not.toHaveBeenCalled();
  });

  it("topics with payload carry data", () => {
    const { dataChange } = useBus();
    const onProject = vi.fn();
    withScope(() => dataChange.on("project", onProject));

    dataChange.emit("project", { id: 7 });
    expect(onProject).toHaveBeenCalledWith({ id: 7 });
  });

  it("all subscribers on a topic receive events", () => {
    const { dataChange } = useBus();
    const a = vi.fn();
    const b = vi.fn();
    withScope(() => dataChange.on("space", a));
    withScope(() => dataChange.on("space", b));

    dataChange.emit("space");
    expect(a).toHaveBeenCalledTimes(1);
    expect(b).toHaveBeenCalledTimes(1);
  });

  it("effectScope disposal unsubscribes (onScopeDispose)", () => {
    const { dataChange } = useBus();
    const fn = vi.fn();
    const scope = effectScope();
    scope.run(() => dataChange.on("space", fn));
    scope.stop();

    dataChange.emit("space");
    expect(fn).not.toHaveBeenCalled();
  });

  it("different topics stay isolated", () => {
    const { dataChange } = useBus();
    const space = vi.fn();
    const project = vi.fn();
    withScope(() => dataChange.on("space", space));
    withScope(() => dataChange.on("project", project));

    dataChange.emit("project");
    expect(project).toHaveBeenCalledTimes(1);
    expect(space).not.toHaveBeenCalled();
  });

  it("every emitted topic has a production subscriber", () => {
    const emitted = new Set<string>();
    const subscribed = new Set<string>();
    for (const file of walkSource({ include: /\.(?:ts|vue)$/ })) {
      const code = readSource(file);
      for (const m of code.matchAll(/dataChange\.(emit|on)\(\s*(['"])([^'"]+)\2/g)) {
        (m[1] === "emit" ? emitted : subscribed).add(m[3]!);
      }
    }
    const missing = [...emitted].filter(topic => !subscribed.has(topic));
    expect(missing, `无生产订阅的 dataChange topic：${missing.join(", ")}`).toEqual([]);
    expect(emitted.size).toBeGreaterThan(0);
  });
});
