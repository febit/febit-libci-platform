/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { PipelineVO } from "@/api/schema";
import { describe, expect, it } from "vitest";
import { commitRunStatusBySha, mergeCommitRuns } from "./commit-runs";

function makePipeline(props: {
  id: number;
  repoId: number;
  commitSha: string;
  shortSha?: string;
  title?: string;
  author?: string;
  status?: string;
  triggeredBy?: string;
  createdAt?: string;
  ref?: string;
  commitTitle?: string;
  name?: string;
}): PipelineVO {
  return {
    id: props.id,
    status: props.status as PipelineVO["status"],
    triggeredBy: props.triggeredBy,
    createdAt: props.createdAt,
    plan: {
      commitSha: props.commitSha,
      gitRepoId: props.repoId,
      ref: props.ref,
      commitTitle: props.commitTitle,
      name: props.name,
      gitCommit: {
        shortSha: props.shortSha,
        title: props.title,
        authorName: props.author,
        committedAt: props.createdAt,
        authoredAt: props.createdAt,
      },
    },
  } as unknown as PipelineVO;
}

describe("mergeCommitRuns", () => {
  it("按 (repoId, sha) 去重并累计 rerun 次数，保留首次出现", () => {
    const ps = [
      makePipeline({
        id: 1,
        repoId: 10001,
        commitSha: "abc",
        shortSha: "abc",
        title: "feat",
        status: "success",
        author: "A",
        createdAt: "2024-01-02",
      }),
      makePipeline({
        id: 2,
        repoId: 10001,
        commitSha: "abc",
        shortSha: "abc",
        title: "feat",
        status: "failed",
        author: "A",
        createdAt: "2024-01-01",
      }),
      makePipeline({
        id: 3,
        repoId: 10001,
        commitSha: "def",
        shortSha: "def",
        title: "fix",
        status: "running",
        author: "B",
        createdAt: "2024-01-03",
      }),
    ];
    const runs = mergeCommitRuns(ps);
    expect(runs).toHaveLength(2);
    const abc = runs.find(r => r.commitSha === "abc")!;
    expect(abc.count).toBe(2);
    expect(abc.pipelineId).toBe(1);
    expect(abc.status).toBe("success");
  });

  it("跳过缺 commitSha 的流水线", () => {
    const invalid = [makePipeline({ id: 1, repoId: 10001, commitSha: "" })];
    expect(mergeCommitRuns(invalid)).toHaveLength(0);
  });

  it("标题回退链 commit.title ?? plan.commitTitle ?? plan.name ?? '—'", () => {
    const p = makePipeline({ id: 1, repoId: 10001, commitSha: "x", name: "planName" });
    expect(mergeCommitRuns([p])[0]!.title).toBe("planName");
  });

  it("sha 回退到 commitSha 前 7 位", () => {
    const p = makePipeline({ id: 1, repoId: 10001, commitSha: "abcdef123456" });
    expect(mergeCommitRuns([p])[0]!.sha).toBe("abcdef1");
  });
});

describe("commitRunStatusBySha", () => {
  it("同一提交取首次出现（最近一次运行）的状态", () => {
    const statuses = commitRunStatusBySha([
      makePipeline({ id: 1, repoId: 10001, commitSha: "abc", status: "failed" }),
      makePipeline({ id: 2, repoId: 10001, commitSha: "abc", status: "success" }),
    ]);
    expect(statuses.get("abc")).toBe("failed");
  });

  it("跳过缺 commitSha / 缺状态的流水线", () => {
    const statuses = commitRunStatusBySha([
      makePipeline({ id: 1, repoId: 10001, commitSha: "" }),
      makePipeline({ id: 2, repoId: 10001, commitSha: "abc" }),
    ]);
    expect(statuses.size).toBe(0);
  });

  it("无运行过的提交不出现在映射中", () => {
    const statuses = commitRunStatusBySha([
      makePipeline({ id: 1, repoId: 10001, commitSha: "abc", status: "success" }),
    ]);
    expect(statuses.has("def")).toBe(false);
  });
});
