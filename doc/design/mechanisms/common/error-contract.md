---
name: 全链路错误契约（Error Contract）
description: 错误码、响应消息、服务端日志与前端文案四段的角色、格式与 1:1 映射。
---

# 全链路错误契约（Error Contract）

> 逐条禁令见 [reliability.md](../../../../.agent/guides/reliability.md)
> （异常+日志）、[febit response-and-errors](../../../../.agent/skills/java/febit/references/response-and-errors.md)
> （IResponse/IErrors）、[i18n-keys.md](../../../../.agent/guides/i18n-keys.md)（error 命名空间）。本文只定 **四段各自的角色、格式、与彼此的
1:1 映射**，不重复细则。

## 角色与唯一权威

错误码（IErrors 枚举常量名）是整条链路的 **主键与稳定契约**，也是其余各段的唯一权威；其余三段都围绕它展开。

| 角色               | 载体                                                 | 受众         | 语言                      | 占位符              | 缺失时的行为                     |
|--------------------|------------------------------------------------------|:------------:|---------------------------|---------------------|----------------------------------|
| **错误码**         | `*Errors` 枚举常量（如 `LIFECYCLE_STAGE_NOT_FOUND`） | 机器         | 语言无关（`UPPER_SNAKE`） | —                   | 改名 = 破坏性变更                |
| **IResponse 消息** | `IResponse.message`（随响应返回）                    | 用户（兜底） | 英文句子                  | MessageFormat `{0}` | 前端无 `error.{code}` 时回退到此 |
| **服务端日志**     | `log.*`（带 `[Module]` 前缀）                        | 运维/SRE     | 英文                      | SLF4J `{}`          | 必须带错误码 + 上下文参数        |
| **前端 i18n 文案** | `error.{CODE}`（双语文案）                           | 用户（权威） | 本地化                    | vue-i18n `{name}`   | 缺失 → 回退 IResponse 消息       |

## 四段映射（1:1 契约）

```text
错误码 LIFECYCLE_STAGE_NOT_FOUND            ← 后端 *Errors 枚举常量（稳定主键）
   │
   ├─ IResponse.message = "Stage state not found, it may have been cleaned up"
   │                              ← 英文默认文案（兜底，MessageFormat 占位）
   │
   ├─ 服务端日志 = "[Workflow] stage not found, code=LIFECYCLE_STAGE_NOT_FOUND stage={}"
   │                              ← 运维诊断，必带 code + 上下文
   │
   └─ 前端 error.LIFECYCLE_STAGE_NOT_FOUND  ← 本地化权威文案（缺失则回退 message）
```

- 前端 key 构造：`error.${code}`，`code` 即后端枚举常量名（见 `src/shared/i18n/errors.ts` 的 `resolveErrorMessage`）。
- 前端 `normalizeError` 对各 HTTP 状态码映射出传输层码（`HTTP_SERVER_ERROR` / `HTTP_CLIENT_ERROR` / `NETWORK_ERROR` /
  `CLIENT_ERROR` / `AUTH_EXPIRED` 等），这些码 **无对应后端枚举**，属前端/传输层自有契约，收口在 `src/i18n/error/`
  （与后端枚举名同命名空间、逐字共存）。

## 格式对齐（每段格式规则）

### 错误码定义（IErrors）

- 每个常量 = 一类错误，必须 `status`（HTTP 语义码）＋ `logger`（`IErrors.Logger` 级别）双要素。
- 双构造器：`(int)` 默认 `Logger.DEBUG`；需审计的（冲突/业务拒绝）显式 `(int, Logger.INFO/WARN)`。同一枚举内同类语义的
  码级别必须一致，不得逐个随意取：`LifecycleErrors` 的 409 / 422 统一 `Logger.INFO`，服务端故障（500 / 503）与异常清理
  （stage / job 状态缺失）用 `Logger.WARN`，仅「正常收敛信号」保留 `Logger.DEBUG`（如 `LIFECYCLE_PIPELINE_NOT_FOUND` 在 guard 中
  表示目标已清理）。其它枚举按自身审计需要定级，不要求跨模块取同一级别。前端 `severityFromCode` 按此级别映射，
  不得只按 HTTP 状态码推导。
- `logger` 字段类型统一为 `Logger`（即 `IErrors.Logger`），不可写成 `ILogger` 等别名。
- 状态码取标准集（RFC 9110）：404 / 400 / 409 / 422 / 403 / 401 / 500 / 503。`413`（Payload Too Large）作为载荷体积超限
  的特例保留（`WebhookErrors.WEBHOOK_PAYLOAD_TOO_LARGE`，级别 WARN）；`503` 仅用于「依赖暂时不可读、稍后重试可能成功」，
  与 500「不可预期的服务端故障」区分；其余非常规码须显式评审。
`status` 按 **真实表现**取（RFC 9110）。

| 表现                               | status    | 说明                                                     |
|------------------------------------|-----------|----------------------------------------------------------|
| 入参缺失                           | 400       | —                                                        |
| 调用方请求内容语义非法（校验失败） | 422       | 重投不会自愈                                             |
| 目标资源当前状态确定不允许该动作   | 422       | 重投不会自愈                                             |
| 请求的目标状态已达成               | 422       | 重投不会自愈                                             |
| 调用方选错操作路径                 | 422       | 重投不会自愈                                             |
| 请求与目标资源当前状态暂时冲突     | 409       | 并发已被/尚未推进，或前置未就绪/宽限期未到；重跑可能成功 |
| 凭证与权限                         | 401 / 403 | —                                                        |
| 资源缺失                           | 404       | —                                                        |
| 服务端故障                         | 500 / 503 | —                                                        |
- 实时通道（jsonrpc2）的 `RealtimeRpcErrors` 实现 `RpcErrors`、带 `message`+`description`，属 **特例**，单列不纳入本契约的
  IErrors 段。

### IResponse 消息

- 占位符一律 MessageFormat `{0}` `{1}`， **禁止** SLF4J 的 `{}`（两者混用会导致参数不被替换）。
- 英文、祈使/陈述句子；不夹 `[模块]` 前缀（模块标签是日志关切，不是用户文案）。
- 同一概念文案唯一：同一错误码的所有返回点用同一句文案，不因位置改写措辞；场景差异一律用 `{0}` / `{1}` 占位参数化，
  不得拼措辞变体。动作、期望状态等诊断细节归服务端日志，不进用户兜底文案。
- 禁止字符串拼接（`"x" + ref`），一律占位。

### 服务端日志

- 消息以 `[前缀]` 开头，前缀取 **子系统词根**（所在包 / 类名词根），同一子系统内统一，不得有的加、有的不加。现状：
  workflow→`[Workflow]`（编排与生命周期）/`[Guard]`/`[Cleanup]`/`[Store]`/`[Etcd]`/`[CDC]`/`[Persist]`/`[Delay]`/
  `[CiVariable]`；console→`[Realtime]`/`[Trace]`/
  `[System]`/`[Auth]`/`[Repo]` 等；webhook→`[Webhook]`；runner-coordinator→`[JobReq]`/`[Dispatch]`/
  `[JobIndex]`/`[Queue]`；boot→`[Auth]`/`[Bus]`；common→`[System]`。新增子系统按包词根起前缀，不沿用已删除层的旧词根。
- 占位符 `{}`，禁拼接；异常作 **末参**传入（SLF4J 渲染堆栈），禁 `e.toString()` 当占位。
- 关键路径日志必带错误码与跟踪参数（便于与 IResponse 关联）。

### 前端 i18n 文案（`error.*`）

- key 与后端枚举名 **逐字一致**（`UPPER_SNAKE`），双语（zh-CN / en-US）键结构须完全一致（有测试守护）。
- 业务错误文案收口在 `src/i18n/error/`， **不得散落** `shared/i18n/locales`。
- 每条后端错误码须有对应 `error.{CODE}`；无对应文案即暴露英文兜底，视为缺陷。

## 概念对齐（术语表）

| 概念        | 后端                                      | 前端                                            | 对齐点                                                                |
|-------------|-------------------------------------------|-------------------------------------------------|-----------------------------------------------------------------------|
| 错误标识    | `IErrors` 常量名                          | `AppError.code` = `error.{CODE}`                | 同一字符串，逐字                                                      |
| 级别/严重度 | `IErrors.Logger`（DEBUG/INFO/WARN/ERROR） | `AppError.severity`（info/warn/error/critical） | 后端 per-code 级别须映射到前端 severity，**不能只按 HTTP 状态码推导** |
| 文案权威    | `IResponse.message`（英文兜底）           | `error.{CODE}`（本地化权威）                    | 命中本地化则覆盖兜底                                                  |
| 模块归属    | 枚举所在包/聚合                           | `error` 命名空间集中收口                        | 同命名空间、逐字共存                                                  |

## 不变量（全篇性质）

- **错误码改名 = 破坏性变更**：须同时改动 枚举常量 + 所有 `.response()/.exception()` 引用 + 前端 `error.{CODE}` key + 任何
  `@:` 引用；缺任一即静默失效（回退英文 message 或裸码）。
- **四段齐备或显式豁免**：每个对外错误码应同时具备 ①枚举常量 ②IResponse 消息 ③带码日志 ④`error.{CODE}` 文案；豁免须记 ISS
  并说明原因。
- **占位符两套不可混**：响应 `{0}` vs 日志 `{}`，分属 MessageFormat 与 SLF4J，混用即 bug。
- **新错误码落地清单**：定义枚举 → 写 IResponse 消息 → 补 `[Module]` 日志 → 加 `error.{CODE}` 双语文案 + 测试守护。
