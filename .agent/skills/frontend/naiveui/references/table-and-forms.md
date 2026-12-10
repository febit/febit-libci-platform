---
name: 抽屉表单与字段错误
description: 写编辑抽屉、接服务端字段错误或做本地草稿时读。覆盖抽屉表单三要素、草稿槽位与字段错误落点；不含取数 composables 与反馈通道。
---

# 抽屉表单与字段错误

## WHAT

入口 `src/shared/form/` 的 `useFormModel`、`LcFormDrawer.vue`、`useFormAction`；三者构成一次抽屉表单，缺一即不成立：`useFormModel` 持有数据、校验、脏值与草稿，`LcFormDrawer` 提供抽屉壳并在传 `form` 时挂草稿恢复条，`useFormAction` 串校验、提交与清稿。
错误呈现不在上述三件事里：`LcFormItem` 是 `NFormItem` 的包装，按 `path` 自动注入错误，每个字段都要经过它，手写 `:feedback` 视为绕过。
宿主与字段靠注入键连接：宿主 `provide(LC_FORM_MODEL_KEY, form)`，字段 `inject` 取校验态。

## WHEN

适合：

- 写新增或编辑抽屉，需要草稿、脏值、服务端字段错误
- 服务端返回 422 `fieldErrors`，要落到对应控件旁
- 多个抽屉共用一套提交骨架

不适合：

- 只读取数与写操作封装 → [data](../../vue/references/data.md)
- 反馈通道与错误呈现 → [feedback](feedback.md)
- 表格列与数据源 → [components](components.md)

## HOW

1. 建模型：`useFormModel` 传 `defaultValues`、`schema`、`draft`
2. 定槽位：`featureKey` 固定，`id` 编辑态用实体 id，新建态用固定值
3. 暴露：`provide(LC_FORM_MODEL_KEY, form)`，否则字段拿不到校验态
4. 挂抽屉：`:form` 传 `hosts.form` 保住 Ref 引用，`load` 里重置模型以触发草稿检测
5. 接提交：`useFormAction(form, { submit })`，成功后自动清草稿
6. 定归属：抽屉挂 `:error` 则错误内联，未挂则主动呈现，判据见 [feedback](feedback.md)
7. 写字段：`LcFormItem` 带 `path` 与 `label`，不手写 `:feedback`

### 示例

模型与提交：

```ts
const form = useFormModel({
  defaultValues: () => ({name: "", path: "", visibility: "INTERNAL" as "PRIVATE" | "INTERNAL" | "PUBLIC"}),
  schema: {name: [requiredText("base.props.name"), maxLength(MAX_NAME_LENGTH, "base.props.name")]},
  draft: {featureKey: "space-create", id: () => `project:${props.projectId}:space:${props.id ?? "new"}`},
});
provide(LC_FORM_MODEL_KEY, form);

const action = useFormAction(form, {
  submit: async (f: ProjectSpaceCreateForm) => {
    await ProjectSpacesApi.create({body: f});
  },
});
```

抽屉与字段：

```vue
<LcFormDrawer v-model:show="show" :form="hosts.form" :load="load" :title="title" :width="600">
  <NForm class="libci-form-sections" label-placement="top" @submit.prevent="action.submit">
    <LcFormItem :label="t('cmp.ciVariable.props.key.label')" path="key">
      <NInput v-model:value="form.key" :disabled="isEdit" />
    </LcFormItem>
  </NForm>
</LcFormDrawer>
```

模板里 `form` 自动解包，写 `form.key`；脚本里要写 `form.value.key`。

## 参考

### 表单件职责

| 件              | 位置                               | 职责                                                                   |
|:----------------|:-----------------------------------|:-----------------------------------------------------------------------|
| `useFormModel`  | `src/shared/form/useFormModel.ts`  | 数据、校验 hints、脏值、草稿检测                                       |
| `LcFormDrawer`  | `src/shared/form/LcFormDrawer.vue` | 抽屉壳，`form` 有草稿时渲染恢复条，`load` 在打开时调用                 |
| `useFormAction` | `src/shared/form/useFormAction.ts` | 校验 → `useMutation` 提交 → 成功后 commit 草稿                         |
| `LcFormItem`    | `src/shared/form/LcFormItem.vue`   | 按 `path` 注入 `feedback` 与 `validation-status`，`display` 项不绑错误 |

`form` 是 `Ref`，模板里会自动解包，故传 prop 时用 `hosts.form`，不写 `:form="form"`。

### 错误落点

- 服务端字段错误：`useFormAction` 已把 `form.validation.fieldSink` 接到 `useMutation`，422 自动分流
- 控件旁展示：`LcFormItem` 读 `validation.hints[path]`，取严重度最高的一条
- 非字段错误：抽屉 `:error` 或 `LcFormErrorTip`
- 手写 `useMutation` 时须自己传 `fieldSink: form.validation.fieldSink`：422 判为 `inline` 后反馈层直接放手，无人接 `fieldSink` 就彻底静默

### 草稿行为

- 槽位键 = `featureKey` 加 `id`，两者都可传函数，用于随模式变化
- `load` 内 `form.reset()` 后草稿自动检测，命中则渲染恢复条
- 提交成功即清稿；关抽屉不清稿，重开仍可恢复

### 布局原子类

| 场景             | 类                                      |
|:-----------------|:----------------------------------------|
| 行内控件加操作   | `.libci-row` 加 `.libci-actions--fixed` |
| 勾选与标签网格   | `.libci-grid`                           |
| 含辅助文字的堆叠 | `.libci-stack`                          |
| 纯单控件字段     | 不额外包裹                              |

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 漏 `provide(LC_FORM_MODEL_KEY, form)` | 静默失效：`LcFormItem` 取不到校验态，错误静默不显示 | 在抽屉脚本顶层 provide | dev 控制台搜 `[LcFormItem]` 告警 |
| `draft.id` 用自增或时间戳 | 静默失效：关掉重开槽位漂移，命中不到草稿 | 编辑态用实体 id，新建态用固定值 | 关掉抽屉再重开，看恢复条是否出现 |
| `:form="form"` 直接传 | 语义反选：模板解包成数据对象，抽屉拿不到 `draft` 与 `validation` | `hosts = { form }` 后传 `hosts.form` | `grep -n ':form="form"'` 应为 0 |
| 手写 `:feedback="hintOf('x')?.message"` | 职责错位：与宿主注入重复，严重度映射丢失 | `LcFormItem` 的 `path` | `grep -rn "hintOf(" src --include=*.vue` 应为 0 |
| 抽屉未挂 `:error` 却留默认 `errorsToCaller` | 语义反选：框架不弹，页面内联也没有，双重静默 | 显式传 `errorsToCaller: false` 并渲染 | 提交一个必失败请求，看是否有呈现 |
| 手写 `useMutation` 提交 | 职责错位：成功后没人调 `draft.commit()`，草稿不消失 | 用 `useFormAction`，或自行 commit | 提交成功后重开抽屉，恢复条仍弹出即漏了 |
