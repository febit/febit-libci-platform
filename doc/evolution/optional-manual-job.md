---
name: 提案：Optional 手动作业不阻塞流水线终态
description: Optional 手动作业不阻塞流水线终态的痛点、收益与迁移步骤。
---

# 提案：Optional 手动作业不阻塞流水线终态

> 未定案。前置依赖与验收要点见文末；定案后结论回写 [08-when-and-fate](../design/mechanisms/workflow/08-when-and-fate.md)。

## 痛点

`when: manual` 且未显式 `allow_failure: false` 时，GitLab 语义允许流水线在作业未触发时仍 `success`。当前模型未区分
optional / blocking：`MANUAL` 一旦出现即按 blocking 计入（不进终态聚合），非关键人工步骤（通知、可选验证）因此拖住整条流水线，
并阻塞下游 stage 与 MR 合并。

## GitLab 语义对照

| 类型                | 判定                                           | 未触发时的行为                                                               |
|---------------------|------------------------------------------------|------------------------------------------------------------------------------|
| Optional manual job | `when: manual` + `allow_failure: true`（默认） | **不阻塞** pipeline 终态；pipeline 可 `success`；作业状态 `skipped`          |
| Blocking manual job | `when: manual` + `allow_failure: false`        | pipeline **停在所在 stage** 等待；未触发则整体 `blocked`；阻塞下游与 MR 合并 |

核心差异：optional 的状态不计入 pipeline 整体状态；blocking 使 pipeline 悬停于 `blocked`。

## 收益

- 非关键人工步骤不再阻塞流水线与 MR 合并。
- 与 GitLab 语义对齐，既有配置无需改写。

## 迁移步骤

1. stage 推进分两支：optional 未触发视为 `skipped` 且不阻塞终态；blocking 停在所在 stage，以「等待手动确认」标识呈现。
2. pipeline 聚合状态排除 optional；等待只作标识暴露，不进状态值——同一 stage 内其它作业仍在运行，单一状态无法同时表达两者。
3. 回归：`allow_failure: false` 的行为不变。

> 前置依赖（未满足）：workflow 需具备「stage 悬停 vs 放行终态」的分支能力。

## 验收要点

- [ ] `when: manual` + `allow_failure: true` 未触发时，pipeline 仍可 `success`
- [ ] 该作业状态为 `skipped`，不阻塞下游 stage
- [ ] `when: manual` + `allow_failure: false` 行为保持 blocking（回归）

## 代价

- 流水线完成判定新增一个维度；聚合状态须区分 optional 的贡献，聚合逻辑复杂度上升。
