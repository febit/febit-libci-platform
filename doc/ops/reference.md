---
name: 运维参考字典
description: 查事实：端点、日志、指标、审计、运行时参数、etcd 键、归档、存储布局。
---

# 运维参考字典

[← 返回运维索引](README.md)

## 速查

| 项       | 位置                                                     |
|----------|----------------------------------------------------------|
| 存活     | `/livez`（应用端口）                                     |
| 就绪     | `/readyz`（应用端口）                                    |
| 指标     | `/actuator/prometheus`，字典见[指标](#指标)              |
| 日志     | `【日志目录】`，按级别分文件；前缀见[日志](#日志)        |
| 系统信息 | 控制台管理员页：配置摘要、运行快照、中间件连接与队列映射 |
| 审计     | 管理后台 → 审计，或[审计取数](#审计取数)                 |
| 配置项   | [运行时参数](#运行时参数)                                |
| etcd 键  | [etcd 键空间](#etcd-键空间)                              |
| 存储路径 | [本地存储布局](#本地存储布局)                            |
| 归档     | [日志表归档](#日志表归档)                                |

### 系统信息

直调端点 `GET /api/v1/admin/system/info`，权限 `@Permissions.Admin` 或 `@Permissions.Maintenance`。

- `env` / `sysProps` 列出全部键名；`RESTRICTED` 是展示标签，服务端不按级别过滤返回内容。
- 键名含 `password` / `token` / `secret` / `auth` / `credential` 等子串时值置空；URL 中的 userinfo 打码。

## 字典

### 日志

日志前缀标明模块。

| 前缀                 | 典型内容                                     | 对应现象                   |
|----------------------|----------------------------------------------|----------------------------|
| `[Workflow]`         | 状态推进、CAS 冲突、孤儿收口                 | 流水线不动、状态跳变       |
| `[Etcd]`             | 心跳租约创建 / 冲突 / 撤销、TTL 过小         | 心跳失联、租约异常         |
| `[CDC]`              | 消息解码失败、Rabbit 队列与 fanout 声明      | 队列声明失败、消息解码异常 |
| `[Persist]`          | 读模型落库、CDC 事件解码失败                 | 读模型不更新               |
| `[Guard]`            | 卡住检测、纠正、延迟消息、CAS 冲突           | 状态与读模型不一致         |
| `[Cleanup]`          | 清理扫描、备份到 holdout、删除、holdout 同步 | 清理未执行、备份区增长     |
| `[Realtime]`         | 订阅、连接、CDC 队列声明与消息忽略           | 控制台状态不刷新           |
| `[Auth]`             | 登录、二次验证、令牌续期                     | 登录失败、权限异常         |
| `[Trace]`            | 作业日志切片读写                             | 日志缺失或截断             |
| `[JobIndex]`         | CDC 消费                                     | 执行器拿不到作业           |
| `[JobReq]`           | 作业领取                                     | 执行器拿不到作业           |
| `[Dispatch]`         | 作业下发                                     | 执行器拿不到作业           |
| `[Queue]`            | 入队与出队                                   | 执行器拿不到作业           |
| `[Artifact]`         | 产物落库                                     | 产物异常                   |
| `[Runner]`           | Runner 令牌与标志变更                        | Runner 离线                |
| `[Gitea]`            | 出站调用三方 Git                             | 仓库同步失败               |
| `[System]`           | 系统信息采集、中间件探测降级                 | 配置摘要缺项               |
| `[IssuedCredential]` | 长期凭据登记、用量统计                       | 令牌异常、用量缺失         |
| `[Webhook]`          | 入站受理、投递记录                           | 推送不触发                 |
| `[WebhookEvent]`     | 判决、提交落库                               | 推送不触发                 |
| `[WorkflowClient]`   | 服务间令牌缺失 / 自签                        | 服务间调用被拒             |

前缀来自日志消息字面量。

### 指标

命名规则（点号、连字符→下划线、计数追加 `_total`）见 [observability 的指标](observability.md#指标)。

| 指标组                      | 代表指标                                                                                                             | 正常表现                                    | 异常指向                                                                                           |
|-----------------------------|----------------------------------------------------------------------------------------------------------------------|---------------------------------------------|----------------------------------------------------------------------------------------------------|
| `lifecycle.pipeline.*`      | `created` / `started` / `success` / `failed` / `init.failed` / `time`                                                | 与业务量同阶；`init.failed` 接近 0          | `init.failed` 增长说明触发后初始化失败，对应 CDC 与状态库异常                                      |
| `lifecycle.stage.*`         | `activated` / `completed` / `skipped`                                                                                | 与流水线量同阶                              | 长期不增长说明状态机停摆                                                                           |
| `lifecycle.job.*`           | `dispatched` / `claimed` / `success` / `failed` / `retry.auto` / `retry.exhausted` / `queue.time` / `execution.time` | `retry.exhausted` 接近 0，`queue.time` 稳定 | `queue.time` 上升说明调度或 Runner 不足；`retry.exhausted` 增长说明作业持续失败                    |
| `guard.reconcile.*`         | `fail` / `skip`                                                                                                      | `fail` 接近 0                               | 持续增长说明读模型与状态库不同步                                                                   |
| `guard.cleanup.*`           | `scan.total` / `success` / `error` / `delete.fail` / `lock.acquired` / `lock.skipped` / `duration`                   | `error` 与 `delete.fail` 接近 0             | `delete.fail` 增长说明读模型删除受阻                                                               |
| `guard.delay.*`             | `armed` / `fired` / `acted` / `deadlettered` / `error`                                                               | `deadlettered` 接近 0                       | 增长说明延迟消息反复失败                                                                           |
| `guard.holdouts.*`          | `total_keys` / `fallback` / `api.sync.ok` / `api.sync.fail`                                                          | `total_keys` 缓增                           | 快增说明清理在把大量数据推进备份区                                                                 |
| `webhook.event.*`           | `finished{status}` / `rejected{status}` / `log.write-failed{decision}`                                               | `rejected` 与 `log.write-failed` 接近 0     | 按 `status` 区分令牌过期、绑定不符、载荷非法，见 [runbook 的入站大量拒绝](runbook.md#入站大量拒绝) |
| `auth.login.failed{reason}` | 按原因计数                                                                                                           | 与正常用户操作同阶                          | 突增见 [runbook 的登录渗透监控](runbook.md#登录渗透监控)                                           |
| `issued_credential.usage.*` | `recorded` / `dropped` / `flush.failed`                                                                              | `dropped` 与 `flush.failed` 接近 0          | 增长说明用量统计写入受阻                                                                           |

框架指标见 [observability 的框架指标](observability.md#框架指标)。

未在上表列出的业务指标（消息质量 `rehop` / `malformed`、人工与级联取消、重试、调度耗时等）以 `/actuator/prometheus` 抓取到的完整清单为准。

### 审计取数

| 项   | 说明                                               |
|------|----------------------------------------------------|
| 页面 | 管理后台 → 审计                                    |
| 端点 | `POST /api/v1/admin/audits/search`，游标分页       |
| 筛选 | 类型、主体类型、严重级别、对象类型、动作、结果状态 |
| 导出 | 页面筛选与详情查看；批量走下方 SQL 查询            |
| 保留 | 分区保留由部署环境配置，旧条目可能已被清理         |

**严重级别**

| 级别       | 含义         |
|------------|--------------|
| `NORMAL`   | 常规操作     |
| `ELEVATED` | 需关注的变更 |
| `CRITICAL` | 高风险变更   |

`CRITICAL` 类型：账号禁用 / 删除、权限授予 / 收回 / 重置、Bot 令牌签发、Git 实例禁用、取消孤儿、项目 / 空间 / Runner 删除。完整类型见审计页筛选。

**取证载荷**：登录成败载荷含 `username` 与失败 `reason`；权限变更载荷含变更后的权限全集；备份区删除载荷含 `pipelineId`。字段以审计详情与 `log.sys_audit.data` 为准。

时间窗查询示例：

```sql
SELECT created_at, type, ACTION, status, actor_type, actor_ref, source_ip, object_label
FROM log.sys_audit
WHERE created_at >= '2026-01-01'
  AND created_at
    < '2026-02-01'
  AND TYPE IN ('AUTH_LOGIN_SUCCEEDED')
ORDER BY created_at DESC
  LIMIT 1000;
```

### 运行时参数

| 参数                                                              | 要改的场景                                                                                    |
|-------------------------------------------------------------------|-----------------------------------------------------------------------------------------------|
| `app.site.ui-base-url`                                            | OAuth 回调地址的来源；API 与 UI 分离部署时必须设置                                            |
| `app.flyway.mode`                                                 | 迁移与校验分工见[数据库结构变更](playbook.md#数据库结构变更)                                  |
| `app.http.client-ip.trusted-proxies`                              | 有网关时需填网关网段，否则来源是代理地址；读法见[来源地址](playbook.md#来源地址)              |
| `app.http.client.connect-timeout` / `read-timeout`                | 应用对外调用（非网关）调参                                                                    |
| `app.request-id.trusted-path-prefixes`                            | 只信任网关 rewrite 的路径前缀；见[网关规则](playbook.md#网关规则)                             |
| `server.shutdown` / `spring.lifecycle.timeout-per-shutdown-phase` | 优雅停机；宽限期见[部署拓扑](playbook.md#部署拓扑)                                            |
| `app.issued-credential.redis-usage.enabled`                       | 开启令牌用量统计，需 Valkey 9.x                                                               |
| `jetcache.remote.default.broadcastChannel`                        | 多副本缓存失效广播，副本间有延迟                                                              |
| `logging.structured.format.file`                                  | 采集端按 ECS 解析时                                                                           |
| `app.workflow.client.token`                                       | 服务间调用令牌；未配置则自签短时令牌并半衰期续期，仍不可用则匿名调用并告警                    |
| `app.biz.job-fetch.*`                                             | 作业领取轮询超时、冷却、卡住判定、调度对账间隔                                                |
| `app.lifecycle.heartbeat.runner.ttl` / `job.ttl`                  | Runner / 作业心跳租约 TTL                                                                     |
| `app.lifecycle.orphan.grace`                                      | 孤儿收口宽限期                                                                                |
| `spring.data.redis.database`                                      | 多环境共用 Redis 实例时的 DB 隔离；广播频道由 `jetcache.remote.default.broadcastChannel` 决定 |
| `app.runner.masking.key-patterns`                                 | 按键名部分匹配追加打码；非法表达式启动失败                                                    |
| `app.etcd.namespace`                                              | etcd 键空间前缀，见[etcd 键空间](#etcd-键空间)                                                |
| `app.local-storage.root-dir`                                      | trace / 产物 / 头像根目录，见[本地存储布局](#本地存储布局)                                    |

**CDC（etcd → RabbitMQ）**

- 读模型滞后时看：`[CDC]` 日志、队列积压、`lifecycle.*` 指标
- 批大小与重试上限默认值：见该组件配置

### 运维端点

- 运维 / 管理员直调端点，完整 API 见 `doc/openapi/*.yaml`
- 运行时 `springdoc.api-docs.enabled` / `springdoc.swagger-ui.enabled` 均为 `false`
- Actuator：独立管理端口，由 `management.server.port` 配置，与应用端口分离
- Actuator 暴露面：`health`、`info`、`prometheus`
- 探针同时暴露在应用端口 `/livez`、`/readyz` 与管理端口
- `healthcheck.sh` 探应用端口 `SERVER_PORT` 上的 `/readyz`

| 端点                                                     | 方法   | 权限                                               | 作用                         |
|----------------------------------------------------------|--------|----------------------------------------------------|------------------------------|
| `/actuator/health/liveness`                              | GET    | 无（Actuator 端点）                                | 存活探针                     |
| `/actuator/health/readiness`                             | GET    | 无（Actuator 端点）                                | 就绪探针                     |
| `/actuator/prometheus`                                   | GET    | 无（Actuator 端点）                                | 指标抓取                     |
| `/api/v1/pipelines/{id}/cancel`                          | POST   | `libci:any:basic` + `project:this:pipeline:manage` | 取消流水线                   |
| `/api/v1/pipelines/{id}/cancel-orphan`                   | POST   | 同上                                               | 取消孤儿（无推进者时）       |
| `/api/v1/pipelines/{id}/rerun`                           | POST   | 同上                                               | 重跑                         |
| `/api/v1/jobs/{jobId}/attempts/{attempt}/cancel`         | POST   | `libci:any:basic` + `project:this:job:control`     | 取消作业                     |
| `/api/v1/jobs/{jobId}/attempts/{attempt}/retry`          | POST   | 同上                                               | 重试作业                     |
| `/api/v1/jobs/{jobId}/attempts/{attempt}/manual/confirm` | POST   | 同上                                               | 人工放行                     |
| `/api/v1/jobs/{jobId}/attempts/{attempt}/manual/reject`  | POST   | 同上                                               | 人工拒绝                     |
| `/api/v1/admin/holdout-pipelines`                        | GET    | `@Permissions.Admin` 或 `@Permissions.Maintenance` | 备份区分页（控制台入口）     |
| `/api/v1/workflow/holdouts`                              | GET    | `libci:any:internal`（服务间）                     | 备份区分页                   |
| `/api/v1/workflow/holdouts/count`                        | GET    | 同上                                               | 备份区计数                   |
| `/api/v1/workflow/holdouts/{pipelineId}`                 | DELETE | 同上                                               | 删除备份（不可恢复）         |
| `/api/v1/workflow/holdouts/{pipelineId}/sync`            | POST   | 同上                                               | 按备份修补读模型并删除备份键 |
| `/api/v1/admin/accounts/{id}/password/reset`             | POST   | `@Permissions.Admin` 或 `@Permissions.Maintenance` | 重置密码                     |
| `/api/v1/admin/accounts/{id}/mfa/reset`                  | POST   | 同上                                               | 重置 MFA                     |
| `/api/v1/admin/accounts/{id}/enable`                     | POST   | 同上                                               | 启用账号                     |
| `/api/v1/admin/accounts/{id}/block`                      | POST   | 同上                                               | 临时阻断（可逆）             |
| `/api/v1/admin/accounts/{id}/deactivate`                 | POST   | 同上                                               | 停用（可逆）                 |
| `/api/v1/admin/accounts/{id}`                            | DELETE | `@Permissions.Admin`                               | 删除（软删）                 |
| `/api/v1/admin/bots/{id}/token`                          | POST   | `@Permissions.Admin` 或 `@Permissions.Maintenance` | 签发 Bot 令牌                |
| `/api/v1/admin/issued-credentials/{id}/revoke`           | POST   | 同上                                               | 吊销长期凭据                 |
| `/api/v1/admin/issued-credentials/expiring`              | GET    | 同上                                               | 到期前凭据                   |

Actuator 端点无权限注解（见 [playbook 的部署拓扑](playbook.md#部署拓扑)）。
作业权限码：`project:this:job:view` / `project:this:job:control`。

## 数据与状态

### 队列拓扑

命名规则（`RabbitNaming`）：

- `base` → 交换 `base.ex`、队列 `base.q`、路由键 `base`
- 死信加 `.dlx`，延迟加 `.dlx-delayed`
- `base` 值以各服务配置为准
- guard 队列直接用 `app.guard.rabbit.queue` 的完整名，不走该规则；delayed job 配的是 base，按该规则派生

| 交换/队列                                                               | 路由键                                                                                         | 承载                                   | 消费者                |
|-------------------------------------------------------------------------|------------------------------------------------------------------------------------------------|----------------------------------------|-----------------------|
| CDC topic 交换                                                          | `running.pipelines` / `running.stages` / `running.jobs` / `running.runners`                    | etcd 变更事件源                        | —                     |
| CDC fanout `*.pipelines` / `*.stages` / `*.jobs`                        | 按类型扇出                                                                                     | 事件分发                               | —                     |
| CDC 队列 `persistence` / `metrics` / `lifecycle` / `guard` / `activity` | 各自绑定子集                                                                                   | 持久化 / 指标 / 生命周期 / 守护 / 活动 | workflow              |
| guard 队列                                                              | 卡住 / 清理 / 孤儿等守护路由键（具体键以服务配置为准）                                         | 守护纠错与清理                         | workflow              |
| delayed job 队列                                                        | `lifecycle.delayed.job`（队列 `lifecycle.delay-job.v1.q`，DLQ `lifecycle.delay-job.v1.dlx.q`） | 定时 / 延迟作业                        | workflow              |
| webhook 触发队列 + DLX + DLQ + parking + retry delay                    | —                                                                                              | 入站推送受理与重试                     | integration           |
| `scheduled` / `realtime` 队列                                           | —                                                                                              | 调度 / 实时推送（按实例）              | integration / console |

主队列带 DLX + DLQ；webhook 另有 parking（二次死信）与 retry delay 队列。

消费者边界：

- listener 本地重试次数由 `spring.rabbitmq.listener.simple.retry.max-attempts` 控制；被拒消息不回主队列（`default-requeue-rejected=false`），进入 DLX。
- `missing-queues-fatal=false`：启动时队列缺失不阻断应用，就绪通过不代表队列拓扑完整。
- webhook 重试次数与间隔由 `app.integration.webhook.trigger.retry.max-retries` / `backoff` 控制；耗尽后进 parking。

### 核心表

按模块分 schema，以 `db/migration` 的 DDL 为准；只增不改的三张归档表见[日志表归档](#日志表归档)。

| schema   | 表                                                                                                                                                                    |
|----------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| iam      | `account`、`account_liveness`、`account_permission`、`issued_credential`、`pin`、`project_space`、`project_space_member`、`project`、`project_star`、`project_member` |
| git      | `git_instance`、`git_repo`、`git_repo_star`、`git_webhook`、`git_commit`、`git_ref`                                                                                   |
| ci       | `ci_var_namespace`、`ci_settings`、`ci_variable`、`runner`                                                                                                            |
| log      | `project_activity`、`sys_audit`、`git_event_log`                                                                                                                      |
| workflow | `pipeline_plan`、`job_plan`、`pipeline`、`stage`、`job`、`job_attempt`、`job_artifact`                                                                                |

### etcd 键空间

根为配置的命名空间，表中用 `【命名空间】` 表示。`running/**` 是业务真相，手工删除等同于删业务数据。

| 键前缀                                                                           | 内容                         | 手删后果                                       |
|----------------------------------------------------------------------------------|------------------------------|------------------------------------------------|
| `【命名空间】/running/pipelines/{pipelineId}`                                    | 流水线状态                   | 流水线消失，读模型残留并被守护判为孤儿         |
| `【命名空间】/running/pipelines/{pipelineId}/cleanup`                            | 清理进度标记                 | 清理重复执行或跳过后不再重试                   |
| `【命名空间】/running/stages/{pipelineId}/stage/{stageIid}`                      | 阶段状态                     | 阶段消失，推进中断                             |
| `【命名空间】/running/jobs/{pipelineId}/stage/`                                  | 某流水线下的作业索引（前缀） | 作业无法列举                                   |
| `【命名空间】/running/jobs/{pipelineId}/stage/{stageIid}/job/`                   | 某阶段下的作业索引（前缀）   | 作业无法列举                                   |
| `【命名空间】/running/jobs/{pipelineId}/stage/{stageIid}/job/{jobIid}`           | 作业状态                     | 作业无法领取或上报                             |
| `【命名空间】/running/jobs/{pipelineId}/stage/{stageIid}/job/{jobIid}/heartbeat` | 作业心跳租约                 | 立即被判失联                                   |
| `【命名空间】/running/runners/{runnerId}/heartbeat`                              | Runner 心跳                  | 立即判离线（心跳在线标志），不改启用与认领资格 |
| `【命名空间】/running/relations/{pipelineId}/{jobIid}/{depJobIid}`               | 作业依赖关系                 | 依赖判定错乱                                   |
| `【命名空间】/holdouts/pipelines/{pipelineId}`                                   | 清理前备份                   | 追溯数据永久丢失                               |
| `【命名空间】/holdouts/stages/{pipelineId}/stage/{stageIid}`                     | 备份的阶段状态               | 同上                                           |
| `【命名空间】/holdouts/jobs/{pipelineId}/stage/{stageIid}/job/{jobIid}`          | 备份的作业状态               | 同上                                           |
| `【命名空间】/holdouts/relations/{pipelineId}/{jobIid}/{depJobIid}`              | 备份的作业依赖关系           | 同上                                           |
| `【命名空间】/locks/cleanup/pipelines`                                           | 清理全局锁                   | 手删会让其他实例立刻抢锁并重复清理             |

**查看与导出**

```bash
NS='【命名空间】'
PIPELINE_ID='【流水线ID】'
etcdctl --endpoints=$ETCD get --prefix "$NS/running" --keys-only | wc -l
etcdctl --endpoints=$ETCD get --prefix "$NS/running/pipelines/$PIPELINE_ID" -w json > pipeline.json
etcdctl --endpoints=$ETCD snapshot save /backup/etcd-$(date +%F).db
```

### 日志表归档

三张表的分区保留由部署环境配置，旧条目可能已被清理：

按 `id`（UUIDv7）按月分区，依赖 `pg_partman` 后台任务（BGW）预加载，预建数量见 `db/migration` 的 DDL。空间释放
按分区 detach / drop；按 `created_at` 过滤的 DELETE 不触发分区裁剪。

| 表                     | 内容         | 增长来源             |
|------------------------|--------------|----------------------|
| `log.sys_audit`        | 审计         | 每次业务操作一行     |
| `log.git_event_log`    | 入站投递记录 | 每次成功投递一到两行 |
| `log.project_activity` | 项目活动     | 每次项目内操作一行   |

**体积与增长**

```sql
SELECT relname, pg_size_pretty(pg_total_relation_size(c.oid)) AS SIZE
FROM pg_class C JOIN pg_namespace n
ON n.oid = C.relnamespace
WHERE n.nspname = 'log' AND C.relkind = 'r'
ORDER BY pg_total_relation_size(C.oid) DESC;

SELECT date_trunc('day', created_at) AS DAY, COUNT(*)
FROM log.sys_audit
WHERE created_at >= now() - INTERVAL '30 days'
GROUP BY 1
ORDER BY 1 DESC;
```

**归档 SQL 示例**（以审计为例，其余两张同法）

导出：

```bash
TABLE=log.sys_audit
CUTOFF='2026-01-01'
OUT="$(echo "$CUTOFF" | tr -d '-').csv"

psql "$DSN" -c "\copy (SELECT * FROM $TABLE WHERE created_at < '$CUTOFF') TO '$OUT' CSV HEADER"
psql "$DSN" -c "SELECT count(*), min(created_at), max(created_at) FROM $TABLE WHERE created_at < '$CUTOFF'"
```

删除（事务内计数）：

```sql
BEGIN;
SELECT count(*)
FROM log.sys_audit
WHERE created_at < '2026-01-01';
DELETE
FROM log.sys_audit
WHERE created_at < '2026-01-01';
COMMIT;
```

删除后不可恢复。

### 本地存储布局

| 目录                            | 布局                                                | 说明                  |
|---------------------------------|-----------------------------------------------------|-----------------------|
| `【存储根目录】/jobs-trace`     | `{pipelineId}/{jobIid}-{attempt}.log`               | 每次 attempt 一个文件 |
| `【存储根目录】/jobs-artifacts` | 路径记录在数据库 `workflow.job_artifact.store_path` | 定位用查询            |
| `【存储根目录】/avatars`        | 按账号 id 与派生尺寸                                | 源图与派生图          |

**定位某个作业的产物**

```sql
SELECT store_path, file_name
FROM workflow.job_artifact
WHERE job_id = 12345;
```

**定位某个流水线的日志占用**

```bash
ROOT='【存储根目录】'
PIPELINE_ID='【流水线ID】'
du -sh "$ROOT/jobs-trace/$PIPELINE_ID"
```

删除见 [runbook 的磁盘与存储](runbook.md#磁盘与存储)：手工删文件不会同步读模型，控制台仍显示条目、下载返回 404。
