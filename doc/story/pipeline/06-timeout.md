---
name: 执行超时处理
description: 作业执行超时与 Runner 失联处理的执行契约。
---

# User Story: 执行超时处理

## Story

**作为** CI/CD 系统 **我希望** 自动检测并处理超时作业 **以便** 避免资源被长时间占用，及时释放 Runner

## 场景 1：作业执行超时

### 触发条件

- Job `RUNNING`，且已超过其声明超时（`$CI_JOB_TIMEOUT`，由 YAML `timeout:` 注入的作业变量；代码：`CI_JOB_TIMEOUT`）。
- 超时终止由运行环境依据该变量执行；本 story 不要求 workflow 另起独立计时器。

### 业务流程

1. 系统定时检测超时 Job
2. 超时 → `RUNNING → FAILED`（失败原因取自 Runner 上报；平台侧卡死兜底写 `stuck`）
3. 触发 Stage 推进
4. 若可重试 → 自动创建新 attempt

### 验收标准

- [ ] 超时后 Job `FAILED`，`failureReason` 为 Runner 上报的原始原因（平台无固定 `job_timeout` 值）
- [ ] 可重试时自动创建新 attempt

## 场景 2：Runner 失联

### 触发条件

- Job `RUNNING`，Runner 心跳超时

### 业务流程

1. 系统检测到 Runner 心跳超时
2. Job `RUNNING → FAILED`（`reason=stuck`；流水线级心跳失联为 `runner_heartbeat_lost`）
3. 若可重试 → 自动创建新 attempt

### 验收标准

- [ ] Runner 失联后 Job `FAILED`
- [ ] 可重试时自动创建新 attempt

## 业务规则

- 作业超时检测覆盖：
  - 声明超时（`$CI_JOB_TIMEOUT`，作业级）：由运行环境据变量终止；
  - 心跳丢失：心跳未续约时由守护兜底；
  - 非终态卡死：停留在非终态时由守护兜底。
- 流水线超时：GitLab CI 无 YAML 流水线级 `timeout` 关键字，本架构不建模独立流水线级超时；长期停留 `CREATED` 按卡死兜底处理，不作为流水线超时。
