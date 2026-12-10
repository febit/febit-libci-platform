---
name: When 与 Stage 宿命（Fate）设计
description: when 语义与 Stage 宿命双维度模型及 dispatch 决策矩阵。
---

# When 与 Stage 宿命（Fate）设计

## 背景与目标

Job 通过 `when` 声明执行前提：

| `when`     | 含义                   | 不执行时 |
|------------|------------------------|----------|
| ON_SUCCESS | 前驱成功才执行（默认） | Skipped  |
| ALWAYS     | 无论前驱成败都执行     | Skipped  |
| ON_FAILURE | 前驱失败才执行         | Skipped  |
| NEVER      | 无论如何都不执行       | Skipped  |

**问题**：若依据前驱 `status` 整体跳过——前驱为 FAILED/CANCELED/SKIPPED/CANCELING 时，后续 Stage
全部落定 `SKIPPED`（等价于全部按 `on_success`）。`on_failure` / `always` Job 在前驱失败后无法运行。

**目标**：依据前驱的「成败宿命（fate）」而非 `status`，在 dispatch 时按 `when` 精确决定每个 Job 是否跳过；Pipeline 终态由末
Stage 的 fate 推导。

## 双维度模型

`Stage` 携带两个正交维度：

| 维度         | 字段           | 含义                                   | 用途                            |
|--------------|----------------|----------------------------------------|---------------------------------|
| 执行结果状态 | `Stage.status` | 本 stage 内 job 的实际执行结果         | 现有 CAS 状态机流转（不变）     |
| 流水线宿命   | `Stage.fate`   | 流水线走到本 stage「最终会怎样」的判定 | 激活决策 / dispatch 跳过 / 终态 |

> 推论：一个 stage 可 `status=SUCCESS` 但 `fate=FAIL`（如继承 FAIL 宿命、仅运行 `on_failure` job 且成功）。`status` 描述「本
> stage 跑了什么」，`fate` 描述「流水线因此走向何方」。

### 取值与合并

| 取值   | 含义                   |
|--------|------------------------|
| FINE   | 流水线目前顺利（默认） |
| FAIL   | 流水线已注定失败       |
| CANCEL | 流水线已注定取消       |

序关系为 `FINE < FAIL < CANCEL`，权重由枚举承载，不在文档固定数值。

**合并**：`combine(a, b) = 序较高者`。宿命只升不降（单调），CAS 更新时「仅当新序 > 当前才写」，天然幂等。

| 继承   | 本 stage 事件 | 结果 fate |
|--------|---------------|-----------|
| FINE   | 关键失败      | FAIL      |
| FAIL   | 无新事件      | FAIL      |
| FINE   | 流水线被取消  | CANCEL    |
| FAIL   | 流水线被取消  | CANCEL    |
| CANCEL | 任何事件      | CANCEL    |

## 宿命设置时机

宿命随 `StageState` 持久化（etcd），所有变更走 CAS（modRevision）。

| 时机                   | 触发点                             | 动作                                                                                                               |
|------------------------|------------------------------------|--------------------------------------------------------------------------------------------------------------------|
| 激活继承               | `WAITING → RUNNING`                | stage1：`FINE`；stageN(>1)：继承前驱 fate，取 max 写入                                                             |
| 运行期标记             | `RUNNING` 中评估                   | 有关键失败 / 单 job 取消→`FAIL`（阻断 `on_success` 下游，`always` 仍运行）；Execution 级取消→`CANCEL`（覆盖 FAIL） |
| 取消标记（整条流水线） | Execution 级取消（整条流水线）     | `fate=CANCEL`（权重最高，覆盖 FAIL；下游 `always` 亦跳过，对齐 GitLab 整条取消）                                   |
| 取消标记（单 job 级）  | 单 job 取消 / runner 上报 CANCELED | `fate=FAIL`：阻断 `on_success` 下游，但 `always`/`on_failure` 仍运行，对齐 GitLab 单 job 取消                      |
| 重置（重试）           | `RETRY_RESETTING`                  | 不继承；依当前自包含 Jobs 重算（单调不降）                                                                         |

> **关键失败定义**：仅 `FAILED && !failureAllowed() && !shouldRetry()`。`shouldRetry` 为真视为将自动恢复，不污染
> `fate=FAIL`；`CANCELED` 经单独分支处理，不混入关键失败（因果倒置）。

## 激活规则

Stage 激活 **继承前驱 `fate` 并始终激活**，不依据前驱 `status` 判定「跳过全部」；fate 差异在 dispatch 时经 fate×when
矩阵体现。

```text
推进 Stage（WAITING）:
  prev = 读取前驱 Stage            // 必须已终态，否则报错
  inherited = 前驱 fate            // 继承前驱宿命（向后传播）
  start(inheritedFate = inherited) // 始终激活（WAITING → RUNNING），取 max 写入 fate
```

| 前驱 status | 前驱 fate | 旧行为（按 status） | 新行为（激活后 dispatch 依 fate×when）                          |
|-------------|-----------|---------------------|-----------------------------------------------------------------|
| FAILED      | FAIL      | 后续整体 SKIPPED    | 激活；运行 `on_failure`/`always`，跳过 `on_success`             |
| SKIPPED     | FINE      | 后续整体 SKIPPED    | 激活并正常运行（fate=FINE）                                     |
| SKIPPED     | FAIL      | 后续整体 SKIPPED    | 激活；运行 `on_failure`/`always`，跳过 `on_success`             |
| CANCELED    | CANCEL    | 后续整体 SKIPPED    | 激活；全部 job 被矩阵跳过 → stage `SKIPPED`（fate=CANCEL 保留） |
| CANCELING   | CANCEL    | 后续整体 SKIPPED    | 同 CANCELED                                                     |
| SUCCESS     | FINE      | 激活正常运行        | 激活正常运行（fate=FINE）                                       |

## dispatch 决策矩阵（fate × when）

dispatch 在派发前，对每个可跳过 Job 按 when×fate 决定是否跳过，并与派发合并为同一
快照 + 单次批量 CAS。

| `when` ↓ \ fate → | FINE                        | FAIL     | CANCEL |
|-------------------|-----------------------------|----------|--------|
| ON_SUCCESS        | 运行                        | **跳过** | 跳过   |
| ALWAYS            | 运行                        | 运行     | 跳过   |
| ON_FAILURE        | **跳过**                    | 运行     | 跳过   |
| NEVER             | 跳过                        | 跳过     | 跳过   |
| MANUAL            | 呈现为 MANUAL（等人工确认） | **跳过** | 跳过   |
| DELAYED           | 运行（视同 ON_SUCCESS）     | **跳过** | 跳过   |

跳过后若 stage 内 **无任何可运行 Job**（全部被 fate×when 跳过），则 stage 直接落定 `SKIPPED`（沿用完成状态判定），其 `fate`
维持继承值不变。

## 完成状态与最终 Pipeline 状态

| 项             | 规则                                                                                                          |
|----------------|---------------------------------------------------------------------------------------------------------------|
| Stage 完成状态 | 完成状态判定依 job 实际结果给 `Stage.status`（SUCCESS/FAILED/CANCELED/SKIPPED），沿用既有判定，与 `fate` 解耦 |
| Pipeline 终态  | 终态判定取**最后一个 stage 的 `fate`** 推导（不再扫描全部 stage `status`）                                    |

| 末 stage fate | Pipeline 终态 |
|---------------|---------------|
| FINE          | SUCCESS       |
| FAIL          | FAILED        |
| CANCEL        | CANCELED      |

## 状态机扩展

`Stage` 新增「宿命（fate）」作为与 `status` 正交的第二维度。

- 持久化：随 `StageState`。
- 变更约束：走 CAS，单调不降。

```text
  Stage  WAITING ──► RUNNING ──► SUCCESS
              │              ├────► FAILED
              │              ├────► CANCELING ──► CANCELED
              │              └────► （运行期 fate 更新，不改变 status）
              ├──► SKIPPED    （被 fate×when 矩阵跳过，fate 保留继承值）
```

其余转移与并发安全机制（CAS / casBatch / SidePut / 防抖）均不变。

## 并发与 CAS

| 约束                        | 说明                                                                                 |
|-----------------------------|--------------------------------------------------------------------------------------|
| `fate` 持久化字段           | 所有写入走 CAS（modRevision）                                                        |
| 运行期 fate 更新改 revision | 推进经重试 + 每次重读，无 stale 问题                                                 |
| 单调不降                    | CAS「仅当新权重 > 当前」才写，天然幂等、可重入                                       |
| 取消原子联动                | `SidePut` 原子联动 Execution + Stage，`fate=CANCEL` 与 `status=CANCELING` 同事务落定 |
