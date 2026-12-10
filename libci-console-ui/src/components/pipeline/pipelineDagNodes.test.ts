/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Component } from "vue";
import { h } from "vue";
import { describe, expect, it, vi } from "vitest";
import { mount } from "@vue/test-utils";
import type { JobNodeData, StageNodeData } from "./pipelineDagNodes";
import { CustomNode, StageNode } from "./pipelineDagNodes";

// The node modules pull in @/components/meta/enums → @/shared/i18n; mirror the project's test i18n stub.
vi.mock("@/shared/i18n", async () => {
  const { mockSharedI18n } = await import("@/test-utils/i18n");
  return mockSharedI18n();
});

// Handles need VueFlow injection; the render assertions only care about node markup.
vi.mock("@vue-flow/core", async () => {
  const actual = await vi.importActual<typeof import("@vue-flow/core")>("@vue-flow/core");
  return {
    ...actual,
    Handle: {
      props: { type: String, position: String, id: String },
      setup: (props: { id?: string }) => () => h("span", { "class": "vue-flow__handle", "data-id": props.id }),
    },
  };
});

const runningJob: JobNodeData = {
  label: "build",
  status: "running",
  duration: "",
  rag: "blue",
  ragColor: "var(--libci-color-info)",
};

const successJob: JobNodeData = {
  label: "build",
  status: "success",
  duration: "12s",
  rag: "green",
  ragColor: "var(--libci-color-success)",
};

describe("pipelineDag 节点渲染随 data 实时刷新", () => {
  // Regression guard: a node that captured `nodeProps.data` once at setup would keep showing the old
  // status/color after a realtime update. Updating the `data` prop must re-render with the new values.
  it("job 节点在 data 更新后反映最新状态、颜色与文案", async () => {
    const wrapper = mount(CustomNode as unknown as Component, {
      props: { data: runningJob },
    });

    const running = wrapper.find(".libci-pipeline-dag-node");
    expect(running.exists()).toBe(true);
    expect(running.classes()).toContain("libci-pipeline-dag-node--running");
    expect((running.element as HTMLElement).style.getPropertyValue("--libci-node-rag")).toBe("var(--libci-color-info)");

    await wrapper.setProps({ data: successJob });

    const done = wrapper.find(".libci-pipeline-dag-node");
    expect(done.classes()).not.toContain("libci-pipeline-dag-node--running");
    expect((done.element as HTMLElement).style.getPropertyValue("--libci-node-rag")).toBe("var(--libci-color-success)");
    expect(done.find(".libci-pipeline-dag-node__duration").text()).toBe("12s");
  });

  it("job 节点提供四个方向的连接锚点，支撑列内纵向与列间横向依赖", () => {
    const wrapper = mount(CustomNode as unknown as Component, {
      props: { data: successJob },
    });
    const handles = wrapper.findAll(".vue-flow__handle").map(h => h.attributes("data-id"));
    expect(handles).toEqual(["in-left", "in-top", "out-right", "out-bottom"]);
  });

  it("stage 节点在 data 更新后反映最新 label 颜色", async () => {
    const wrapper = mount(StageNode as unknown as Component, {
      props: { data: { label: "build", labelColor: "color-mix(in srgb, red 55%, ink)" } as StageNodeData },
    });
    expect((wrapper.element as HTMLElement).style.getPropertyValue("--libci-stage-label")).toBe(
      "color-mix(in srgb, red 55%, ink)",
    );

    await wrapper.setProps({
      data: { label: "build", labelColor: "color-mix(in srgb, green 55%, ink)" } as StageNodeData,
    });
    expect((wrapper.element as HTMLElement).style.getPropertyValue("--libci-stage-label")).toBe(
      "color-mix(in srgb, green 55%, ink)",
    );
  });

  it("阶段标签可截断并为门禁徽标让位，不额外挂状态色轨", async () => {
    const wrapper = mount(StageNode as unknown as Component, {
      props: {
        data: {
          label: "build",
          labelColor: "color-mix(in srgb, green 55%, ink)",
        } as StageNodeData,
      },
    });
    const label = wrapper.find(".libci-pipeline-dag-stage__label");
    expect(label.text()).toBe("build");
    expect(label.classes()).toContain("libci-truncate");
    expect(label.classes()).not.toContain("libci-pipeline-dag-stage__label--gated");
    expect((wrapper.element as HTMLElement).style.getPropertyValue("--libci-stage-pad-x")).toBe("24px");
    expect(wrapper.find(".libci-pipeline-dag-stage__rail").exists()).toBe(false);

    await wrapper.setProps({
      data: { label: "build", manualWaitingCount: 2, manualWaitingLabel: "2 waiting" } as StageNodeData,
    });
    expect(wrapper.find(".libci-pipeline-dag-stage__label").classes()).toContain(
      "libci-pipeline-dag-stage__label--gated",
    );
    expect(wrapper.find(".libci-pipeline-dag-stage__manual").text()).toContain("2");
  });
});
