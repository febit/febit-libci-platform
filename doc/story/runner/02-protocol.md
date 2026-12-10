---
name: Runner 协议（GitLab Runner v4 兼容）
description: Runner 与平台之间的 GitLab Runner v4 协议契约：接入流程、端点、令牌通道、状态码、响应头与能力协商；对接官方 Runner 二进制或排查「连不上 / 拿不到作业」时读。
---

# User Story: Runner 协议（GitLab Runner v4 兼容）

> 上游权威：GitLab Runner
>
官方客户端与 [Runners API](https://docs.gitlab.com/api/runners/)、[register 文档](https://docs.gitlab.com/runner/register/)。
> 契约以本文的状态码、响应头与字段为准；上游文件名与日志文案随版本变动，只作定位线索。
> 排查「连不上 / 拿不到作业」时，先跑接入演练与观测点表，再往下读场景。

## Story

**作为** 平台运维 **我希望** 用官方 `gitlab-runner` 二进制、只改 `url` 与 `token` 两个配置项就能接入 **以便**
执行端无需改代码、装插件或加专有请求头，且出问题可从 Runner 日志与 HTTP 状态码定位

## 兼容底线

以下性质约束全部端点，违反任一条即视为协议破坏：

- **形状一致**：路径、方法、成功状态码与官方一致；成功体是裸 JSON 对象，不套平台响应信封。
- **令牌私有、通道公开**：令牌格式由平台自定，只经请求体 `token` 字段与 `RUNNER-TOKEN` / `JOB-TOKEN` 头传递，不占
  URL、不占自定义头、不改请求方法。
- **只增不改**：不新增必填字段与必填头；官方字段里平台不使用的部分一律忽略，不以 `4xx` 拒绝。

## 接入演练：从控制台建 Runner 到跑通第一个作业

### 业务流程

1. 运维在控制台新建 Runner，再点「续签令牌」取得平台签发的 Runner 令牌（列表不回显令牌，续签是拿到令牌的唯一入口）
2. 运维把令牌写进 Runner 侧配置：既可直接写 `config.toml`，也可用 `gitlab-runner register` 生成
3. 运维启动 `gitlab-runner run`，Runner 先调校验端点确认凭据，再进入拉取循环
4. 流水线产生可认领作业后，Runner 拉到载荷、执行脚本、边跑边传日志，结束时回报终态并上传构件
5. 控制台可见该 Runner 在线并有作业在跑；作业结束后流水线推进到下一阶段

### 配置样例

```toml
concurrent = 4
check_interval = 0

[[runners]]
  name = "linux-docker"
  url = "https://ci.example.com"
  token = "<控制台签发的 Runner 令牌>"
  executor = "docker"

  [runners.docker]
    image = "docker:28"
    privileged = true
    volumes = ["/cache"]
```

`url` 填平台站点根地址（不带 `/api/v4`），Runner 自行拼接协议路径；`token` 原样填平台签发的字符串，不需要也不存在注册令牌。

可直接运行的完整样例见 [quickstart 的 runner 配置](../../../quickstart/runner/config.toml)，含 docker 执行器与缓存段。

### 配置生成方式

| 方式                                                                           | 平台侧实际调用                               | 配置里被写入的字段                                                        |
|--------------------------------------------------------------------------------|----------------------------------------------|---------------------------------------------------------------------------|
| 直接写 `config.toml` 后 `gitlab-runner run`                                    | 启动时 `runners/verify`，随后 `jobs/request` | 由运维填写；`id`、`token_expires_at` 可省略                               |
| `gitlab-runner register --non-interactive --url … --token … --executor docker` | 只调 `runners/verify`，不调 `POST /runners`  | `url`、`token`、`executor`、`id`、`token_obtained_at`、`token_expires_at` |

`gitlab-runner register` 判断令牌类型靠前缀：平台令牌带 `glrt-` 前缀，Runner 走认证令牌分支（`verifyRunner`），回填 `id`、
`token_obtained_at`、`token_expires_at`，并按 75% 生命周期自动换发；中断时走 `DELETE /runners/managers`（平台回 `501`，无副作用）。
`--registration-token`（`-r`）注册令牌流程不被支持：Runner 会调用 `POST /runners`，平台恒回 `410 Gone`。

### 验收标准

- [ ] 配置里只出现 `url` 与 `token` 两项平台相关设置，`url` 不带协议路径后缀
- [ ] `gitlab-runner run` 启动日志出现 `Verifying runner... is valid`（令牌 `glrt-` 前缀）
- [ ] 令牌填错时启动日志出现 `Verifying runner... failed` 或 `is removed`，Runner 不再进入拉取循环
- [ ] 有作业时日志出现 `Checking for jobs... received`，无作业时进入静默轮询（`no content` 仅在 debug 级别可见）
- [ ] 作业结束后日志出现 `Job succeeded`，构件上传时出现 `Uploading artifacts as "archive" to coordinator...`

## 端点总览

| 方法     | 路径                                              | 鉴权           | 成功          | 语义                                          |
|----------|---------------------------------------------------|----------------|---------------|-----------------------------------------------|
| `POST`   | `/api/v4/runners`                                 | Runner 令牌    | `410`         | 不支持注册令牌注册（registration disallowed） |
| `POST`   | `/api/v4/runners/verify`                          | Runner 令牌    | `200`         | 校验令牌有效性                                |
| `POST`   | `/api/v4/runners/reset_authentication_token`      | 请求体 `token` | `201`         | Runner 自续期（无请求头）                     |
| `POST`   | `/api/v4/runners/{id}/reset_authentication_token` | —              | `501`         | 暂不支持按 ID 强制重置                        |
| `DELETE` | `/api/v4/runners`                                 | Runner 令牌    | `204`         | 注销 Runner                                   |
| `DELETE` | `/api/v4/runners/managers`                        | Runner 令牌    | `501`         | 不支持按 manager 注销                         |
| `GET`    | `/api/v4/runners/router/discovery`                | Runner 令牌    | `501`         | 不支持 Job Router                             |
| `POST`   | `/api/v4/jobs/request`                            | Runner 令牌    | `201` / `204` | 拉到作业 / 队列空                             |
| `PUT`    | `/api/v4/jobs/{id}`                               | 作业令牌       | `200`         | 回报状态、心跳、取取消信号                    |
| `PATCH`  | `/api/v4/jobs/{id}/trace`                         | 作业令牌       | `202`         | 追加日志分片                                  |
| `POST`   | `/api/v4/jobs/{id}/artifacts`                     | 作业令牌       | `201`         | 上传构件                                      |
| `GET`    | `/api/v4/jobs/{id}/artifacts`                     | 作业令牌       | `200`         | 下载构件                                      |

## 观测点

排查先看本节，再看对应场景。

1. Runner 侧日志
2. 平台侧状态码
3. 响应头

三者互相对应。日志文案随 Runner 版本可能变化，判定以状态码与响应头为准。

| 环节             | 正常表现                                                                          | 异常表现与含义                                                                                                |
|------------------|-----------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------|
| 令牌校验         | `Verifying runner... is valid` + `200`                                            | `is removed`（`403`：令牌不被承认）/ `failed`（`401`：令牌无法解析或过期）                                    |
| 注册（注册令牌） | —                                                                                 | `Registering runner... failed` + `410 Gone`（registration disallowed）：平台不支持注册令牌注册                |
| 拉取作业         | `Checking for jobs... received` + `201`                                           | `no content`（`204`：队列空）；`forbidden`（`403`：令牌身份或权限不被接受，Runner 转退避）；`failed`（`401`） |
| 状态回报         | `200`，响应头带 `X-GitLab-Trace-Update-Interval`                                  | `403`：令牌不覆盖该作业；`404`：作业已被清理                                                                  |
| 取消作业         | 回报响应带 `Job-Status: canceling`                                                | 无该头 = 平台没有取消意图，Runner 继续执行                                                                    |
| 日志上报         | `202`，响应头带 `Range: 0-<已存字节数>`；运行中被取消时带 `Job-Status: canceling` | `416`：偏移不衔接，按 `Range` 续传；`413`：分片过大；`404`：作业已清理                                        |
| 构件             | `201` 上传 / `200` 下载                                                           | `403`：令牌不覆盖该作业；`404`：该作业没有构件                                                                |
| 能力协商         | `501`（Router 发现、manager 注销、按 ID 强制重置）                                | `200` 会让 Runner 直连一个不存在的 Job Router                                                                 |

## 场景 1：令牌与身份

### 触发条件

Runner 携带平台签发的令牌发起任意协议请求。

### 业务规则

- **两类令牌**：Runner 令牌随 Runner 生命周期，作业令牌随单次作业在拉取时下发。二者格式由平台自定，Runner 只原样回传。
- **无注册令牌**：平台不设 registration token，也不支持 `--registration-token` 注册流程。Runner 先在控制台登记取得令牌，再写入
  Runner 侧 `token`；`POST /api/v4/runners` 恒回 `410`（registration disallowed），不是取得身份的入口。
- **传递通道**：请求体 `token` 字段、`RUNNER-TOKEN` 头（Runner 级）、`JOB-TOKEN` 头（作业级）；平台同等接受 `PRIVATE-TOKEN`
  头，供人工用 `curl` 调试。
- 请求头是该 Runner 的凭据。自续期端点（`reset_authentication_token`）不带头令牌，请求体 `token` 单独作为凭据；校验 /
  注销端点的请求体 `token` 与头令牌做一致性校验（指向不同 Runner 即 `401`）；拉取与回报端点以头令牌为准。
- 作业令牌只覆盖签发它的那一次作业尝试：访问其他作业一律 `403`，不泄露该作业是否存在。
- **主体区分**：Runner 令牌与作业令牌的主体、权限码不同，不是同一份凭据的两种用途。
- **用途边界**：作业令牌只用于该次尝试的日志、状态与构件。
- **双重拒绝**：拉取作业、换发令牌或注销时，准入层先按权限码拒绝，主体层再按 kind 拒绝；两道校验互不依赖。
- **有效期**：作业令牌按「声明超时 + 收尾脚本 + 余量」计算。
  - 夹取：下限不低于配置下限，上限不超过配置上限。
  - 进行中：作业令牌不得失效；超过上限需运维抬高上限。
  - 上限不可省：令牌不登记台账、无法吊销，其寿命就是泄露后的可用窗口。
- **终态与重试**：尝试被重试取代、或已进入终态后，旧作业令牌不得再写日志、构件或状态，一律 `403`。构件上传不受终态限制（`when: always`
  的工件在状态回报之后才上传）。
- **一机一码**：令牌与 `system_id` 一对一绑定。令牌首次带码时（校验或拉取皆可）记录其 `system_id`，此后用不同的 `system_id`
  携带同一令牌 → `403`；`system_id` 不参与授权，只用于这层绑定校验。

### 验收标准

- [ ] 缺少令牌，或令牌无法解析、已过期 → `401`，不落任何业务副作用
- [ ] 令牌可解析但不覆盖目标作业 → `403`
- [ ] 校验 / 注销请求体 `token` 与请求头令牌指向不同 Runner → `401`
- [ ] 同一令牌用不同的 `system_id` 校验 → `403`
- [ ] 用 A 作业的令牌上报 B 作业的日志 → `403`，B 的日志不被写入
- [ ] 用作业令牌拉取作业、换发令牌或注销 → `403`
- [ ] 作业运行 2 小时（声明超时 2 小时）期间持续上报 → 始终 `202` / `200`，不出现 `401`
- [ ] 声明超时超过上限的作业 → 令牌按上限签发，超出部分的上报为 `401`
- [ ] 作业已终结或已被重试取代 → 再上报日志 / 状态为 `403`，`when: always` 的构件仍可上传

## 场景 2：校验、注销与令牌重置

### 触发条件

Runner 首次接入、启动自检、重置令牌或下线。

### 业务流程

1. 运维在控制台登记 Runner 并取得 Runner 令牌，写入 Runner 侧配置
2. Runner 每次启动调用校验端点确认凭据有效，平台在首次带码（校验或首次拉取）时把令牌与 Runner 的 `system_id` 绑定（一机一码）
3. Runner 的标签、并发等配置只能在控制台变更，Runner 侧不再有注册回填入口
4. 运维重置令牌：Runner 用当前令牌换新令牌
5. 运维下线 Runner：注销后平台不再向其分发作业

### 业务规则

- `--locked` / `--access-level` / `--run-untagged` / `--maximum-timeout` / `--paused` / `--tag-list` / `--maintenance-note`
  属服务端保留参数，平台忽略、不回填；这些配置只在控制台设定。
- 校验响应回显 `id`、`token_expires_at`：`id` 为该 Runner 的标识，`token_expires_at` 为令牌过期时间；不回显 `token`。
- 校验请求体里的 `info`（Runner 版本、平台、执行器、能力）被忽略；Runner 自报信息只在拉取路径刷新。
- **自续期**（`POST /runners/reset_authentication_token`，无 ID）：Runner 用它当前持有的令牌换新令牌；该端点 **不带头令牌**，凭据只放在请求体 `token` 里，平台按请求体令牌鉴权。这是自动轮换与 `gitlab-runner reset-token`（不带 PAT）走的路径。响应中的新
  `token` 替换 Runner 侧旧值，不改变 Runner 身份与挂靠范围。
- **带 ID 的强制重置暂不支持**（`POST /runners/{id}/reset_authentication_token`）：不是 Runner 自动轮换，平台也不提供「按 ID
  强制换发」的语义，固定回 `501`。令牌已丢失、过期或泄露时，改由人在控制台续签（控制台接口带项目上下文做范围校验）。
- 换发与注销会让该 Runner 此前签发的令牌失效：鉴权时查凭据台账（本地缓存数秒），旧令牌在缓存过期后回答 `401`；作业令牌不登记台账，不受影响，故其寿命由上限而非吊销控制。作业令牌也调不动这些端点，泄露后能做的仍只限于自己那一次尝试。注销后需在控制台续签新令牌才能重连。
- `DELETE /api/v4/runners/managers` 固定 `501`：平台不支持按 manager 注销；一机一码按 `system_id` 绑定，同一机器上的多进程共用同一
  `system_id`，不因此冲突。

### 验收标准

- [ ] `POST /api/v4/runners`（注册令牌注册）→ `410`，不落任何业务副作用
- [ ] 校验有效令牌 → `200`，响应 `id` 与控制台展示的 Runner 一致、`token_expires_at` 为令牌过期时间
- [ ] 同一令牌用不同的 `system_id` 校验 → `403`
- [ ] 自续期（无 ID）→ `201` 并返回新令牌；Runner 换用新令牌后校验仍 `200`
- [ ] 调用 `/{id}/reset_authentication_token` → `501`，不换发令牌
- [ ] 重置后继续用旧令牌拉取 → 缓存过期后 `401`，该 Runner 不再被分派作业
- [ ] 注销 → `204`；注销后该 Runner 不再被分发新作业，其令牌随后 `401`
- [ ] 调用 manager 注销 → `501`，不影响 Runner 自身可用性

## 场景 3：作业拉取

### 触发条件

Runner 空闲时按自身节奏请求作业（含并发多路请求）。

### 业务流程

1. Runner 发起 `POST /api/v4/jobs/request`，`Content-Type: application/json`，请求头带 `RUNNER-TOKEN`
2. 请求体含 `token`、`system_id`、`last_update`、`info`（名称、版本、平台、架构、执行器、能力、标签）、可选 `session`
3. 平台按认领资格筛出可认领作业，命中则独占认领并返回载荷
4. 无命中则挂起至等待上限后返回空响应，Runner 按自身退避继续轮询

### 业务规则

- **有作业** `201` + 载荷（字段契约见 [03-job-payload](03-job-payload.md)），响应 `Content-Type: application/json`；Runner
  会拒绝非 JSON 的 `201`。
- **无作业** `204` 且无响应体。Runner 把 `200`、`404`、`502` 解释为异常，不得用它们表达「队列空」。
- 平台长轮询：无作业时保持连接至出现作业或到达部署配置的等待上限，再回 `204`；等待上限属部署配置，Runner 侧无需感知。
- `info` 每次携带，相同内容重复上报不产生变化，控制台只读；`info.labels` 只是自描述，不参与认领资格。
- `last_update` 缺失或平台不识别 → 忽略，不得报错。
- 停用、注销或超出挂靠范围的 Runner 一律按「无作业」处理，返回 `204` 而非错误；心跳离线不改变认领资格。
- 携带的 `system_id` 与令牌绑定不一致 → `403`（一机一码，见场景 1）；这是身份失败，不按「无作业」处理。
- `session`、作业 `inputs` 等平台未启用的能力：接受并忽略，不以 `4xx` 拒绝。

### 验收标准

- [ ] 存在可认领作业 → `201`，响应体为裸 JSON 作业载荷，`Content-Type` 为 `application/json`
- [ ] 队列空 → 等待上限到达后 `204` 且无响应体
- [ ] 令牌无效 → `401`；Runner 被停用或注销 → `204`
- [ ] 携带与绑定不一致的 `system_id` 拉取 → `403`
- [ ] 请求体携带平台未识别的字段 → 请求照常成功，不报 `4xx`
- [ ] 并发拉取的独占认领行为见 [01-job-dispatch](01-job-dispatch.md) 场景 1

## 场景 4：作业状态回报与取消

### 触发条件

Runner 开始执行、周期性心跳、被取消或执行终结。

### 业务流程

1. Runner 以 `PUT /api/v4/jobs/{id}`（头 `JOB-TOKEN`，体含 `token`）回报状态，`state` ∈ `pending` / `running` /
   `canceling` / `success` / `failed` / `canceled`
2. `state=running` 兼作心跳，可重复发送且不改变状态，平台借此判定 Runner 仍持有该作业
3. 平台在响应头回写 `Job-Status`（`running` / `canceling`）与 `X-GitLab-Trace-Update-Interval`（秒）
4. Runner 读到 `Job-Status: canceling` 后中止脚本、执行收尾脚本，再回报 `canceled`
5. 平台把终态转交作业执行真相的持有方推进，本端点只搬运

### 业务规则

- **终态成功或幂等重复回 `200`**：终态已落账后必须回 `200` 结束 Runner 更新循环；只有 CAS 冲突等可重试场景才回 `202`，其他失败回 `5xx`。
- 终态回报幂等：重复回报同一终态或重复回报已终结作业 → `200`，状态不二次推进。
- 非终态（除 `running` / `canceling` 外）不推进状态，仍回 `200`。
- `Job-Status` 中 `failed` / `canceled` 会让 Runner 直接放弃作业、跳过收尾脚本，只在作业已被判定失败或取消时使用；平台只下发
  `running` 与 `canceling`。
- 取消是 **持续信号**：从取消发起到作业终结，每次回报都继续回 `canceling`，避免 Runner 在两次轮询之间错过信号。
- 请求体 `exit_code`、`failure_reason` 接受并落库；未知 `failure_reason` 不得报错（Runner 版本新增原因属正常现象）。
  `runtime_environment_key` 等未启用字段忽略。
- 日志校验：终态回报里的 `output.bytesize` 或 `output.checksum` 与平台已存日志不一致 → `412`。平台先删除已存 trace 文件，
  Runner 从偏移 `0` 全量重传后再回报终态；不清空会让重发命中幂等前缀而无法修正尾部。`checksum` 按 Runner 现行约定
  `crc32:%08x` 比对；顶层 `checksum` 已在上游弃用，忽略即可。

### 验收标准

- [ ] 回报 `running` → `200`，响应含 `Job-Status: running` 与 `X-GitLab-Trace-Update-Interval`，作业保持运行
- [ ] 回报 `success` / `failed` / `canceled` → `200`，作业进入对应终态，响应不再带 `Job-Status`
- [ ] 同一终态重复回报 → 仍为 `200`，状态与时间戳不二次变更
- [ ] 回报 checksum 不一致 → `412`，平台清空已存 trace，Runner 全量重传后可成功回报终态
- [ ] 终态 CAS 冲突 → `202` + `JOB_REPORT_PENDING`，Runner 重试成功后回 `200`
- [ ] 终态内部失败 → `5xx`，不得伪装成 `202` 让 Runner 无限重试
- [ ] 作业被取消后首次回报 → 响应含 `Job-Status: canceling`，Runner 执行收尾脚本后回报 `canceled`
- [ ] 回报未知 `failure_reason` → `200`，不拒绝
- [ ] 作业不属于该令牌 → `403`；作业已清理 → `404`

## 场景 5：日志分片上报

### 触发条件

Runner 累积到上报节奏（由 `X-GitLab-Trace-Update-Interval` 决定）或作业终结时上报日志。

### 业务流程

1. Runner 发起 `PATCH /api/v4/jobs/{id}/trace?debug_trace=<bool>`，`Content-Type: text/plain`，头 `JOB-TOKEN` 与
   `Content-Range`
2. 分片按偏移顺序追加；平台校验偏移衔接后落盘，并回写 `Range: 0-<已存字节数>`
3. Runner 收到 `202` 继续累积下一片

### 业务规则

- **`Content-Range` 形态**：Runner 实际发送 `<start>-<end>`（无单位、无总长），平台必须接受该形态。额外接受
  `bytes <start>-<end>/<total>` 与 `<start>-<end>/<total>` 只为容忍人工 curl 调试；官方 Runner 从不发送这两种，不构成对旧版
  Runner 的兼容承诺。
- **只认 `202`**：Runner 把非 `202` 一律视为失败并重试，因此成功应答不得是 `200`。
- **偏移冲突回 `416` + `Range: 0-<已存字节数>`**：请求起始偏移与平台已有日志长度不相等时按此应答，Runner 会把 `Range`
  的第二段当作续传偏移；不得静默覆盖或错位写入，否则日志不可读且冲突会持续放大。
- **重复分片幂等**：同偏移同内容再次送达 → `202`，平台不重复写入；部分重叠且前缀一致时只追加未重叠的尾部。
  同偏移不同内容或出现空洞 → `416 + Range: 0-<已存字节数>`，Runner 跳到已存末尾继续；平台不得截断已有内容。
- 作业已清理或不存在 → `404`，Runner 停止上报该作业，不再刷重试。
- 单片与单 attempt 总量超过部署配置的上限 → `413`，Runner 记为上报失败并放弃该作业的后续上报。服务端上限必须低于
  Runner 入口网关的 `client_max_body_size`，让平台先于网关拒绝；具体数值不在 story 固化，以部署配置为准。
- 响应携带 `Job-Status` 传递取消信号，使只上报日志的长作业在下一个分片就能被取消，不必等状态回报。

### 验收标准

- [ ] 正常分片 → `202`，响应含 `Range: 0-<已存字节数>`，日志按偏移正确落地
- [ ] `Content-Range` 为 `<start>-<end>`、`<start>-<end>/<total>`、`bytes <start>-<end>/<total>` → 均被接受
- [ ] 起始偏移超前或同偏移内容不同 → `416` + `Range: 0-<已存字节数>`，Runner 从该偏移续传后日志完整无空洞
- [ ] 同偏移同内容重发 → `202`，日志不重复、不截断；部分重叠且前缀一致时只追加尾部
- [ ] 单片超过上限 → `413`
- [ ] 作业不存在 → `404`；`Content-Range` 无法解析 → `400`
- [ ] 成功应答状态码恒为 `202`，不出现 `200`

## 场景 6：构件上传与下载

### 触发条件

作业执行产生产物时上传；下游作业或重跑需要历史构件时下载。

### 业务流程

1. Runner 发起 `POST /api/v4/jobs/{id}/artifacts?expire_in=&artifact_format=&artifact_type=`，`multipart/form-data`，文件字段名固定 `file`
2. 平台存储构件并提取报告类产物，返回 `201`
3. Runner 或下游作业发起 `GET /api/v4/jobs/{id}/artifacts`，头 `JOB-TOKEN`
4. 平台以 `application/zip` 流式返回归档

### 业务规则

- 上传成功固定 `201`；查询参数只作提示，平台可忽略但不得因未知取值报错。
- 上传体积超过部署配置的请求上限 → `413`，Runner 记为上传失败，并与服务端故障区分。
- 重复上传同一作业 → 覆盖同一份构件，不产生多份。
- 下载支持两条路径：直接 `200` 流式返回，或 `302` / `307` 重定向到对象存储（Runner 两种都支持）；平台恒为直接流式。
- `direct_download` 与 `download_mode` 是 Runner 的传输提示，平台可忽略，但不得返回 `4xx`。
- 作业没有构件 → `404`，Runner 记为「无构件」，不算失败。
- 下载只认作业令牌：令牌不覆盖该作业 → `403`，不得跨作业读取构件。

### 验收标准

- [ ] 上传成功 → `201`，构件可被同一作业的下载请求取回
- [ ] 上传超过请求体积上限 → `413`；令牌无权重 → `403`
- [ ] 下载存在构件 → `200`，`Content-Type` 为 `application/zip`，响应体为归档内容
- [ ] 下载 `direct_download=true` → 直接流式返回完整归档，不返回 `4xx`
- [ ] 下载不存在的构件 → `404`
- [ ] 用 A 作业令牌下载 B 作业构件 → `403`

## 场景 7：能力协商与向前兼容

### 触发条件

Runner 版本差异带来新字段、新能力，或平台不具备某官方能力。

### 业务规则

- `info.features` 与 `info.config` 是 Runner 自报能力，平台只读保存，不回写、不据此改协议行为。
- 载荷 `features` 是平台声明能力：`trace_sections`（分段日志）、`token_mask_prefixes`（日志掩码前缀）、`failure_reasons`
  （平台理解的失败原因白名单）。未启用的官方能力省略。
- `token_mask_prefixes` 非空时 Runner 按「前缀 + 合法字符」匹配打码。平台登记作业令牌的 JWT 头部作为前缀，用于拦住被截断或拼接后的令牌；完整值另由掩码变量
  `CI_JOB_TOKEN` 兜住。
- `failure_reasons` 为空数组表示「不限制」，Runner 可上报任意原因；非空则只上报列表内原因。
- 平台不具备的官方能力回 `501`，不得回 `200` 加无效载荷：Job Router 发现端点若回 `200`，Runner 会把 `server_url` 当作可直连的
  Job Router 地址。
- 未知字段与未知取值忽略；平台不得因 Runner 升级新增字段而返回 `4xx`。

### 验收标准

- [ ] 载荷始终包含 `features` 对象，`trace_sections` 为 `true`，`tracing` 不出现
- [ ] 脚本里 `echo $CI_JOB_TOKEN` → 日志显示 `[MASKED]`；把令牌截断后打印同样被打码
- [ ] `GET /api/v4/runners/router/discovery` → `501`，开启 `FF_USE_JOB_ROUTER` 的 Runner 回落到轮询
- [ ] `DELETE /api/v4/runners/managers` → `501`
- [ ] 请求或响应中出现未知字段 → 不导致 `4xx`

## 故障排查：注册报错

平台不支持注册令牌注册（`POST /api/v4/runners` 恒回 `410 Gone`），Runner 登记只能走控制台签发的 Runner
令牌。以下报错都指向「改用控制台签发的 Runner 令牌，而非注册令牌」：

- **`Check registration token`**：`gitlab-runner register --registration-token …` 在注册令牌不被承认时报的错（旧版 `403`）。平台不设注册令牌，此路径不适用；看到它说明令牌不是控制台签发的 Runner 令牌。
- **`410 Gone - runner registration disallowed`**：平台禁用注册令牌注册时报的错。出现时确认两点：一是令牌应写入
  `config.toml` 的 `token`（Runner 认证令牌），而不是 `--registration-token`；二是该 Runner 已先在控制台登记并签发令牌。

## 业务规则

- 协议层只做翻译与搬运，作业执行真相与其状态推进由 design/workflow 拥有（见 [01-job-dispatch](01-job-dispatch.md)）。
- 全部端点位于 `/api/v4/` 前缀：该前缀下的成功响应是裸对象，错误响应按平台错误契约返回错误码；非此前缀的控制台 API 不受
  Runner 协议影响，不套用裸对象规则。
- HTTP 状态码按 RFC 9110 语义取，不用 `200` 或 `502` 兼职表达「无作业」「依赖不可用」这类业务状态；凭证与权限取 `401` / `403`，资源缺失取 `404`。
- 状态码、响应头与 Runner 日志的对应关系是本契约的一部分：改任一语义须同步本文的观测点表。
- 要让某 Runner 立即失去执行能力（不再被分派作业），走控制台停用或注销，不依赖换发令牌。

## 非目标

- registration token（`--registration-token` 注册令牌）与官方 `POST /user/runners` 创建流程：平台由控制台完成身份登记，
  `POST /runners` 恒回 `410`。
- Job Router（gRPC / WebSocket 长连接下发）与 manager 维度管理。
- 按 ID 强制重置令牌（`POST /runners/{id}/reset_authentication_token` 恒回 `501`）：换发留在控制台的带范围续签。
- Runner 侧执行逻辑：执行器选择、镜像拉取、脚本运行、日志分段渲染。
- 平台自有控制台 API 的协议形态（见 [Runner 管理](00-runner-management.md)）。
