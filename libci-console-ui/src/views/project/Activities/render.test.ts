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

describe("severityGutterStyle（严重度色条）", () => {
  it("颜色直接来自 ENUMS，新增成员也可见", () => {
    expect(severityGutterStyle("CRITICAL").background).toBe(ENUMS.operationSeverity.CRITICAL.color);
    expect(severityGutterStyle("ELEVATED").background).toBe(ENUMS.operationSeverity.ELEVATED.color);
  });

  it("缺失严重度回落 normal", () => {
    expect(severityGutterStyle(null).background).toBe(ENUMS.operationSeverity.NORMAL.color);
    expect(severityGutterStyle(undefined).background).toBe(ENUMS.operationSeverity.NORMAL.color);
  });
});

describe("renderActor（操作者列）", () => {
  it("操作者为 USER 且带 actorRef（账号）→ 包 NPopover，hover 展示 ID", () => {
    const vnode = renderActor(vo({ actorType: "USER", actorRef: "user:7", actorName: "bob" }));
    expect(vnode.type).toBe(NPopover);

    const slots = vnode.children as { trigger: () => VNode; default: () => VNode };
    const cell = slots.trigger();
    expect(classOf(cell)).toBe("libci-stream-actor-cell");
    expect(kids(cell).length).toBeGreaterThan(0);
  });

  it("操作者为 EXTERNAL → 不包 Popover，追加「外部」徽标", () => {
    const vnode = renderActor(vo({ actorType: "EXTERNAL", actorRef: null }));
    expect(vnode.type).toBe("div");

    const tags = kids(vnode).filter(c => c.type === NTag);
    expect(tags).toHaveLength(1);
    expect(tags[0]!.props?.class).toBe("libci-stream-actor-tag");
  });

  it("操作者为 USER 但无 actorRef → 不包 Popover（无可解析的 ID）", () => {
    const vnode = renderActor(vo({ actorType: "USER", actorRef: null }));
    expect(vnode.type).toBe("div");
  });

  it("actorName 缺失 → 回落未知占位", () => {
    const vnode = renderActor(vo({ actorType: null, actorName: null }));
    const nameSpan = kids(vnode).find(c => hasClass(c, "libci-stream-actor"));
    expect(nameSpan!.children as string).toBe("T:entity.projectActivity.props.unknown.label");
    expect(nameSpan!.props?.title).toBe("T:entity.projectActivity.props.unknown.label");
  });
});

describe("renderSummary（摘要列）", () => {
  it("含色条 + 动词 + 补充（补充带全角括号）", () => {
    const vnode = renderSummary(vo({ type: "SETTING_CHANGED", severity: "CRITICAL", data: { scope: "x" } }));
    const spans = kids(vnode);

    expect((spans[0]!.props as { style?: Record<string, string> }).style?.background).toBe(
      ENUMS.operationSeverity.CRITICAL.color,
    );
    expect(spans[1]!.children).toBe("Changed setting");
  });

  it("无补充时不产生 suffix 节点（filter(Boolean) 移除 null）", () => {
    const vnode = renderSummary(vo({ data: {} }));
    expect(kids(vnode)).toHaveLength(2);
  });
});

describe("renderExpand（展开明细）", () => {
  beforeEach(() => {
    mocks.buildDetails.mockReset();
    mocks.buildDetails.mockReturnValue([]);
  });

  it("data 为空 → 渲染空态，不含明细列表", () => {
    const vnode = renderExpand(vo({ data: null }));
    expect(kids(vnode).some(c => hasClass(c, "libci-activity-detail__empty"))).toBe(true);
    expect(kids(vnode).some(c => hasClass(c, "libci-stream-detail__list"))).toBe(false);
  });

  it("有明细条目 → 渲染列表，逐条产出 item", () => {
    mocks.buildDetails.mockReturnValue([
      { key: "scope", label: "Scope", kind: "text", value: "project" },
      { key: "setting", label: "Setting", kind: "text", value: "x" },
    ] as DetailEntry[]);

    const list = kids(renderExpand(vo())).find(c => hasClass(c, "libci-stream-detail__list"));
    expect(kids(list!)).toHaveLength(2);
  });

  it("失败原因置顶于明细列表之前", () => {
    mocks.buildDetails.mockReturnValue([{ key: "a", label: "A", kind: "text", value: "1" }] as DetailEntry[]);
    const vnode = renderExpand(vo({ data: { reason: "disk full" } }));
    const parts = kids(vnode);

    expect(hasClass(parts[1]!, "libci-activity-detail__reason")).toBe(true);
    expect(hasClass(parts[2]!, "libci-stream-detail__list")).toBe(true);
  });

  it("reason 为空串时不渲染原因行", () => {
    const vnode = renderExpand(vo({ data: { reason: "" } }));
    expect(kids(vnode).some(c => hasClass(c, "libci-activity-detail__reason"))).toBe(false);
  });

  it("审计元信息：仅渲染非空项", () => {
    const vnode = renderExpand(vo({ sourceIp: "10.0.0.1", actorRef: "user:5", objectId: null }));
    const meta = kids(vnode).find(c => hasClass(c, "libci-stream-detail__meta"));

    expect(kids(meta!)).toHaveLength(3);
  });

  it("审计元信息全空 → 不渲染 meta 区块", () => {
    const vnode = renderExpand(vo({ sourceIp: null, actorRef: null, objectId: null }));
    expect(kids(vnode).some(c => hasClass(c, "libci-stream-detail__meta"))).toBe(false);
  });
});

describe("明细值渲染（空值占位）", () => {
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

  it("文本明细空值 → 占位「—」", () => {
    mocks.buildDetails.mockReturnValue([{ key: "branch", label: "Branch", kind: "text", value: "" }] as DetailEntry[]);

    expect(entryValue(renderExpand(vo())).children).toBe("—");
  });

  it("文本明细有值 → 原样渲染", () => {
    mocks.buildDetails.mockReturnValue([
      { key: "branch", label: "Branch", kind: "text", value: "main" },
    ] as DetailEntry[]);

    expect(entryValue(renderExpand(vo())).children).toBe("main");
  });

  it("枚举明细空值 → 占位「—」", () => {
    mocks.buildDetails.mockReturnValue([
      { key: "accessLevel", label: "Access level", kind: "enum", value: "", enumOpts: {} },
    ] as DetailEntry[]);

    expect(entryValue(renderExpand(vo())).children).toBe("—");
  });

  it("标签明细空数组 → 占位「—」", () => {
    mocks.buildDetails.mockReturnValue([
      { key: "changes", label: "Changes", kind: "tags", value: [], enumOpts: {} },
    ] as DetailEntry[]);

    expect(entryValue(renderExpand(vo())).children).toBe("—");
  });
});
