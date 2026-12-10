/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vitest";

import PlanList from "./PlanList.vue";

describe("plan list", () => {
  it("renders nested tasks with progress and collapses groups", async () => {
    const wrapper = mount(PlanList, {
      props: {
        title: "Cleanup",
        progressText: "1/2",
        introText: "intro",
        doneCount: 1,
        totalCount: 2,
        groups: [
          {
            key: "hooks",
            title: "Hooks",
            action: "Disable",
            state: "running",
            items: [{ id: "h1", label: "hook-1", state: "done", stateLabel: "Disabled" }],
            emptyText: "none",
          },
        ],
        finalTask: { id: "final", label: "Archive", state: "pending", stateLabel: "To archive" },
      },
    });

    expect(wrapper.text()).toContain("hook-1");
    expect(wrapper.find(".libci-plan__task--done").exists()).toBe(true);
    expect(wrapper.find(".libci-plan__task--final").exists()).toBe(true);

    await wrapper.findAll("button")[0]?.trigger("click");
    expect(wrapper.find(".libci-plan__group-body").attributes("style")).toContain("display: none");
  });
});
