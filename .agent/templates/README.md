---
name: 模板索引
description: 脚手架与样例的索引：页面脚手架、前后端范式样例。
---

# 模板索引

> 模板是可复制的参考，不是被直接消费的成品。每个文件头部的 `<!-- -->` / `/* */` 注释块给出本模板必须保留的约束，
> 并在 Related design 指向约束真源，如 [spec-libci-arch](../libci-spec/arch.md) / [spec-libci-ui](../libci-spec/ui.md)；落地删块不删约束。
> 写作类参考结构不在此：Story / 设计 / 升迁 / 索引见 [doc-writing](../skills/doc-writing/SKILL.md)。
> [AGENTS.md 范式样例速查](../../AGENTS.md) 以直链表镜像全部范式样例；新增 / 删除范式样例时须同步该表，页面脚手架仅在本索引登记。

## 落地步骤

1. **脚手架**：复制整文件 → 替换 TODO 与占位符 → 删除顶部注释块。
2. **样例**：照抄命名与接线；头部注释块已标注必须保留的约束与对应设计文档，落地前先读。
3. **多类型 / 增量样例**：按文件头说明把每个 public type 拆到独立文件，或把方法增量并入目标类；不要直接生成第二个同名类。

占位符统一用 `{{...}}`，实体名统一用 `Xxx`：

| 占位符 | 替换为 |
|---|---|
| `{{basePackage}}` | 项目 Java 根包 |
| `{{appModule}}` | 目标业务模块包名 |
| `{{idType}}` | 实体主键类型，与 jOOQ PO 一致 |
| `{{clientModule}}` | 出站客户端所属模块包名 |
| `{{resourceType}}` | 与 `XxxAccess.resource()` 一致的 `ResourceType` 常量 |
| `{{createdActivityType}}` / `{{updatedActivityType}}` | 与事件对象类型匹配的 `ProjectActivityType` 常量名 |
| `{{idFixture}}` / `{{ownerIdFixture}}` | 测试主键 fixture 表达式，如 `11L` 或 `UUID.fromString(...)` |

前端 `XxxApi` / `XxxVO` / `xxxSchema` 与 `AdminScope.Xxx*` / `ProjScope.Xxx*` 都是显式待替换项。权限常量只在
`admin-scopes.ts` / `project-scopes.ts` 铺平表中新增；项目权限码还须与后端 `AccessVO` 对齐，页面不调用
`adminCode(...)` / `memberCode(...)` 构造字面量。

## 一、前端页面脚手架

| 我什么时候用                  | 文件                                                      | 演示什么                                                                                                   |
|-------------------------------|-----------------------------------------------------------|------------------------------------------------------------------------------------------------------------|
| 新建列表页                    | [list-page.vue](frontend/scaffolds/list-page.vue)         | 标准列表页：`section`→`.libci-panel--table` flex 链防塌陷 / `LcTableView` / `ActionButton`+`confirm`       |
| 新建编辑抽屉                  | [edit-drawer.vue](frontend/scaffolds/edit-drawer.vue)     | 标准编辑抽屉：`useFormModel` + `LcFormDrawer` + `useFormAction` + 草稿两要素（`featureKey`+稳定 `id`）     |
| 新建创建抽屉                  | [create-drawer.vue](frontend/scaffolds/create-drawer.vue) | 标准创建抽屉：无 entity 入参、`load()` 重置、`draft.id` 稳定常量、`build` 跨字段重塑 |
| 新建设置 / 配置页（常驻表单） | [form-page.vue](frontend/scaffolds/form-page.vue)         | 标准页面常驻表单：手动接 `LcFormDraftRestoreBar` + `LcFormErrorTip`（抽屉由 `LcFormDrawer` 自动挂）        |
| 新建详情 / 非表格页           | [panel.vue](frontend/scaffolds/panel.vue)                 | 标准内容面板（非表格页）：`useFetch` 内联三态（`WidgetState` loading/error/empty）+ flex 链防塌陷          |

## 二、前端范式样例

>
判据归属列给出该范式由哪篇持有；对应设计见 [interface-naming.md](../../doc/design/mechanisms/console-ui/interface-naming.md)、[principles.md](../../doc/design/mechanisms/console-ui/principles.md)。

| 我什么时候用             | 文件                                                              | 演示什么                                                                                                                  | 判据归属         |
|--------------------------|-------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------|------------------|
| 组件 prop / emit 命名    | [naming.vue](frontend/samples/naming.vue)                         | 布尔肯定式、`v-model` 分层（`value` / `show` / `visible`）                                                                | interface-naming |
| 取数与动作               | [data-action.vue](frontend/samples/data-action.vue)               | `useFetch` / `useMutation`、`errorsToCaller` 归属性、`onSuccess(data, vars)`、`confirm` 破坏动作                          | interface-naming |
| 设置面板                 | [settings-panel.vue](frontend/samples/settings-panel.vue)         | 左标签分区：标题头部 + `.libci-form-field-label` + `--form-label-width`；草稿两要素、`errorsToCaller` 单一出口、保存      | spec-libci-ui    |
| 权限门控                 | [permission.vue](frontend/samples/permission.vue)                 | `ProjScope` + `can(code)` / `v-can`；管理区改用 `AdminScope`，用户↔运维物理隔离                                       | principles       |
| 区块状态呈现             | [widget-state.vue](frontend/samples/widget-state.vue)             | 非表格区块状态呈现（`WidgetState`）：`kind` 三态 / `:error` 按 `error.<code>` 解析 / `:retry` 统一重试 / 禁 `NAlert` 自绘 | principles       |
| i18n 键命名              | [i18n-keys.vue](frontend/samples/i18n-keys.vue)                   | 顶层封闭集、`@:` 复用、叶子即字符串、双语文案结构一致                                                                     | i18n-keys        |
| 前端护栏测试             | [test-guardrail.test.ts](frontend/samples/test-guardrail.test.ts) | 纵向切片：扫源码断言红线零出现 + 覆盖率自检                                                                               | testing          |
| 跨字段表单校验           | [form-cross-field.vue](frontend/samples/form-cross-field.vue)     | `constraints` / `ConstraintRule`：A=B、至少填一个等字段间一致性，与单字段规则互补                                         | validation       |
| 选枚举 / 字典 / 远程选项 | [selector.vue](frontend/samples/selector.vue)                     | `EnumSelect` 接 `ENUMS` / 远程选项喂 `NSelect`；枚举与字典须走 `EnumSelect`，勿手搓                                       | spec-libci-ui    |

## 三、后端分层样例

> 对应设计：本仓模块与依赖见 [spec-libci-arch.md](../libci-spec/arch.md)
> ，分层落点见 [spec-libci-arch-scaffold.md](../libci-spec/arch-scaffold.md)。分层为
> `api → (biz/)service → repository → dao(jOOQ)`。

### 3.1 分层骨架

| 我什么时候用         | 文件                                                     | 演示的分层                                                                                                        | 约定归属            |
|----------------------|----------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------|---------------------|
| Web / API 入口层     | [backend/api.java](backend/api.java)                     | `*Api`：`@JsonApiMapping` + `IBasicApi.ok()`、权限、只读直达 Repo                                                 | 分层边界            |
| 权限枚举             | [backend/access.java](backend/access.java)               | `*Access` implements `Access`，定义于 `domain.access`；与 `*Authing` 分处两包                                     | permissions         |
| 权限层               | [backend/auth.java](backend/auth.java)                   | `*Authing` 鉴权入口、`ensure(access, id)`、用户↔运维物理隔离                                                      | permissions         |
| 业务编排             | [backend/service.java](backend/service.java)             | `*Service`：事务边界、跨 Repo 多步写                                                                              | 事务边界            |
| Biz 编排             | [backend/biz.java](backend/biz.java)                     | `*Biz`：动作导向、吃对外契约、不标事务、委派领域服务                                                              | 事务边界            |
| 持久化（Repository） | [backend/repository.java](backend/repository.java)       | 单聚合 CRUD、禁 jOOQ DSL、返回 PO 不装配 VO                                                                       | 分层边界 / 事务边界 |
| 持久化（DAO）        | [backend/dao.java](backend/dao.java)                     | `BaseReadWriteDao`、jOOQ DSL 唯一层、语义化方法                                                                   | 分层边界            |
| 列表筛选             | [backend/filter.java](backend/filter.java)               | jOOQ `SearchForm` `*Filter`：`@Equals`/`@In`/`@Contains`/`@GreaterThan`/`@LessThan` + `@OrderMappingBy` 排序白名单 | validation          |
| 列表排序白名单       | [backend/order-mapping.java](backend/order-mapping.java) | `*OrderMapping`，被 `*Filter` 的 `@OrderMappingBy` 引用                                                           | 排序防注入          |
| DTO 模型             | [backend/model.java](backend/model.java)                 | `*Form` 入参 / `*VO` 出参、`of(po)` 工厂、`@Data` 禁令                                                            | coding-java         |
| 配置层               | [backend/config.java](backend/config.java)               | `@ConfigurationProperties` record，禁 `@Value`                                                                    | spring/props        |
| 引用装配             | [backend/assembler.java](backend/assembler.java)         | Aware + LiteVO + `*Assembler`：FK→引用快照批量回填，杜绝 N+1                                                      | 装配流水线          |

### 3.2 支撑构件

| 我什么时候用        | 文件                                                     | 演示的构件                                                                                                           | 约定归属        |
|---------------------|----------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------|-----------------|
| 错误定义            | [backend/errors.java](backend/errors.java)               | `XxxErrors` implements `IErrors`：每类错误=HTTP 状态+日志级，`XxxErrors.X.exception("msg {0}", arg)`                 | 异常归一        |
| 领域枚举            | [backend/domain.java](backend/domain.java)               | `Valued<String>` + `@JsonValue`：序列化只吐业务编码，行为内聚枚举内                                                  | 命名 / 构造形态 |
| 出站 HTTP 客户端    | [backend/client.java](backend/client.java)               | `{{clientModule}}` `@HttpExchange`：与入站 `*Api` 同名但方向相反，返回 `IResponse<T>`                                | 分层边界        |
| 分层测试            | [backend/test.java](backend/test.java)                   | JUnit 5 直接构造被测对象 + Mockito `verify`；注释给出 `AppTestBase` / `@MockitoBean` 集成测试扩展                 | testing         |
| 项目动态 / 活动发布 | [backend/activity.java](backend/activity.java)           | `Activities` + `*Data.builder().toEvent(...)`：Repo 单聚合写副作用、`publish` / `publishAfterCommit`                 | activities      |
| 活动事件定义        | [backend/activity-data.java](backend/activity-data.java) | `*Data` record + Builder implements `ProjectActivityDataBuilder`：`toEvent(projectId, ObjectRef)` 固定项目与对象维度 | activities      |

## 四、参照关系

模板的字段 / 类型 / 命名 / 约束都有上游真相，改前先认清参照谁。

**schema 真相链**：`db/migration/V*.sql`（DDL）→ jOOQ codegen →
生成 `jmodel.{po,record,table}`（`XxxPO` / `XxxRecord` / `TXxx`）。PO/Record/Table 是 DDL 的强类型投影， **禁手改**，改 DDL
后重新 codegen；模板里的 `XxxPO` / `TXxx` / `T.Columns.*` 多源自此。

**各模板主要参照**（未单列者默认参照 PO/Record/Table，即 DDL 经 jOOQ 的投影）：

| 模板                                              | 主要参照                                                                                          |
|---------------------------------------------------|---------------------------------------------------------------------------------------------------|
| `dao.java` / `filter.java` / `order-mapping.java` | DDL（经 jOOQ 列常量 `TXxx.Columns.*` / `T.FIELD`）；Filter 谓语含 `@IsNotNull` 软删默认过滤       |
| `model.java`（VO / Form / LiteVO）                | PO：`of(po)` 映射；Form 镜像 PO 列（排除审计列 id/createdAt/createdBy/updatedAt/updatedBy）       |
| `repository.java` / `assembler.java`              | PO + DAO + LiteVO（批量回填防 N+1）                                                               |
| `api.java` / `service.java` / `biz.java`          | PO 派生（Form / VO / LiteVO）+ 权限（`*Authing` / `*Access`）；`{{idType}}` 见 PO 的 `IEntity<X>` |
| `activity.java` / `activity-data.java`            | PO 身份（`ObjectRef.of(po.getId(), po.getName())`）+ 业务 `*Data` 事件                          |
| `domain.java`                                     | DDL 列值域（离散业务编码，须与列存储值一致）                                                      |
| `access.java` / `auth.java` / `errors.java`       | 权限模型（*Access 枚举 ∈ domain.access，*Authing ∈ 业务包）/ 业务错误模型（不参照 PO/DDL 字段）   |
| `config.java` / `client.java` / `test.java`       | `libci-<module>.yml` / 外部 API 契约 / 被测层（不参照 PO/DDL）                                    |
