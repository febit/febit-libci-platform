---
name: 前端 Naive UI 层
description: 用组件、写表格或抽屉表单、处理反馈与破坏性操作时读。职责是让交互走已封装契约与唯一入口：按钮带权限与确认、表格带数据源、字段错误落控件旁、反馈不散落；不含取数写操作与色值令牌本身。
---

# 前端 Naive UI 层

> 入口：`ActionButton` / `LcTableView` / `LcFormDrawer` / `LcFormItem` / `useFormModel` 与 `useFormAction` / `useFeedback`
> 定位：组件契约与状态机收口，反馈只走 `useFeedback`，不直接用 naive 的 message / notification / dialog 原语

## 子技能

责任域按进入点划分。按「进」的失败信号命中，不按目录读。

- **[components](references/components.md)** — 状态机与状态、组件清单、展示类、naive 已知坑
  进：手搓 `NButton` 或漏 `empty` 分支 → 权限确认 loading 漏写，空态空白
  不进：抽屉接线 → [table-and-forms](references/table-and-forms.md)

- **[table-and-forms](references/table-and-forms.md)** — 抽屉接线要素、草稿槽位、字段错误落点
  进：漏 `provide` 或手写 `:feedback` → 错误静默不显示
  不进：取数 → [vue/data](../vue/references/data.md)

- **[feedback](references/feedback.md)** — `useFeedback` 通道、错误域映射、确认分级
  进：设 `errorsToCaller` 不渲染或高危只用气泡 → 错误双重静默或误删不可逆
  不进：字段错误 → [table-and-forms](references/table-and-forms.md)

- **[action-button-theme](references/action-button-theme.md)** — `ActionButton` 的 `type` / `tone` 分工、防彩虹
  进：一栏多主色或删除配 `tone="info"` → 视觉无主次，颜色与语义相反
  不进：色值令牌 → [vue/theme](../vue/references/theme.md)

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:-----|:---------------|
| ① | 自定义包装组件用裸 `v-model`，只有 Naive 叶子用 `v-model:value` | `modelValue` 不更新，值为 `undefined` |
| ② | 字段用 `LcFormItem` 的 `path` 绑定，宿主 `provide(LC_FORM_MODEL_KEY, form)` | 错误不落到控件旁，dev 控制台 `[LcFormItem]` 告警 |
| ③ | `FetchState` 与 `MutationState` 按判别联合判 `kind`，穷尽分支 | 漏分支渲染 `undefined`，空数据页白屏 |
| ④ | 破坏性操作必须二次确认，低危 `confirm` 加 `confirmTitle`，高危 `modal` 加严格匹配 | 直接执行，误删不可逆 |
| ⑤ | 颜色走主题令牌，间距字号走尺度阶梯 | 切暗色不跟随，或出现同值多别名 |

## 决策

| 你的情况 | 用哪个 | 该新建抽象还是就地写 |
|:---------|:-------|:---------------------|
| 任何按钮 | `ActionButton`，权限确认 loading 一体 | 新建封装组件：同一带状态按钮形态在三个以上页面出现；不要：单页就地，不手搓 `NButton` 堆 props |
| 列表页 | `LcTableView` 加 `LcTableToolbar` | 新建：无；不要：就地套现成表格壳，不新造表格 |
| 编辑表单 | `LcFormDrawer` 加 `useFormModel` 与 `useFormAction` | 新建封装：多表单共用同一字段组合时抽业务表单件；不要：单表单就地用三要素 |
| 表单字段 | `LcFormItem` 的 `path` | 新建：无；不要：就地绑 `path`，不手写 `:feedback` 三元 |
| 枚举展示与下拉 | `EnumSelect` / `EnumDisplay` / `EnumDot` / `EnumRadio` | 新建：无；不要：就地用现成枚举件，不手写选项数组 |
| 反馈与确认 | `useFeedback` 的 `message` / `notify` / `modal` | 新建：无；不要：就地走唯一入口，不用 naive 原语 |

## 坑

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 区块错误态自绘 `NAlert`、加载态自绘 `NSpin` | 职责错位：`error.<code>` 词条不生效，重试各写一遍 | `WidgetState` 按 `kind` 呈现 | 看错误出口是否只经 `WidgetState` |
| 表格页外再包一层 `WidgetState` | 职责错位：表格自带状态兜底，外层重复空态错误态 | 只给非表格区块加 `WidgetState` | 看错误时是否同时出现两处提示 |

## 自己验

- `cd libci-console-ui && ./scripts/verify.sh typecheck`：`v-model` 契约与 props 类型错在此暴露
- 手点新增的破坏性操作：应先弹确认，而不是直接执行
- 切暗色主题看新样式：颜色不跟随即写死了色值
