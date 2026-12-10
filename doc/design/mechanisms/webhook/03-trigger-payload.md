---
name: Webhook 接入：触发载荷与 MQ 拓扑（跨平台）
description: 归一化触发 Payload、MQ 拓扑、Provider 适配与跨平台字段映射。
---

# Webhook 接入：触发载荷与 MQ 拓扑（跨平台）

> 对齐 Story: [06-webhooks](../../../story/organization/06-webhooks.md)（场景 2 / 4 / 5）
> 配套：[01-integration.md](01-integration.md)（IO 边界 / 状态机）、[04-binding-auth.md](04-binding-auth.md)
> （仓库映射 / 鉴权 / 投递记录）

## 触发场景与 action 枚举

触发场景以 `action` 单层枚举表达（类别已内嵌于命名前缀，无独立 `category` 字段）：

| 触发场景                                                               | action                                              |
|------------------------------------------------------------------------|-----------------------------------------------------|
| 分支 push（新建 / 更新由 `beforeSha`=全 0 区分，见「类型化字段落点」） | PUSH                                                |
| tag 新建                                                               | TAG_CREATED                                         |
| tag 删除                                                               | TAG_REMOVED                                         |
| MR 新建                                                                | MERGE_REQUEST_OPENED                                |
| MR 更新                                                                | MERGE_REQUEST_UPDATED                               |
| MR 合入                                                                | MERGE_REQUEST_MERGED（→ source=PUSH, ref=目标分支） |
| 评论指令 /retest                                                       | COMMAND                                             |

## 归一化消息体（类型化事件）

信封字段置于 `context`，触发事实与差异字段按事件种类类型化定义；消费方只依赖这些字段，不解析来源原生结构，不依赖通用扩展对象。

### 消息体与事件上下文

消息体即 `GitEvent` 本身（`action` 作为多态判别字段），无独立信封：

| 字段                                           | 位置         | 说明                                                                                                                                                                  |
|------------------------------------------------|--------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| action                                         | 顶层判别字段 | `push` / `tag_created` / `tag_removed` / `merge_request_opened` / `merge_request_updated` / `merge_request_merged` / `command`（JSON 值为小写）                       |
| context.version                                | context      | 契约版本标识；取值见协议常量                                                                                                                                          |
| context.traceId                                | context      | 去重键：由投递号与 action 派生的 UUID；投递号缺失时为随机 UUID，去重不成立                                                                                            |
| context.deliveryId                             | context      | 来源投递号，原样透传：Gitea `X-Gitea-Delivery` / GitHub `X-GitHub-Delivery` / GitLab `Idempotency-Key`（17.4+，重试稳定）或 `X-Gitlab-Event-UUID`；不派生，缺失即缺省 |
| context.originalKind                           | context      | 来源方事件类型（方言值，如 `push` / `pull_request` / `tag_push`）；仅用于投递排查，不参与动作映射                                                                     |
| context.provider                               | context      | Git 实例产品族；按实例配置取值                                                                                                                                        |
| context.repository / sender / protectedContext | context      | 仓库身份、触发者、受保护标记                                                                                                                                          |
| ref / commitSha                                | 顶层         | 构建引用与固定 commit                                                                                                                                                 |

事件类型自身的差异字段定义在各自事件上：push 的 `before` / `forced` / `totalCommits` / `headCommit`，MR 的 `title` / `source` /
`target` / `draft`，command 的 `source`；不设通用扩展对象。

### 触发事实（构建必需）

| 字段      | 类型    | 必填 | 说明                                                                                                                 |
|-----------|---------|:----:|----------------------------------------------------------------------------------------------------------------------|
| gitRepoId | Long    | 是   | → git 仓库 id（适配层映射后）                                                                                        |
| ref       | String  | 是   | 构建引用：分支名 / tag 名 / MR 源分支/ `command` 关联 MR 的 head ref                                                 |
| commitSha | String? | 否   | 固定 commit（稳定构建）：push=`after`、tag=tag commit、MR=head sha、`command`=关联 MR 的 head sha；缺省构建 ref 尖端 |
| protected | Boolean | 是   | ref/分支/tag 是否受保护（由 integration 映射判定）→ 受保护上下文                                                     |

### 指令（COMMAND 专用）

指令动词与变量不进 `GitEvent`，由触发侧按来源上下文派生（见 [02-generic-event](02-generic-event.md)）。COMMAND 事件只携带关联 MR
的 `source`（完整 ref 与 sha），供 `ref` / `commitSha` 与触发源映射使用。

### 类型化字段落点

| 字段                 | 落点                   | 来源（原生，仅映射不透明传）                     |
|----------------------|------------------------|--------------------------------------------------|
| `headCommit.message` | push 的 `headCommit`   | push `head_commit.message`                       |
| `title`              | MR 的 `title`          | MR `title`                                       |
| `commitCount`        | push 的 `totalCommits` | `size` / `total_commits_count` / `total_commits` |
| `beforeSha`          | push 的 `before`       | push `before`                                    |
| `forcePush`          | push 的 `forced`       | `forced`                                         |
| `sourceRef`          | MR 的 `source.ref`     | `source_branch` / `head.ref`                     |
| `targetRef`          | MR 的 `target.ref`     | `target_branch` / `base.ref`                     |
| `draft`              | MR 的 `draft`          | `draft` / `work_in_progress`                     |

## action → source 映射（消费方，不进 Payload）

| action                                       | source                     | ref                  | commitSha    |
|----------------------------------------------|----------------------------|----------------------|--------------|
| PUSH                                         | PUSH                       | 分支名               | after        |
| TAG_CREATED                                  | PUSH                       | tag 名               | after        |
| TAG_REMOVED                                  | —（`source=null`，不触发） | tag 名               | —            |
| MERGE_REQUEST_OPENED / MERGE_REQUEST_UPDATED | MERGE_REQUEST_EVENT        | head ref（源分支）   | head sha     |
| MERGE_REQUEST_MERGED                         | PUSH                       | base ref（目标分支） | merge commit |
| COMMAND                                      | CHAT（ChatOps 指令）       | 关联 PR head ref     | head sha     |

## RabbitMQ 拓扑（触发场景专用）

- **Exchange**：Topic 类型，持久
- **路由键**：按产品 / 动作组织，由各来源外壳拼接，不再按提供方归并。
- **队列**：单一触发队列 + 死信 / 延迟重试队列；重试次数与退避由部署配置决定。
- **去重**：来源投递号透传至建计划阶段，按仓库 + 事件号唯一约束；消费方先查已有计划，并发插入由唯一约束兜底。
  排他触发命中已有计划即跳过、不再建 execution，同一事件只执行一次。
- **重试**：消费失败按 `status` 分流，判据是重投同一条消息能否改变结果。与消息内容绑定的调用方错误
  （400 / 401 / 403 / 404 / 413 / 422）记录日志后 ack 丢弃；其余状态，含 409 状态冲突、429 限流、
  500 / 503 服务端故障与未识别状态，经延迟重投（DLQ → 延迟队列 → 原队列，`max-retries=5`、
  `backoff=30s`），超限入停车队列待人工处置。ack 是终态而重投次数有界，故未识别状态归重投侧；
  重投与首次消费共用上述去重规则。消息体不可解析或事件不可触发时 ack 丢弃，不进入重试。`code` 只用于
  诊断与文案，不参与分流。解绑仓库后已入队的消息在消费前按仓库已解绑、作用域凭据已撤销的状态直接 ack
  不再触发，不调用触发链路，也不进入重试或死信。

## Provider 适配层

入站端点验签后，适配层将三方原生结构翻译为 1 字段，并完成 `gitRepoId` 归属定位与 `protected`（受保护标签/分支）判定，发布到 3
MQ。新增平台 = 新增一个适配实现并登记，触发消费方零改动；入站与触发解耦。

## 跨平台字段映射对照（核心交付物）

### Gitea（模型可复用）

| 原生事件                                             | action                                       | ref        | commitSha          |
|------------------------------------------------------|----------------------------------------------|------------|--------------------|
| push（ref 前缀 `refs/heads/`）                       | PUSH                                         | strip 前缀 | `after`            |
| push / create（ref 前缀 `refs/tags/`，ref_type=tag） | TAG_CREATED                                  | strip 前缀 | `after`            |
| delete（ref_type=tag）                               | TAG_REMOVED                                  | `ref`      | —                  |
| pull_request opened / updated                        | MERGE_REQUEST_OPENED / MERGE_REQUEST_UPDATED | `head.ref` | `head.sha`         |
| pull_request merged                                  | MERGE_REQUEST_MERGED                         | `base.ref` | `merge_commit_sha` |

### GitHub

| 原生事件                                   | action                                       | ref                     | commitSha                   |
|--------------------------------------------|----------------------------------------------|-------------------------|-----------------------------|
| push（ref 前缀 `refs/heads/`）             | PUSH                                         | strip 前缀              | `after`（`head_commit.id`） |
| push（ref 前缀 `refs/tags/`）              | TAG_CREATED                                  | strip 前缀              | `after`                     |
| delete（tag，after=0）                     | TAG_REMOVED                                  | tag 名                  | —                           |
| pull_request opened / edited / synchronize | MERGE_REQUEST_OPENED / MERGE_REQUEST_UPDATED | `head.ref`              | `head.sha`                  |
| pull_request closed+merged                 | MERGE_REQUEST_MERGED                         | `base.ref`              | `merge_commit_sha`          |
| issue_comment（body=`/retest`）            | COMMAND                                      | 取关联 PR 的 `head.ref` | 取关联 PR 的 `head.sha`     |

tag 统一用 `push` 事件（create 无 sha）；`/retest` 经 `issue_comment` 触发，需二次取关联 PR 的 ref/sha。

### GitLab

| 原生事件                           | action                                       | ref                      | commitSha          |
|------------------------------------|----------------------------------------------|--------------------------|--------------------|
| Push Hook（分支）                  | PUSH                                         | strip `refs/heads/`      | `checkout_sha`     |
| Tag Push Hook（创建）              | TAG_CREATED                                  | strip `refs/tags/`       | `checkout_sha`     |
| Tag Push Hook（删除，after=0）     | TAG_REMOVED                                  | strip `refs/tags/`       | —                  |
| Merge Request Hook opened / update | MERGE_REQUEST_OPENED / MERGE_REQUEST_UPDATED | `source_branch`          | `last_commit.id`   |
| Merge Request Hook merge           | MERGE_REQUEST_MERGED                         | `target_branch`          | `merge_commit_sha` |
| Note Hook（body=`/retest`）        | COMMAND                                      | 取 MR 的 `source_branch` | 取 MR 的 head sha  |

删分支（after=0）`checkout_sha` 为 null，不入触发队列；`/retest` 需取关联 MR 的 ref/sha。

## 触发入口定位

事件态入口与用户态触发表单入口并列平等：拥有独立入参（由 1 派生，含 commitSha / protected 等；`source` 按 2 从 `action`
映射），不复用用户态表单。

两者走同一触发路径（事件态与用户态入参各自映射到底层触发链路），区别仅入参来源。受保护上下文由 `protected`
驱动，机制见 [workflow/09 受保护上下文](../workflow/09-protected-context.md)。

## 跨域契约登记

- **归一化事件动作 `action`（单层枚举）**：取值在本文件定义（PUSH / TAG_CREATED / TAG_REMOVED / MERGE_REQUEST_OPENED /
  MERGE_REQUEST_UPDATED / MERGE_REQUEST_MERGED / COMMAND），各适配层与消费方引用，不另立定义。
- **source**：唯一权威 = 平台受支持的流水线源（`workflow` 拥有），本设计仅映射。
- **provider**：复用 Git 实例类型，不新造枚举。
