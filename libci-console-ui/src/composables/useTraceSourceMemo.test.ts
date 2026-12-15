/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it, vi } from "vitest";
import { ref } from "vue";
import { useTraceSourceMemo } from "@/composables/useTraceSourceMemo";
import { jobTraceSource } from "@/domain/job-trace-source";

describe("useTraceSourceMemo", () => {
  it("same (id, attempt) reuses one instance and constructs once", () => {
    const jobId = ref<number | null | undefined>(1);
    const attempt = ref(1);
    const create = vi.fn(jobTraceSource);
    const src = useTraceSourceMemo(jobId, attempt, create);
    const a = src.value;
    expect(a).not.toBeNull();
    jobId.value = 1;
    expect(src.value).toBe(a);
    expect(create).toHaveBeenCalledTimes(1);
  });

  it("attempt change creates new instance", () => {
    const jobId = ref(1);
    const attempt = ref(1);
    const create = vi.fn(jobTraceSource);
    const src = useTraceSourceMemo(jobId, attempt, create);
    const a = src.value;
    attempt.value = 2;
    expect(src.value).not.toBe(a);
    expect(create).toHaveBeenCalledTimes(2);
  });

  it("jobId change creates new instance", () => {
    const jobId = ref(1);
    const attempt = ref(1);
    const create = vi.fn(jobTraceSource);
    const src = useTraceSourceMemo(jobId, attempt, create);
    const a = src.value;
    jobId.value = 2;
    expect(src.value).not.toBe(a);
    expect(create).toHaveBeenCalledTimes(2);
  });

  it("jobId null/undefined returns null, clears cache, and rebuilds on restore", () => {
    const jobId = ref<number | null | undefined>(1);
    const attempt = ref(1);
    const create = vi.fn(jobTraceSource);
    const src = useTraceSourceMemo(jobId, attempt, create);
    expect(src.value).not.toBeNull();
    jobId.value = null;
    expect(src.value).toBeNull();
    jobId.value = 1;
    expect(src.value).not.toBeNull();
    expect(create).toHaveBeenCalledTimes(2);
  });

  it("attempt null/undefined returns null and rebuilds on restore", () => {
    const jobId = ref(1);
    const attempt = ref<number | null>(1);
    const create = vi.fn(jobTraceSource);
    const src = useTraceSourceMemo(jobId, attempt, create);
    expect(src.value).not.toBeNull();

    attempt.value = null;
    expect(src.value).toBeNull();
    attempt.value = 1;
    expect(src.value).not.toBeNull();
    expect(create).toHaveBeenCalledTimes(2);
  });
});
