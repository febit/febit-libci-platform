---
name: 流水线执行状态查询
description: 流水线执行状态查询的只读接口契约与筛选场景。
---

# User Story: 流水线执行状态查询

> 本 story 只读 workflow
>
权威状态，不修改核心真相；协议设计见 [design/integration/execution-status-api.md](../../design/mechanisms/execution-status-api.md)。

## Story

**作为** CI/CD 系统用户 **我希望** 查询整条流水线执行的完整状态 **以便** 在前端展示、监控面板或自动化脚本中获取执行进度

## 场景 1：查询运行中流水线的完整状态

### 触发条件

- 提供 `pipelineId`（流水线实例标识）

### 业务流程

1. 调用 API，返回执行摘要：

- 执行状态（`RUNNING`）
- 当前阶段序号、总阶段数
- 各 Stage 状态与 Job 列表（进度由前端按 jobs 统计，响应不含 Job 计数）

2. 返回每个 Stage 的状态和所属 Job 列表
3. 对每个 Job，返回最新 attempt 的状态及关键信息：

- 状态、attempt 序号、开始时间、Runner 信息
- 若为终态：耗时、退出码、失败原因（如有）

### 验收标准

- [ ] 返回字段包含 Execution 摘要、Stage 列表、Job 列表
- [ ] 每个 Job 只返回最新 attempt 的状态
- [ ] 执行不存在时返回未找到

## 场景 2：查询已完结流水线的完整状态

### 业务规则

- 返回与场景 1 相同结构
- Execution 状态为终态（`SUCCESS` / `FAILED` / `CANCELED`）
- 全部 Job 为终态

### 验收标准

- [ ] 终态执行正确返回完整状态
- [ ] 已清理的执行：workflow 侧端点返回 404；console 侧重模型端点仍返回最后一次快照（DB 读模型保留）

## 场景 3：读取子树

### 触发条件

- 「完整状态」端点不带筛选参数；子树按需另调 Stage / Job 子端点

### 验收标准

- [ ] 完整状态端点返回整棵执行树
- [ ] Stage / Job 子树由各自端点提供（`/state`、`/stages/{stageIid}/state`、`/stages/{stageIid}/jobs`）

## 业务规则

- 状态数据来源于权威存储，实时反映当前进度
- 已清理的执行：workflow 端点 404，console 读模型端点仍返回快照
- 每个 Job 只返回最新 attempt
