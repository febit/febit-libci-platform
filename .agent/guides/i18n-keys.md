---
name: i18n key 层级约定
description: i18n key 的归属判据、命名空间与结构不变量。
---

# i18n key 层级约定

> key 按点分层级组织：一实体一命名空间、UI 与通用动作下沉、实体归 `entity.`、页面归 `feat.`。
> 本文件只定义 key 的点分层级；文件布局、审计、批量改名见 [frontend/ts skill](../skills/frontend/ts/SKILL.md)
> （[i18n.md](../skills/frontend/ts/references/i18n.md)）。

## 一、归属判据

> 一个 key 归哪层，依自身稳定来源：描述的领域概念、有无对应 TS 类型或组件 / 页面支撑；不依频次、复用预期或词面。

- 先看渲染场景，再看词面；冲突时场景优先。

| 渲染位置                       | 归属                                     |
|:-------------------------------|------------------------------------------|
| 表单字段、列头、详情字段名     | `props.{字段}.label`                     |
| 按钮文字、菜单项、`aria-label` | `action.{动作}.label`                    |
| 输入框占位                     | `props.{字段}.placeholder`               |
| 无可见文字的图标按钮           | `action.{动作}.tooltip`                  |
| 确认弹窗                       | `action.{动作}.confirm.{message\|title}` |
| 说明 / 提示条                  | `hint`、`desc`                           |

- 同一概念只定义一处，其余用 `@:{key}` 引用。
- 字段段名用 UI 尾词；取数据字段名（`props.description.label`，非 `props.remark.label`）。

## 二、顶层命名空间（封闭集）

> 顶层命名空间为封闭集，新增须在 PR 中说明归属判据并经架构评审确认；下表给出结构与收什么，禁令见下文。

| 顶层         | 结构                                                                                                        | 收什么                                 |
|--------------|-------------------------------------------------------------------------------------------------------------|----------------------------------------|
| `entity`     | `entity.{实体}.{语义段}.{leaf}`<br>`props`、`action`、`status`、`lifecycle`、`feedback`、`empty`、`filters` | 实体的属性与操作                       |
| `feat`       | `feat.{流程}.{结构段?}.{leaf}`<br>`section`、`tab`、`feedback`、`empty`、`filters`、`action`                | 页面 / 流程壳                          |
| `cmp`        | `cmp.{组件}.{语义段}`                                                                                       | 跨流程复用的组件与界面态 copy          |
| `base`       | `base.props.{词}`<br>`base.action.{词}.{语义位}`<br>`base.status.{词}`                                      | 脱离任何组件 / 实体 / 页面的通用原子词 |
| `error`      | `error.{ERROR_CODE}`                                                                                        | 后端错误码契约                         |
| `enum`       | `enum.{枚举名}.{枚举值}`                                                                                    | 有 TS / 后端枚举支撑的展示             |
| `validation` | `validation.{code}.{scope?}`                                                                                | 字段级人话校验                         |

### 禁令

- `entity`：禁 `columns` 段、`entity.*.detail`、实体名带页面 scope；实体名用专有名，不用泛词如 `entity.repo.*`
- `feat`：实体字段与生命周期操作归 `entity.{实体}.props.*` 或 `base.props.*`；路由页按 View 名取小写驼峰段，不另造缩写或去前缀；实体名可作后台列表页段名，其下只放页面壳词
- `cmp`：禁按 UI 态堆词与名词直挂。
  - 动作 → `action.*`
  - 状态 → `status.*`
  - 结果 → `feedback.*`
  - 字段 → `props.*`
- `base`：禁 `base.cancel` 这类动作裸词与 loading / empty 裸词；通用按钮文案走 `base.action.{动作}.label`
- `error`：禁自造或本地化 CODE；zh/en 两侧同步
- `enum`：禁自造或本地化取值；键原样镜像枚举 wire 值，含连字符；渲染见 [enum-dictionary skill](../skills/domain/enum-dictionary/SKILL.md)
- `validation`：禁 scope 前置与字段标签混进校验；code 前置；有变体时通用值归 `.default`

### 选顶层

- 被路由直接渲染 → `feat`；被多页嵌入 → `cmp`；拿不准是否通用 → 放所属组件 / 实体， **不塞 `base`**。
- `nav` 单列（归 `feat.nav`）；在 `feat.nav` 定义实体页 label（走 `@:entity.实体.label`）。

## 三、结构不变量：父子不可同体

> 叶子是字符串，不能再挂子节点。通用文案让位到具体语义位：

| 场景         | 让位到               |
|:-------------|----------------------|
| 通用兜底值   | `.default`           |
| 确认弹窗正文 | `.confirm.message`   |
| 分组标题     | `.section.<x>.title` |
| 字段标签     | `.label`             |

- 父子同体（`validation.max` 与 `validation.max.name` 并存）→ `validation.max.default` 与 `validation.max.name`
- 为对齐给无变体者加 `.default`（`validation.min` / `slug` / `path` 保持扁平）

## 项目附加条款

- 实体是闭集，新增须在 PR 中说明归属判据并经架构评审确认；按同目录结构补齐中英双语
- 关联实体嵌套成子资源（各自独立成命名空间）
- 自造缩写仅限 `nav` `enum` `stat` `env` `repo` `feat` `cmp`
- 段名非 camelCase 或首字母大写（`enum` 取值原样镜像 wire 值、`error` CODE 大写、`feat.systemInfo.{category,connectivity}`
  逐字镜像后端标识、含 `${}` 的动态段，均为例外，由审计脚本校验）
