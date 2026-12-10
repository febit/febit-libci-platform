---
name: 发布与变更 Playbook
description: 发布与变更：部署拓扑、首次部署、部署配置、升级回滚、扩缩容、数据库迁移。
---

# 发布与变更 Playbook

[← 返回运维索引](README.md)

## 上线与变更

### 部署拓扑

中间件（PostgreSQL、etcd、RabbitMQ、Redis）→ workflow-api → console-api / integration-api → console-ui →
gateway。端口与实例数由部署环境配置；`502` 对应被依赖方未就绪。

- 共享卷：trace、产物、头像、日志目录
- 挂载范围：所有 api 副本
- 不共享：各副本内容不一致

共享中间件隔离由部署配置决定：Redis DB 与 JetCache 广播频道、etcd 命名空间、RabbitMQ vhost 各自独立。多个环境共用同一 Redis 实例或同一 etcd / RabbitMQ 命名空间时，缓存失效广播与键空间会互相可见；配置键见 [reference 的运行时参数](reference.md#运行时参数)。

`graceful` 停机，宽限期高于应用侧阶段超时，见[优雅停机](#优雅停机)。

Actuator 端点监听独立管理端口，由 `management.server.port` 配置，与应用端口分离，暴露 `health,info,prometheus`。
探针见[健康探针](#健康探针)。端点无权限注解。

### 健康探针

| 探针 | 应用端口端点 | 管理端口端点                 | 探测什么               | 编排用法             |
|------|--------------|------------------------------|------------------------|----------------------|
| 存活 | `/livez`     | `/actuator/health/liveness`  | 应用存活状态，不含依赖 | 失败即重启容器       |
| 就绪 | `/readyz`    | `/actuator/health/readiness` | 应用就绪状态，不含依赖 | 失败摘除流量，不重启 |

`healthcheck.sh` 探应用端口 `SERVER_PORT` 上的 `/readyz`；管理端口端点保留供直调。

### 优雅停机

`server.shutdown=graceful`；宽限期低于应用侧阶段超时会导致进程被强杀。

### 首次部署

新环境首次上线条件：中间件就绪；网关按[必填项](#必填项)配完；数据库与 etcd 可写。

启动顺序：中间件（PostgreSQL、RabbitMQ 独立 vhost、etcd、缓存、状态库变更投递组件）→ workflow-api（迁移完成、日志无失败）→ console-api → integration-api → console-ui。

就绪判据：各实例管理端口 `management.server.port` 上的 `/actuator/health/readiness` 返回成功。

```bash
curl -fsS http://$WORKFLOW_HOST:$WORKFLOW_MGMT_PORT/actuator/health/readiness
curl -fsS http://$CONSOLE_HOST:$CONSOLE_MGMT_PORT/actuator/health/readiness
curl -fsS http://$INTEGRATION_HOST:$INTEGRATION_MGMT_PORT/actuator/health/readiness
```

console 或 integration 启动失败且日志提到迁移校验时，对应 workflow 迁移未完成或失败，见 [runbook 的启动失败且提到迁移](runbook.md#启动失败且提到迁移)。

### 版本升级

升级条件：当前版本健康且已备份（[runbook 的备份](runbook.md#备份)）。

发布顺序：workflow-api（迁移与就绪）→ console-api（逐实例替换，逐实例就绪）→ integration-api → console-ui。

验收事实：各单元就绪通过；登录成功；流水线跑通；一轮投递拒绝计数无异常增长。

workflow 迁移失败时后续单元不启动（见 [runbook 的启动失败且提到迁移](runbook.md#启动失败且提到迁移)）；已升级单元就绪持续不通过时回退该单元（见[回滚](#回滚)）。

### 回滚

适用条件：升级后功能异常且不需改数据库结构；目标版本的迁移版本号不高于当前库结构，结构不兼容时旧版本拒绝启动。

回滚顺序为[版本升级](#版本升级)的反序；workflow 最后回滚。

验收事实：就绪通过；迁移校验通过；核心流程可用。

旧版本因迁移校验拒绝启动对应结构不兼容；此时恢复新版本并前向修复。

### 扩缩容

容量不足或缩容时按单元可扩性调整；副本数变化后新实例就绪，各实例在 `/actuator/prometheus` 有上报，调度侧入队与领取数量正常。

| 单元            | 多副本 | 可扩条件                                                                         |
|-----------------|--------|----------------------------------------------------------------------------------|
| console-api     | 可以   | 共享存储已挂载；撤权在副本间有数分钟延迟；实时推送为实例级，客户端重连后重新订阅 |
| workflow-api    | 可以   | 清理由状态库全局锁互斥                                                           |
| integration-api | 谨慎   | 调度队列在进程内，重启清空并对账重建；多副本各自调度，重复下发由状态库收敛       |
| console-ui      | 可以   | 无状态                                                                           |

integration 多副本时调度队列在进程内，重复下发由状态库收敛；单副本可消除重复下发。

### 数据库结构变更

结构变更场景：加表、加列、改约束、初始化字典数据。变更条件：已备份（[runbook 的备份](runbook.md#备份)）；当前结构版本可查询；滚动升级期间新旧实例并存且旧版本保持读写。当前结构版本查询：`select max(version) from flyway_schema_history where success`。

迁移脚本位于镜像 `/app/db/migration`，`spring.flyway.locations` 指向该路径；未配置时从 classpath 查找，启动时报找不到迁移脚本。

```yaml
spring.flyway.locations:
  - filesystem:/app/db/migration
```

workflow-api 以 `app.flyway.mode=migrate` 启动并执行迁移；console-api 与 integration-api 以 `app.flyway.mode=validate` 启动，结构不符时拒绝启动。脚本命名 `V【日期】_【时分】__【描述】.sql`，版本号单调递增。

```bash
psql "$DSN" -c "select version, description, success from flyway_schema_history order by installed_rank desc limit 3"
```

最新一条 `success = true` 且各单元就绪通过为结构变更完成判据。

| 现象               | 原因                                     | 结果                                     |
|--------------------|------------------------------------------|------------------------------------------|
| 校验和不匹配       | 已发布脚本被改过                         | 校验和固定；repair 不改变脚本内容        |
| 迁移中途失败       | 脚本错误或依赖缺失                       | 单事务脚本整体回滚；已部分提交按日志收敛 |
| 版本顺序冲突       | 同一版本号被并行使用                     | 历史顺序不变                             |
| 服务启动报结构不符 | console / integration 先于 workflow 升级 | workflow 未完成迁移                      |

边界：

- `flyway_schema_history` 由 Flyway 维护；不提供 undo。
- 加列可空或带默认值；删列 / 重命名使旧实例失去依赖列；数据回填不在迁移脚本中执行。
- 执行者只有 workflow；空库直接 migrate，已有表未纳入 Flyway 时 baseline 到实际结构版本。

### 版本兼容与发布顺序

滚动升级期间新旧实例同时在线；结构变更的兼容边界由下表记录。

| 应用版本       | 迁移最新版本   | Runner 协议 | UI 构建        | 备注 |
|----------------|----------------|-------------|----------------|------|
| 【部署方填写】 | 【部署方填写】 | v4          | 【部署方填写】 |      |

**发布顺序**：workflow（迁移）→ console → integration → UI。

**兼容规则**

- 新增列：可空或带默认值；旧实例写入条件见[数据库结构变更](#数据库结构变更)。
- 删除列与重命名：旧实例失去依赖列后不可读写。
- 接口：语义变更通过新端点承载；旧端点在一个发布周期内保留。
- Runner 协议固定 v4：平台升级不要求 Runner 同步升级，协议变更走新的兼容层。

**回滚边界**：跨结构的回滚按前向修复处理（[回滚](#回滚)）；目标版本的迁移版本号不高于当前库结构。

## 部署配置

部署配置项如下；密钥生成与轮换见 [security](security.md)。

### 配置组织

配置加载顺序为模块 baseline → profile 文件 → 环境变量，后者覆盖前者。模块 baseline 由 `spring.config.import` 导入 `libci-config/common.yml` 与各单元 `libci-*.yml`；profile 文件由 `SPRING_PROFILES_ACTIVE` 选定，经 `SPRING_CONFIG_ADDITIONAL_LOCATION` 挂载。

各单元 baseline 位于对应模块 `src/main/resources`；配置值由部署环境提供。

### 必填项

| 配置                                         | 填错的表现                                                                                                |
|----------------------------------------------|-----------------------------------------------------------------------------------------------------------|
| 数据库连接                                   | 启动失败或迁移校验不通过                                                                                  |
| Flyway 脚本位置（`filesystem:db/migration`） | 启动报找不到迁移脚本；见[数据库结构变更](#数据库结构变更)                                                 |
| RabbitMQ 连接与 vhost                        | 队列声明失败，或消息不消费                                                                                |
| etcd 端点与命名空间                          | 流水线不推进                                                                                              |
| 缓存连接                                     | 权限缓存退化、令牌用量统计缺失                                                                            |
| 对外地址（站点、入站、workflow）             | 生成的回调与推送地址不可达                                                                                |
| 服务间调用令牌                               | 触发与状态回报被拒                                                                                        |
| 本地存储根目录                               | console 与 integration 共用同一存储目录；路径分离时看不到作业日志与产物                                   |
| 日志目录                                     | 非本地 profile 下只有标准输出，没有日志文件                                                               |
| 加密密钥（按用途一组）                       | 敏感列写入失败或读不出                                                                                    |
| 令牌签名配置                                 | 无法签发或所有令牌失效                                                                                    |
| 可信代理网段                                 | 留空表示不信任任何转发头；有网关时需填网关网段，否则审计来源是代理地址。配置与排障见[来源地址](#来源地址) |

### Git 服务接入

三方 Git 实例涉及以下接入参数：

| 项       | 说明                                                                                                               |
|----------|--------------------------------------------------------------------------------------------------------------------|
| 地址     | 平台与 Runner 使用内网 API 地址，用户使用浏览器 UI 地址；两者分别配置                                              |
| 访问令牌 | 仓库读写：`read:repository` / `write:repository`；实例纳管：`write:admin`。令牌明文仅在创建时返回                  |
| OAuth    | 回调路径 `/-/oauth/gitea/callback`；redirect_uri 由站点 UI 地址推导，在 Git 服务登记；client_secret 仅在创建时返回 |
| 事件订阅 | `push` / `tag_created` / `tag_removed`                                                                             |
| 入站钩子 | 钩子按 URL 匹配；指向旧入站地址的钩子会持续投递失败                                                                |

### 网关规则

体积、速率、并发、超时由网关执行。按入口分级，严宽不同；具体数值按业务量与 Runner
数量估算（见[接口分级与限额评估](#接口分级与限额评估)）。

| 入口        | 判据                                                                                                                                      |
|-------------|-------------------------------------------------------------------------------------------------------------------------------------------|
| 登录        | 最严的速率与并发；拒绝压缩体（压缩炸弹）；失败封禁与应用的计数并行                                                                        |
| 用户 API    | 常规交互超时；方法白名单；不需要长连接                                                                                                    |
| 入站事件    | 流式转发、关请求缓冲；体积不得低于应用侧内存上界；只收 `application/json`                                                                 |
| Runner 协议 | 产物上传放宽体积与超时；上传/下载关缓冲；按 Runner 数量估轮询速率                                                                         |
| 实时通道    | WebSocket 透传 `Upgrade`/`Connection`（HTTP 1.1）；SSE 走 `/api/v1/jobs/{jobId}/attempts/{attempt}/trace/sse`；两者都关响应缓冲、长读超时 |

**通用约束**（与入口无关）：

- 真实来源：只信任本层之上的 LB 段，覆盖 `X-Real-IP`，剥离外部伪造的转发头（见[来源地址](#来源地址)）。
- 请求标识：网关生成并透传 `X-Request-ID`。
- 安全头：HSTS、`X-Content-Type-Options: nosniff`、`Referrer-Policy`
- 关闭 `server_tokens`
- TLS 仅 1.2+
- 登录响应不缓存（`Cache-Control: no-store`）；二次验证同样按登录入口收紧。

### 静态资源缓存

console-ui 侧：

- `/assets/`：内容哈希文件名，设长期缓存（时长由部署方填写）
- `index.html`：`no-cache`，`expires epoch`
- `gzip_static on`

### 接口分级与限额评估

请求体读取有内存上界。分级按暴露面与调用方定。

| 入口       | 严宽             | 理由               |
|------------|------------------|--------------------|
| 公网匿名   | 最严             | 无身份，暴露面最大 |
| 登录       | 严格             | 爆破目标           |
| 用户 API   | 常规             | 有身份与常规交互   |
| Runner     | 放宽体积与超时   | 大文件、长连接     |
| 内部服务   | 禁止对外         | 仅内网可达         |
| 健康与指标 | 只开给内网与监控 | 无权限注解         |

**估算**

| 限项 | 算法                                                 |
|------|------------------------------------------------------|
| 速率 | 峰值 QPS × 2；作业轮询按 Runner 数量 ÷ 轮询间隔 × 2  |
| 体积 | 请求体 P99 × 2，取常用档位；应用侧各入口上界见下表   |
| 并发 | 在线用户 × 每用户标签数 × 每标签连接数（浏览器 4–6） |
| 超时 | `upstream_response_time` P99 × 2；长连接与上传单独设 |

**各入口上界**

| 入口     | 上限来源                                                                            |
|----------|-------------------------------------------------------------------------------------|
| console  | `spring.servlet.multipart.max-file-size` / `max-request-size`                       |
| 入站事件 | webhook API 硬编码 `MAX_PAYLOAD_BYTES`（4MB），超限返回 `WEBHOOK_PAYLOAD_TOO_LARGE` |
| 头像     | `app.biz.avatars.upload-max`                                                        |
| Runner   | `app.biz.jobs-trace.max-bytes` / `app.biz.jobs-artifacts.max-bytes`                 |

网关侧体积上限低于对应入口上界时，正常请求在网关被截断。

### 来源地址

来源地址取连接的 socket 对端；对端命中 `trusted-proxies` 时，读 `header` 指定的转发头并从右往左取第一个不在列表里的地址；全为已知代理或解析失败时回落 socket 对端。

| 层   | 配置                                      | 事实                                     |
|------|-------------------------------------------|------------------------------------------|
| 网关 | 信任来自上层负载均衡的地址段，覆盖来源头  | 剥离外部传入的转发头                     |
| 网关 | 向上游写 `X-Real-IP` 与 `X-Forwarded-For` | 下游按 `header` 读取                     |
| 应用 | `app.http.client-ip.trusted-proxies`      | 留空表示不信任任何转发头，记 socket 对端 |
| 应用 | `app.http.client-ip.header`               | 指向网关写入的转发头                     |

多跳代理的每一层网段都需在 `trusted-proxies` 中；缺失时来源停在网关地址。不同入口的负载均衡网段均需列入。

| 症状                         | 原因                                                                       | 结果                   |
|------------------------------|----------------------------------------------------------------------------|------------------------|
| 所有记录都是网关地址         | `trusted-proxies` 为空或未配                                               | 来源为 socket 对端     |
| 已配网段仍是网关             | 网关写的头与应用读的头不一致                                               | 应用读取不到可信转发头 |
| 来源是随机公网地址，可被伪造 | 网关未剥离外部转发头；或应用把不可信网段配进了列表                         | 来源取自伪造头         |
| 来源是内网地址               | 多层代理，中间层未列入                                                     | 来源停在中间代理       |
| 部分记录对、部分错           | 多入口只配了其中一个网段                                                   | 未列入入口记为代理地址 |
| IPv4 正常、IPv6 记成代理     | CIDR 只配了 v4                                                             | v6 地址命中代理        |
| Runner 与作业的记录没有来源  | 该调用不经过 HTTP 入口（无请求上下文），或入口网段未列入 `trusted-proxies` | 无请求上下文           |

### 证书与 TLS

TLS 在网关或负载均衡终止，应用只接收来自可信代理的流量。

**生成**

**自签证书（内网 / 测试）**

```bash
DOMAIN='【域名】'
openssl req -x509 -nodes -newkey rsa:2048 \
  -keyout "$DOMAIN.key" -out "$DOMAIN.crt" \
  -days 90 -subj "/CN=$DOMAIN"
```

**正式证书：私钥 + CSR，提交 CA 签发**

```bash
DOMAIN='【域名】'
openssl req -new -newkey rsa:2048 -nodes \
  -keyout "$DOMAIN.key" -out "$DOMAIN.csr" \
  -subj "/CN=$DOMAIN"
```

| 项       | 做法                                                                                                                                      |
|----------|-------------------------------------------------------------------------------------------------------------------------------------------|
| 续签     | 由网关或负载均衡工具链执行                                                                                                                |
| 重载     | 替换证书后 reload，不重启                                                                                                                 |
| 有效期   | `DOMAIN='【域名】'`；`openssl s_client -connect "$DOMAIN:443" -servername "$DOMAIN" </dev/null 2>/dev/null \| openssl x509 -noout -dates` |
| 到期告警 | 阈值【部署方填写】，见 [observability 的告警](observability.md#告警)                                                                      |
| 协议     | 仅 1.2 及以上；重载后版本不回退                                                                                                           |

**注意**

- HSTS 进入预加载列表后无法撤回。
- 证书与私钥文件属主与网关进程用户不一致时，重载后启动失败。
- 中间证书缺失表现为部分客户端握手失败。

### 监控与日志采集接入

- 指标：Prometheus 抓取每实例 `/actuator/prometheus`，按 `application` 标签区分单元。
- 日志：按级别分文件、ECS 结构化，采集端按 ECS 解析。
- 中间件指标见 [observability 的开通前置](observability.md#开通前置)。
