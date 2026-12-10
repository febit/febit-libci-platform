---
name: 手动重试
description: 手动重试的流程、RETRY_RESETTING 设计与级联恢复。
---

# 手动重试

用户侧行为契约见 [Story 03-retry](../../../story/pipeline/03-retry.md)。

## 核心原则

**原则 1 — 保持逐 Stage advance 不变**
重试不引入新的推进通道。重置后由单次 advance 从回退位置走常规前推。

**原则 2 — 仅非 SUCCESS 终态 Job 可重试；SKIPPED 是"恢复"不是"重试"**

- 重试：仅 FAILED / CANCELED 终态 Job → attempt+1
- 恢复：SKIPPED Job 不消耗 attempt，重置为 CREATED 复用原 attempt
- 选中集合 ⊆ {非 SUCCESS 终态 Job}，资格校验整体原子

**原则 3 — 选中集合触发固定级联恢复**
设 A = min (stageIid over selectedJobs)：

- ≥A 的 Stage → 重置为 WAITING（依当前自包含 Jobs 重算自身 fate，不继承前驱）
- ≥A 的 SKIPPED Job → 复活为 CREATED（复用 attempt）
- `< A` 的 SKIPPED Job 保持原终态、不复活：复活会重跑失败点之前已做过跳过决策的 Stage，违背「仅从 A 续跑」。整条流水线重跑属
  触发链路职责，不归手动 Job 重试。

**原则 4 — RETRY_RESETTING 临时态护栏**

- 加锁：CAS Execution {RUNNING, FAILED, CANCELED} → RETRY_RESETTING
- 期间：不可 cancel、不可 advance 自愈、不可被清理
- 释放：CAS RETRY_RESETTING → RUNNING（唯一合法去向）；guard 超时另置 FAILED（见[卡死守卫](#卡死守卫)）
- 不可叠加：已在 RETRY_RESETTING 时二次 CAS 必败

## 重试流程

```text
retry(stub, selectedJobs):

  0) 资格校验（CAS 之前，整体通过才继续）
      require job.status ∈ {FAILED, CANCELED}

  1) 记录活跃 Stage + 加锁
      prevStageIid = exec.stageIid
      CAS Execution: {RUNNING, FAILED, CANCELED} → RETRY_RESETTING

  2) 选中 Job attempt+1（批量 batchInitialRetry）

  3) 计算最早重试点 A = min(stageIid over selectedJobs)

  4) ≥A 全部 Stage 批量重置为 WAITING，并依当前自包含 Jobs 重算 fate（<A 的 Stage 保留原 fate）

  5) ≥A 的 SKIPPED Job 批量复活（recoverSkipped，复用 attempt）

  6) 释放锁
      targetStageIid = min(prevStageIid, A)
      CAS Execution: RETRY_RESETTING → RUNNING, stageIid = targetStageIid

  7) 单次常规推进 advance(stub)
      → 从 targetStageIid 自愈前推
      → WAITING 的 Stage A 由 advance 自动激活派发
```

### 关键不变量

- **Stage A 的处理**：A 内被选中 Job 已 attempt+1 → CREATED，A 重置为 WAITING，advance 自动激活。
- **指针回退**：`min(prevStageIid, A)` 确保 `< A` 的更早 Stage 不丢失。
- **SKIPPED 复活复用 attempt**：复活重置 status=CREATED、清空 result/completedAt、重置 dependents。
- **fate 重算（≥A）**：≥A 的 Stage 依当前 job 重算 fate（`FAIL > FINE`），结果作为该 stage 的“自身宿命下限”，激活时再与前驱 fate 合并；<A 的 Stage 保留原 fate，`CANCEL` 只由 Execution 级取消直接落定、不经重算。详见 [08-when-and-fate.md](08-when-and-fate.md)。
- **部分选中的下游失败 Job**：≥A 的未选中 FAILED Job，该 Stage 重走时会再次因 critical failure 被级联 SKIPPED。

## RETRY_RESETTING 状态设计

### 判定

- 非终态（不触发清理、不触发持久化终态写入）
- 不可取消

### 期间行为

- advance 对 RETRY_RESETTING 返回 no-op
- 释放锁后单次 advance 是重试流程内的重新派发点（并发 CDC 终态事件仍可能触发 debounced advance，二者 CAS 竞争）

### 卡死守卫

RETRY_RESETTING 是临时锁态，若进程崩溃卡在该态则 Execution 永久冻结。由异常纠正提供 liveness 保证： **超时（默认 3m）后强制置
FAILED**（不回滚续派，避免永久冻结）。
