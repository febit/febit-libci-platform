---
name: 故障排查 Runbook
description: 故障排查：故障处置、日常处置、维护任务。
---

# 故障排查 Runbook

[← 返回运维索引](README.md)

## 故障处置

### 流水线停在某状态

状态停滞的观测项：各单元就绪与 etcd 可用性；状态库变更投递组件的队列深度与消费者；守护纠错指标的纠正数。以上正常但状态不动时对应[队列积压](#队列积压)。

### Runner 拿不到作业

调度观测项：入队、冷却、卡住数量（领取冷却由 `app.biz.job-fetch.*` 控制，卡住判定用 `stats-stuck-after`）；Runner 心跳在线态、启用状态、锁定约束、标签、可见范围（心跳租约 TTL 由 `app.lifecycle.heartbeat.runner.ttl` 控制，孤儿宽限见 `app.lifecycle.orphan.grace`）；作业可调度状态。仍不下发时对应调度侧指标与 Runner 日志。

### 三方推送不触发

入站观测项：拒绝计数与拒绝日志按状态分布；令牌代际与 Git 侧一致性；订阅状态；载荷仓库与绑定一致性。

### 控制台不刷新

实时刷新依赖状态库变更投递组件；订阅是实例级的，客户端重连到其他实例后需重新订阅；单实例故障后客户端自动重连。

### 启动失败且提到迁移

启动失败与迁移相关时，对应 workflow 启动与迁移状态、当前镜像版本与数据库结构匹配情况；不匹配时部署匹配版本，见 [playbook 的数据库结构变更](playbook.md#数据库结构变更)。

### 依赖不可用

| 依赖     | 命令                         | 观察项           |
|----------|------------------------------|------------------|
| 数据库   | `pg_isready -d "$DSN"`       | 连接池与慢查询   |
| etcd     | `etcdctl endpoint health`    | 状态收敛         |
| RabbitMQ | `rabbitmqctl status`         | 队列声明与消费者 |
| 缓存     | `redis-cli -h 【主机】 ping` | 权限缓存命中     |

### 入站大量拒绝

拒绝状态与成因：令牌过期对应 Git 侧配置同步；绑定不符对应 webhook 被复制到其他仓库；载荷非法对应对端版本或事件格式变化。持续拒绝且来源异常时对应入口限流配置，见 [playbook 的接口分级与限额评估](playbook.md#接口分级与限额评估)。

### 审计里的来源地址不对

来源地址由两个条件决定：`app.http.client-ip.trusted-proxies` 包含网关网段；网关写出的头与应用读取的头一致。见 [playbook 的来源地址](playbook.md#来源地址)。

### 登录或权限异常

1. 无法登录：账号状态、MFA 配置、令牌签名配置轮换状态。
2. 已移除成员仍能操作：权限缓存在副本间有数分钟延迟，随缓存过期或实例重启收敛。
3. 登录失败量异常升高：入口限流配置见 [playbook 的接口分级与限额评估](playbook.md#接口分级与限额评估)。

### 作业执行失败

失败作业的日志切片端点：`GET /api/v1/jobs/{jobId}/attempts/{attempt}/trace`（分页 / 游标）与实时流 `/api/v1/jobs/{jobId}/attempts/{attempt}/trace/sse`，控制台作业详情页同源。判因维度：脚本退出码、依赖缺失、Runner 环境、超时；重试动作见 [取消与重跑](#取消与重跑)。

### 性能劣化

- 慢接口：网关 `upstream_response_time` 与 HTTP 服务端指标（按状态码耗时）。
- 慢查询：`pg_stat_statements`（见 [observability 的开通前置](observability.md#开通前置)）。
- 内存 / GC：`jvm_memory_used_bytes`、`jvm_gc_pause_seconds`、`jvm_threads_live_threads`（Micrometer 自动配置，指标名见 `/actuator/prometheus`）。

### 数据一致性

- etcd：状态真相
- PostgreSQL：读模型
- 不一致时以 etcd 为准，由守护对账收敛

观测项：`guard_reconcile_fail_total` 与 `guard_delay_*`；`[Guard]` 日志记录被纠正 / 标记的 pipe / job。无法收敛时见 [恢复](#恢复)。

### 作业日志与产物异常

- 日志截断 / 缺失对应 `[Trace]` 日志与 `【存储根目录】/jobs-trace`。
- 产物缺失 / 下载 404 对应 `workflow.job_artifact.store_path` 与存储目录；磁盘与存储见 [磁盘与存储](#磁盘与存储)。
- 写入边界：Runner 分片间隔与服务端更新间隔决定日志可见延迟；PATCH 的相同前缀重放按字节相等判定，超出 `app.biz.jobs-trace.max-bytes` 返回 `RUNNER_TRACE_TOO_LARGE` (413)；CRC32 校验在终态回报，不一致返回 `RUNNER_TRACE_CHECKSUM_MISMATCH` (412)。

## 日常处置

### 取消与重跑

| 操作     | 端点                                                          | 适用                                                                                                                | 结果                                           | 额外权限                       |
|----------|---------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------|------------------------------------------------|--------------------------------|
| 取消     | `POST /api/v1/pipelines/{id}/cancel`                          | 状态库仍有人推进                                                                                                    | 各阶段进入取消流程，作业收到取消信号           | `project:this:pipeline:manage` |
| 取消孤儿 | `POST /api/v1/pipelines/{id}/cancel-orphan`                   | `/running/pipelines/{id}` 状态已不存在、未完成作业无存活心跳、宽限期已过、etcd 可读；状态仍在会被拒并要求用普通取消 | 不走状态库推进，直接把读模型写成 CANCELED 终态 | `project:this:pipeline:manage` |
| 重跑     | `POST /api/v1/pipelines/{id}/rerun`                           | 需要重新执行                                                                                                        | 新建一条流水线，旧记录保留                     | `project:this:pipeline:manage` |
| 取消作业 | `POST /api/v1/jobs/{jobId}/attempts/{attempt}/cancel`         | 只停某个作业                                                                                                        | 该 attempt 进入取消                            | `project:this:job:control`     |
| 重试作业 | `POST /api/v1/jobs/{jobId}/attempts/{attempt}/retry`          | 只重跑某个作业                                                                                                      | 新建 attempt，旧 attempt 保留                  | `project:this:job:control`     |
| 人工放行 | `POST /api/v1/jobs/{jobId}/attempts/{attempt}/manual/confirm` | 作业处于人工等待                                                                                                    | 继续执行                                       | `project:this:job:control`     |
| 人工拒绝 | `POST /api/v1/jobs/{jobId}/attempts/{attempt}/manual/reject`  | 作业处于人工等待                                                                                                    | 终止并记失败                                   | `project:this:job:control`     |

全部端点要求 `libci:any:basic`。权限码见 [reference 的运维端点](reference.md#运维端点)。

验收事实：流水线列表状态为终态；作业无 RUNNING；守护纠错的纠正计数不再增长。

取消后仍显示运行对应状态库没有推进者，改用取消孤儿；两者都无效时对应 [流水线停在某状态](#流水线停在某状态)。

### 清理备份区

- etcd：`/running/**` 转存到 `/holdouts/**`，并删除 running 键
- PostgreSQL：读模型不删，清理前按状态修补
- 备份区：状态真相的追溯副本，删掉即永久丢失

| 操作     | 端点                                               | 说明                                              |
|----------|----------------------------------------------------|---------------------------------------------------|
| 分页查看 | `GET /api/v1/workflow/holdouts`                    | 按流水线 id 升序                                  |
| 计数     | `GET /api/v1/workflow/holdouts/count`              | 用于容量巡检                                      |
| 删除     | `DELETE /api/v1/workflow/holdouts/{pipelineId}`    | 不可恢复                                          |
| 同步     | `POST /api/v1/workflow/holdouts/{pipelineId}/sync` | 要求 DB 行已存在，按备份 patch 读模型后删除备份键 |

- 控制台管理员页：分页 / 删除 / 同步，走 `/api/v1/admin/holdout-pipelines`
  - 权限：`@Permissions.Admin` 或 `@Permissions.Maintenance`
  - 无需服务令牌
- workflow 端点：服务间调用，`libci:any:internal`
  - 供脚本在 workflow 网段内用服务令牌调用

**删除边界**：删除不可恢复；`sync` 后备份键同样移除。

状态判据：`count` 下降；`sync` 成功也会让 `count` 下降。

`sync` 返回 `RECONCILE_DB_STATE_NOT_FOUND` 说明读模型行已丢失，属严重数据缺失，无法从备份恢复，需靠数据库备份（[备份](#备份)）重建。

### 账号与凭据端点

| 用途                | 端点                                                                                                 |
|---------------------|------------------------------------------------------------------------------------------------------|
| 重置密码            | `POST /api/v1/admin/accounts/{id}/password/reset`                                                    |
| 重置 MFA            | `POST /api/v1/admin/accounts/{id}/mfa/reset`                                                         |
| 启用                | `POST /api/v1/admin/accounts/{id}/enable`                                                            |
| 阻断                | `POST /api/v1/admin/accounts/{id}/block`                                                             |
| 停用                | `POST /api/v1/admin/accounts/{id}/deactivate`                                                        |
| 删除                | `DELETE /api/v1/admin/accounts/{id}` 或 `DELETE /api/v1/admin/accounts?ids=`                         |
| 到期凭据 / 吊销凭据 | `GET /api/v1/admin/issued-credentials/expiring`、`POST /api/v1/admin/issued-credentials/{id}/revoke` |

语义见 [security 的身份与令牌](security.md#身份与令牌)。

### 队列积压

| 队列类别                                                 | 积压后的现象                                         |
|----------------------------------------------------------|------------------------------------------------------|
| 状态库变更事件（持久化 / 指标 / 生命周期 / 守护 / 活动） | 读模型不更新、状态不推进、实时推送停止、守护纠错停摆 |
| 延迟消息                                                 | 定时触发的作业不启动、取消后状态不收尾               |

**排查**

```bash
rabbitmqctl list_queues name messages_ready messages_unacknowledged consumers
```

三列分别对应：堆积未投递、已投递未确认、消费者数量。

| 状态                                          | 含义                             |
|-----------------------------------------------|----------------------------------|
| `consumers = 0`                               | 消费者进程未启动或异常退出       |
| `consumers > 0` 且 `unacknowledged` 增长      | 消息已投递未确认，处理侧存在阻塞 |
| `messages_ready` 增长而 `unacknowledged` 正常 | 消费能力低于入队速率             |

### Runner 维护

| 目的                 | 操作                                                                                                              | 影响                                                 |
|----------------------|-------------------------------------------------------------------------------------------------------------------|------------------------------------------------------|
| 临时停用             | 关闭启用开关（`enabled=false`，`paused` 为派生展示）                                                              | 不再被调度选中，当前作业继续跑完                     |
| 锁定到注册范围不外借 | 置 `locked`（作用域约束，非状态）                                                                                 | 仍心跳、仍认领本范围作业，不外借给其他项目 / 组      |
| 换令牌               | `POST /api/v1/git-repos/{repoId}/runners/{id}/token/rotate` 或 Runner 自助更换                                    | 轮换即撤销旧凭证并主动失效校验缓存                   |
| 注销                 | `DELETE /api/v1/git-repos/{repoId}/runners/{id}`；仓库批量用 `POST /api/v1/git-repos/{repoId}/runners/deregister` | 凭据撤销、写入 `deregisteredAt`，历史作业仍引用其 id |

注销不终止在跑作业；作业持续到心跳租约或守护兜底判定。

### 磁盘与存储

| 目录                            | 内容             | 删除后果                     |
|---------------------------------|------------------|------------------------------|
| `【存储根目录】/jobs-trace`     | 作业日志切片     | 控制台日志为空，无法再查看   |
| `【存储根目录】/jobs-artifacts` | 作业产物         | 产物下载 404，读模型记录仍在 |
| `【存储根目录】/avatars`        | 头像源图与派生图 | 头像不显示                   |

作业日志的单片上限与单 attempt 总量上限由 runner-coordinator 运行配置决定（`app.biz.jobs-trace.max-bytes` 控制总量）；超限返回 `413`，属于写入上限而非保留期。
网关 `client_max_body_size` 低于服务端总量上限时，请求在网关被截断。

**定位**

```bash
du -sh 【存储根目录】/*
du -sh 【存储根目录】/jobs-artifacts/* | sort -h | tail -20
```

产物目录按作业 id 分层，`tail` 出来的大目录对应作业，可在控制台按 id 核对后再删。

**删除边界**

- 手工删除不会同步读模型：控制台仍显示产物条目，点击下载返回 404。
- 日志切片与产物不随读模型删除。

## 维护任务

### 巡检

```bash
#!/bin/sh
set -eu

# $MGMT_PORT 取目标实例的 management.server.port
echo "== 就绪 =="
curl -fsS http://$HOST:$MGMT_PORT/actuator/health/readiness

echo "== 入站拒绝 / 登录失败 =="
curl -s http://$HOST:$MGMT_PORT/actuator/prometheus | grep -E 'webhook_event_rejected|auth_login_failed' || true

echo "== etcd =="
etcdctl --endpoints=$ETCD endpoint health

echo "== 队列积压 =="
rabbitmqctl list_queues name messages_ready messages_unacknowledged

echo "== 数据库连接 =="
psql "$DSN" -c "select count(*) from pg_stat_activity"

echo "== 存储余量 =="
df -h 【存储根目录】
```

巡检项：

- 就绪状态
- 入站拒绝按状态分布
- 登录失败按原因分布
- 队列积压
- 数据库连接数
- 存储余量

阈值与通知路由见 [observability 的告警](observability.md#告警)。

### 备份

| 对象           | 命令                                                                       | 周期             |
|----------------|----------------------------------------------------------------------------|------------------|
| etcd           | `etcdctl snapshot save 【路径】`                                           | `【部署方填写】` |
| 数据库         | `pg_dump -Fc "$DSN" -f 【路径】`                                           | `【部署方填写】` |
| 本地存储根目录 | `rsync` 或存储快照                                                         | `【部署方填写】` |
| 加密与签名密钥 | 随密钥托管系统，见 [security 的密钥备份与托管](security.md#密钥备份与托管) | 【部署方填写】   |
| 消息在途数据   | 依赖队列持久化与对账，不单独备份                                           | —                |

```bash
TS=$(date +%F)
etcdctl --endpoints=$ETCD snapshot save /backup/etcd-$TS.db
pg_dump -Fc "$DSN" -f /backup/pg-$TS.dump
rsync -a 【存储根目录】/ /backup/storage-$TS/
```

备份判据：备份文件非空；etcd 快照可 `snapshot status` 读出。

### 恢复

顺序：etcd → 数据库 → 本地存储 → 中间件 → workflow → console → integration。

```bash
etcdctl snapshot restore 【快照】 --data-dir 【新数据目录】
pg_restore -d "$DSN" 【备份】
```

验收事实：就绪通过；流水线列表可读；新流水线可执行；守护纠错指标无大量纠正。

数据库恢复后与 etcd 状态不一致时，以 etcd 为准等待对账。

### 登录渗透监控

**数据来源**

| 来源         | 内容                                                                                                    | 用途             |
|--------------|---------------------------------------------------------------------------------------------------------|------------------|
| 网关访问日志 | 401 / 429、来源地址、UA、路径、耗时                                                                     | 流量形态         |
| 网关指标     | 按状态码的请求速率                                                                                      | 告警             |
| 安全设备     | 暴力破解、撞库、扫描器告警                                                                              | 阻断             |
| 应用日志     | `[Auth] Login failed username=… reason=…`、`[Auth] Second factor rejected`                              | 被撞的账号与原因 |
| 应用指标     | `auth_login_failed_total{reason}`，原因见 [observability 的登录失败原因](observability.md#登录失败原因) | 告警             |

**判定特征**

| 特征         | 数据来源                                              |
|--------------|-------------------------------------------------------|
| 单来源多账号 | 网关日志的来源地址与账号字段                          |
| 单账号多来源 | 应用日志的账号与来源字段                              |
| 撞库节奏     | 应用日志的用户名序列                                  |
| 先败后成     | 应用日志 + 审计的成功登录记录（受部署侧保留窗口限制） |
| 限流命中     | 网关 429 指标                                         |
| 非浏览器特征 | 网关日志的 UA 与路径                                  |


**告警规则**

```promql
sum(rate(auth_login_failed_total[5m])) > 0.5
sum by (reason) (increase(auth_login_failed_total[15m])) > 50
```

网关入口指标：`http_server_requests_seconds_count`：

```promql
sum(rate(http_server_requests_seconds_count{status="401"}[5m])) > 1
sum(rate(http_server_requests_seconds_count{status="429"}[5m])) > 0.1
```

**取证字段**

| 来源     | 字段                                     |
|----------|------------------------------------------|
| 网关     | `request_id`、来源地址、UA、状态码、时间 |
| 应用日志 | `username`、`reason`                     |
| 审计     | 成功登录的来源与时间                     |

关联字段：`request_id`、时间窗。

