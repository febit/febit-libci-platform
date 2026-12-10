---
name: 架构规范（本仓）
description: 本仓后端架构：模块拆分与依赖、分层落法与装配、端点形态、聚合边界与构建命令。
---

# 架构规范（本仓）

> 换项目即失效，是本仓 Specific。本文件只写本仓后端专属内容，不复述通用原理。
> - 分层原理 → [architecture.md](../guides/architecture.md)
> - 领域建模判据 → `AGENTS.md`「设计原则、领域设计」
> - 前端分层 → [spec-libci-ui.md](ui.md)

## 后端模块拆分

| 模块                       | 包根                                                 | 职责                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       | 模块依赖                                                                                          |
|----------------------------|------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------|
| `libci-common`             | `org.febit.libci.platform.{common,domain,jmodel}`    | 共享内核：`common/*` 基建（`jooq` DAO 基类、web / 校验 / Jackson / crypto / Rabbit 命名、活动与审计门面 `Activities`/`Audits`、事件总线）；`domain/*` 共享领域模型与状态枚举；**auth 公共定义**落此：`common/auth`（权限注解 `Permissions`、令牌编解码接口）、`domain/access`（领域访问点 `ProjectAccess`/`SpaceAccess` 等、角色枚举 `ProjectRole`/`ProjectSpaceRole`/`Visibility`）、`domain/auth`（`AppAuth`、主体与资源类型、令牌 VO）；`jmodel` 为 JOOQ 生成代码。etcd 存储与延迟队列不在此模块（见 `libci-workflow`） | —                                                                                                 |
| `libci-boot`               | `org.febit.libci.platform.boot`                      | **auth 与基础设施运行时（独立模块）**：令牌编解码、主体解析、权限校验（`PermissionVerifier` 实现）、Runner 令牌、活动与审计实现、事件总线、crypto、request-id、jOOQ 与 Jackson 定制、Bean 命名，复用 libci-common 的公共定义；账号增删改查与登录端点不在此（见 `libci-console`）                                                                                                                                                                                                                                           | `libci-common`                                                                                    |
| `libci-workflow`           | `org.febit.libci.platform.workflow`                  | 流水线三级状态机、ETCD 存储、守护纠错、清理、调度投影扫描（`/api/v1/workflow/jobs/scheduled`）；同时是**可运行工作流应用**（`LibciWorkflowApplication`，对外只暴露 `/api/v1/workflow/*`）                                                                                                                                                                                                                                                                                                                                  | `libci-common`, `libci-workflow-contract`, `libci-boot`                                           |
| `libci-workflow-contract`  | `org.febit.libci.platform.workflow.contract`         | workflow 的跨模块共享契约：CDC 事件与状态载荷、状态枚举、etcd 键布局；消费方与工作流应用共用，不随服务拆分变化                                                                                                                                                                                                                                                                                                                                                                                                             | `libci-common`                                                                                    |
| `libci-workflow-client`    | `org.febit.libci.platform.workflow.client`           | 由 `febit.boot.rest.client` 从 `workflow.api.*` 生成的 REST 客户端（`Wf*Api`）+ 传输层装配（baseUrl / 集成令牌续签）                                                                                                                                                                                                                                                                                                                                                                                                       | `libci-workflow-contract`（+ 生成期扫描 `libci-workflow` 源码）                                   |
| `libci-runner-coordinator` | `org.febit.libci.platform.runner.coordinator`        | GitLab Runner v4 协议协调端（注册 / Job 拉取 / 日志 / 产物），对外路径为 `/api/v4/*`；另持有 H2 的调度投影存储（`ScheduledJobQueue`）与作业下发通知                                                                                                                                                                                                                                                                                                                                                                        | `libci-common`, `libci-workflow-contract`, `libci-workflow-client`              |
| `libci-console`            | `org.febit.libci.platform.console`                   | 面向全体用户的平台控制面 HTTP API；同时是**可运行应用**（`LibciConsoleApplication`）                                                                                                                                                                                                                                                                                                                                                                                                                                       | `libci-common`, `libci-workflow-client`, `libci-workflow-contract`, `libci-boot`, `libci-clients` |
| `libci-clients`            | `org.febit.libci.platform.clients`                   | 出站 HTTP 客户端（外部 Git 服务 API）                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      | `libci-common`                                                                                    |
| `libci-webhook`            | `org.febit.libci.platform.webhook`                   | 三方 Git 服务入站集成（Webhook 受理 / 验签 / 事件适配与归一化 / 投递记录与自动禁用 / 延迟重试 / 触发发布与消费 / 仓库图落库）                                                                                                                                                                                                                                                                                                                                                                                              | `libci-common`, `libci-workflow-client`, `libci-workflow-contract`                                |
| `libci-integration`        | `org.febit.libci.platform`（+ `integration.config`） | **集成面应用**（`LibciIntegrationApplication`）：装配 boot / libci-runner-coordinator / libci-webhook，承载入站集成与 Runner 协调端；本模块只留应用装配（主类与 `integration/config` 的 Springdoc 配置），端点与业务都落各库模块，不回填                                                                                                                                                                                                                                                                                   | `libci-common`, `libci-boot`, `libci-runner-coordinator`, `libci-webhook`                         |
| `libci-test-support`       | `org.febit.libci.platform.test`                      | 测试夹具：真库扩展、种子数据；供需要真库测试的模块 `testImplementation`                                                                                                                                                                                                                                                                                                                                                                                                                         | `libci-common`                                                                                    |

目录与项目名并非总同名：`libci-webhook` / `libci-runner-coordinator` 的代码在 `../../libci-integration-modules`，Gradle
项目名仍是
`:libci-<name>`（见 `settings.gradle` 的 `integration()` 助手），其余模块目录即 `libci-<name>/`。

模块依赖方向（DAG，禁止反向或成环）：

```text
libci-common ← { libci-boot, libci-workflow-contract, libci-clients, libci-test-support }
libci-workflow-contract ← { libci-workflow, libci-workflow-client, libci-console, libci-webhook, libci-runner-coordinator }
libci-workflow ← libci-boot
libci-workflow-client ← { libci-console, libci-webhook, libci-runner-coordinator }

libci-console（应用）= common + workflow-contract + workflow-client + boot + clients
libci-integration （应用）= common + boot + runner-coordinator + webhook
libci-workflow（应用）= common + workflow-contract + boot
```

`libci-integration` 不直接声明 `workflow-client` / `workflow-contract`，靠子模块传递。

模块依赖的 **权威是 `libci-arch-guard` 的 `PlatformModule` 枚举**，由 ArchUnit 门禁校验，改依赖须同步该枚举，否则测试失败；上表与 DAG 图仅为说明，不参与判定。

应用各自装配所需模块、彼此不直接依赖：`libci-console` 面向 UI 提供控制面 API，`libci-integration` 承载入站 Webhook 与
Runner
协调端，`libci-workflow` 运行流水线状态机。跨模块协作只经契约：调度类调用走 `libci-workflow-client`（HTTP，端点标注
`@Permissions.Internal`），状态变更通知走 MQ（消息与状态载荷由 `libci-workflow-contract` 定义）。

包内沿用分层：`api/`（REST 端点）→ `service/`（业务编排，跨 Repo 多步写与领域状态机命令；装配类以 `*Service` / `*Biz` 命名，同落此包）→
`repository/`（聚合 CRUD，委托 `dao/` 承载 JOOQ DSL）→ `model/`（VO / Form）。单聚合 CRUD 与只读查询由 API 直接调 Repo，不经 Service；
跨聚合编排或领域状态机写入经 Service / Biz。Repo 自带事务与领域守卫，API 直调单聚合写不绕过写入约束。各层职责与基础设施约束见
[architecture.md](../guides/architecture.md)。

### Repository 层（本仓落法）

> 分层的通用判据见 [architecture.md](../guides/architecture.md)「各层职责」；本节只写本仓 Repo 的 **落法与命名**，DTO/VO
> 的构造范式见 [coding-java.md 三、风格](../guides/coding-java.md#三风格)。

`@Repository` + `@RequiredArgsConstructor`；注入 `AppAuth auth`、本聚合 DAO、`Activities`。写路径可为校验/活动富化读别聚合 DAO，但不得写别聚合；跨聚合写由 `*Service` 编排，并经目标聚合自己的 Repo 完成（如项目 OWNER 初始化与清成员经 `ProjectMemberRepo`）。装配边界见「专用禁止项」。

**读路径**——返回 PO 或 PO 集合：

| 方法                 | 形态                                     |
|----------------------|------------------------------------------|
| `require(id)`        | `dao.findById(id)`，缺失抛错             |
| `findXxx(...)`       | 返回 PO，`@Nullable` 标注                |
| `list(filter)`       | 返回 `List<PO>`                          |
| `search(page, filter)` | 返回 `Page<PO>`                        |

> 装配不在读路径内完成，落点见「引用装配」与「专用禁止项」。

**写路径**——事务 + 落库 + 发活动：

```java
@Transactional(rollbackFor = Exception.class)
public ProjectPO patchArchived(Long id, boolean archived) {
    var po = requireActive(id);
    var from = po.getArchived();
    dao.updateArchived(id, archived, auth);
    activities.publish(archived
            ? ProjectArchivedData.builder().toEvent(id, ObjectRef.of(po))
            : ProjectUnarchivedData.builder().toEvent(id, ObjectRef.of(po))
    );
    return requireActive(id);
}
```

| 要素 | 约定                                                                                                                               |
|------|------------------------------------------------------------------------------------------------------------------------------------|
| 事务 | 写方法标 `@Transactional(rollbackFor = Exception.class)`；读方法不标                                                               |
| 前置 | `require(id)` / `requireActive(id)` 取实体，缺失抛 `*_NOT_FOUND`                                                                   |
| 落库 | 经 DAO 写、审计字段由 DAO 统一补；聚合已按业务拆分出 `updateXxx(id, …, auth)` 时**禁 `update(po)` 整行覆盖**，未拆分的简单结构可用 |
| 活动 | 状态变更在写后 `activities.publish(...)`（见 [activities skill](../skills/domain/activities/SKILL.md)）                            |
| 返回 | 写方法默认 `void`（`create` 返回新建 PO 作为真实产出）；不为响应回读。API 需要最新资源时显式调用读路径并经 Assembler 装配；无产出的动作用 `ok()` |

> 整行覆盖会用表单外的旧值回写并发修改的字段，故只对已拆分的聚合禁止。

**命名**：取实体（缺失即抛）`require` / `requireActive`；可空 `findXxx`；分页 `search(page, filter)`；全量
`list(filter)`；单字段更新 `patchXxx(id, value)`；删除 `deleteById(id)`。VO 装配见「引用装配」。

**装配流水线**——谁负责哪一段：

```text
PO ──Assembler.vo(...)──→ 完整 VO ──(Api 层)──→ 补 auth 上下文视图
   Assembler（VO::of + 引用 fill + postProcess）      Api（membership / star）
```

边界红线见[专用禁止项](#专用禁止项)与「聚合边界与跨聚合读取」。

### 引用装配（*Aware + LiteAssembler + *LiteVO）

FK→被引用 VO 的填充走一套固定三件套， **不逐行查**：

| 组件                         | 位置           | 职责                                                    |
|------------------------------|----------------|---------------------------------------------------------|
| `*Aware`                     | `model/aware/` | 接口：`@Nullable getXxxId()` + `setXxx(@Nullable Lite)` |
| `LiteAssembler<A, ID, P, L>` | `assembler/`   | 通用批量填充代理（五函数构造）                          |
| `*LiteVO`                    | `model/lite/`  | 被引用实体的精简快照（无嵌套、无 auth 上下文）          |

```java
public interface SpaceAware {                       // ① 契约：取 id + 回填 lite
    @Nullable Long getSpaceId();
    void setSpace(@Nullable ProjectSpaceLiteVO space);
}

this.delegate = LiteAssembler.<GitRepoAware, Long, GitRepoPO, GitRepoLiteVO>builder()
        .idExtractor(GitRepoAware::getGitRepoId)     // null 表示该对象无需查询
        .liteSetter(GitRepoAware::setGitRepo)
        .lister(gitRepoDao::listByIds)               // 按 id 集合批量查
        .toLite(GitRepoLiteVO::of)
        .keyOf(GitRepoPO::getId)
        .postProcess(gitRepoInstanceAssembler::fillAll)
        .build();
```

`fillAll(collection)`： **收集非空 id → 单次批量查 → 按 id 回填**，避免逐行 N+1；`fill(one)` 是委托 `fillAll` 的便捷方法。

**具体 Assembler 是薄封装**：`@Service` 单例持有一个 `LiteAssembler` 委托，暴露 `fill` / `fillAll`（见 `GitRepoAssembler`、
`ProjectSpaceAssembler`）。新增一种引用填充：

| 步骤 | 动作                                                                                                 |
|:----:|------------------------------------------------------------------------------------------------------|
|  1   | `model/lite/XxxLiteVO` + `of(PO)`（若尚不存在）                                                      |
|  2   | `model/aware/XxxAware` 接口（`getXxxId` + `setXxx`）                                                 |
|  3   | VO `implements XxxAware`，其 aware getter 标 `@JsonIgnore`（不进 JSON，见 `ProjectVO.getProjectId`） |
|  4   | `assembler/XxxAssembler` 构造 `LiteAssembler` 委托并暴露 `fill` / `fillAll`                          |
|  5   | 对应 Assembler 的 `vo(...)` 内部调用 `fillAll(rows)`，API 只调 `assembler.vo(...)`                                                                          |

**Assembler 按对应 VO 归属**：每个公开 VO 有唯一对应 Assembler，提供 `vo(...)` 及形态变体 `adminVO(...)` / `publicVO(...)` / `liteVO(...)`，内部完成 `VO::of`、引用 fill 与 postProcess 链。

| 形态          | 判据                                 | 例                                                    |
|---------------|--------------------------------------|-------------------------------------------------------|
| 引用装配型    | 只查 DAO，无 auth 上下文             | `ProjectSpaceAssembler` / `GitRepoAssembler`          |
| auth 上下文型 | 依赖 `*Authing`（当前用户角色/收藏） | `ProjectMembershipAssembler` / `ProjectStarAssembler` |

> 二者都 `@Service` 单例 + `fillAll` 批量签名；引用型装配收口在对应 `vo(...)` 内，API 只调 `vo(...)` 与 auth 型 `fill` / `fillAll`（先引用后 auth）。Assembler 不得注入 Repo。

### `*Biz` vs `*Service`

同属编排层，按 **入参形态与职责**区分（判据非返回值——二者皆常返回 `IResponse<T>`）：

|        | `*Biz`                                       | `*Service`                                     |
|--------|----------------------------------------------|------------------------------------------------|
| 入参   | **对外契约**：Form / stub                    | **领域对象**：`VarsHeap` / `PipelinePlan` / PO |
| 职责   | 入参准备（planner）、结构化日志、异常转译    | 编排、落库、发活动                             |
| 被谁调 | Api 层                                       | Api 层 **或** Biz                              |
| 依赖   | `*Service` / `*Planner` / 领域 lifecycle     | Repo / 领域 lifecycle / 领域 service           |
| 例     | `PipelineTriggerBiz` / `PipelineTrigger` | `PipelineInitializer` / `ProjectSpaceService`  |

```java
// Biz：吃 Form → planner 准备 → 调 Service → 按成败打结构化日志
public IResponse<PipelineStub> trigger(PipelineTriggerForm form) {
    log.info("[Biz] Pipeline trigger requested repo={} ref={} entry={}",
            form.getGitRepoId(), form.getRef(), form.getEntry());
    var inputs = planner.prepareInputs(form);
    var plan = planner.plan(inputs);
    var result = service.trigger(inputs, plan);      // 领域对象入参
    if (result.isFailed()) {
        log.warn("[Biz] Pipeline trigger failed pipeline={}", result.getData());
    }
    return result;
}
```

**调用方向单向**：`Biz → Service`（`PipelineTrigger` 注入 `PipelineInitializer`）， **Service 不注入 Biz**。

> 事务：Repo 写方法与跨 Repo 多步写的 `*Service`（如 `ProjectSpaceService`）标 `@Transactional(rollbackFor = Exception.class)`；`*Biz` 不标——它编排的是领域生命周期，事务语义由领域保证。
> `@Permissions.Internal` 的 workflow 契约端点吃对外契约（Form / stub）、做日志与响应转译时，可直接调领域 lifecycle 或 Access 门面（`HeartbeatLease` / `HoldoutStore` 等），视为 Biz；`JobApi` 的 cancel / retry 是既有例子，`claim / report / manual*`、`PipelineApi cancel / advance`、`heartbeat / stop / holdout delete` 同属此类。
> **Biz 可有 Service 也可没有**，判据始终是「吃对外契约」；用户态 console 端点仍须经 Service / Biz，不得复用该许可。

### 端点形态与协议镜像

端点形态按 **通道**选，不按模块选：

| 通道                  | 类注解                                | 返回                                             | 例外来源                                                                        |
|-----------------------|---------------------------------------|--------------------------------------------------|---------------------------------------------------------------------------------|
| JSON                  | `@JsonApiMapping` + `IBasicApi`       | `IResponse<T>`                                   | —                                                                               |
| SSE / 文件流 / 二进制 | 裸 `@RequestMapping` 或 `@Controller` | `SseEmitter` / `void` / `ResponseEntity<byte[]>` | 非 JSON 通道不套信封                                                            |
| GitLab Runner v4 协议 | `IGitlabV4Api`                        | `IResponse<T>` 且状态码取协议                    | 镜像外部协议                                                                    |
| 服务间调用            | `@JsonApiMapping` + `IBasicApi`       | `IResponse<T>`                                   | 端点标 `@Permissions.Internal`，客户端由 `libci-workflow-client` 从这些端点生成 |

**服务间调用**：跨模块不直接依赖实现类，调用方注入 `libci-workflow-client` 生成的 `Wf*Api`；端点参数只收标量或
`libci-workflow-contract` 里的共享类型，响应不返回 sealed 接口（客户端无法还原分支）。

**协议镜像**：`runner-coordinator` 的 `/api/v4/*` 端点服从 GitLab Runner 协议——路径段 snake_case、JSON
snake_case、分页走响应头、准入用 `@Permissions.Runner`。这些与 console 的 kebab-case、camelCase、`Pagination` DTO、
`@Permissions.BasicUser` 并存属 **既定差异**，不按漂移处理；console
侧形态见 [web-api](../skills/java/spring/references/web-api.md)「输出形态」。

### 专用禁止项

> 模块 DAG、事务标注与 Repo VO 装配见前述各节；端点注解 `@Permissions.BasicUser` / `.Admin` 的判据见
> [permissions skill](../skills/domain/permissions/SKILL.md)「决策」。

- 端点准入注解不得把 `@Permissions.BasicUser` 与机器主体码（`Runner` / `RunnerJob` / `Internal` / `GitWebhook`）混标：账户命中 `BASIC_USER` 短路即被放行，绕过机器码要求；隔离由 `PermissionCodes.implicitOf` 单一映射保证，端点只取其一。
- Controller 不得直接调 DAO；跨聚合编排与领域状态机写入经对应 `*Service` / 领域 Access 门面，单聚合 CRUD 的落点见前文「包内沿用分层」。
- `@Value` 一律改 `@ConfigurationProperties` record，见 [spring/props](../skills/java/spring/references/props.md)。
- Repo 不得出现 jOOQ DSL，条件与查询下沉 DAO 语义化方法。
- Repo 不得产出 VO 或注入 Assembler；VO 转换与引用装配只在对应 Assembler 的 `vo(...)` 内完成。
- Assembler 不得注入 Repo 或依赖 api / service 层，避免构造注入环与反向依赖。
- 超管域端点只看 `api/admin` 包：包内只允许 `@Permissions.Admin` / `Maintenance`，包外不得出现 `@Permissions.Admin`
  ——超管端点散落会与 `BasicUser` 域混在一起审阅（门禁见 `libci-arch-guard` 的 `PlacementRulesTest`）。
- `AdminVO` 只允许由 `api/admin` 包内、带 `@Permissions.Admin` 或 `Maintenance` 的端点返回，嵌套在 `IResponse` /
  `Page` / `KeysetPage` / `List` 中同样受约束——管理视图误入普通端点即越权（门禁见 `libci-arch-guard` 的
  `ApiContractRulesTest`）。
- 端点不把 PO 写进协议：`api/` 的字段、参数与返回只认 VO/Form，PO→VO 的装配由对应 Assembler 的 `vo(...)` 承担（门禁见
  `libci-arch-guard` 的 `ApiContractRulesTest`）。
- 端点方法显式声明准入：`@Permissions.*` 或 `@AnonymousApi`（类级亦可）；漏标由 febit-boot 判 `FORBIDDEN_ABSENT`
  并拒绝（运行时见 `MethodPermissionResolvers.resolve`，构建期门禁见 `libci-arch-guard` 的 `ApiContractRulesTest`）。

### 聚合边界与跨聚合读取

判据： **看调用方契约，不看 Repo 读了几张表。** 写路径取数留 Repo，调用方只传领域输入；要求调用方预读别聚合、传 name / path 才算逃逸。

| 情形                                                                                            | 判定                                               | 处理                                                                    |
|-------------------------------------------------------------------------------------------------|----------------------------------------------------|-------------------------------------------------------------------------|
| 同聚合内 FK 取数富化 PO（如 `GitRefRepo.list`）                                                 | 架构允许的 Repo 职责                               | 留 Repo                                                                 |
| `GitRepoRepo.create` 读 `GitInstanceDao` 校验实例存在并取 name 填活动                           | 写路径本职，不算逃逸                               | 留 Repo，调用方只传 `projectId` 与 Form                                 |
| Repo 写方法要求调用方先读别聚合，再传入 name / path 等富化字段                                  | 逃逸：职责外推给调用方                             | 收回 Repo 内部读取，调用方只传领域输入                                  |
| 同名 `*Repo` 跨模块（`GitRefRepo` 在 webhook、`GitRefRepo` 在 console）                         | 不同聚合各自实现（摄取 vs 业务）                   | 不得共用实例 / 逻辑                                                     |

### 测试布局与夹具

需真实外部依赖的用例按归属分档：全栈真库用例只放 `libci-console`，走独立 `integrationTest` 档；模块内真依赖用例留在模块 `test`，如 `libci-console` 的 Dao 真库与 `libci-workflow` 的 etcd 状态机，执行需要 Docker。测试标签、默认 `test` 不跑与门禁命令见 [testing 指南项目附加条款](../guides/testing.md#项目附加条款)。

`AppTestBase` 落在 `libci-console` 的测试源集：`spring-boot-starter-test` 由 `libci-test-support` 以 `api` 发布，模块加一条 `testImplementation project(':libci-test-support')` 即可写 Spring 集成测试。第二个模块需要同类底座时，公共部分下沉到 `libci-test-support` 的 main 源集，模块内只留应用特有的桩与属性开关。

隔离分在配置项与基类桩，改动外部依赖时都要看：

| 位置 | 隔离内容 |
|------|----------|
| `../../libci-console/src/test/resources/application-local-test.yml` | `spring.flyway.enabled=false`、`spring.rabbitmq.dynamic=false`、`spring.rabbitmq.amqp-container.auto-startup=false`、`jetcache.remote.default.type=mem`、关 springdoc |
| `AppTestBase` 的 `@MockitoBean` | etcd `Client`、Rabbit 监听注册表与连接工厂、延迟队列；逐项见 [spring skill](../skills/testing/references/spring.md)「基类预桩清单」 |

> Rabbit 必须桩到 bean、不能只配属性：`@EnableRabbit` 的 registry 在 `ContextRefreshed` 显式 start 容器，绕过 `auto-startup=false`；延迟队列在 febit-commons-rabbit 内部自建容器，不经 registry；队列名如 `workflow.cdc.v1.*` 与开发环境共用，不隔离会消费真实消息。
> `@MockitoBean` 无 `answer` 属性，深桩用 `answers = Answers.RETURNS_DEEP_STUBS`。

**用例地图**

| 模块 | 主要写什么 | 起容器或连库 |
|:-----|:-----------|:-------------|
| `libci-common` | 领域规则、校验器、枚举语义、事件路由，多为表驱动 | 否 |
| `libci-boot` | 令牌编解码、权限校验、活动与审计装配 | 否 |
| `libci-console` | Service、权限、缓存监听、Dao 真库、全栈端点准入（`AppTestBase`） | Dao 真库档与全栈档需要 Docker |
| `libci-clients` | 声明式 HTTP 客户端的请求构造与响应解析 | 否 |
| `libci-workflow` | 状态机、Store、生命周期 | etcd 档需要 Docker |
| `libci-workflow-contract` | CDC 编解码、状态载荷、etcd 键布局 | 否 |
| `libci-workflow-client` | 客户端传输层，令牌获取与续签 | 否 |
| `libci-runner-coordinator` | 任务派发、调度对账、Dao 真库 | 调度队列是进程内 H2；Dao 真库档需要 Docker |
| `libci-webhook` | Webhook 接入与投递顺序、Dao 真库 | Dao 真库档需要 Docker |
| `libci-integration` | 无自有用例，纯装配 | — |

**夹具分层**

| 形态 | 放哪 | 何时升级到它 |
|:-----|:-----|:-------------|
| 内联 builder | 用例方法内 | 单用例、字段少 |
| 私有 static 工厂 | 用例类内 | 同类数据被多个用例复用 |
| Stub 类 | `../../libci-common` | 跨模块共享，测试源集不发布到其他模块 |
| Harness | 被测模块的测试包 | 多个真实对象要按生产拓扑装配 |
| 造数 JSON | `SeedData` | 落库前置数据，见 [containers skill](../skills/testing/references/containers.md) |

数据 PO 与 record 默认用真实对象；字段多到构造调用失去可读性时才 mock，只桩被读的访问器。

**测试件**

| 测试件 | 位置 | 用途 |
|:-------|:-----|:-----|
| `StubValidatorContext` | `../../libci-common` | 不触达真实校验链的 `ConstraintValidatorContext` |
| `JobStub`、`PipelineStub`、`StageStub`、`JobAttemptStub`、`RunnerStub` | `../../libci-common` | 跨模块共享的领域 stub；`JobStub` 可链到 `pipeline()` 与 `stage()`，`StageStub` 有 `toNext()` 与 `toPrev()` |
| `LifecycleHarness` | `libci-workflow/src/test/java/org/febit/libci/platform/workflow/lifecycle/` | 状态机用例按生产拓扑装配，`wire(client)` 归还整条 lifecycle 与各 store |

## 构建命令

`./gradlew build`（全量）、`./gradlew :<module>:test`（单模块测试）、`./gradlew :libci-arch-guard:test`（架构门禁，已含于全量
`test`）、`./gradlew :libci-console:bootRun`（本地运行控制台）、
`./gradlew :libci-integration:bootRun`（本地运行集成面）、`./gradlew :libci-workflow:bootRun`（本地运行工作流）
