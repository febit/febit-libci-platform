---
name: 前端页面起手：本仓
description: 本仓前端页面的创建流程与技术栈基线。
---

# 前端页面起手：本仓

> 红线与架构契约见 [spec-libci-ui.md](ui.md)—— **改现有页面/写业务代码不必读本文件**。

## 一、创建/修改前端页面的强制流程

### 对齐原则：一致性体验优先

**对齐的是「一致性体验」，不是「长得像某个参照」。**

- 参照页面 / 模板只用于对齐 **一致性体验基线**——布局骨架、交互习惯、空 / 错态、权限门控、草稿恢复等可预期体验。
- 基线由一组 **不变量**定义，见 [spec-libci-ui 一、本仓约定](ui.md#一本仓约定项目-specific)，守住即自由，内部写法不拘。
- 「不得从零写」意为 **不要凭空发明风格**，非「禁止简化」。普通表单优先压平状态，不引入多余抽象维度。
- 偏离参照但守基线，是被鼓励的简化；复制结构却漏掉基线不变量，才是真「没对齐」。

> 复制骨架只是最省力路径，非义务。

### 强制流程

写代码前按下列步骤对齐一致性体验基线；起手骨架允许偏离，守住 ui.md 不变量即可。

### 步骤 1：定位参照页面，作为风格基线

确定页面类型后， **指定一个参照页面**，不要凭空发明一套风格：

| 页面类型         | 参照页面，风格基线                       | 模板                                                               |
|------------------|------------------------------------------|--------------------------------------------------------------------|
| 列表页，项目区   | `GitRepos.vue`                           | [list-page.vue](../templates/frontend/scaffolds/list-page.vue)     |
| 列表页，超管模式 | `GitInstances.vue`                       | 同上模板                                                           |
| 抽屉表单         | `GitInstances.vue` 内的 create/edit 抽屉 | [edit-drawer.vue](../templates/frontend/scaffolds/edit-drawer.vue) |

### 步骤 2：写代码前回答以下问题

1. **页面类型？** 列表页 / 表单页 / 详情页
2. **参照哪个已有页面？** 须明确文件名，如 `参照 GitRepos.vue`
3. **权限码是什么？** 去后端查 Access 枚举确认 module 与 value，不要编造
4. **侧边栏入口？** 哪个 Layout？菜单 key 是什么？
5. **需要哪些已有封装？** 优先复用，禁止重复造轮子

   > **先查 [frontend skill](../skills/frontend/SKILL.md) 的「子 skill 地图」**——它按栈分流，即 ts / vue /
   naiveui，到完整清单与正确用法，此处只列最常用项。

- 列表：`LcTableView` 配 `useOffsetTableSource` / `useCursorTableSource` / `useListTableSource` 与 `LcTableToolbar` /
  `LcTableToolbarFilter`
- 操作/按钮：`ActionButton`，含权限门控、confirm 与 loading
- 抽屉表单：`LcFormDrawer` 配 `useFormModel({ draft: { featureKey, id } })`，恢复条由宿主渲染
- 字典/选择：`EnumSelect` / `EnumDisplay` / `EnumDot` / `EnumRadio`、`UserSelect`
- 通用 UI：`CopyableText`、`RelativeTime`、`Chip`
- 写操作：`useMutation`；表单提交：`useFormAction`，含校验、提交与清草稿
- 权限码：`memberCode` / 后端 Access 枚举

### 步骤 3：起手骨架，默认从模板起手，允许偏离

- **列表页结构**：页面内容落在布局提供的 `.libci-main-content` 内，其为 flex column；表格页用
  `<div class="libci-panel libci-panel--table">` 包裹 `LcTableToolbar`，auto 高，配 `LcTableView`，flex:1 与 min-height:
  0。flex 链与「`.libci-panel--table` 必须是 `.libci-page` 直接子」的完整约束见 [spec-libci-ui](ui.md)
  一.1 Table 塌陷，红线唯一权威。
- **Tab 内面板**：若 `.libci-panel` 被 `NTabs > NTabPane` 包裹，即非直接子，需将 `.n-tabs` / `.n-tab-pane` 逐一设为 flex
  column 与 flex:1，否则弹性链断裂。
- **宽度只按 ≥1280px 设计**：窄窗由 `html{min-width:1280px}` 撑住并给文档横向滚动，不缩排、 **不写窄屏断点**，红线见
  [spec-libci-ui](ui.md) 一.15 布局底线 1280px。
- **抽屉挂载契约**：常驻挂载，不用 `v-if`；依赖实体 id 传可空 prop（如 `:repo-id="x?.id ?? null"`），用 `show` 的 `false→true` 翻转驱动打开，父级 `v-model:show` 绑定。`v-if` 挂载时 `watch(show)` 不触发，`load` 与草稿检测失效；红线见 [spec-libci-ui](ui.md) 三「抽屉挂载契约」。
- **表单规范**：字段用 `LcFormItem` 的 `path` 绑定错误，宿主 `provide(LC_FORM_MODEL_KEY, form)`，`LcFormItem` 读
  `validation.hints[path]` 注入 `feedback` 与 `validation-status`；字段错误经 `useMutation` / `useFormAction` 的
  `fieldSink`
  写入 `form.validation`。纯单控件不额外包容器。
- **本地草稿，可编辑抽屉统一接入**：`useFormModel({ draft: { featureKey, id } })` 配抽屉传 `:form="form"`。
  - `LcFormDrawer` 在 `form?.draft` 存在时自动渲染 `LcFormDraftRestoreBar`。
  - 成功提交的清稿由 `useFormAction` 内置；仅手写 `useMutation` 时需自行 `form.draft.commit()`。
  - `id` 必须稳定可重现：编辑态取实体 id，新建态固定 `"new"`；否则关掉重开槽位漂移，草稿命中不到。

### 步骤 4：添加侧边栏入口

新增页面后 **必须同步更新**对应 Layout 的菜单配置——映射表见 [spec-libci-ui](ui.md) 三「侧边栏入口映射」。

### 步骤 5：自检

完成后对照 [spec-libci-ui 一、本仓约定](ui.md#一本仓约定项目-specific) 逐项检查。

## 二、前端技术栈

| 类别         | 工具                                                                                                                                                                                 |
|--------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 包管理       | **pnpm** 12.x，`packageManager` 已锁定（`pnpm@12.14.0`）                                                                                                                             |
| 构建         | **Vite** 配 `unplugin-auto-import`，Vue/VueUse 零 import；`unplugin-vue-components`，Naive UI 自动注册；`unplugin-icons`，Iconify 按需                                               |
| 图标         | **Iconify**，含 lucide 与 simple-icons，`unplugin-icons` 编译时按需；模板标签 `<IconLucidePlus />` 零 import，`h()` / prop 值 `:icon="IconXxx"` 需 `import X from '~icons/lucide/x'` |
| 日期         | **dayjs** 2KB，`shared/utils/time.ts` 封装                                                                                                                                           |
| Composable   | **@vueuse/core** 配项目自写 `useMutation` / `useFetch` / `useTableSource` / `useFormModel` / `useFormAction` / `useLocalDraft`                                                       |
| Store 持久化 | **pinia-plugin-persistedstate**，`auth.ts` 用 `persist: { key, pick }`                                                                                                               |
| Lint         | **oxlint**，Rust 实现，correctness 基线并承接迁移前规则集，落 `.oxlintrc.json`                                                                                                       |
| 格式化       | **oxfmt**，Prettier 兼容的 Rust 实现，TS/JS/Vue/CSS/JSON 一体，落 `.oxfmtrc.json`                                                                                                    |
| 样式         | **stylelint**，用 `stylelint-config-standard`，检查范围 `src/**/*.{css,vue}`，`.vue` 走 `postcss-html`，落 `.stylelintrc.json`                                                       |
| Git hooks    | **simple-git-hooks** + **lint-staged**                                                                                                                                               |
| 依赖管理     | **taze**，`pnpm deps:check` 查看可升级 major，`pnpm deps:upgrade` 直接升级                                                                                                           |
| 构建分析     | **rollup-plugin-visualizer**，产出 `stats.html`                                                                                                                                      |

> 通用规律见 [coding-vue-ts](../guides/coding-vue-ts.md)
> ；构建细节见 [frontend/vue skill、build](../skills/frontend/vue/references/build.md)。
> oxlint 的 vue 插件只覆盖 [coding-vue-ts](../guides/coding-vue-ts.md) 的子集；模板语义类红线，如
> `no-mutating-props`、`no-use-v-if-with-v-for`、`require-v-for-key`、`no-template-key`、`no-dupe-v-else-if` 等，
> 仍按 [coding-vue-ts](../guides/coding-vue-ts.md) / [spec-libci-ui](ui.md) 人工执行。
> stylelint 的 `.vue` 覆盖段关掉 `no-invalid-position-declaration`，配置文件是严格 JSON，无法就地注释，：`postcss-html`
> 会把模板内联 `style="…"` 解析成顶层声明，该规则在此必然误报，规则本意只针对 `<style>` 块。
