/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { VNode, VNodeArrayChildren } from "vue";
import type { DetailEntry } from "./data";
import type { ProjectActivityVO } from "@/api/schema";
import { NPopover, NTag } from "naive-ui";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { severityGutterStyle } from "@/components/meta/activity";
import { ENUMS } from "@/components/meta/enums";
import { renderActor, renderExpand, renderSummary } from "./render";

const mocks = vi.hoisted(() => ({ buildDetails: vi.fn<() => DetailEntry[]>() }));

vi.mock("./data", async importOriginal => {
  const actual = await importOriginal<typeof import("./data")>();
  return { ...actual, buildDetails: mocks.buildDetails };
});

vi.mock("@/components/meta/enums", async importOriginal => ({
  ...(await importOriginal<typeof import("@/components/meta/enums")>()),
  ENUMS: {
    activityType: { SETTING_CHANGED: { label: () => "Changed setting" } },
    operationSeverity: {
      NORMAL: { color: "#94a3b8" },
      ELEVATED: { color: "#f59e0b" },
      CRITICAL: { color: "#dc2626" },
    },
    projectRole: { OWNER: { label: () => "Owner" } },
    visibility: { PRIVATE: { label: () => "Private" } },
    ciVariableScope: {},
    activityWebhookEvent: {},
    runnerAccessLevel: {},
    pipelineSource: {},
  },
}));

vi.mock("@/shared/i18n", async () => {
  const { mockSharedI18n } = await import("@/test-utils/i18n");
  return mockSharedI18n();
});

function vo(partial: Record<string, unknown> = {}): ProjectActivityVO {
  return {
    projectId: 1,
    type: "SETTING_CHANGED",
    action: "UPDATE",
    outcome: "SUCCESS",
    severity: "NORMAL",
    actorType: "USER",
    actorRef: "user:1",
    actorName: "alice",
    objectType: "PROJECT",
    objectId: 10,
    objectLabel: "p1",
    sourceIp: null,
    createdAt: "2026-01-01T00:00:00Z",
    data: {},
    ...partial,
  } as unknown as ProjectActivityVO;
}

function kids(vnode: VNode): VNode[] {
  return ((vnode.children ?? []) as VNodeArrayChildren).filter(
    (c): c is VNode => typeof c === "object" && c !== null && !Array.isArray(c),
  );
}

function classOf(vnode: VNode): string {
  return String(vnode.props?.class ?? "");
}

function hasClass(vnode: VNode, needle: string): boolean {
  return classOf(vnode).split(/\s+/).includes(needle);
}

describe("severityGutterStyle (severity color bar)", () => {
  it("colors come from ENUMS, new members work", () => {
    expect(severityGutterStyle("CRITICAL").background).toBe(ENUMS.operationSeverity.CRITICAL.color);
    expect(severityGutterStyle("ELEVATED").background).toBe(ENUMS.operationSeverity.ELEVATED.color);
  });

  it("missing severity falls back to normal", () => {
    expect(severityGutterStyle(null).background).toBe(ENUMS.operationSeverity.NORMAL.color);
    expect(severityGutterStyle(undefined).background).toBe(ENUMS.operationSeverity.NORMAL.color);
  });
});

describe("renderActor (actor column)", () => {
  it("wraps NPopover for USER with actorRef, shows ID on hover", () => {
    const vnode = renderActor(vo({ actorType: "USER", actorRef: "user:7", actorName: "bob" }));
    expect(vnode.type).toBe(NPopover);

    const slots = vnode.children as { trigger: () => VNode; default: () => VNode };
    const cell = slots.trigger();
    expect(classOf(cell)).toBe("libci-stream-actor-cell");
    expect(kids(cell).length).toBeGreaterThan(0);
  });

  it("adds external tag for EXTERNAL, no Popover", () => {
    const vnode = renderActor(vo({ actorType: "EXTERNAL", actorRef: null }));
    expect(vnode.type).toBe("div");

    const tags = kids(vnode).filter(c => c.type === NTag);
    expect(tags).toHaveLength(1);
    expect(tags[0]!.props?.class).toBe("libci-stream-actor-tag");
  });

  it("no Popover for USER without actorRef", () => {
    const vnode = renderActor(vo({ actorType: "USER", actorRef: null }));
    expect(vnode.type).toBe("div");
  });

  it("missing actorName -> falls back to unknown", () => {
    const vnode = renderActor(vo({ actorType: null, actorName: null }));
    const nameSpan = kids(vnode).find(c => hasClass(c, "libci-stream-actor"));
    expect(nameSpan!.children as string).toBe("T:entity.projectActivity.props.unknown.label");
    expect(nameSpan!.props?.title).toBe("T:entity.projectActivity.props.unknown.label");
  });
});

describe("renderSummary (summary column)", () => {
  it("shows color bar + verb + parenthesized suffix", () => {
    const vnode = renderSummary(vo({ type: "SETTING_CHANGED", severity: "CRITICAL", data: { scope: "x" } }));
    const spans = kids(vnode);

    expect((spans[0]!.props as { style?: Record<string, string> }).style?.background).toBe(
      ENUMS.operationSeverity.CRITICAL.color,
    );
    expect(spans[1]!.children).toBe("Changed setting");
  });

  it("no suffix node without a suffix (filter(Boolean) drops null)", () => {
    const vnode = renderSummary(vo({ data: {} }));
    expect(kids(vnode)).toHaveLength(2);
  });
});

describe("renderExpand (expanded details)", () => {
  beforeEach(() => {
    mocks.buildDetails.mockReset();
    mocks.buildDetails.mockReturnValue([]);
  });

  it("empty data -> empty state, no detail list", () => {
    const vnode = renderExpand(vo({ data: null }));
    expect(kids(vnode).some(c => hasClass(c, "libci-activity-detail__empty"))).toBe(true);
    expect(kids(vnode).some(c => hasClass(c, "libci-stream-detail__list"))).toBe(false);
  });

  it("with details -> renders list of items", () => {
    mocks.buildDetails.mockReturnValue([
      { key: "scope", label: "Scope", kind: "text", value: "project" },
      { key: "setting", label: "Setting", kind: "text", value: "x" },
    ] as DetailEntry[]);

    const list = kids(renderExpand(vo())).find(c => hasClass(c, "libci-stream-detail__list"));
    expect(kids(list!)).toHaveLength(2);
  });

  it("failure reason comes before the detail list", () => {
    mocks.buildDetails.mockReturnValue([{ key: "a", label: "A", kind: "text", value: "1" }] as DetailEntry[]);
    const vnode = renderExpand(vo({ data: { reason: "disk full" } }));
    const parts = kids(vnode);

    expect(hasClass(parts[1]!, "libci-activity-detail__reason")).toBe(true);
    expect(hasClass(parts[2]!, "libci-stream-detail__list")).toBe(true);
  });

  it("empty reason shows no reason row", () => {
    const vnode = renderExpand(vo({ data: { reason: "" } }));
    expect(kids(vnode).some(c => hasClass(c, "libci-activity-detail__reason"))).toBe(false);
  });

  it("audit meta: only non-empty items", () => {
    const vnode = renderExpand(vo({ sourceIp: "10.0.0.1", actorRef: "user:5", objectId: null }));
    const meta = kids(vnode).find(c => hasClass(c, "libci-stream-detail__meta"));

    expect(kids(meta!)).toHaveLength(3);
  });

  it("all-empty audit meta -> no meta block", () => {
    const vnode = renderExpand(vo({ sourceIp: null, actorRef: null, objectId: null }));
    expect(kids(vnode).some(c => hasClass(c, "libci-stream-detail__meta"))).toBe(false);
  });
});

describe("detail values (empty placeholders)", () => {
  beforeEach(() => {
    mocks.buildDetails.mockReset();
  });

  function entryValue(vnode: VNode, index = 0): VNode {
    const list = kids(vnode).find(c => hasClass(c, "libci-stream-detail__list"))!;
    const item = kids(list)[index]!;
    const cell = kids(item)[1]!;
    const raw = cell.children;
    return (Array.isArray(raw) ? raw[0] : raw) as VNode;
  }

  it("empty text detail -> placeholder", () => {
    mocks.buildDetails.mockReturnValue([{ key: "branch", label: "Branch", kind: "text", value: "" }] as DetailEntry[]);

    expect(entryValue(renderExpand(vo())).children).toBe("—");
  });

  it("text detail with value -> renders as-is", () => {
    mocks.buildDetails.mockReturnValue([
      { key: "branch", label: "Branch", kind: "text", value: "main" },
    ] as DetailEntry[]);

    expect(entryValue(renderExpand(vo())).children).toBe("main");
  });

  it("empty enum detail -> placeholder", () => {
    mocks.buildDetails.mockReturnValue([
      { key: "accessLevel", label: "Access level", kind: "enum", value: "", enumOpts: {} },
    ] as DetailEntry[]);

    expect(entryValue(renderExpand(vo())).children).toBe("—");
  });

  it("empty tags detail -> placeholder", () => {
    mocks.buildDetails.mockReturnValue([
      { key: "changes", label: "Changes", kind: "tags", value: [], enumOpts: {} },
    ] as DetailEntry[]);

    expect(entryValue(renderExpand(vo())).children).toBe("—");
  });
});
