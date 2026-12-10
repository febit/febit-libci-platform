# AGENTS.md — febit-libci-platform

CI/CD Platform。多模块 Gradle 后端 Java/Spring Boot/JOOQ + Vue 3 前端 TS/Pinia/Naive UI。运行时 etcd 为状态真相、PostgreSQL
为读模型、RabbitMQ 承载事件。

## 纪律

1. 先判任务类型，加载路由表全部命中行的必读。
   - 续作、增量、refactor 同样适用，不豁免。
2. 改前按高频清单预扫，改后按快速自检核对。
   - 两者只是红线摘要，权威在指南正文。
3. 不预读指不提前通读全部指南，不等于跳过命中行。

## 高频踩坑清单

改码前按场景预扫相关红线。

| 场景      | 踩坑                         | 红线                                                                                                                                                                                                                 |
|-----------|------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 前端>布局 | Table 塌陷                   | Table 容器须保证 flex 链完整，父级高度未撑开会导致表格高度为 0、渲染空白。                                                                                                                                           |
| 前端>布局 | 窄屏断点白写                 | 只支持 ≥1280px：`html{min-width:1280px}` 兜底 + 文档横向滚动<br>媒体查询判视口不判布局宽度，窄窗会命中并把窄版塞进 1280px 画布<br>禁写 `@media (width <= …)`，见 [spec-libci-ui](.agent/libci-spec/ui.md) |
| 前端>UI   | 页面样式不统一               | 新页面对齐 `GitInstances.vue`/`GitRepos.vue` 的一致性基线，允许简化；抽屉表单字段用 `LcFormItem` 的 `path` 绑定错误、宿主 `provide(LC_FORM_MODEL_KEY, form)`（纯单控件不额外包容器）。 |
| 前端>权限 | 权限码自行编造               | 项目权限码须与后端 `AccessVO` 一致，并铺平到 `project-scopes.ts` 的 `ProjScope`；管理区使用 `admin-scopes.ts` 的 `AdminScope`（`admin:*` 为前端专属码）。页面不得调用 `adminCode`/`memberCode` 构造字面量；Admin 用 `@Permissions.Admin`、项目页用 `@Permissions.BasicUser`。 |
| 前端>工程 | import `.vue` 不带后缀       | 引入 `.vue` 组件必须带后缀：`import X from '@/components/X.vue'`。                                                                                                                                                   |
| 前端>导航 | 新增页面漏加侧边栏           | 新增页面须在 Layout 菜单源数组注册 `ProjectHomeLayout.navGroups` / `AdminAreaLayout.navGroups`，否则侧边栏无入口。                                                                                                   |
| 前端>组件 | 不使用已有封装               | 列表/选择器/字典/写操作须复用 `ActionButton`/`LcFormDrawer`/`useMutation`/`enum*`/`LcTableView`；`ActionButton` 用于独立动作入口，抽屉内紧凑按钮可用 `NButton`/`PopConfirm`。                                                                                                          |
| 前端>Vue  | 传值被固化成快照             | 模板内直接传 `computed` 值即可；仅当该值在渲染之外被捕获（setup 构造的配置对象 / `h()` 参数）时才传 getter `() => state`。                                                                                           |
| 前端>模板 | 插槽名不匹配                 | 具名插槽名必须存在，写错名字会静默丢弃内容且不报错。                                                                                                                                                                 |
| 前端>样式 | scoped 样式在 teleport 失效  | teleport 到 body 的组件样式不能用 scoped，须用非 scoped 全局 `<style>` 加 `libci-` 前缀。                                                                                                                            |
| 前端>样式 | 主题覆盖写进 scoped 块       | scoped 里 `:global(前缀) .rest` 被截断成裸 `[data-theme=dark]` 落到 `<html>`，样式静默失效<br>主题覆盖须用组件内非 scoped `<style>`，见 [coding-vue-ts](.agent/guides/coding-vue-ts.md)                         |
| 前端>样式 | 压 Naive 规则进 @layer       | Naive 的 `.n-*`、`:where()`、`[data-theme]` 留 unlayered，进层即输给运行时 CSS<br>裸 `.n-*` 加 `.libci-app` 前缀并挂 `<html>`，见 [spec-libci-ui](.agent/libci-spec/ui.md)                                    |
| 前端>表单 | NInputNumber 用于 ID         | 用 `NInputNumber` 录入 ID 须加 `:show-button="false"` 与 `:keyboard="{ ArrowUp:false, ArrowDown:false }"` 防误改，见 [spec-libci-ui](.agent/libci-spec/ui.md)                                                    |
| 前端>操作 | 破坏操作未加 confirm         | 破坏性操作须加 `confirm:true` + `confirmTitle` 二次确认，不得直接执行。                                                                                                                                              |
| 前端>图标 | 品牌图标库选错               | 品牌类图标不能用 lucide，须用 simple-icons 取 SVG path 与品牌色 hex，见 [spec-libci-ui](.agent/libci-spec/ui.md)                                                                                                |
| 前端>图标 | loading 字形各写一套         | 区块内容位 `LoadingBars`、按钮/下载 `LoadingDotsFade`、live/手势 `LoadingDots`；`NSpin` 只作 `:show` 遮罩（权威：spec-libci-ui 加载指示）。                                                                          |
| 前端>Vue  | v-model 契约分型             | Naive 叶子组件 `NInput`/`NSelect` 用 `v-model:value`；自定义包装 `UserSelect`/`EnumSelect`/defineModel 用裸 `v-model`；`LcFormDrawer` 用 `v-model:show`。                                                                 |
| 跨端>API  | 后端新增端点不能前端立即可用 | 新增后端 Controller 端点后前端不能立即调用，须重编译部署；优先复用已有端点改权限注解。                                                                                                                               |
| 后端>落库 | 敏感值明文入库               | `masked` / `file` 变量须以密文落 `job_plan.vars`，keyRef 随密文对象存放，不设独立 `encryption_key` 列；范式见 database 指南「敏感列加密」。                                                                          |

## 设计原则

总纲。编码、命名、选型、分层时主动贯彻，不被动满足红线。展开归对应指南。

- 命名：自解释、语义精确、同概念全仓统一。见 [coding-java 二、命名](.agent/guides/coding-java.md#二命名)、[clean-code / naming](.agent/skills/clean-code/SKILL.md)。
- 领域设计：聚合边界、状态机、权限模型对齐 GitLab/GitHub/Jenkins 行业范式。
- 分层：边界不越界。判据见 [architecture](.agent/guides/architecture.md)。
- 测试：依赖可注入、副作用收敛、关键契约有测试。见 [testing](.agent/guides/testing.md)。
- 健壮：错在该响处响、炸该炸处炸。判据见 [reliability 二、健壮性设计原则](.agent/guides/reliability.md#二健壮性设计原则)。

## 按场景必读

本文件是唯一常驻入口。
命中所有相关行，逐行加载必读，多任务取各行并集。
下表是场景→文档的唯一路由权威。
每项须为可跳转链接，只写成纯文本会加载不到。

| 任务                                            | 必读                                                                                                                                                                                     | 用到才读                                                                                                                                                                                                                                                                                                                                                                                                    |
|-------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 写/改 Java 后端                                 | [coding-java](.agent/guides/coding-java.md) + [architecture](.agent/guides/architecture.md) + [spec-libci-arch](.agent/libci-spec/arch.md) + [reliability](.agent/guides/reliability.md) | [febit](.agent/skills/java/febit/SKILL.md) IResponse/IErrors；[jooq](.agent/skills/java/jooq/SKILL.md) DAO/方法/筛选/upsert；[lombok](.agent/skills/java/lombok/SKILL.md) 消样板/Builder；[spring](.agent/skills/java/spring/SKILL.md) Bean 装配 / 配置属性 / Web 端点 / 入参校验；[delay-queue](.agent/skills/infra/delay-queue/SKILL.md) 延迟队列；[scheduling](.agent/skills/infra/scheduling/SKILL.md) 周期任务 |
| 写/改前端页面                                   | [coding-vue-ts](.agent/guides/coding-vue-ts.md) + [spec-libci-ui](.agent/libci-spec/ui.md)                                                                                               | [frontend](.agent/skills/frontend/SKILL.md) 分流入 [naiveui](.agent/skills/frontend/naiveui/SKILL.md)；[vue](.agent/skills/frontend/vue/SKILL.md)；[ts](.agent/skills/frontend/ts/SKILL.md)                                                                                                                                                                                                                 |
| 改全局样式 / 主题 / 样式归属                    | [spec-libci-ui](.agent/libci-spec/ui.md) 样式所有权                                                                                                                                      | [coding-vue-ts](.agent/guides/coding-vue-ts.md) 一.1 teleport 与非 scoped 块                                                                                                                                                                                                                                                                                                                                |
| 写/改 i18n 文案 / 迁移 key                      | [coding-vue-ts](.agent/guides/coding-vue-ts.md) + [i18n-keys](.agent/guides/i18n-keys.md)                                                                                                | [ts](.agent/skills/frontend/ts/SKILL.md) i18n 参考                                                                                                                                                                                                                                                                                                                                                          |
| 写/改 枚举 / 字典                               | —                                                                                                                                                                                        | [enum-dictionary](.agent/skills/domain/enum-dictionary/SKILL.md)                                                                                                                                                                                                                                                                                                                                            |
| 写注释 / Javadoc / 公共 API                     | [code-comment](.agent/guides/code-comment.md)                                                                                                                                            | [clean-code](.agent/skills/clean-code/SKILL.md)                                                                                                                                                                                                                                                                                                                                                             |
| 写好代码正向范式                                | —                                                                                                                                                                                        | [clean-code](.agent/skills/clean-code/SKILL.md)                                                                                                                                                                                                                                                                                                                                                             |
| 审计/加固存量代码                               | —                                                                                                                                                                                       | [clean-code](.agent/skills/clean-code/references/health-and-anti-rot.md) 脆弱点与腐化的成因与特征                                                                                                                                                                                                                                                                                                                      |
| 改库表                                          | [database](.agent/guides/database.md)                                                                                                                                                    | [jooq](.agent/skills/java/jooq/references/codegen.md) codegen                                                                                                                                                                                                                                                                                                                                               |
| 用 febit 工具库                                 | —                                                                                                                                                                                        | [febit](.agent/skills/java/febit/SKILL.md)                                                                                                                                                                                                                                                                                                                                                                  |
| JSON 序列化 / Jackson 读写                      | [coding-java](.agent/guides/coding-java.md)                                                                                                                                              | [febit](.agent/skills/java/febit/SKILL.md) json 参考                                                                                                                                                                                                                                                                                                                                                        |
| 写测试                                          | [testing](.agent/guides/testing.md)                                                                                                                                                      | [testing](.agent/skills/testing/SKILL.md) 按被测行为选档与运行命令                                                                                                                                                                                                                                                                                                                                          |
| 写/改权限                                       | [coding-java](.agent/guides/coding-java.md) + [architecture](.agent/guides/architecture.md)                                                                                              | [permissions](.agent/skills/domain/permissions/SKILL.md) @Permissions + *Authing + 前端码拼接                                                                                                                                                                                                                                                                                                               |
| 写/改表单字段校验                               | [coding-java](.agent/guides/coding-java.md) + [coding-vue-ts](.agent/guides/coding-vue-ts.md) + [spec-libci-ui](.agent/libci-spec/ui.md)                                                 | [validation](.agent/guides/validation.md)；[ts](.agent/skills/frontend/ts/SKILL.md) 校验文案/i18n                                                                                                                                                                                                                                                                                                           |
| 写/改 Webhook 集成                              | [coding-java](.agent/guides/coding-java.md) + [spec-libci-arch](.agent/libci-spec/arch.md)                                                                                               | [02-generic-event](doc/design/mechanisms/webhook/02-generic-event.md)                                                                                                                                                                                                                                                                                                                                       |
| 写/改 Git 端点 / 跨聚合读取                     | [spec-libci-arch](.agent/libci-spec/arch.md)                                                                                                                                             | —                                                                                                                                                                                                                                                                                                                                                                                                           |
| 用 etcd 锁 / 状态存取                           | [reliability](.agent/guides/reliability.md)                                                                                                                                              | [etcd-lock](.agent/skills/infra/etcd-lock/SKILL.md) 分布式锁；[etcd-state-access](.agent/skills/infra/etcd-state-access/SKILL.md) 状态即真相                                                                                                                                                                                                                                                                |
| 写/改 CI 配置（`.gitlab-ci.yml` / `.libci/**`） | —                                                                                                                                                                                        | [gitlab-ci](.agent/skills/infra/gitlab-ci/SKILL.md) 分层 / 复用机制 / 命名 / 入口权限                                                                                                                                                                                                                                                                                                                       |
| 写/改 `doc/**/*.md`                             | [documentation](.agent/guides/documentation.md)                                                                                                                                          | [doc-writing](.agent/skills/doc-writing/SKILL.md) 类型路由 / 各类型参考结构 / 形状 / 句式 / 异味 / 审查 / 优化 / 压缩                                                                                                                                                                                                                                                                                         |
| 写/改仓库 README（根 / 子模块）                 | —                                                                                                                                                                                        | [type-readme](.agent/skills/doc-writing/references/type-readme.md) 门面与下钻 / 受众分视角 / 参数不写死 / 英文措辞                                                                                                                                                                                                                                                                                          |
| 新增前端页面                                    | [spec-libci-ui](.agent/libci-spec/ui.md) + [spec-libci-ui-scaffold](.agent/libci-spec/scaffold.md)                                                                                       | [naiveui](.agent/skills/frontend/naiveui/SKILL.md)；模板见下方速查                                                                                                                                                                                                                                                                                                                                          |
| 新增后端功能                                    | [spec-libci-arch](.agent/libci-spec/arch.md) + [spec-libci-arch-scaffold](.agent/libci-spec/arch-scaffold.md)                                                                            | [jooq](.agent/skills/java/jooq/SKILL.md)；[spring](.agent/skills/java/spring/SKILL.md)；[permissions](.agent/skills/domain/permissions/SKILL.md)；[activities](.agent/skills/domain/activities/SKILL.md)                                                                                                                                                                                                    |
| 发布 项目动态 / 活动                            | —                                                                                                                                                                                        | [activities](.agent/skills/domain/activities/SKILL.md)                                                                                                                                                                                                                                                                                                                                                      |
| 新增 / 修改 skill / guide                       | —                                                                                                                                                                                        | [authoring](.agent/skills/authoring.md)；[guides README](.agent/guides/README.md)                                                                                                                                                                                                                                                                                                                           |

> `.agent/` 目录全貌见 [.agent/README.md](.agent/README.md)；skill 清单见 [skills/README.md](.agent/skills/README.md)。

## 快速自检

改后全量核对。后端分层与模块依赖由 `libci-arch-guard` 的 ArchUnit 门禁固化，`./gradlew test` 已含；前端高频项见清单，此处只列清单未覆盖项。

### 后端 / Java 语言与风格

> 完整定义见 [coding-java 五、禁令](.agent/guides/coding-java.md#五禁令)。

| 红线                                                                              |
|-----------------------------------------------------------------------------------|
| `@Data`：隐含 `@ToString`，把 token/密钥等敏感字段拼进 `toString()`               |
| Jackson V2 运行时包 `com.fasterxml.jackson.databind` / `core`：须统一 V3 `tools.jackson.*`；注解包 `com.fasterxml.jackson.annotation.*` 保留 |
| 裸 `ObjectMapper`：须走 `JacksonUtils`/`JacksonCodec`，否则丢失命名策略等统一配置 |
| 魔法值，须常量/枚举；吞异常，捕获须记日志/重抛/转错误码                           |
| `if/for/while` 无大括号；`switch` 漏分支，穷尽表达式与 sealed 匹配禁加 `default`  |
| 遍历 Map 取值用 `keySet()`；可变出参；集合初始化不指定大小                        |

### 后端 / 本仓架构

> 完整定义见 [spec-libci-arch](.agent/libci-spec/arch.md)。

| 红线                                                                               |
|------------------------------------------------------------------------------------|
| 模块反向依赖，下层模块不得依赖上层                                                 |
| `@Value`：须 `@ConfigurationProperties` record                                     |
| Controller 直接调 DAO 或 `component/` 实现类                                       |
| 项目页面 API 标 `@Permissions.Admin`，应 `BasicUser`                               |
| Repo 产出 VO 或注入 Assembler；Assembler 未收口 `vo(...)`；Repo 出现 jOOQ DSL          |
| DAO 条件同行多写 `.where(c1, c2)`/`findBy(c1, c2)` 等 sugar；链式 `.and()`/`.or()` |

### 后端 / 库表

> 完整定义见 [database](.agent/guides/database.md)。

| 红线                            |
|---------------------------------|
| 原始 SQL：须 JOOQ DSL           |
| 手动编辑 `jmodel/` 下的生成代码 |

### 后端 / 可靠性

> 完整定义见 [reliability 错误处理](.agent/guides/reliability.md#错误处理)「含状态写入、或被其依赖的方法，不得吞错误」。

| 红线                     |
|--------------------------|
| 状态写入失败静默处理     |
| 被写入依赖的方法吞掉错误 |

### 前端 / 通用

> 权威定义见 [coding-vue-ts](.agent/guides/coding-vue-ts.md) 通用 Vue/TS 红线。

| 红线                                          | 判据                 |
|-----------------------------------------------|----------------------|
| 初始化未拉数据，取数源不自触发，须 `reload()` | 取数源显式重载       |
| 图标 prop 绑定漏 import                       | 图标 prop 值显式 import |

### 前端 / 本仓

> 权威定义见 [spec-libci-ui](.agent/libci-spec/ui.md) 本仓约定。

| 红线                                 | 判据                       |
|--------------------------------------|----------------------------|
| 取数命名不规范                       | 取数命名约定               |
| 枚举未走 `ENUMS`                     | 枚举统一入口               |
| 写操作未走 `useMutation`             | 写操作统一入口             |
| 表单原语未走 `libci-`                | 表单原语统一入口           |
| 抽屉错误出口不唯一                   | 抽屉错误出口唯一           |
| 跨路由刷新未走 `useBus`              | 跨路由刷新走事件总线       |
| 编辑抽屉草稿要素缺失 / `id` 不稳定 | 草稿状态与稳定 id            |
| `v-if` 挂载抽屉阻断读路径            | 落法表「抽屉挂载契约」     |

### 前后端通用

| 红线                                                                                 | 权威定义                                                    |
|--------------------------------------------------------------------------------------|-------------------------------------------------------------|
| 注释不合规，复述/分段/过时未删                                                       | [code-comment](.agent/guides/code-comment.md)               |
| 文档写实现细节/进度/妥协/同一概念多处定义/一词多义                                   | [documentation](.agent/guides/documentation.md)             |
| 字段校验分层未对齐，后端 Form/Filter 与前端共享 schema 的长度/必填/pattern 不一致    | [validation](.agent/guides/validation.md)                   |
| 构造形态错位，惯例序被套 builder/旁挂静态工厂/pass-through 包装/以现状计数判机制多余 | [coding-java 三、风格](.agent/guides/coding-java.md#三风格) |

---

## 范式样例速查

落地具体范式优先照抄。完整清单、用法与每文件红线见 [templates/README.md](.agent/templates/README.md)。

| 我要做              | 直链样例                                                                                                    |
|---------------------|-------------------------------------------------------------------------------------------------------------|
| 组件 prop/emit 命名 | [naming.vue](.agent/templates/frontend/samples/naming.vue)                                                  |
| 取数与动作          | [data-action.vue](.agent/templates/frontend/samples/data-action.vue)                                        |
| 权限门控            | [permission.vue](.agent/templates/frontend/samples/permission.vue)                                          |
| 设置面板            | [settings-panel.vue](.agent/templates/frontend/samples/settings-panel.vue)                                  |
| 区块状态呈现        | [widget-state.vue](.agent/templates/frontend/samples/widget-state.vue)                                      |
| i18n 键命名         | [i18n-keys.vue](.agent/templates/frontend/samples/i18n-keys.vue)                                            |
| 前端护栏测试        | [test-guardrail.test.ts](.agent/templates/frontend/samples/test-guardrail.test.ts)                          |
| 跨字段校验          | [form-cross-field.vue](.agent/templates/frontend/samples/form-cross-field.vue)                              |
| 选择器              | [selector.vue](.agent/templates/frontend/samples/selector.vue)                                              |
| 新建列表页          | [list-page.vue](.agent/templates/frontend/scaffolds/list-page.vue)                                          |
| 新建编辑抽屉        | [edit-drawer.vue](.agent/templates/frontend/scaffolds/edit-drawer.vue)                                      |
| 新建创建抽屉        | [create-drawer.vue](.agent/templates/frontend/scaffolds/create-drawer.vue)                                  |
| 新建设置/配置页     | [form-page.vue](.agent/templates/frontend/scaffolds/form-page.vue)                                          |
| 新建详情/非表格页   | [panel.vue](.agent/templates/frontend/scaffolds/panel.vue)                                                  |
| Web / API 入口层    | [api.java](.agent/templates/backend/api.java)                                                               |
| 权限层 / 权限枚举   | [access.java](.agent/templates/backend/access.java) · [auth.java](.agent/templates/backend/auth.java)       |
| 业务编排            | [service.java](.agent/templates/backend/service.java) / [biz.java](.agent/templates/backend/biz.java)       |
| 持久化              | [repository.java](.agent/templates/backend/repository.java) / [dao.java](.agent/templates/backend/dao.java) |
| 列表筛选            | [filter.java](.agent/templates/backend/filter.java)                                                         |
| 列表排序白名单      | [order-mapping.java](.agent/templates/backend/order-mapping.java)                                           |
| DTO 模型            | [model.java](.agent/templates/backend/model.java)                                                           |
| 配置层              | [config.java](.agent/templates/backend/config.java)                                                         |
| 引用装配            | [assembler.java](.agent/templates/backend/assembler.java)                                                   |
| 错误定义            | [errors.java](.agent/templates/backend/errors.java)                                                         |
| 领域枚举            | [domain.java](.agent/templates/backend/domain.java)                                                         |
| 出站 HTTP 客户端    | [client.java](.agent/templates/backend/client.java)                                                         |
| 分层测试            | [test.java](.agent/templates/backend/test.java)                                                             |
| 项目动态/活动发布   | [activity.java](.agent/templates/backend/activity.java)                                                     |
| 活动事件定义        | [activity-data.java](.agent/templates/backend/activity-data.java)                                           |
