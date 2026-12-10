---
name: 代码约定：前端、本仓
description: 本仓前端约定：架构级原则、本仓红线、分层架构与落点。
---

# 代码约定：前端、本仓

> 本仓特定组件 / 约定红线，换项目即失效。跨项目成立的通用 Vue/TS
> 规律见 [coding-vue-ts.md](../guides/coding-vue-ts.md)；组件级 **用法与基建地图**
> 见 [frontend skills](../skills/frontend/SKILL.md)，
> 其下 ts/vue/naiveui 子 skill 只写用法。
>
>
相邻：[code-comment](../guides/code-comment.md)、[reliability](../guides/reliability.md)、[coding-java](../guides/coding-java.md)、[ts-foundation](../../doc/design/mechanisms/console-ui/ts-foundation.md)
> **新增 / 大改页面的操作手册**，涵盖对齐原则、强制流程、技术栈，见 [spec-libci-ui-scaffold.md](scaffold.md)，
> 改现有页面不必读。
> **改码前先过**： **一、本仓约定** 与 **〇、架构原则**——本文件是前端本仓红线唯一权威。

## 〇、架构级设计原则：违反即返工

> 这些是 Console UI 的 **架构级契约**，决定具体设计取舍。以「约束」形态列于此，作为写码时可违反的红线；
> **取舍依据见 [principles](../../doc/design/mechanisms/console-ui/principles.md)**，此处不重述。

1. **用户 ↔ 运维物理隔离**：普通成员态与运维态在状态层、权限码、类型上隔离，能力上下文不可混用。禁止把运维 Admin
   端点当项目页能力、或在成员态组件里复用运维态 store/类型。
2. **数据驱动，UI 不持真相**：领域数据只从 API 进 store，视图只 `computed` 派生，写操作走 store action。组件/业务层 **禁止直接碰
   HTTP / axios / url**——统一经 `data-source` 屏蔽。
3. **code 即契约，前端不重建角色**：权限只用 `can(code)` 判定， **禁止 `if (role === 'owner')` 这类按角色名硬编码**；code
   由后端 Access 枚举铺平，禁自拼。
4. **路由即状态**：URL 承载「资源定位 + 视图 + 筛选」，是可分享、可恢复的真实状态源。新视图状态优先落 URL，不私下藏在组件内私有
   ref。
5. **错误拦截与呈现分离**：传输层只做归一 + 通用动作，如 401 清登录、429 退避；呈现策略，即 severity 到渠道的映射，由 skill
   `frontend-naiveui`
   的 `references/feedback.md` 统一裁决。业务层 **禁止自吞 / 自呈错误**——走 `useMutation` / `useFetch` 的 presenter。
6. **类型即护栏，运行期零开销**：成员码与运维码用 brand type 区分、状态机用判别联合 + 穷尽守卫，编译期拦住混用与漏分支；
   **禁止裸 `if/else` 覆盖状态机**，编译后零开销，见 `ts-foundation`。
7. **一致性体验优先**：布局 / 交互 / 空错态 / 反馈全仓可预期且一致，一致性体验基线由本仓约定定义，非长得像某参照。

## 一、本仓约定：项目 Specific

> 绑定本仓组件库 / 约定，换项目即失效；只列要点与锚点，不展开 why。组件级 **用法**
> 见 [frontend skills](../skills/frontend/SKILL.md)，本表不重述；落法，即组件名 / 路径 / 格式，见 三。

1. **Table 塌陷**：`LcTableView` 自身已是 `flex:1; min-height:0`，但需祖先供 flex 链才生效 —— 高度起点
   `.libci-main-content .libci-page{height:100%}` → 承上启下 `.libci-page > .libci-panel{flex:1;min-height:0}`。 **`flex`
   在非 flex 父下静默失效**，表格塌成 0 高且不报错；从模板起手最省力，手搭亦可，关键是
   `.libci-panel--table` 必须是 `.libci-page` 的 **直接子**，即 `>` 选择器，中间隔一层即断供。
2. **权限码不编造**：`PROJECT` 为 `project:this:<value>`，其余为 `project:this:<module小写>:<value>`；`module` / `value`
   取自后端 `AccessVO`，禁自拼。
3. **新增可独立导航的一级页面**：同步对应 Layout 菜单；详情页 / 子页 / Tab 内页不属此列，勿硬塞侧边栏。
4. **优先用已有封装**：`ActionButton`/`LcFormDrawer`/`LcTableView`+`use*TableSource`/`EnumSelect`/`useMutation`/
   `StageSteps`/`SegmentedSwitcher`/`CopyableText`。写操作统一走 `useMutation`，权限门控与异步 loading 不手搓；
   `ActionButton` 用于页面 / 列表的独立动作入口，带 `can` / `accessDecision` / `confirm` / `action`。
   抽屉 / 表单内的行内次级按钮允许 `NButton` / `useMutation`，需二次确认时用 `PopConfirm`。
5. **取数命名**：`useFetch` 本命资源免前缀、附属加 `<资源>Fetch`、禁数据语义命名；页面层禁解构 `useFetch`；`useXxxStore` 本命
   `store`、附属保 `<领域>Store`。
6. **枚举走 ENUMS**：`ENUMS.*`，定义在 `src/domain/enums.ts`，禁硬编码 label / 手写数组。新增枚举须同时进 `ENUMS` 与 i18n
   `enum.*`
   词条，两侧同键，缺一侧即渲染裸键。
7. **写操作走 useMutation**：`:action="() => xxx.run(input)"`，禁手搓 onClick + message。
8. **表单原语走 libci-**：单控件直接 `LcFormItem`；列 `.libci-col`、行 `.libci-row`，其中撑满用 `.libci-row__grow`、动作簇用
   `.libci-actions--fixed`；换行网格 `.libci-grid`、堆叠 `.libci-stack`；分区 `.libci-form-sections` >
   `.libci-form-section`、说明 `.libci-form-hint`，控件旁用 `--inline`；字段错误走 `LcFormItem` 的 `path`，由宿主
   `provide(LC_FORM_MODEL_KEY, form)` 注入。
   - 设置页（项目设置 / 账号与偏好）用 **left-label 变体**：`.libci-form-sections.libci-form--label-left` + `label-placement="left"` +
     `label-width="var(--form-label-width)"` + `.libci-form-field-label`（`span` 主标签、`small` 说明）；分区标题走
     `libci-panel__section-title`。通用常驻表单仍用 top-label，见 `form-page.vue`。
9. **错误呈现出口**：抽屉 / 表单走 `useMutation errorsToCaller` + `LcFormDrawer`/`LcFormErrorTip`，面板级用 `WidgetState`
   ；装载走 `useFetch errorsToCaller` + `refreshOn`，禁裸 try。

- 该开关只决定 **错误归属**：置真 → 框架不再弹，调用方必须自己渲染，即 `LcFormErrorTip` / `WidgetState` / `role="alert"`。
- 无处内联的场景，如紧凑下拉，留默认 → 走 notify；置真即既不弹也不显示，形成双重静默。

10. **跨路由刷新走 useBus**：在 `DataChangeEvents` 注册 topic，禁散落字符串 / 专用 store。
11. **编辑抽屉草稿走 `useFormModel({ draft })`**：`featureKey` + 稳定 `id` getter 两要素，恢复条由 `LcFormDrawer :form`
    宿主渲染。提交成功后清草稿：走 `useFormAction` 的抽屉 **已内置**，仅手写 `useMutation` 的抽屉需自行
    `form.draft?.commit()`。
12. **表单 schema 键 ⊆ 数据键**：`useFormModel` 的 `schema` / `validators` 键必须是 `defaultValues` 里 **真实存在** 的字段。校验遍历 schema 全集，多声明字段即恒产 error、`validation.valid` 恒假；`useFormAction.submit()` 静默 `return false`，不调 API、不报错，表现为点保存毫无反应。
13. **ID 类数字输入**：用 `NInputNumber` 录入 ID 须加 `:show-button="false"` 与
    `:keyboard="{ ArrowUp: false, ArrowDown: false }"`，防步进按钮与方向键误改标识。
14. **品牌图标不走 lucide**：GitHub / Gitea / GitLab 等品牌类图标用 simple-icons 的 `~icons/simple-icons/<brand>`
    ，配合品牌色；lucide 只用于通用语义图标。
15. **布局底线 1280px**：只支持 **≥1280px** 视口，`global.css` 以 `html{min-width:1280px}` 兜底——窄窗不缩排，而是撑到
    1280px 并给文档横向滚动条。页面一律按这一个宽度设计。 **禁写 `@media (width <= …)` 窄屏断点**：媒体查询判的是视口而非布局宽度，窄窗下它照样命中，把窄版塞进
    1280px 画布，比不写更糟。`hover:none` 与 `prefers-reduced-motion` 属输入方式 / 动效偏好，不在此列。新增断点、以及
    `min-width` 被删，由护栏 `src/test/layout-floor-guardrails.test.ts` 机械拦截。
16. **时长槽只放时长**：运行中的节点显示 **已用时长并逐秒跳动**，禁在时长位置写「运行中 / 进行中」这类状态词，状态由状态 Chip
    承担。取
    `pipelineDurationText` / `jobAttemptDurationText` 配 `useNow({ scheduler: cb => useIntervalFn(cb, 1000) })`；
    `formatDurationRange`
    只用于两端已知的闭合区间，未完成返回 `—`。唯一例外是 `PipelineDag` 节点：图内小徽标逐秒重绘会干扰读图。
17. **标题层级落到元素上**：页面标题 `h1`（`PageHeader`），实体名 `h2`，面板分区标题与分组标题一律 `h3` —— 分组标题用
    `<h3 class="libci-form-section__title">`，禁 `div` / `p` 承载。面板标题样式只由 `.libci-panel__header h3` 与
    `.libci-panel__section-head h3` 提供，禁再写 `.libci-panel h3` 通配，否则会溢出到嵌套的分组标题。
18. **文件名按层定风格**：`api`、`api/schema`、`domain` 用 kebab-case；`shared`、`stores`、`composables`、`components`、
    `views`、`layouts`、`router` 用 camelCase，组合式函数带 `use` 前缀；组件与组件测试 PascalCase，单模块测试跟被测对象命名，
    跨模块集成、`src/test` 护栏与 `test-utils` 用 kebab-case。Vue 指令 `v-*`、根 `*.config.ts`、语言包 `en-US.ts` /
    `zh-CN.ts` 与 `.d.ts` 生成物保持既有惯例。

## 二、前端分层架构

> 依赖方向自上而下单向，下层绝不依赖上层。本节定义 **依赖方向与各层职责**，此处是架构权威；布局壳 / 路由 / 状态 /
> 取数用法见 [frontend/vue skill](../skills/frontend/vue/SKILL.md)，组件 /
> 反馈见 [frontend/naiveui skill](../skills/frontend/naiveui/SKILL.md)。

### 层级栈

```text
┌─────────────────────────────────────────┐
│              views/ 页面层               │  ← 最上层，用户可见
├─────────────────────────────────────────┤
│           layouts/ 布局层                │
├─────────────────────────────────────────┤
│        components/ 通用组件层            │
├─────────────────────────────────────────┤
│       composables/ 组合式函数层          │
├─────────────────────────────────────────┤
│          stores/ 状态层 (Pinia)          │
├─────────────────────────────────────────┤
│          domain/ 业务领域层              │
├─────────────────────────────────────────┤
│           api/ 业务契约层                │
├─────────────────────────────────────────┤
│      shared/ 基础设施层（框架/工具）      │  ← 最底层，无业务依赖
└─────────────────────────────────────────┘
```

> **目录对位**：基础设施层对位 `shared/`，含 `http/` 请求内核、`contract/` 契约类型、`table/`、`form/`、`trace/`、`rpc/`、
> `oauth/`、
> `utils/`，以及 `validation/`、`directives/`、`config/`、`i18n/`、`styles/` 等零业务依赖目录；`api/` 经 `shared/contract/`
> 声明端点、经 `api/client.ts` 装配层对接 `shared/http/` 发请求。`domain/` 为业务领域层，含纯逻辑与领域数据源 adapter，依赖
> `api/` 与 `shared/`，不依赖 Vue/组件。`router/` 为装配层，仅挂载 `views/` 与 `layouts/`，可依赖任意页面与布局，但不承载业务逻辑。

### 依赖方向

- `views/` → `components/` / `composables/` / `stores/` / `domain/` / `api/`，页面可组合任意下层
- `layouts/` → `components/` / `composables/`，布局只装配壳，不直接写业务；经 `router/` 挂载 `views/`
- `components/` 通用组件 → `composables/` / `stores/` / `domain/` / `api/` / 基础设施
- `composables/` → `stores/` / `domain/` / `api/` / 基础设施
- `stores/` → `domain/` / `api/` / 基础设施，状态层只调契约层与领域层
- `domain/` → `api/` / 基础设施，即 `shared/`，含领域纯逻辑与数据源 adapter
- `api/` → 基础设施，即 `shared/`，经 `client.ts` 装配层对接请求内核
- 基础设施 → 不依赖任何业务层

**共同禁令**：任何层不得反向引用上层——`api/` 引 `domain/`、`components/`/`composables/` 引 `views/`、`api/` 引 `stores/`
，以及基础设施引任意业务目录，皆禁止。方向由护栏
`src/test/layer-boundary-guardrails.test.ts` 机械拦截，例外只认下节清单；新增例外须同改本清单与护栏用例。

### 各层职责

| 层           | 实际目录                                                             | 职责                                                               |
|--------------|----------------------------------------------------------------------|--------------------------------------------------------------------|
| 页面层       | `views/`                                                             | 组合组件/组合式/状态/契约，编排用户交互                            |
| 布局层       | `layouts/`                                                           | 装配页面壳、导航、权限门控                                         |
| 通用组件层   | `components/`                                                        | 接收 props / emit，复用 UI 与交互；可依赖 `stores/` 获取全局上下文 |
| 组合式函数层 | `composables/`                                                       | 封装状态逻辑，调 `stores/`/`domain/`/`api/`                        |
| 状态层       | `stores/`                                                            | 持有跨页共享状态，调 `domain/`/`api/`                              |
| 业务领域层   | `domain/`                                                            | 业务纯逻辑与领域数据源 adapter，不依赖 Vue / 组件                  |
| 业务契约层   | `api/`                                                               | 定义入参/出参，调请求内核 `shared/`，经 `client.ts` 装配层         |
| 基础设施层   | `shared/` `validation/` `directives/` `config/` `i18n/` `styles/` 等 | 提供框架/工具/类型，零业务依赖                                     |

### 交叉关注例外

「基础设施零业务依赖」为 **系统工程型交叉关注**留有例外——以下依赖允许，但须明确用途、不得承载业务 CRUD：

- `api/client.ts` 引用 `stores/auth`、`stores/preferences`，注入 token 与 `Accept-Language`——请求内核装配认证上下文
- `shared/composables/useFeedback.ts` 引用 `domain/error-code`、`stores/errorLog`、`stores/message`、`stores/notify`
  ——统一错误反馈
- `shared/composables/useHighlightTheme.ts` 引用 `stores/preferences`——主题偏好
- `directives/v-can.ts` 引用 `stores/access`——权限门控指令
- `shared/components/enum/Enum*.vue`、`renderEnumDisplay.ts` 引用 `domain/enums`——字典渲染，对应 一.6 枚举走 ENUMS
- `shared/auth/requestHeaders.ts` 引用 `stores/auth`——`api/client.ts` 认证头装配的同一实现
- `shared/components/ui/LocaleSwitch.vue` 引用 `stores/preferences`——语言偏好的展示与写回
- `layouts/*`、`router/index.ts` 引用 `stores`——会话 bootstrap / 导航门控 / 权限门控
- `App.vue`、`api/client.ts` 引用 `devkit/`——开发期调试浮层与请求统计，仅装配点旁路接入，业务层不得引用

### 「当前项目」门面契约

所有「当前项目」交互经此单一门面：

- `useProjectScope` 是 composable 门面：① 路由→解析→装配 `project`/`permission` store 的编排，模块级单例守卫，仅布局启动一次；②
  读取 `brief`；③ 权限判定 `can`，委托 `permissionStore.canInProject`
- `projectStore` 是 **纯实体状态**，不做权限判定
- 项目级权限判定 **唯一权威**是 `permissionStore.canInProject`，即 `domain/permission.ts` 纯函数
  `resolveProjectScopeCode`，
  承载 `project:this:`→`project:<id>` 解析；`accessStore.can` 与门面 `can` 均委托它，避免 store 间相互依赖与逻辑重复
- 页面/组件一律经 `const project = useProjectScope()` 取 `project.brief` 与 `project.can`
- 当前项目只有一个入口：组件要用当前项目就经门面自取， **不再由宿主透传 `projectId`**
  ——透传让同一事实有两个来源，宿主换页即漏传；组件要指向「非当前项目」时才收显式 id prop

## 三、本仓落法

> 本仓落法，即组件名 / 路径 / 格式，在此隔离；换项目即失效，故不混入正文。组件级 **用法**
> 见 [frontend skills](../skills/frontend/SKILL.md)，本表只给锚点。

| 红线 一               | 本仓落法                                                                                                                                                                                                                                                              | 路径 / 用法                                                                                              |
|-----------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------|
| 1 Table 不塌陷        | `section.libci-page > .libci-panel--table` 配 `LcTableView` flex:1 min-height:0；Tab 内 `:deep(.n-tabs/.n-tab-pane)` 补 flex                                                                                                                                          | 列表页模板 `.agent/templates/frontend/scaffolds/list-page.vue`；frontend skills `vue/references/data.md` |
| 4 优先用已有封装      | `ActionButton`/`LcFormDrawer`/`LcTableView`+`useOffsetTableSource`/`useCursorTableSource`/`useListTableSource`/`LcTableToolbar`+`LcTableToolbarFilter`/`EnumSelect`/`EnumDisplay`/`EnumDot`/`EnumRadio`/`useMutation`/`StageSteps`/`SegmentedSwitcher`/`CopyableText`；独立动作入口用 `ActionButton`，抽屉内紧凑按钮可用 `NButton` / `PopConfirm` | frontend skills `SKILL.md`                                                                               |
| 2 权限门控            | `:access-decision="() => decision"`，或用 `:can="code"`；**禁用已废弃 `availability`**                                                                                                                                                                                | frontend skills                                                                                          |
| v-model 契约          | 自定义包装用**裸 `v-model`**，含 `UserSelect`/`EnumSelect`/`LcFormDrawer` 与 `defineModel`；仅 Naive 叶子组件用 `v-model:value`                                                                                                                                       | frontend skills，裸 `v-model` 误写 `v-model:value` 会静默不回写                                          |
| 抽屉挂载契约          | `defineModel("show")` + 常驻挂载，禁 `v-if` 控制挂载，否则 `watch(show)` 不触发、`load` 与草稿自动检测失效                                                                                                                                                            | frontend skills                                                                                          |
| 6 枚举走字典          | `ENUMS.*`；品牌图标 `ENUMS.gitInstanceProduct[product].icon/iconColor`                                                                                                                                                                                                | `src/domain/enums.ts`                                                                                    |
| 7 写操作              | `useMutation`：`:action="() => m.run(input)"`，错误路由走 presenter                                                                                                                                                                                                   | frontend skills                                                                                          |
| 8 表单原语            | 单控件 `LcFormItem`，用 `path` 绑错误；`.libci-col`/`.libci-row`，即 `__grow` / `__actions`/`libci-grid`/`.libci-stack`；分区 `.libci-form-sections` > `.libci-form-section`、说明 `.libci-form-hint`                                                                 | frontend skills                                                                                          |
| 9 错误出口            | `useMutation errorsToCaller:true` + `LcFormDrawer` + `LcFormErrorTip`，面板级用 `WidgetState`；装载 `useFetch errorsToCaller` + `refreshOn`；**置真必须配套呈现**，由 `src/test/feedback-guardrails.test.ts` 守卫                                                     | frontend skills `feedback.md`                                                                            |
| 10 跨路由刷新         | `useBus` + `DataChangeEvents` 注册 topic                                                                                                                                                                                                                              | `src/shared/composables/useBus.ts`                                                                       |
| 11 编辑抽屉草稿       | `useFormModel({ draft: { featureKey, id } })` + `LcFormDrawer :form`，渲染 `LcFormDraftRestoreBar`，成功后清草稿。`useFormAction` 已内置，手写 mutation 才需 `form.draft?.commit()`                                                                                   | `src/shared/form/useFormModel.ts`                                                                        |
| 12 schema 键 ⊆ 数据键 | `schema` / `validators` 只声明 `defaultValues` 里有的字段；护栏 `src/test/form-schema-guardrails.test.ts` 随 `vitest run` 自动拦截                                                                                                                                    | `src/shared/form/useFormModel.ts`                                                                        |
| 13 ID 数字输入        | `NInputNumber` + `:show-button="false"` + `:keyboard="{ ArrowUp: false, ArrowDown: false }"`                                                                                                                                                                          | frontend skills                                                                                          |
| 14 品牌图标           | `~icons/simple-icons/<brand>` + 品牌色；通用语义图标才用 lucide                                                                                                                                                                                                       | `src/domain/enums.ts`                                                                                    |
| 空态档位              | 要图标 + 文案 + 操作 → `WidgetState`；只一行灰字 → 就地 `text-tertiary`，**不建类**；未选择前的覆盖层宿主 → `.libci-pick-overlay`。上述形态不得互相顶替                                                                                                                   | frontend skills                                                                                       
| 15 布局底线           | `html{min-width:1280px}` 撑住画布 + 文档横向滚动；不写窄屏断点，窄了只横滚不缩排                                                                                                                                                                                      | `src/styles/global.css`                                                                                  |

### 文件锚点

| 用途            | 路径                                                                                                            |
|-----------------|-----------------------------------------------------------------------------------------------------------------|
| 列表页模板      | `.agent/templates/frontend/scaffolds/list-page.vue`                                                             |
| 抽屉表单模板    | `.agent/templates/frontend/scaffolds/edit-drawer.vue` / `.agent/templates/frontend/scaffolds/create-drawer.vue` |
| TS 基础类型方向 | `doc/design/mechanisms/console-ui/ts-foundation.md`                                                             |
| 架构取舍依据    | `doc/design/mechanisms/console-ui/principles.md`                                                                |

### 设计令牌与视觉尺度

| 资源     | 位置                                   |
|:---------|:---------------------------------------|
| 设计令牌 | `src/styles/tokens.css` 加 `tokens.ts` |
| 全局样式 | `src/styles/global.css`                |
| 动画     | `src/styles/animations.css`            |
| 模式切换 | `useThemeMode()`                       |
| 代码高亮 | `useHighlightTheme()`                  |

| 令牌                                                  | 含义                          |
|:------------------------------------------------------|:------------------------------|
| `--libci-color-surface-bg`                            | 表面背景，卡片底色            |
| `--libci-color-shadow-md`                             | 中等阴影                      |
| `--libci-color-border` / `--libci-color-border-hover` | 边框色，hover 只改它加 shadow |
| `--libci-color-text-tertiary`                         | 辅助文字                      |
| `--libci-color-primary`                               | 主色，可点击行与强调态        |
| `--control-sm` / `--control-lg`                       | 控件宽度 140px 与 220px       |

尺度细档值即名：间距 `--space-2` / `--space-6` / `--space-10` / `--space-20` / `--space-48`；字号 `--text-10` 图形内微标签、
`--text-15` 卡片与区块标题、`--text-20` 页面标题。

| 元素           | 规范                                                                      |
|:---------------|:--------------------------------------------------------------------------|
| 头像           | 用 `AvatarView`；文案、配色与形态由组件内部派生，见组件源码              |
| 状态 / 枚举标签 | 用 `EnumDisplay`；语义色由共享颜色工具派生，组件不写色值                  |
| 内容胶囊       | 统一 `Chip`                                                               |

加载指示按场景分档，共用 `svg-spinners` 字形：区块内容位 → `LoadingBars`
（bars-scale-fade）；控件内一次性进行中，含按钮与下载 → `LoadingDotsFade`（3-dots-fade）；持续性接收或手势态，含 live
流与下拉加载 → `LoadingDots`（3-dots-scale）。按钮的图标位由组件接管（`ActionButton` / `PopConfirm` 内置），裸 `NButton` 则写
`#icon` 加 `aria-busy`，别让 Naive 的 `loading` 顶掉图标位、也别为此把按钮置灰——重复触发由 handler 或 `useMutation` 单飞兜住。
`NSpin` 只用于 `:show` 内容遮罩，不作独立 loading 图标。

延迟淡入由 `LoadingBars` 内部持有，快请求因此不会闪一下；消费侧不得在容器上重复加同一段动画。表格首屏把
`LoadingBars` 放进 `#empty`（表头保留、不与「暂无」叠字），刷新态用右上角角标。

下拉一律不用 `loading`：它会用 Naive 的圆弧把菜单整块换掉、连输入框箭头一起替换，而 `NPopselect` 根本没有这个 prop。改为
`#empty` 里放 `SelectEmpty`（`loading` 走 glyph，空态文案可传 `message`）。`NSwitch` 与 `NTransfer` 无可用插槽，属规范例外。

### 样式所有权：令牌 / 全局 / 组件

| 落点             | 承接                                                                            | 不承接                           |
|:-----------------|:--------------------------------------------------------------------------------|:---------------------------------|
| `tokens.css`     | 设计令牌，含颜色、间距、字号、半径、层级、动效                                  | 任何选择器                       |
| `global.css`     | 元素 reset、`.n-*` 内部选择器的跨组件覆盖、多处复用的共享骨架、跨组件 dark 覆盖 | 单一消费者的 `.libci-*` 类       |
| `animations.css` | keyframes、状态动画类                                                           | 布局与颜色                       |
| 组件 `<style>`   | 该组件自有类名的全部声明，含盒模型、皮肤、dark 覆盖                             | 与 `global.css` 重复声明同一属性 |

1. **一个类只有一个定义处**：同一类的颜色在 global、间距在组件即违规。挂进全局工具组，如截断组、`user-select`
   组，同样算一处声明，类下沉时须一并带走。违反时旧规则成为死代码且无人报错。下沉落点看节点来源：模板渲染的进 scoped 块；由
   `h()` 生成的节点不注入 `data-v`、或选择器需向上跨到 `[data-theme]`，进组件内非 scoped
   块。基类与其修饰符同处：基类被多处复用而修饰符单一消费者时，修饰符随组件走，基类留 global；两者都在同一骨架里时（如
   `.libci-stat__value` 的 `--skeleton`）不拆，拆开意味着判一个组合要跳两个文件。
2. **dark 覆盖跟随被覆盖规则**：组件自有类 → 组件内独立的非 scoped `<style>`
   块，理由见 [coding-vue-ts 一.1 非 scoped 块](../guides/coding-vue-ts.md)；`.n-*` 原语 → `global.css` 末「Dark theme」分区，该分区不定义
   `.libci-*`，只允许它充作 `.n-*` 锚点。发光优先 `text-shadow`（就地绘制），只有 SVG 图标留 `filter: drop-shadow()`
   ——滤镜把元素提升为合成层，按钮一多就成倍，两者视觉等价。
3. **压 Naive 用特异性不用 `!important`**：`.libci-sidebar.n-layout-sider` 高于 `.n-layout-sider`。`!important` 仅用于覆盖
   Naive 运行时写入行内的 `--n-*`（如 `.libci-actions--compact` 压缩按钮尺寸），且就地写明原因。这类规则绑定 Naive
   内部实现，故两道保险：护栏 `src/test/compact-actions.browser.test.ts` 锁住结果几何（26px / 8px / 10px 图标，升级后改名或改默认即红），
   `naive-ui` 钉确切版本（勿用 caret，浮动升级会让契约无预警变化）；护栏红了按报错中的期望几何改 CSS。
4. **层级走阶梯**：`--z-behind` / `--z-sticky` / `--z-drawer` 至 `--z-toast` / `--z-devkit`，顺序与例外见 `tokens.css`
   注释；组件内兄弟层叠写裸数字，不套此表。
5. **跨组件置位写在使用侧**：父组件为自己的布局约束子组件（抽屉页脚把 `LcFormErrorTip` 顶到动作行上方、页签标签给徽标留位）时，规则写在使用侧组件的
   scoped 块里、直接以子组件根类名为选择器——子组件根继承父 scope id，无需 `:deep`，也不进 `global.css`；`global.css`
   里跨文件命名别人的 `.libci-*` 正是死代码的来源。同一变体被多个消费者需要时走 prop + 自有修饰符（如 `CtaCard` 的
   `wide` → `.libci-cta-card--wide`），不要靠父级类名组合去改子组件内部。
6. **`@layer` 只分层自有类，压 Naive 留 unlayered**：`global.css` 顶部
   `@layer libci-base, libci-components, libci-overrides;` 一处声明层顺序（base < components < overrides），只把「连续纯
   `.libci-*` 大段」（reset、共享骨架）分入对应层，内部规则任意重排不改变级联。压 Naive 的 `.n-*` 规则、`:where()` 弱规则、
   `[data-theme]` 覆盖必须留 unlayered——unlayered 普通声明优先于任何 layered 声明，进层即整体输给 Naive 运行时注入的 CSS。
7. **压 Naive 的裸 `.n-*` 加 `.libci-app` 作用域前缀**：无 `.libci-` 宿主的 `.n-*` 覆盖统一加 `.libci-app` 前缀（
   `.libci-app .n-xxx`）。`.libci-app` 挂 `<html>`（`index.html`）而非应用根 div——drawer/modal/popover/notification teleport
   到 `body`，只有 html 作用域能覆盖；应用根容器类名是 `.libci-app-body`（`App.vue`）。前缀 +1 档特异性，把「靠 source order 压
   Naive」改为「靠特异性稳赢」。

### 侧边栏入口映射：对应 一.3

| 区域     | Layout              | 新增入口    | 渲染字段               |
|----------|---------------------|-------------|------------------------|
| 项目区   | `ProjectHomeLayout` | `navGroups` | `menuOptions`          |
| 超管模式 | `AdminAreaLayout`   | `navGroups` | `menuOptions`          |
| 工作台   | `IndexLayout`       | —           | 单页布局，无侧边栏菜单 |

### 草稿 id 约定：对应 一.11

`useFormModel({ draft })` 的 `id` 是 getter，即 `() => string`，按 `scope:entity` 拼，如 `admin:account:12`、`repo:7`、
`project:3:env:new`；编辑 / 新建双态用同一 getter 统一拼，实体缺省位落 `"new"`，禁止裸串。
