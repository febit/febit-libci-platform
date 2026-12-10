---
name: 后端功能扩展起手：本仓
description: 本仓后端功能扩展的强制流程与分层落点。
---

# 后端功能扩展起手：本仓

> 红线与架构契约见 [spec-libci-arch.md](arch.md)—— **改现有单文件不必读本文件**。

## 一、新增 / 大改后端功能的强制流程

### 对齐原则：一致性即守分层契约基线

**对齐的是「分层一致性」，不是「抄某个参照文件」。**

- 参照物只用于对齐 **分层契约基线**——api / biz、service / repository / dao / model / assembler 各层该放什么、依赖方向、装配流水线。
- 基线由一组 **不变量**定义，见 [spec-libci-arch.md](arch.md)「专用禁止项」与「装配流水线」，守住即自由，层内写法不拘。
- 偏离参照但守基线，是被鼓励的简化；复制结构却漏掉禁止项，如 Repo 里写 jOOQ DSL、VO 用 `@Data`，才是真「没对齐」。

> 每层写法见对应 skill；本文件给出跨层落点。

### 强制流程

写代码前按下列步骤对齐分层契约基线；具体写法见对应 skill，可违反项以 arch.md 与 arch-guard 为准。

### 步骤 1：定位功能类型与归属模块

确定功能形态后， **指定归属模块**，不要凭空发明分层：

| 功能类型                        | 归属模块                 | 参照落点                                     |
|---------------------------------|--------------------------|----------------------------------------------|
| 平台控制面 HTTP API，全体用户   | `libci-console`          | `api/` 配 `service/`/`repository/` 与 `dao/` |
| 三方 Git 入站集成，Webhook 受理 | `webhook`                | 受信边界与归一化消息投递                     |
| 流水线状态机 / ETCD 存储        | `libci-workflow`         | `store/` 状态存取与守护纠错                  |
| 账号 / 登录 / 令牌 / 权限校验   | `libci-boot`，独立运行时 | `PermissionVerifier` 实现                    |
| 跨模块共享基础设施 / 领域模型   | `libci-common`           | `common/` / `domain/` / `jmodel/`            |

> 模块依赖是 DAG，见 [spec-libci-arch.md](arch.md)「模块拆分」，下层不得依赖上层。

### 步骤 2：写代码前回答以下问题

1. **功能类型？** 新实体 CRUD / 现有实体字段扩展 / 跨聚合动作 / 只读查询
2. **哪个聚合？** 实体归属哪个聚合，决定 Repo / DAO / 装配的边界
3. **端点权限？** `@Permissions.BasicUser`，用于项目区，还是 `.Admin`，用于超管——项目页 **禁** `.Admin`
4. **写路径取数归属？** 留 Repo，调用方只传领域输入，不预读别聚合、不传富化字段
5. **复用哪些基建？** 优先复用，禁止重复造轮子：

   > **先查各层 skill 的「基建地图」**——它们按层分流，即 jooq / spring / lombok / febit / permissions /
   activities，到完整清单与正确用法，此处只列最常用项。

- 端点：`@JsonApiMapping` 配 `IResponse<T>`，见 [spring/web-api](../skills/java/spring/references/web-api.md)
- 入参校验：`@NotNull`/`@NotBlank`/`@Size` 另加本仓约束 `@Slug`/`@Name`/`@EnvName`/
  `@GitCommitSha`，见 [spring/validation](../skills/java/spring/references/validation.md)
- 数据访问：语义化 DAO 方法，见 [jooq/project-dao](../skills/java/jooq/references/project-dao.md)
- 样板消减：`@Builder` / `@RequiredArgsConstructor`，见 [lombok](../skills/java/lombok/SKILL.md)
- 权限运行时：`*Authing.ensure/has`，见 [permissions](../skills/domain/permissions/SKILL.md)
- 活动发布：`activities.publish(...)`，见 [activities](../skills/domain/activities/SKILL.md)

### 步骤 3：逐层落点清单，纵向切片

以一个「新增带 FK 引用的实体 + 对应 CRUD 端点」为例，各层 **该加什么**：

| 层                   | 落点                                                                      | 关键约束                                                                                                                   | 用法 / 扩展触发                                                                                                        |
|----------------------|---------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------|
| `api/`               | `XxxApi`，用 `@JsonApiMapping`，配 `*CreateForm`/`*UpdateForm` 与 `XxxVO` | 项目区 `@Permissions.BasicUser`；VO 禁 `@Data`，理由见 [coding-java 一、空安全](../guides/coding-java.md#一空安全分层策略) | [spring/web-api](../skills/java/spring/references/web-api.md)                                                          |
| `biz/` 或 `service/` | 入参 Form/stub → `*Biz`；领域对象 → `*Service`                            | 调用方向 **Biz → Service 单向**；跨 Repo 多步写才标 `@Transactional`                                                       | [spec-libci-arch](arch.md)「`*Biz` vs `*Service`」                                                                     |
| `repository/`        | `XxxRepo`，标 `@Repository`                                               | 读走统一 `fillAll` 装配；写经 DAO 语义化 `updateXxx` 与 `activities.publish`；**禁 jOOQ DSL**                              | [spec-libci-arch](arch.md)「Repository 层」                                                                            |
| `dao/`               | `XxxDao`，JOOQ DSL 唯一层                                                 | 语义化 `listBy`/`page`/`updateXxx`；审计形参 `AuthSubject` 统一补 by 字段；禁裸 SQL                                        | [jooq/project-dao](../skills/java/jooq/references/project-dao.md)                                                      |
| `model/`             | `XxxVO` / `XxxForm` / `XxxLiteVO` / `XxxAware` / 枚举                     | VO 用 `@Builder`/record；出参字段不标 `@lombok.NonNull`，与 `VO::new` 构造器引用冲突                                       | [coding-java 三、风格](../guides/coding-java.md#三风格)                                                                |
| `assembler/`         | 引用型 / auth 上下文型                                                    | 引用型只查 DAO，归 **Repo 层**；auth 上下文型依赖 `*Authing`，归 **Api 层**                                                | [spec-libci-arch](arch.md)「引用装配」                                                                                 |
| `validation/`        | 何时新增约束，维度②                                                       | 多 Form 复用同一字符集规则 → 抽 `@Xxx` 配 `ValidateUtils` 与前端镜像；一次性/纯标准/跨字段 → 勿抽                          | [spring/validation](../skills/java/spring/references/validation.md)「扩展触发」                                        |
| `db/migration/`      | DDL                                                                       | 审计块 / 软删 / 列默认按「有人为操作主体」条件式；唯一索引谓词与迁移定义一致                                              | [database](../guides/database.md)                                                                                      |
| 前端配套             | `api-dsl` client 与页面                                                   | `defineApi` + factories 生成类型安全 client，编译期校验端点与字段                                                          | [frontend/vue/api-dsl](../skills/frontend/vue/references/api-dsl.md)、页面起手见 [spec-libci-ui-scaffold](scaffold.md) |

> 各层协作的装配流水线，以及集合路径与单实体路径走同一套 `fill` 的要求，见 [spec-libci-arch](arch.md)
> 「Repository 层」。

### 步骤 4：跨聚合读取判据

判据见 [spec-libci-arch](arch.md)「聚合边界与跨聚合读取」：看调用方契约，写路径取数留 Repo，调用方不预读别聚合。

### 步骤 5：前端配套

后端端点落地后：

1. 前端经 `api-dsl` 生成类型安全 client。
2. 按 [spec-libci-ui-scaffold.md](scaffold.md) 起手页面。
3. 新增页面同步侧边栏入口。

- 约束：后端新增端点需重新编译部署后才可用。
  - 优先复用已有端点，改权限注解，而不是新增。

### 步骤 6：自检

完成后对照 [spec-libci-arch.md](arch.md)「专用禁止项」逐项检查：

- [ ] 模块依赖未反向，下层不依赖上层
- [ ] 项目区端点未误标 `@Permissions.Admin`
- [ ] Repo 返回 PO，VO 装配在 API 层经 Assembler 完成
- [ ] Repo 无 jOOQ DSL，条件与查询下沉 DAO
- [ ] VO 未用 `@Data`；出参字段未误标 `@lombok.NonNull`
- [ ] 写路径取数留 Repo，调用方不预读别聚合
- [ ] DDL 审计 / 软删 / 默认值按「有人为操作主体」条件式，唯一索引谓词与迁移定义一致

## 二、模块与分层落点

> 模块拆分与依赖的权威定义见 [spec-libci-arch.md](arch.md)「后端模块拆分」，本文件不复举。

包内分层：`api/`，REST 端点，→ `biz/`、`service/`，业务编排，→ `repository/`，聚合 CRUD，委托 `dao/`，→ `model/`，VO 与 Form。
**只读查询 `api/` 可直接 → `repository/`，不经 `biz/`**。

> 各层的具体 **用法**与 **扩展触发**归对应 skill，见上表「用法 / 扩展触发」列；本文件只负责把它们 **串成纵向切片**，不重复各
> skill 的内容。
