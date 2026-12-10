---
name: Webhook 接入：通用事件模型（GitEvent）
description: 通用 Webhook 事件 GitEvent 的类型层级、方言与取舍。
---

# Webhook 接入：通用事件模型（GitEvent）

> 对齐 Story：[06-webhooks](../../../story/organization/06-webhooks.md)（场景 2 的归一化中间产物、内部领域对象节）
> 配套：[01-integration.md](01-integration.md)（IO 适配器边界）、[03-trigger-payload.md](03-trigger-payload.md)
> （触发消息：指令与变量下沉于触发侧）

## 它是什么

- `GitEvent` 是「不同来源的 webhook 事件」的 **统一封装**，与下游用途无关，命名不含 trigger。
- 它不是单一胖记录：事件按**种类（kind）**分化为类型化实现，每个种类自持其语义字段。来源无关靠方言（适配器）保证，种类无关靠
  sealed 层级保证。
- 它是 IO 适配器对内的规范化输出，是「方言」翻译的收口产物；贫血（无行为），派生/归一逻辑外置。

## 类型层级（贫血 + sealed + 嵌套值对象）

- **建模纪律**：对齐真实 payload 的丰富嵌套值对象，跨 Gitea / GitLab / GitHub 抽共性稳定字段；信息要足（勿裁空心壳）、层次用嵌套值对象而非平铺原始值、命名取三平台共识词，大小写风格不作约束。类型与字段构成以代码为准，本文只定归一化规则与不变量。
- **共享值对象**：Repository / EventActor / Ref / Commit / CommitAuthor 跨所有事件复用、与来源无关；`visibility` 归一
  Gitea private ↔ GitLab PUBLIC / PRIVATE / INTERNAL；提交只保留单条 headCommit 与 `totalCommits` 统计，不含 commits 列表。
- **事件上下文**：嵌套于每条事件，携带投递目标、所属项目、发送者与去重键；刻意不扁平化——扁平后 `action` 会与 JSON 判别子重名。
  下游据上下文取投递归属，不反查配置行。
- **事件族**：事件按种类分 push / tag / 合并请求三族；只收终值，是纯数据载体、零行为。

不变量：

- **ref 一律完整**（`refs/heads/x` / `refs/tags/x`）：过滤规则与受保护 ref 都按完整 ref 书写匹配，kind 与短名由消费侧按前缀派生。
- **`sha == null` 表示该 ref 已不存在**（删除或无提交）；来源以全 0 sha 表达删除时由适配器归一为 null，消费侧不必识别全 0。
- **分支统一为 target（目标）/ source（源）**：GitLab 的 source / target_branch、Gitea / GitHub 的 base / head 归一到这里。
- **MR 的 `target.sha` / `source.sha` 只承载对应分支当前 tip**：来源只给 diff / merge-base 语义的 sha 时留 null，不把另一种概念
  塞进同名字段。
- **`mergeCommitSha` 只在已合并时填充**：未合并时来源给的是预览值，适配器丢弃。
- **判别子是细粒度 `action`，不是 `kind`**：`push` / `tag_created` / `tag_removed` /
  `merge_request_opened|updated|merged`；
  切勿按 action 1:1 拆类型。
- **去重键**：由事件号与动作派生；来源不发送投递号（本地重放 / 合成事件）时取随机值，此时去重键不成立。
- **派生字段统一注入**：去重键、受保护上下文与代际等派生值由上下文统一计算后注入，避免绕过推导。

## 它怎么变：报案人 / 结论

- **报案人**：入站服务只把来源载荷翻译为原始事实（提供方 / 仓库 / 发送者 / 动作 / 引用 / 受保护引用 / 投递号），装配上下文与事件；
  不推导去重键、不套领域规则、不碰未类型化散列字段。不设多态适配器接口——翻译逻辑内聚在按来源分族的服务里，新增来源等于新增同族服务。
- **结论**：去重键、受保护上下文与代际由事件上下文的无状态派生逻辑从原始事实算出，事件保持纯数据。
- **出站**：入站服务只返回译好的事件（无副作用、不落库、不投递）；端点 **先**落投递记录、**再**发一次进程内总线，MQ 转发与
  归档都是总线订阅者，不并排调用。投递行自带上下文、不依赖反查——消费者可能比它更快。

## 方言（来源 → 通用）

- 方言 = 每个来源（Gitea / GitLab …）把特有载荷翻译为对应 **种类**的事件：以原始事实装配上下文（派生值由统一逻辑计算），
  再装配事件载荷。新来源照此填表，不复用彼此逻辑。
- 本设计仅覆盖 **单向（来源 → 通用）**。通用事件如何「说回」某来源（重放 / 跨平台转发 / 测试回灌）用途未定，不设计。
- 报案人交代原始事实的规范（以 Gitea 实证，字段名用三平台共识）：
  - `provider` ← 绑定阶段产出的 `git_instance.kind`（同一次读取也校验了仓库 path）；`repository` ← 仓库稳定身份子集（`id`/
    `fullPath`/`name`/`url`/
    `defaultBranch`/`visibility`/`description`）
  - `sender` ← 操作人（`id`/`login`/`name`/`email`/`avatarUrl`/`url`）
  - `action` ← 来源事件类型（push / tag push / merge request …）
  - ref 一律用 **完整 ref**（`refs/heads/x` / `refs/tags/x`）：分支/Tag 过滤规则（`refsInclude`/`refsExclude`）与受保护 ref
    都按完整 ref 书写与匹配；ref 的 kind 与短名由消费侧按前缀派生
  - push（分支）：`branch` ← `Ref(ref=完整 ref, sha=after)`（after 全 0 = 删除该 ref → sha 归一为 **null**）；`before` ←
    `before`（全 0 视为 null）；`forced`/`totalCommits`/`headCommit` ← 载荷字段；删除照常产事件（sha 为
    null），触发侧据此判定不可触发、归档据此删 ref
  - push（标签）：产 `TagEvent`——`tag` ← `Ref(ref=完整 ref, sha=after)`；删除（after 全 0）时 `action = tag_removed` 且
    sha=null
  - MR：`target`/`source` ← `Ref(补全为 refs/heads/x, 分支 tip sha)`（Gitea/GitHub 的 base/head、GitLab 的
    target_branch/source_branch 都归一到这里）；`id`/`iid`/`title`/`body`/`state`/`draft`/`webUrl`/`createdAt`/
    `updatedAt`/`mergedAt` ← 载荷字段；`mergeCommitSha` ← 载荷字段，但 **仅未合并态丢弃**
  - MR 动作 → 事件动作：`opened` → `merge_request_opened`；`edited`、`synchronized`（源分支新提交） →
    `merge_request_updated`；`closed` 且 `merged`/`merged_at` 为真（Gitea 合并即以 closed 上报） → `merge_request_merged`；未合并的 `closed`、`reopened` 无对应动作，不产事件
  - ref 的 `create` / `delete` 事件（按 `ref_type`）：tag → `TagEvent`（`tag_created` / `tag_removed`，ref 补全为
    `refs/tags/x`）；branch 的 delete → 以「push + sha=null」表达（归档删 ref、触发侧跳过）；branch 的 create
    无对应动作，不产事件（避免凭空触发流水线，新分支待首次 push 入目录）
  - 受保护引用判定 ← 仓储解析结果（原始事实；标签恒受保护由事件上下文的结论处理，报案人不预判）
  - 事件号 ← 来源投递号，原样透传：Gitea `X-Gitea-Delivery` / GitHub `X-GitHub-Delivery` / GitLab `Idempotency-Key`
    （17.4+，重试稳定）或 `X-Gitlab-Event-UUID`；不发送（如本地重放 / 合成事件）时为空，去重键取随机值且不再成立

## 为什么这样（取舍）

- **类型化事件模型（而非单一散列记录）**：数据质量在类型层保障，脏数据无法混入未类型化字段；平台特异的散列扩展字段不进入通用模型。
- **分层事件族**：消费者按接口做路由 / 过滤，按种类做穷尽匹配（trigger 取 push 的前后状态、MR 的源 / 目标）；新增种类必须显式处理，无遗漏分支。
- **派生结论收口于事件上下文**：派生逻辑单点收口、可单测、可审计；排除反序列化与生产者绕过推导的裂缝。
- **丢弃手动触发与变量注入字段**：它们只服务于触发链路，非通用事件，下沉触发侧。
- **丢弃平台特异散列扩展**：其承载字段已全部类型化进各事件；个别来源特异扩展待出现时再决策，不预先设计。

## 边界

- 不持有流水线执行真相（归 workflow）。
- 不包含「通用 → 来源」回放 / 转发：下游用途未定，不设计。
- 序列化：事件以动作为判别子反序列化为具体种类，消息消费侧按种类穷尽匹配。
- 与 [03-trigger-payload.md](03-trigger-payload.md) 的关系：本对象是与下游用途无关的通用事件；03 在其上叠加触发消息（指令、
  `ext`、MQ 拓扑）。
- **不设归一化 / 信封中转层**：派生身份收口于事件上下文的统一逻辑，入站适配器直接装配；不再引入一套事件标准化与信封对象（拆东墙补西墙反模式）。
