---
name: 状态机定义
description: Execution、Stage、Job 三层状态机定义、流转、联动与并发安全。
---

# 状态机定义

> 本文档是生命周期的总纲，其余子文档是其垂直切片。

## 术语约定

| 用词      | 含义                         |
|-----------|------------------------------|
| Execution | 一次流水线运行的实例         |
| Pipeline  | 流水线定义（.gitlab-ci.yml） |
| Stage     | 流水线中的阶段               |
| Job       | 阶段内的作业                 |
| Relation  | 作业间的依赖/被依赖关系      |

**层级关系**：Execution 包含 N 个 Stage，Stage 包含 M 个 Job。上层状态由下层聚合决定，但上层可主动驱动下层状态变更。

## Execution 状态机

### 状态定义

| 状态            | 含义                       | 下一状态                                    |
|-----------------|----------------------------|---------------------------------------------|
| CREATED         | 已初始化，待启动           | RUNNING                                     |
| RUNNING         | 执行中                     | SUCCESS, FAILED, CANCELING, RETRY_RESETTING |
| RETRY_RESETTING | 手动重试重置中（临时锁态） | RUNNING（唯一合法去向）                     |
| CANCELING       | 取消过渡态                 | CANCELED                                    |
| SUCCESS         | 终态                       | —                                           |
| FAILED          | 终态                       | —                                           |
| CANCELED        | 终态                       | —                                           |

### 状态流转

```text
  Execution CREATED ──► RUNNING ──► SUCCESS
                              ├────► FAILED
                              ├────► RETRY_RESETTING ──► RUNNING
                              └────► CANCELING ──► CANCELED
```

#### CREATED → RUNNING（启动）

```text
前置: 状态 == CREATED
动作: 原子切换 CREATED → RUNNING
事件: PipelineStateChangedEvent
联动: 推进首个 Stage
```

#### RUNNING → 终态（正常完成）

```text
推进 Execution:
  → 当前 Stage 已终态？
     是，存在下一 Stage: 推进 stageIid，激活下一 Stage
     否（末级 Stage）: 评估结果并收尾（SUCCESS / FAILED / CANCELED）
```

**终态判定规则**由末 stage fate 推导，见 [08-when-and-fate](08-when-and-fate.md)「完成状态与最终 Pipeline 状态」；与各 Stage 当前状态正交。

保留守卫：

- 执行处于取消中并到达此处 → CANCELED（取消进行中兜底）。
- 若存在先前 Stage 非终态（不变量破坏）→ 返回错误，交由延迟队列守护告警。

#### RUNNING → CANCELING（取消入口）

```text
前置: Execution 为 RUNNING
前置: 当前 Stage 处于 RUNNING
动作: 跨层原子切换：Execution RUNNING→CANCELING，当前 Stage RUNNING→CANCELING
事件: 执行与 Stage 状态变更事件
联动: 推进当前 Stage（进入取消收尾）
```

#### CANCELING → CANCELED（取消完成）

当前 Stage 全部 Job 终态 → Stage 落定 CANCELED → 触发 Execution 推进 → Execution CANCELED。

#### RETRY_RESETTING（手动重试锁态）

```text
加锁: 原子切换 Execution {RUNNING, FAILED, CANCELED} → RETRY_RESETTING
      （锁定期内：不可取消、不可终态化、阻断新 Job 派发）
级联恢复（A = 选中 Job 的最小 stageIid，见 [07-manual-retry](07-manual-retry.md)「选中集合触发固定级联恢复」）:
  · ≥A 的 Stage 重置为 WAITING
  · ≥A 的 SKIPPED Job 复活为 CREATED（复用 attempt）
  · 选中 Job attempt+1
释放锁: 原子切换 RETRY_RESETTING → RUNNING（唯一合法去向，stageIid 回退）
推进: 单次 advance 从回退后的位置走常规前推
```

## Stage 状态机

### 状态定义

| 状态      | 含义           | 下一状态                              |
|-----------|----------------|---------------------------------------|
| WAITING   | 等待前驱完成   | RUNNING, SKIPPED                      |
| RUNNING   | 执行中         | SUCCESS, FAILED, CANCELING, SKIPPED   |
| CANCELING | 取消过渡态     | CANCELED                              |
| SUCCESS   | 终态           | RUNNING (reactivate), WAITING (reset) |
| FAILED    | 终态           | RUNNING (reactivate), WAITING (reset) |
| CANCELED  | 终态           | RUNNING (reactivate), WAITING (reset) |
| SKIPPED   | 终态（被跳过） | RUNNING (reactivate), WAITING (reset) |

#### Stage 宿命（Fate）维度

`Stage` 除 `status` 外携带与之一正交的第二个维度 **`fate`（流水线宿命）**，随 `StageState` 持久化（etcd JSON），
所有变更走 CAS、单调不降。它描述"流水线走到本 stage 时最终会怎样"，驱动激活决策、dispatch 跳过矩阵与最终 Pipeline 状态；
`status` 描述"本 stage 实际跑了什么"。二者可分离：一个 stage 可 `status=SUCCESS` 而 `fate=FAIL`。

取值为 `FINE` / `FAIL` / `CANCEL`，序关系单调不降；语义、继承矩阵与合并细节见
[08-when-and-fate.md](08-when-and-fate.md)「取值与合并」。本文只保留一条约束：

- 合并取序较高者，CAS「仅当新序 > 当前」才写，天然幂等。

**fate 的设置时机**（激活继承 / 运行期标记 / 取消标记 / 重置重算）与关键失败定义见
[08-when-and-fate.md](08-when-and-fate.md)「宿命设置时机」。

### 状态流转

```text
  Stage     WAITING ──► RUNNING ──► SUCCESS
              │              ├────► FAILED
              │              └────► CANCELING ──► CANCELED
              └──► SKIPPED
```

> **fate 维度**：`Stage` 另携带与 `status` 正交的 `fate`（见[Stage 宿命（Fate）维度](#stage-宿命fate维度)）。stage
> **始终从 WAITING 激活为 RUNNING**（继承前驱 fate），不因前驱 status 直接落定 SKIPPED；
> fate 差异在 `dispatchInStage` 经 fate×when 矩阵体现。图中 `WAITING → SKIPPED` 实为"激活后经矩阵跳过全部
> job、于 RUNNING 内落定 SKIPPED"的简化表示；`fate=CANCEL` 的 stage 不另走独立 `WAITING → CANCELED` 转移。

#### WAITING → 激活/跳过

```text
推进 Stage（WAITING）:
  首个 Stage → 直接激活（fate = FINE）
  检查前驱 Stage:
    WAITING / RUNNING → 返回错误（前驱未完成）
    SUCCESS / FAILED / CANCELED / CANCELING / SKIPPED → 继承前驱 fate，激活（WAITING → RUNNING）
激活后由 dispatchInStage 经 fate×when 矩阵决定各 Job 跳过/派发；
  若全部 Job 被跳过 → Stage 于 RUNNING 内落定 SKIPPED（fate 保留继承值）
```

#### RUNNING → 评估派发/完成

```text
推进 Stage（RUNNING）:
  评估 Jobs:
    关键失败（FAILED && !failureAllowed()）→ combineFate(FAIL) 单调提升宿命（仅升不降）
  全部 Job 终态:
    status = fate.toCompleteStatus()   // FINE→SUCCESS / FAIL→FAILED / CANCEL→CANCELED（CANCEL 仅来自 Execution 级取消）
    （若 fate×when 矩阵跳过全部可派发 Job → 直接 SKIPPED，fate 维持继承值不变）
  有可派发 Job → dispatchInStage(fate) 按 fate×when 矩阵跳过/派发（单次 listIn + 单次 casBatch）
```

**dispatch 决策矩阵（fate × when）**：`dispatchInStage` 对每个 `isSkippable()` 的 Job 调
`RunWhen.shouldSkipByFate(fate)` 决定是否跳过，可派发者 `CREATED → SCHEDULED / MANUAL`；矩阵取值见
[08-when-and-fate.md](08-when-and-fate.md) 的 fate×when 决策表。

#### 空 Stage

激活时 countInStage == 0 → 直接 SUCCESS，无需派发（fate 已由激活时的 `combineFate` 设好，保留继承值）。

## Job 状态机

### 状态定义

| 状态      | 含义                                     | 分类   |
|-----------|------------------------------------------|:------:|
| CREATED   | 初始状态                                 | 可调度 |
| MANUAL    | 需人工确认                               | 可跳过 |
| PENDING   | Runner 已拉取（Runner 上报）             | 中间态 |
| PREPARING | Runner 准备中（Runner 上报）             | 中间态 |
| SCHEDULED | 已派发，等待 Runner 争抢                 | 可调度 |
| DELAYED   | 延迟等待中（已落库，等延迟队列到期触发） | 中间态 |
| RUNNING   | 执行中                                   | 中间态 |
| CANCELING | 取消过渡态（Runner 上报）                | 中间态 |
| SUCCESS   | 终态                                     | 终态   |
| FAILED    | 终态                                     | 终态   |
| CANCELED  | 终态                                     | 终态   |
| SKIPPED   | 终态（被跳过）                           | 终态   |

### 状态流转

```text
  Job       CREATED ────► SCHEDULED ─────► RUNNING ───► SUCCESS
              │  │          △                  └─────► FAILED
              │  │          │ confirm                   │
              │  ├──► MANUAL ┘                           │
              │  ├── retry ──────► CREATED ◄─────────────┘
              │  ├── skip  ───────────────────────────► SKIPPED
              │  └── cancel ───────────────────────────► CANCELED
              └── delay(when.isDelayed & 正延迟) ──► DELAYED ──► promoteDelayed ──► SCHEDULED
```

### 全量转换矩阵

| 操作                           | 源态           | 目标态                           |
|--------------------------------|----------------|----------------------------------|
| dispatch（含 delay 分支）      | CREATED        | SCHEDULED / MANUAL / DELAYED     |
| confirmManual                  | MANUAL         | SCHEDULED                        |
| claim                          | SCHEDULED      | RUNNING                          |
| complete                       | RUNNING        | SUCCESS / FAILED                 |
| cancel（单个）                 | isCancelable() | CANCELED（RUNNING 先 CANCELING） |
| cancelByStage（批量）          | isCancelable() | CANCELED（RUNNING 先 CANCELING） |
| promoteDelayed（延迟队列触发） | DELAYED        | SCHEDULED                        |
| batchInitialRetry              | 终态           | CREATED（attempt++）             |
| recoverSkipped                 | SKIPPED        | CREATED（复用 attempt，不消耗）  |

### 关键判定

| 判定         | 返回 true 的状态                                                 |
|--------------|------------------------------------------------------------------|
| isSkippable  | CREATED, MANUAL, PENDING, PREPARING, SCHEDULED, DELAYED          |
| isCancelable | CREATED, MANUAL, PENDING, PREPARING, SCHEDULED, DELAYED, RUNNING |
| isTerminal   | SUCCESS, FAILED, CANCELED, SKIPPED                               |

可调度不是独立判定：派发路径只看 `CREATED`；「全部终态且无待重试失败」由 `JobsEvaluation.allFinalTerminal` 汇总。

### 派发（CREATED → SCHEDULED / MANUAL）

```text
前置: 依赖已满足
动作: manual=true → MANUAL，否则 → SCHEDULED
事件: JobStateChangedEvent
联动: 进入调度队列，等待 Runner 认领
```

### Runner 认领（SCHEDULED → RUNNING）

```text
前置: 状态为 SCHEDULED
动作: SCHEDULED → RUNNING（记录 runnerId、startedAt），启动心跳
事件: JobStateChangedEvent
```

### 上报完成（RUNNING → 终态）

```text
前置: attempt 匹配当前执行
动作: 解析结果，由 JobLifecyclePolicy 依 retryMax/retryExitCodes/retryWhen 判定 failureAllowed 与 shouldRetry
动作: 状态 → 终态，更新依赖关系（shouldRetry 时跳过 RelationState 的 SidePut，留给重试重建）
说明: complete 仅落盘终态并标记 shouldRetry，不在此创建新 attempt；自动重试由后续 advance → dispatchInStage 的 RETRY 分支触发
```

### 取消 → CANCELED

```text
前置: isCancelable()（非终态；CANCELING / 已终态 不可取消，DELAYED 可取消）
动作: 状态 → CANCELED（RUNNING 先 → CANCELING，由 Runner 上报完成转 CANCELED）
事件: JobStateChangedEvent
```

### 批量跳过/取消

| 操作           | 目标态   | 过滤条件       | 模式            |
|----------------|----------|----------------|-----------------|
| 取消可取消 Job | CANCELED | isCancelable() | casBatch 单事务 |

### 延迟作业（DELAYED）

`when.isDelayed()` 且 `startIn` 为正时长时，作业不立即派发，而是先落库为 `DELAYED`， 由 **持久化延迟队列**在其绝对
`deadline`（`delayedUntil = now + delayDuration`）到期时触发提升。

```text
dispatch（DELAYED 分支）:
  前置: when.isDelayed() 且 delayDuration 为正
  动作: CREATED → DELAYED（落库 delayedUntil），随后 delay() 向延迟队列投递绝对 deadline 消息
  联动: 延迟队列（持久化单一触发源）到期 → promoteDelayed
promoteDelayed（延迟队列触发，事件驱动）:
  前置: 状态 == DELAYED
  动作: DELAYED → SCHEDULED（进入常规调度）
  幂等: 状态 ≠ DELAYED → no-op（如已被取消/跳过，消息到期直接丢弃，不会复活）
```

- **单一触发源**：延迟队列是 DELAYED 作业的唯一到期触发源，启动不再做 DB 回放（避免与延迟队列分裂为双真相源）。
  `delay()` 向队列投递失败仅记发布错误指标，由延迟队列组件 / broker 可靠性兜底，不另设补偿路径。
- **取消语义**：`DELAYED` 在 `isCancelable()` 中返回 `true`，job-cancel API 与流水线级联 `cancelByStage`（按
  `isCancelable()` 过滤）会直接把它置为 `CANCELED`。理由是延迟消息可能数小时后才触发，若排除在批量取消外，父 Stage
  会一直停在 `CANCELING`。已取消的 DELAYED 作业在消息到期触发 `promoteDelayed` 时因状态已非 `DELAYED` 而 no-op，不会复活。
- **Guard 兜底（消息丢失安全网）**：DELAYED **不进入通用 `STUCK_JOB` 检测**（其到期是绝对 `delayedUntil`，非相对卡死），
  但守护会为 DELAYED **单独布防 `STUCK_DELAYED_JOB`**：到期（= `delayedUntil` +
  延迟兜底延迟，默认 30s，可经内置配置调整）仍 `DELAYED` 则
  `promoteDelayed`，为延迟消息丢失兜底（详见 [03-guard.md](03-guard.md) 时间触发型卡死）。

### 派发兜底与拉取分工

- **状态推进与候选投放分离**：workflow 只把作业推进到 `SCHEDULED` 并发状态变更事件；候选索引、按坐标匹配 Runner、认领 CAS 都在
  Runner 协调端（见 [作业候选与认领](../runner/job-dispatch.md)）。
- **调度扫描是兜底不是主路径**：正常投放靠事件驱动；周期扫描只补事件丢失造成的漏投放，不得把常规调度建在它上面。
- **手动作业不进拉取候选**：`MANUAL` 等人工确认，不经调度队列。

## 三层联动

### advance：状态机协调（reconcile）

通用推进是三层状态机的 **幂等、可重入协调过程**：不依赖"下一步意图"，而是 **依据当前观测状态派生应做的迁移**，重复调用安全（终态直接空操作）。

- 外层推进提供重试 + 防抖（100ms 合并同 key 高频调用）。
- 重试契约：被包动作必须是从当前状态重新派生的幂等推进，故重试覆盖「除实体消失外的全部失败」；收窄到特定失败会让并发竞争失去自愈机会。
- 单次推进按当前状态分发：

| 层        | 当前状态                                        | 单次推进行为                                                               |
|-----------|-------------------------------------------------|----------------------------------------------------------------------------|
| Execution | CREATED                                         | 错误（未完成初始化 / 启动，不应推进）                                      |
| Execution | RUNNING / CANCELING                             | 推进下一 Stage：当前 Stage 未终态→推进它；已终态→推进下一 Stage 或收尾执行 |
| Execution | 终态（SUCCESS/FAILED/CANCELED/RETRY_RESETTING） | 空操作                                                                     |
| Stage     | WAITING                                         | 继承前驱结果激活（→ RUNNING）并派发作业                                    |
| Stage     | RUNNING                                         | 评估各 Job，完成 Stage 或继续派发                                          |
| Stage     | CANCELING                                       | 评估并取消 Stage 内可取消作业（收尾取消）                                  |
| Stage     | 终态                                            | 空操作                                                                     |

- **递归下沉**：一层推进会触发下一层推进，直至全链稳定（无更多可派发 / 可迁移作业）。
- **与延迟提升的区别**：通用推进是轮询 / 事件驱动的协调过程；延迟提升是延迟队列事件触发的特定迁移
  （DELAYED → SCHEDULED），属于另一条事件路径，不应合并。

### 事件驱动的自底向上推进

```text
Job 完成（到达终态）
  └── 发布作业状态变更事件
       └── 触发 Stage 推进（防抖 100ms 合并）
            └── Stage 终态 → 发布 Stage 状态变更事件
                 └── 触发 Execution 推进（防抖 100ms 合并）
                      └── 推进下一 Stage 或收尾执行
```

### 取消流程的跨层原子联动

```text
取消 Execution（跨层原子）:
  Execution  RUNNING → CANCELING
  Stage      RUNNING → CANCELING    （同一 CAS + SidePut 事务）
  → 推进当前 Stage（取消收尾）
      → 取消本 Stage 内所有可取消 Job（含 DELAYED）
      → 全部 Job 终态 → Stage CANCELED
          → 触发 Execution 推进 → Execution CANCELED
```

#### 取消的错误语义

| 场景                                   | 结果                                                   |
|----------------------------------------|--------------------------------------------------------|
| 流水线已在 `CANCELING` / `CANCELED`    | 幂等返回成功（重复请求看到同一结论）                   |
| 流水线非 `RUNNING`（终态、`CREATED`）  | `LIFECYCLE_PIPELINE_DISALLOWED_BY_STATE`               |
| 当前 stage 已被清理或非 `RUNNING`      | `LIFECYCLE_STAGE_NOT_FOUND` / 状态冲突，不强行跨层取消 |
| 作业不可取消（终态、已在 `CANCELING`） | `LIFECYCLE_JOB_DISALLOWED_BY_STATE`                    |
| CAS 冲突（并发推进）                   | `*_CAS_FAILED`，调用方可重试                           |

级联取消只处理 `isCancelable()` 的作业；`DELAYED` 在批量范围内，被直接置为 `CANCELED`，其到期消息随后 no-op。

### 启动流程的逐层向下联动

```text
启动 Execution:
  → CREATED → RUNNING（事件）
  → 推进首个 Stage
      → 首个 Stage WAITING → RUNNING → 派发 Job
```

## 并发安全

所有状态写入以 ETCD 为权威源，CAS（modRevision）保证单写入者胜出。

| 机制                | 场景                        | 保障                            |
|---------------------|-----------------------------|---------------------------------|
| CAS (modRevision)   | 所有状态转换                | 单写入者胜出，冲突方 CAS_FAILED |
| putIfAbsent         | Execution/Job 初始化        | 仅首次创建成功，防重复          |
| casBatch            | 批量派发/取消/跳过          | 全部成功或全部失败              |
| SidePut             | Execution cancel 联动 Stage | 跨前缀原子写入                  |
| 防抖                | advance 调用                | 防止同 key 高频重复推进         |
| RETRY_RESETTING CAS | 手动重试加锁                | CAS 守卫不可叠加，防并发        |

## 重试与恢复

### 自动重试（同 Job 内部，由 dispatchInStage RETRY 分支触发）

Job 失败且 shouldRetry 时，不进临时态、不恢复下游；于下次 advance 的 dispatchInStage 中创建新 attempt：

```text
StageLifecycle.advanceRunning → dispatch → JobLifecycle.dispatchInStage(fate, jobs)
  → 对 FAILED && shouldRetry() 的 job:
       next = JobState.createRetry(prev)        // attempt+1，status=CREATED，覆盖同一个 job 键（键空间不含 attempt 段）
       // 落库新 attempt 行（须在 casBatch 之前）
       next = next.toScheduled()
  → casBatch（含 RETRY 分支的 job）→ 派发新 attempt
```

### 手动重试（用户触发，跨层恢复）

参见 [07-manual-retry.md](07-manual-retry.md)。自动重试与手动重试独立通道，不互扰。
