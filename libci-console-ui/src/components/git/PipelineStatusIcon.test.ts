/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { PipelineStatus } from "@/api/schema";
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vitest";
import { createI18n } from "vue-i18n";

import PipelineStatusIcon from "@/components/git/PipelineStatusIcon.vue";

function mountIcon(status?: PipelineStatus) {
  const i18n = createI18n({ legacy: false, locale: "en", messages: { en: {} } });
  return mount(PipelineStatusIcon, { props: { status }, global: { plugins: [i18n] } });
}

describe("components/git/PipelineStatusIcon", () => {
  it("no pipeline -> placeholder icon, no spin", () => {
    const w = mountIcon();
    expect(w.find(".libci-pipeline-status--none").exists()).toBe(true);
    expect(w.find("svg").exists()).toBe(true);
  });

  it("running status -> spin class (incl. pipeline-only retry_resetting)", () => {
    for (const status of ["running", "canceling", "retry_resetting"] as PipelineStatus[]) {
      expect(mountIcon(status).find(".libci-status-spin").exists(), status).toBe(true);
    }
  });

  it("final status -> no spin", () => {
    for (const status of ["success", "failed", "canceled", "created"] as PipelineStatus[]) {
      expect(mountIcon(status).find(".libci-status-spin").exists(), status).toBe(false);
    }
  });
});
