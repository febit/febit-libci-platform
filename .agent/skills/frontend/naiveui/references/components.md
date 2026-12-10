---
name: 组件封装
description: 查某个封装的契约、判该用哪个组件或组件行为异常时读。覆盖两套状态机与五态呈现、表格与表单件、展示类、布局与入口、业务选择器与 naive-ui 已知坑；不含抽屉表单接线与反馈通道。
---

# 组件封装

## WHAT

封装层的边界：页面只消费组件，组件只表达 UI 与交互，取数、HTTP、权限判定都在外层。
组件按用途分组：动作与确认、表格件、表单件、展示类为通用件，布局与入口、业务选择器按来源单列，全部由 `scanComponents` 自动注册，模板里直接用，不写 import。
异步组件对外只暴露两套状态机：读侧 `FetchState` 刷新时落 `refreshing` 并保留上一份数据，不退回 `loading`；写侧 `MutationState` 失败即终态，不保留上一次成功的载荷。

## WHEN

适合：

- 判该用哪个封装，或核对某个封装的 props 契约
- 写表格、抽屉、选择器时查入口
- 组件行为异常，先排查已知坑

不适合：

- 抽屉表单三要素与字段错误 → [table-and-forms](table-and-forms.md)
- 反馈通道与错误呈现 → [feedback](feedback.md)
- 按钮着色 → [action-button-theme](action-button-theme.md)
- 取数与写操作 → [vue/data](../../vue/references/data.md)

## HOW

1. 按用途定位封装，不用 naive 原语手搓
2. 通用组件只表达 UI 与交互：不内嵌取数、不碰 HTTP、不写死样式
3. 异步组件按 `FetchState` 或 `MutationState` 的 `kind` 穷尽分支
4. 列表页用 `LcTableView` 加工具栏，容器链保证 `flex: 1` 与 `min-height: 0`
5. 形态选择：按钮 `ActionButton`，枚举 `Enum*`，标签 `Chip`，表格 `LcTableView`，区块状态 `WidgetState`

### 示例

门控按钮与枚举筛选，按钮契约与着色见 [action-button-theme](action-button-theme.md)：

```vue
<LcTableToolbarFilter name="masked">
  <EnumSelect v-model="filters.masked" :options="ENUMS.masked" style="width: var(--control-sm)" />
</LcTableToolbarFilter>
<ActionButton :access-decision="() => createDecision" :icon="IconLucidePlus" tone="brand" @click="openCreate">
  {{ t("cmp.ciVariable.action.add.label") }}
</ActionButton>
```

业务选择器：

```vue
<UserSelect v-model="form.owners" :mode="props.mode" multiple />
```

## 参考

目录分工以各表 `位置` 列为准，业务件在 `src/components/business/`。

### 状态机

除 `idle` 外的五个都是要呈现的态，合称五态。

| kind         | 含义             | 渲染                       |
|:-------------|:-----------------|:---------------------------|
| `idle`       | 未触发           | 不渲染，或骨架             |
| `loading`    | 首屏加载         | Skeleton                   |
| `success`    | 成功且有数据     | 正常渲染                   |
| `empty`      | 成功但无数据     | 空态加行动指引             |
| `refreshing` | 持旧数据后台刷新 | 现有数据加顶栏指示         |
| `error`      | 失败，可带 data  | 行内错误加重试，或全局通知 |

写侧 `MutationState` 只有 `idle` / `loading` / `success` / `error` 四态，失败即终态。

### 动作与确认

| 组件           | 位置                        | 契约                                   |
|:---------------|:----------------------------|:---------------------------------------|
| `ActionButton` | `src/components/ui/`        | 页面 / 列表独立动作入口：权限门控 / 确认 / loading / 成功回执 |
| `PopConfirm`   | `src/shared/components/ui/` | 二次确认气泡                           |

`ActionButton` 关键 props：`access-decision` 接受值或 getter，`action` 为异步处理器，`confirm` 加 `confirm-title` 做气泡确认，`tone` 见 [action-button-theme](action-button-theme.md)。
权限侧：`can` 收单个码或数组，默认全部命中，`canAny` 为真则任一命中；`canMode` 决定无权限时隐藏还是留禁用态带提示；`access-decision` 返回字符串时，该字符串即禁用原因。
权限值在渲染之外被捕获时，如 setup 构造的配置对象或 `h()` 参数，须传 getter `() => decision`。

- `action`：只给真正发请求的处理器
- 纯触发动作：开抽屉、弹窗、跳转、切步骤、本地下载，用 `@click`
- `action` 机制：先转圈，再闪对号
- 误用后果：纯触发动作没有可报告结果，闪对号是假的成功反馈

### 表格件

| 组件                   | 位置                | 用途                                                |
|:-----------------------|:--------------------|:----------------------------------------------------|
| `LcTableView`          | `src/shared/table/` | 数据表格，含空态、错误态、加载态；分页由 pager 提供 |
| `LcTableToolbar`       | `src/shared/table/` | 工具栏容器                                          |
| `LcTableToolbarFilter` | `src/shared/table/` | 筛选控件位                                          |
| `LcCursorPager`        | `src/shared/table/` | 游标分页器                                          |

- `LcTableView` 必须占满弹性链，否则高度塌为 0，权威在 [spec-libci-ui](../../../../libci-spec/ui.md)
- `LcTableToolbar` 收 `:source="table"`，筛选态与「已筛选」提示由它读同一份源
- 筛选控件用 `LcTableToolbarFilter`，字段定义类型是 `FilterFieldDef`
- 非 `LcTableView` 消费方的首屏装载见 [vue/data](../../vue/references/data.md)

### 表单件

| 组件                    | 位置                        | 用途                                                              |
|:------------------------|:----------------------------|:------------------------------------------------------------------|
| `LcFormDrawer`          | `src/shared/form/`          | 抽屉骨架，传 `form` 时挂恢复条                                    |
| `LcFormDraftRestoreBar` | `src/shared/form/`          | 草稿恢复条，由抽屉自动渲染                                        |
| `LcFormItem`            | `src/shared/form/`          | 按 `path` 注入错误，`display` 项不绑                              |
| `LcFormErrorTip`        | `src/shared/form/`          | 非字段错误的行内提示                                              |
| `useFormModel`          | `src/shared/form/`          | 数据、校验、脏值、草稿                                            |
| `useFormAction`         | `src/shared/form/`          | 校验、提交、清草稿                                                |
| `DateRangePicker`       | `src/shared/components/ui/` | 日期区间选择，对外值是 `{ from, to }` 秒级 ISO                    |
| `PasswordStrength`      | `src/shared/components/ui/` | 密码强度分档提示，空值不展示，`personal` 参与「不含个人信息」判定 |

- 抽屉 `show` 走 `defineModel<boolean>("show", { required: true })`，父级 `v-model:show`
- 抽屉常驻挂载，不用 `v-if` 控制，否则 `watch(show)` 不触发 `load`
- 字段错误接法见 [table-and-forms](table-and-forms.md)
- 日期区间的换算只在 `DateRangePicker` 内做：`from` 为起始日零点，`to` 为结束日次日零点即结束日开区间，页面不自己拼 ISO

### 展示类

| 组件                                                   | 位置                          | 用途                                                                                              |
|:-------------------------------------------------------|:------------------------------|:--------------------------------------------------------------------------------------------------|
| `EnumSelect` / `EnumDisplay` / `EnumDot` / `EnumRadio` | `src/shared/components/enum/` | 枚举下拉、只读展示、状态点、单选组                                                                |
| `Chip`                                                 | `src/shared/components/ui/`   | 胶囊标签，统一用这个                                                                              |
| `ColorTag`                                             | `src/shared/components/ui/`   | 语义色标签，按 label 哈希取色                                                                     |
| `CopyableText`                                         | `src/shared/components/ui/`   | 可复制文本                                                                                        |
| `RelativeTime`                                         | `src/shared/components/ui/`   | 相对时间                                                                                          |
| `KeywordsSearch`                                       | `src/shared/components/ui/`   | 关键词搜索                                                                                        |
| `CommitShaDisplay`                                     | `src/components/git/`         | commit sha 短码，悬浮给全码与复制                                                                 |
| `DescGroup`                                            | `src/components/ui/`          | 键值描述列表                                                                                      |
| `JsonView` / `YamlView`                                | `src/shared/components/ui/`   | JSON 与 YAML 展示                                                                                 |
| `SegmentedSwitcher`                                    | `src/shared/components/ui/`   | 分段切换                                                                                          |
| `PageHeader`                                           | `src/components/ui/`          | 页头，标题加面包屑                                                                                |
| `WidgetState`                                          | `src/components/ui/`          | 区块三态占位，`kind` 取 loading / error / empty，`error` 按 `error.<code>` 解析，`retry` 统一重试 |

### 布局与入口

| 组件              | 位置                        | 用途                                                                       |
|:------------------|:----------------------------|:---------------------------------------------------------------------------|
| `LcSectionLayout` | `src/shared/components/ui/` | 左导航两栏骨架，`items` 决定导航项，滚动高亮由 `setContentEl` 交回的容器算 |
| `FilterButton`    | `src/components/ui/`        | 筛选入口按钮，`active` 落高亮，`label` 超 `maxWidth` 截断                  |
| `LoadMoreBar`     | `src/components/ui/`        | 按钮式加载更多，`hasMore` 为假且无错时整条不渲染                           |
| `PullToLoad`      | `src/shared/components/ui/` | 滚动到底与拉到顶续载，`rows` 由插槽取，`refresh` 供筛选变更后重取          |
| `PickCardShell`   | `src/components/ui/`        | 选择卡外壳，`title` 加 `hint` 加箭头，点击由外层容器接                     |

无限滚动用 `PullToLoad`，显式点击续载用 `LoadMoreBar`，两者不叠加。

### 业务选择器

`UserSelect` 在 `src/components/business/UserSelect.vue`，是 `NSelect` 的包装，走裸 `v-model`。

- `mode` 必填，取 `admin` 或 `user`，决定用 `AdminAccountsApi` 还是 `AccountsApi`
- 搜索内置：300ms 防抖，`minChars` 以下不出选项并给提示
- `multiple` 多选，`readonly` 与 `disabled` 落到同一禁用态
- 选中值不在当前选项内时，用 `AccountsApi.briefs` 回填，故只读态首帧也能显示名字
- 错误由内部 `useFetch` 以 `errorsToCaller: true` 交给组件内联呈现
- 实例与仓库选择分别用 `GitInstancePickCard` 与 `GitRepoPickCard`，外壳是 `PickCardShell`，值走裸 `v-model`

### naive-ui 已知坑

| 坑                                      | 处理                                                                                                                                  |
|:----------------------------------------|:--------------------------------------------------------------------------------------------------------------------------------------|
| `remote` 加 `tag` 无法动态输入          | 源码有 `tag && !remote` 守卫，改用 `filterable` 加 `@search` 加 `:filter="() => true"`                                                |
| `render-option` 整体替换节点丢 padding  | 自带 `var(--n-option-padding-*)`                                                                                                      |
| 下拉 options 每次重建                   | 用 `computed`                                                                                                                         |
| teleport 内容 scoped 样式失效           | 非 scoped 全局 `<style>` 加 `libci-` 前缀                                                                                             |
| `NInputNumber` 录 ID 被滚轮与方向键改动 | 加 `:show-button="false"` 与 `:keyboard="{ ArrowUp: false, ArrowDown: false }"`，权威在 [spec-libci-ui](../../../../libci-spec/ui.md) |

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 手搓 `NButton` 拼权限与 loading | 职责错位：三处各写一遍，必漏一处 | 独立动作入口用 `ActionButton`；抽屉内紧凑按钮用 `NButton` / `useMutation` / `PopConfirm` | 看独立入口是否同时手拼权限与 loading |
| 漏 `empty` 分支 | 静默失效：空数据渲染成空白 | `kind` 穷尽，`empty` 给指引 | 看 `switch` 或 `v-if` 是否覆盖六个 kind |
| 给 `UserSelect` 传 `source` | 符号不存在：无该 prop，类型报错 | 传 `mode`，取数在组件内 | `./scripts/verify.sh typecheck` |
| `UserSelect` 用 `v-model:value` | 语义反选：包装组件不认 `value` | 裸 `v-model` | 选中后看 `modelValue` 是否为 `undefined` |
| 抽屉用 `v-if` 控制显隐 | 静默失效：`load` 不触发，打开即空白表单 | 常驻挂载，用 `show` | 打开抽屉看是否走 `load` 的断点 |
| 区块错误态自绘 `NAlert`、加载态自绘 `NSpin` | 职责错位：`error.<code>` 词条不生效，重试各写一遍 | `WidgetState` 按 `kind` 呈现 | 看错误出口是否只经 `WidgetState` |
| 表格页外再包一层 `WidgetState` | 职责错位：表格自带状态兜底，外层重复空态错误态 | 只给非表格区块加 `WidgetState` | 看错误时是否同时出现两处提示 |
| `PullToLoad` 与 `LoadMoreBar` 同页叠加 | 职责错位：触底与点击都发请求，末页重复拉取 | 二选一 | 看触底一次是否只发一个请求 |
