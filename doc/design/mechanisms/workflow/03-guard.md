---
name: 守护与纠错
description: 守护的异常发现手段、崩溃与依赖恢复顺序、纠正动作、升级与超时处理。
---

# 守护与纠错

## 设计原则

| 原则                 | 说明                                                                                   |
|----------------------|----------------------------------------------------------------------------------------|
| CAS 先行，状态不腐   | 核心状态流转全走 CAS；ETCD 为绝对一致状态源，DB 经事件 + 定期对账最终一致              |
| 正常推进不依赖守护   | 主线负责正常状态推进；守护只做异常发现与纠正，不替代主线推进                           |
| 异常不吞，向上传导   | 原子操作失败返回错误码，由调用链决定止损/重试/降级，不静默丢弃                         |
| advance 通用补偿入口 | stuck RUNNING/CANCELING 经 Execution 级 advance 自愈，一次调用独立收口，不依赖事件级联 |
| 三方依赖主动感知     | Runner 经心跳监控存活，失联后已认领 job 须有接续策略                                   |
| 纠正幂等，可安全重试 | 守护 CAS 纠正与主线并发冲突即 no-op，仅记指标，下轮重试                                |
| 有限重试 + 升级      | 目标已消失（404）视为 acted 并停止自愈；其余错误按瞬时错误重试                         |

## 异常发现手段

| 手段           | 覆盖场景                                                                                             |
|----------------|------------------------------------------------------------------------------------------------------|
| CDC 事件流     | stage/job 状态与 runner 心跳变更 → 可靠重投，驱动推进、持久化与心跳失联发现（主发现手段）            |
| 心跳监控       | Runner 存活（默认约 40s）、Job 执行活性（默认约 30s）；心跳 key 租约到期 DELETE → CDC 事件驱动复核   |
| 延迟队列 guard | 状态变更即布防计时器，到期二次比对 `(status, revision)` 仍一致才 CAS 纠正（卡死/心跳失联/孤儿/清理） |
| CAS 冲突监控   | 高频 CAS_FAILED 可能指示死循环或防抖失效，聚合统计                                                   |

## 卡死与心跳检测（延迟队列 guard）

状态变更经 CDC 捕获后，guard 消费者按实体当前状态布防延迟计时器；到期二次比对 `(status, revision)` 仍等于快照才纠正，已推进或
revision 变化即 no-op（幂等、兼容回溯）。

```text
状态变更 / 心跳 DELETE（CDC）
  → guard 消费者按状态布防延迟计时器（携带快照 status + revision）
  → 到期 → 重查 ETCD 当前 (status, revision)
       → 已推进 / revision 变化（含合法回溯）→ no-op
       → 仍等于快照（真卡死 / 仍失联）→ 执行纠正（CAS）
```

### 时间触发型卡死

| 实体            | 状态                            | 布防延迟（默认）      | 到期动作                                                       |
|-----------------|---------------------------------|-----------------------|----------------------------------------------------------------|
| execution       | CREATED                         | 约 5m                 | 超阈值 → FAILED（标记初始化失败）                              |
| execution       | RETRY_RESETTING                 | 约 3m                 | 锁定期超时 → FAILED（不回滚续派，避免永久冻结）                |
| execution       | RUNNING / CANCELING             | 约 1m                 | 当前 stage 全 job 终态或全 created → Execution 级 advance 自愈 |
| job             | RUNNING                         | 约 1h                 | 判 STUCK_JOB 失败（默认 reason=stuck）                         |
| job             | CANCELING                       | 约 10m                | 仍 CANCELING → 判 CANCELED（reason=canceling_stuck），取消收尾 |
| job             | SCHEDULED / PENDING / PREPARING | 约 1h                 | 判 STUCK_JOB 失败（默认 reason=stuck，仅防卡死）               |
| job             | DELAYED                         | delayedUntil + 约 30s | 仍 DELAYED → 提升为 SCHEDULED（延迟队列消息丢失兜底）          |
| job / execution | MANUAL                          | 不布防                | 需人工确认，不自动判定                                         |

### 心跳失联（CDC DELETE 事件驱动）

心跳 key 为租约式：runner/job 失联 → 停止续期 → 租约到期 → etcd 自动 DELETE → CDC DELETE 事件。

- **Job 自身心跳丢失**：心跳 key DELETE → Job 心跳失联事件 → 重查 ETCD 仍 RUNNING 则布防 STUCK_JOB（默认约 1m）→ 到期复核仍
  RUNNING → 判 STUCK_JOB 失败（默认 reason=stuck）。
- **Runner 心跳丢失**：runner 心跳 key DELETE → Runner 心跳失联事件 → 布防 STUCK_RUNNER（默认约 1m）→ 到期先复核 runner
  仍失联（窗口内恢复则跳过）→ 仍失联则反查该 runner 认领的 running job → 逐个判 STUCK_JOB
  失败（reason=runner_heartbeat_lost）。

## 异常纠正动作

延迟队列到期复核通过后，由统一纠正动作执行 CAS 纠正（单一事实来源，与清理共用）：

| 场景                    | 纠正动作                                                                     |
|-------------------------|------------------------------------------------------------------------------|
| Stuck RUNNING/CANCELING | 当前 stage 全 job 终态或全 created → Execution 级 advance（独立收口）        |
| Stuck CANCELING job     | 到期仍 CANCELING → CAS→CANCELED（reason=canceling_stuck），取消收尾          |
| Stale CREATED           | ETCD 仍 CREATED 超阈值 → CAS→FAILED，并把 DB 读模型 patch 为 failed          |
| DB 孤儿                 | 到期查 ETCD 缺失且 DB 仍中间态 → 流水线与未结束的阶段、作业一并收敛为 failed |
| RETRY_RESETTING 卡死    | 锁定期超时 → CAS→FAILED（不回滚续派，避免永久冻结）                          |
| 心跳失联                | `failStuckJob`（reason=`stuck` / `runner_heartbeat_lost`）                   |
| DELAYED 兜底提升        | 到期仍 DELAYED → `promoteDelayed`（延迟队列消息丢失安全网）                  |

### 孤立流水线终止

「只在 DB、etcd 无运行态」的流水线有两条收口路径，前置校验不同：

| 路径     | 触发         | 前置校验                                                                                 | 结果                                      |
|----------|--------------|------------------------------------------------------------------------------------------|-------------------------------------------|
| 守护自动 | 延迟队列到期 | 只复核 etcd 缺失（心跳与宽限期已由守护自身的等待覆盖）                                   | DB 三层收敛 `FAILED`，reason 标运行态丢失 |
| 治理入口 | 人工取消     | etcd 有状态或心跳存活 → `LIFECYCLE_PIPELINE_DISALLOWED_BY_RUNTIME_STATE`，提示走正常取消 | DB 三层标记取消并补发终态活动             |

etcd 不可读时两条路径都不作为：守护侧直接跳过，避免共享队列热循环；治理侧返回可读错误。判据是 **运行态是否可读**，不靠 DB
状态猜。

## 崩溃与依赖恢复顺序

实例重启或依赖恢复后，不一致状态按固定顺序收口，前一步是后一步的前提：

| 序 | 动作                                | 执行者                   | 依据                           |
|:--:|-------------------------------------|--------------------------|--------------------------------|
| 1  | CDC 订阅随实例启动重建              | 独立 CDC 桥              | 无需人工重注册监听             |
| 2  | 对账以 ETCD 为权威、单向补 patch DB | 清理 Step 1              | 只补缺口，不比较 DB 早于 ETCD  |
| 3  | 卡死 / 心跳失联状态 CAS 纠正        | 延迟队列 guard 到期复核  | 见「异常纠正动作」             |
| 4  | 终态 execution 回收 ETCD            | 延迟队列 hold + 周期扫描 | 见 [05-cleanup](05-cleanup.md) |

不变量：ETCD 是绝对一致源，DB 经事件与对账最终一致。

- 对账方向：ETCD → DB 单向。
- 不做：不检测 DB 残留，不比较 DB 早于 ETCD。

## 升级策略

纠正动作以 CAS 守卫（按 status_revision）执行，按结果分类：

| CAS 结果                                 | 处理                 |
|------------------------------------------|----------------------|
| 成功                                     | 记指标，纠正完成     |
| 冲突（409，已被 runner 上报 / 重试覆盖） | 视为 no-op，不重试   |
| 未找到（404，advance 路径）              | 视为已清理/acted     |
| 未找到（404，纠正目标已消失）            | 视为 acted，停止重试 |
| 其他异常（含顺序推进断裂的 400）         | 记指标，下一轮重试   |

## 超时处理（Job 级 `timeout`）

- **来源**：YAML `timeout:` 是 GitLab 的作业级关键字。
  - 本架构在 Plan / 合成阶段注入作业变量 `$CI_JOB_TIMEOUT`。
  - 运行环境据此终止超时作业，机制本身不在本守护域。
- **守护侧口径**：守护不直接解析 `timeout` 语义，而以心跳失联（默认约 1m，可配）与卡死兜底（默认约 1h，可配）覆盖 Job 执行活性。
- **范围边界**：GitLab 没有 YAML 流水线级 `timeout`，只有作业级 `timeout` 与项目级默认超时。
  - 本架构不建模独立流水线超时。
  - 项目级默认归 console 项目设置，不在 workflow 守护域。
- **职责分层**：
  - 声明式 `timeout`：运行环境（runner）第一责任人；注入作业变量并下发给 runner 作脚本执行超时。
  - 卡死兜底延迟：最后防线。
    - 触发条件：job `RUNNING` 超过该时长仍未终态。
    - 是否声明 `timeout`：不区分。
    - runner 是否已 kill：不区分。
    - 动作：guard 判 `STUCK_JOB` 强制纠偏。
  - 心跳失联检测延迟：专司心跳失联检测，先于卡死兜底触发。
- **边界与优先级**：由本设计文档定义，参数由 workflow 守护策略配置。
  - 可配置性：三者都是可配置时长。
  - 取值依据：数值取决于运行环境 SLA 与容错偏好。
  - 裁决边界：libci-engine 不持有 runner 运行语义，无法给出客观裁决值。
  - 时序约束：心跳失联检测延迟 < 卡死兜底延迟，让心跳先判失联。
  - 超时约束：卡死兜底延迟 > 合理声明式 `timeout` 上限 + 余量，避免误杀“慢但正常”的 job。
  - 配置边界：值域可重叠；边界与优先级由 workflow 配置显式约定，libci-engine 不作默认裁决。
- **互补路径**：
  - 正常路径：`timeout` 先触发，runner 主动终止。
  - 异常路径：runner bug / 失联未在 `timeout` 终止时，由卡死兜底接管。
