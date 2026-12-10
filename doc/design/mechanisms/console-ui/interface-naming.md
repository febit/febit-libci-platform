---
name: 接口命名约定（组件与 composable 的参数）
description: 组件与 composable 参数命名的判据与契约。
---

# 接口命名约定（组件与 composable 的参数）

## 性质

- **同一概念全仓一词**：布尔可读性、开启态、错误归属、草稿键、回调形态，每族只有一套词，不随组件另起名。
- **命名即契约**：参数名决定调用方如何使用（内联呈现 / 全局 toast / 双向绑定边界），错名即错语义——它比实现更早地约束了用法。

## 判据（优先于清单）

清单永远列不全且越列越像待填表；判据可迁移到未列举的情形。新增任何 prop / option 字段前，逐条自问：

1. **同一概念是否全仓一词** —— 布尔开关系用 `clearable` / `editable` / `disabled` / `readonly` 肯定式，禁止 `noX` /
   `disableX` 否定式；开启态统一 `show` / `visible`（抽屉 / 弹窗用 `show`、内联浮层用 `visible`）；定时类用 `autoX`。

- 为什么：否定式把「默认开启还是关闭」藏进名字，调用方须反推；肯定式默认值即是名字所问的题面。

2. **v-model 是否按叶子 / 包装分层** —— Naive 叶子控件用 `v-model:value`；自定义包装（`defineModel`）与表单 / 选择器用裸
   `v-model`。

- 为什么：裸 `v-model` 误写为 `v-model:value` 会静默不回写，且包装层本就该隐藏内部 `value` 细节，不应把内部键暴露成公共契约。

3. **布尔开关是否只表「归属」不表「行为」** —— 如 `errorsToCaller` 仅决定错误交给谁（调用方内联 vs 全局
   notify），不表示「会自动内联显示」；置真必须配套呈现出口，否则错误既不弹也不显（双重静默）。

- 为什么：开关名若暗示行为，调用方会漏接呈现，把显式契约退化成隐式约定。

4. **回调形态是否随「读 / 写」分档** —— 写操作（`useMutation` / `useFormAction`）的 `onSuccess` 一律 `(data, vars)` 双参；取数（
   `useFetch`）的 `onSuccess` 是 `(data)` 单参（取数无需回传入参）。二者不混用。

- 为什么：写操作的 `vars` 是该次提交入参，调用方需它定位刚操作的行 / 刷新对应实体；取数没有等价的「入参回传」需求，强加第二参只会空置。表格
  `onLoaded` / `onError` 形态以 `useOffsetTableSource` 为准。

正例：[data-action.vue](../../../../.agent/templates/frontend/samples/data-action.vue)、[settings-panel.vue](../../../../.agent/templates/frontend/samples/settings-panel.vue)。

5. **草稿键是否两要素** —— `featureKey` + 稳定 `id`（getter）派生存储槽，二者缺一不可，且同一表单只占一份。

- 为什么：缺稳定 `id` 会在实体切换时串稿（把 A 的稿恢复到 B）；缺 `featureKey` 会在不同表单间串稿。

6. **错误出口是否唯一** —— 同一交互的错误只走一条链路（内联 `LcFormErrorTip` / 面板 `WidgetState` / 全局 notify），不双写双出口。

- 为什么：双出口会重复呈现或互相覆盖，且让「错误该响哪」失焦，破坏 [principles.md](principles.md) 的「错误拦截与呈现分离」。

## 与相邻文档

| 想要                                                                                            | 去哪                                                                                                                    |
|-------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------|
| 可执行红线的 do / don't（含 `v-model` 契约、`errorsToCaller`、`featureKey`+`id`、错误出口唯一） | [spec-libci-ui](../../../../.agent/libci-spec/ui.md)（一.8 表单原语、一.9 错误出口、一.11 草稿 id、三「v-model 契约」） |
| 错误拦截与呈现分离的总则 why                                                                    | [principles.md](principles.md)「错误拦截与呈现分离」                                                                    |
| 反馈渠道裁决（modal/message/notify/inline 怎么选）                                              | frontend skill `feedback.md`                                                                                            |
