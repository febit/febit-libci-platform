---
name: 可观测
description: 可观测：日志、指标、请求标识、中间件、重点状态码与告警。
---

# 可观测

[← 返回运维索引](README.md)

## 日志

console / workflow / integration 各单元写本地文件，按级别分三档：

| 文件                     | 内容        |
|--------------------------|-------------|
| `【日志目录】/all.log`   | 全部级别    |
| `【日志目录】/warn.log`  | warn 及以上 |
| `【日志目录】/error.log` | error       |

目录由 `logging.file.path` 配置。

- 格式：由 `logging.structured.format.file` 或 `LOG_STRUCTURED_FORMAT_FILE` 指定，线上值以部署配置为准；采集端按对应格式解析，
  ECS 下 `ecs.service.name` 标服务名。
- 关联靠 MDC 键 `requestId`，用 `X-Request-ID` 串起同一请求 / 作业
  - ECS 输出：JSON 字段
  - 文本输出：呈现形式由 `febit-boot` 的 logback defaults 决定，关联字段由 `LOG_CORRELATION_PATTERN` 定义
  - `traceId` / `spanId`：预留占位，未接分布式追踪，恒为空
- 日志前缀标模块，前缀字典见 [reference 的日志](reference.md#日志)
- 轮转与保留
  - 参数由 `logging.logback.rollingpolicy.*` 或等价的 febit `LOG_*` 变量控制；模块 baseline 见对应模块 `src/main/resources`
  - 落盘目录 `logging.file.path`
  - 模块 baseline 的 `total-size-cap` 为 0，表示无总量上限
  - 采集端（filebeat / vector）的保留期由部署配置决定

### 重点日志

| 日志                                                 | 说明                                                 | 关联                                              |
|------------------------------------------------------|------------------------------------------------------|---------------------------------------------------|
| `[Auth] Login failed username=… reason=…`            | 登录失败，`reason` 见[登录失败原因](#登录失败原因)   | [登录渗透监控](runbook.md#登录渗透监控)           |
| `[Auth] Second factor rejected accountId=… reason=…` | 二次验证被拒，`reason` 为 `not_allowed` / `bad_code` | [登录渗透监控](runbook.md#登录渗透监控)           |
| `[Etcd] Heartbeat …`                                 | 心跳租约创建 / 冲突 / 撤销                           | [依赖不可用](runbook.md#依赖不可用)               |
| `[Guard] … stuck …`、`[Guard] Armed: …`              | 卡住纠正、延迟消息武装                               | [流水线停在某状态](runbook.md#流水线停在某状态)   |
| `[Persist] …`、`[CDC] Failed to …`                   | 读模型落库、CDC 解码失败                             | [流水线停在某状态](runbook.md#流水线停在某状态)   |
| `[JobReq] …`、`[Dispatch] …`、`[Queue] …`            | 作业领取、下发、入队                                 | [Runner 拿不到作业](runbook.md#runner-拿不到作业) |
| `[Webhook] delivery rejected …`                      | 入站推送被拒                                         | [入站大量拒绝](runbook.md#入站大量拒绝)           |
| `[Trace] Failed to …`                                | 作业日志切片读写失败                                 | [磁盘与存储](runbook.md#磁盘与存储)               |

## 指标

指标端点 `/actuator/prometheus` 在独立管理端口，由 `management.server.port` 配置，与应用端口分离。
存活 / 就绪探针同时暴露在应用端口 `/livez`、`/readyz` 与管理端口的 `/actuator/health/liveness`、
`/actuator/health/readiness`。

命名规则：

- 点号、连字符 → 下划线
- counter → 追加 `_total`；基础名已含 `_total` 时不重复追加
  - `auth.login.failed` → `auth_login_failed_total`
  - `guard.cleanup.scan.total` → `guard_cleanup_scan_total`
  - `webhook.event.log.write-failed` → `webhook_event_log_write_failed_total`
- gauge → 不加后缀
- timer → `_seconds_count` / `_sum` / `_max`；`_bucket` 需另配分布直方图
- 每条指标带 `application` 标签区分单元

### 框架指标

- JVM：堆、线程、GC
- HTTP 服务端：`http_server_requests_seconds_*`，按状态码请求数与耗时
- 来源：Spring Boot 自动配置，指标名见 `/actuator/prometheus`

### 业务指标

| 指标                                             | 类型    | 说明                                |
|:-------------------------------------------------|:--------|:------------------------------------|
| `lifecycle_pipeline_created_total`               | counter | 流水线创建                          |
| `lifecycle_pipeline_started_total`               | counter | 流水线启动                          |
| `lifecycle_pipeline_success_total`               | counter | 流水线成功                          |
| `lifecycle_pipeline_failed_total`                | counter | 流水线失败                          |
| `lifecycle_pipeline_canceled_total`              | counter | 流水线取消                          |
| `lifecycle_pipeline_init_failed_total`           | counter | 触发后初始化失败                    |
| `lifecycle_pipeline_time_seconds_count{outcome}` | timer   | 流水线总耗时按终态                  |
| `lifecycle_stage_activated_total`                | counter | 阶段激活                            |
| `lifecycle_stage_completed_total`                | counter | 阶段完成                            |
| `lifecycle_stage_skipped_total`                  | counter | 阶段跳过                            |
| `lifecycle_job_dispatched_total`                 | counter | 作业下发                            |
| `lifecycle_job_claimed_total`                    | counter | 作业领取                            |
| `lifecycle_job_success_total`                    | counter | 作业成功                            |
| `lifecycle_job_failed_total`                     | counter | 作业失败                            |
| `lifecycle_job_retry_auto_total`                 | counter | 自动重试                            |
| `lifecycle_job_retry_exhausted_total`            | counter | 重试耗尽                            |
| `lifecycle_job_queue_time_seconds_count`         | timer   | 作业排队等待                        |
| `lifecycle_job_execution_time_seconds_count`     | timer   | 作业执行耗时                        |
| `guard_reconcile_fail_total`                     | counter | 对账失败                            |
| `guard_reconcile_skip_total`                     | counter | 对账跳过                            |
| `guard_cleanup_scan_total`                       | counter | 清理扫描                            |
| `guard_cleanup_success_total`                    | counter | 清理成功                            |
| `guard_cleanup_error_total`                      | counter | 清理错误                            |
| `guard_cleanup_delete_fail_total`                | counter | 清理删除失败                        |
| `guard_cleanup_duration_seconds_count`           | timer   | 清理周期耗时                        |
| `guard_delay_armed_total`                        | counter | 延迟消息武装                        |
| `guard_delay_fired_total`                        | counter | 延迟消息触发                        |
| `guard_delay_deadlettered_total`                 | counter | 延迟消息死信                        |
| `guard_delay_error_total`                        | counter | 延迟消息错误                        |
| `guard_holdouts_total_keys`                      | gauge   | 备份区键数                          |
| `webhook_event_finished_total{status}`           | counter | 入站推送判决                        |
| `webhook_event_rejected_total{status}`           | counter | 入站推送拒绝                        |
| `webhook_event_log_write_failed_total{decision}` | counter | 投递记录落库失败（`decision` 标签） |
| `auth_login_failed_total{reason}`                | counter | 登录失败                            |
| `issued_credential_usage_recorded_total`         | counter | 令牌用量写入                        |
| `issued_credential_usage_dropped_total`          | counter | 令牌用量丢弃                        |
| `issued_credential_usage_flush_failed_total`     | counter | 令牌用量写入失败                    |

每组指标的「正常表现 / 异常指向」见 [reference 的指标](reference.md#指标)。

## 请求标识

头名 `X-Request-ID`，贯穿一次请求、其触发的作业、以及作业背后的异步消息。

| 项       | 值                                             |
|----------|------------------------------------------------|
| 配置项   | `app.request-id.trusted-path-prefixes`（列表） |
| 校验格式 | `[A-Za-z0-9][A-Za-z0-9._-]{0,63}`，非法即替换  |
| 生成     | 时间序 UUID（`timeBasedEpochRandomGenerator`） |
| 日志字段 | MDC 键 `requestId`                             |
|----------|------------------------------------------------|

**流转**

网关 rewrite `X-Request-ID` 为 nginx `$request_id` 并透传（`proxy_set_header X-Request-ID $request_id`）；应用只在 `trusted-path-prefixes` 内信任 inbound 头，其余服务端生成；RabbitMQ 消费者从消息头取 id 继续放进 MDC。

**配置**

- `trusted-path-prefixes`：网关 rewrite 的路径前缀；未 rewrite 时留空，应用自生成
- 取值链见 [security 的传输与入站](security.md#传输与入站)

网关 `request_id`、应用日志 `requestId` 与审计记录可按时间窗关联；见 [登录渗透监控](runbook.md#登录渗透监控)。

## 中间件

| 中间件         | 观测命令 / 指标                                                                                     |
|----------------|-----------------------------------------------------------------------------------------------------|
| etcd           | `etcdctl endpoint health`；watch 连接数、leader 变更；应用侧 `[Etcd]` / `[Guard]` 日志 + guard 指标 |
| PostgreSQL     | HikariCP 连接池指标、慢查询、锁等待、`pg_stat_activity`                                             |
| RabbitMQ       | `rabbitmqctl list_queues name messages_ready messages_unacknowledged consumers`；死信队列           |
| Redis / Valkey | 命中率、内存；权限缓存与令牌用量统计                                                                |
| 外部 Git 服务  | 出站调用失败（`[Gitea]` 日志）                                                                      |

系统信息页的中间件连通性：探测耗时超过阈值记 `DEGRADED`，日志为 `[System] Middleware probe degraded`；异常或中断记 `UNREACHABLE`，日志为 `[System] … probe unreachable`。两者只影响系统信息页与日志，不改变 `/readyz`。

### 开通前置

中间件自身指标依赖以下前置项：

| 中间件         | 要开什么                                | 用途                   |
|----------------|-----------------------------------------|------------------------|
| RabbitMQ       | `rabbitmq_management` 插件              | 队列深度、速率、连接数 |
| etcd           | `--listen-metrics-urls` 暴露 `/metrics` | 集群健康、raft、存储   |
| PostgreSQL     | `pg_stat_statements` 扩展               | 慢查询定位             |
| Redis / Valkey | `INFO` / 导出器                         | 命中率、内存           |

挂了的影响与恢复见 [stability 的依赖](stability.md#依赖)；队列积压处置见 [runbook 的队列积压](runbook.md#队列积压)。

## 重点路径与状态码

| 路径                                                     | 方法 | 重点盯的状态码                   |
|----------------------------------------------------------|------|----------------------------------|
| `/api/v1/auth/login`                                     | POST | 401（失败持续）、429（限流突增） |
| `/api/v1/auth/login/mfa`                                 | POST | 401（反复试码）                  |
| `/api/v1/integ/webhooks/gitea`                           | POST | 拒绝（见下方 status 取值）       |
| `/api/v4/jobs/request`                                   | POST | 4xx / 5xx 升高                   |
| `/api/v4/jobs/{id}/trace`、`/api/v4/jobs/{id}/artifacts` | 上传 | 4xx / 5xx 升高                   |
| `/api/v1/jobs/{jobId}/attempts/{attempt}/trace/sse`      | GET  | 掉线 / 超时                      |
| 全部                                                     | —    | 5xx 比例显著高于基线             |

- 运维跨项目日志流：`/api/v1/admin/jobs/{jobId}/attempts/{attempt}/trace/sse`，同样盯掉线 / 超时
- 网关侧 401 / 429：网关访问日志
- 平台侧登录失败：`[Auth]` 日志与 `auth_login_failed_total`

### 登录失败原因

`auth_login_failed_total{reason}` 的 `reason`：

| reason                | 含义         |
|-----------------------|--------------|
| `not_found`           | 账号不存在   |
| `password_not_set`    | 未设置密码   |
| `bad_password`        | 密码错误     |
| `bot_login_forbidden` | Bot 禁止登录 |
| `mfa_invalid`         | 二次验证失败 |

### 入站拒绝状态

`webhook_event_rejected_total{status}` 的 `status`：

| status           | 含义     |
|------------------|----------|
| `token-stale`    | 令牌过期 |
| `bound-mismatch` | 绑定不符 |
| `invalid`        | 载荷非法 |
| `failed`         | 投递失败 |

## 告警

| 信号           | 数据来源                                  | 判据           |
|----------------|-------------------------------------------|----------------|
| 登录 401 速率  | 网关日志 + `auth_login_failed_total`      | 持续高于基线   |
| 登录 429 速率  | 网关                                      | 突增           |
| 入站 4xx 速率  | 网关日志 + `webhook_event_rejected_total` | 非零持续增长   |
| 5xx 比例       | 网关                                      | 显著高于基线   |
| upstream P95   | 网关                                      | 高于基线       |
| 网关连接数     | 网关                                      | 接近上限       |
| 限流命中来源数 | 网关                                      | 单 IP 持续命中 |
| 证书到期       | 网关                                      | 临近到期       |

登录渗透的判定特征与告警 PromQL 见 [runbook 的登录渗透监控](runbook.md#登录渗透监控)；常态 429 接近 0。
