---
name: ActionButton 着色语义
description: 给按钮定色或判 tone 该怎么选时读。覆盖 `ActionButton` 的 `type` 与 `tone` 分工、tone 业务语义表与防彩虹判据；不含颜色令牌与暗色适配。
---

# ActionButton 着色语义

## WHAT

`ActionButton` 的着色由 `type` 与 `tone` 分工：`type` 取 naive 原生语义值，`tone` 是本组件扩展的业务语义色，`tone` 覆盖 `type`。
`tone` 是确定性语义色，取值由 `ActionTone` 定义，实心底色加白字，hover 与 pressed 自动派生。
判据是同一动作站内颜色恒定：颜色表达业务情绪，不随上下文变。维度令牌与暗色适配归 [vue/theme](../../vue/references/theme.md)，组件契约与权限、确认归 [components](components.md)，本文件只管配色语义。

## WHEN

适合：

- 新增按钮，要定 `type` 或 `tone`
- 评审时判某个按钮是否着色过头
- 同一操作栏里颜色冲突，需要一个取舍判据

不适合：

- 图标选择与可访问名、确认流程 → [components](components.md) 的 `ActionButton` 段
- 主题令牌本身 → [vue/theme](../../vue/references/theme.md)

## HOW

1. 先判语义：主操作、高危推进、破坏、中性，还是纯信息
2. 语义落在 naive 五值内就用 `type`，不把 `type` 外扩成业务色
3. 语义是信息、成功、启用这类色相，用 `tone`，取值按语义表，不为醒目临时上色
4. 一区域只留一个实心主色，其余降为柔和
5. 行内动作优先柔和色，非强主操作不上实心强色
6. 纯图标按钮补 `aria-label` 或悬浮提示

按钮的完整调用片段见 [components](components.md) 的门控按钮示例，本文件只列取值。

## 参考

### 维度一 type

| 值         | 外观       | 典型场景                                 |
|:-----------|:-----------|:-----------------------------------------|
| `primary`  | 蓝底白字   | 保存、创建、提交、编辑、导入、连接       |
| `warning`  | 橙底白字   | 覆盖、重新部署、归档                     |
| `error`    | 红底白字   | 删除、移除、停用、取消运行               |
| `tertiary` | 浅色柔和   | 取消、关闭、复制、刷新、重试、历史、返回 |
| `default`  | 灰描边白底 | 极少数纯中性，优先 `tertiary`            |

### 维度二 tone

新增色相须走讨论，表外不自创取值。

| tone       | 色相   | 业务语义                       |
|:-----------|:-------|:-------------------------------|
| `success`  | 绿     | 正向完成、社交邀请             |
| `emerald`  | 翠绿   | 成功、健康、验证通过           |
| `lime`     | 黄绿   | 启用、激活、起步               |
| `teal`     | 蓝绿   | 运行、调试、实验               |
| `info`     | 青     | 信息、查看、详情               |
| `sky`      | 天蓝   | 启动、跳转、前往               |
| `brand`    | 蓝     | 主品牌、主操作，等价 `primary` |
| `indigo`   | 靛     | 打开、次级入口                 |
| `upgrade`  | 紫罗兰 | 授权、提权、升级               |
| `purple`   | 紫     | 高级、专属                     |
| `fuchsia`  | 品红   | 高亮、特色、新功能标记         |
| `pink`     | 粉     | 喜爱、星标                     |
| `rose`     | 玫红   | 关注、收藏、标记               |
| `danger`   | 红     | 破坏性操作，与 `error` 同语义  |
| `orange`   | 橙     | 提速、进阶                     |
| `warning`  | 琥珀   | 谨慎、高危推进                 |
| `gold`     | 金     | 荣誉、星、收藏金               |
| `neutral`  | 石板灰 | 中性、轻量次操作               |
| `graphite` | 深石板 | 深中性、次级                   |

### 防彩虹判据

- 颜色是业务情绪，不是装饰，按语义显式指定
- 一区域实心主色 ≤ 1
- 行内动作轻量化，优先柔和色
- `tone` 同时决定确认气泡语义，确认分级见 [feedback](feedback.md)
- `type` 不接受信息、成功这类值，此类需求改用 `tone`
- 纯图标按钮必带可访问名

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 一个操作栏两个 `tone="brand"` | 语义反选：视觉无主次，用户不知该点哪个 | 只留一个实心主色，其余 `tertiary` | 数同一 `#template #actions` 内实心按钮个数 |
| 给删除按钮配 `tone="info"` | 语义反选：颜色与语义相反，误导用户 | `tone="danger"` 或 `type="error"` | 对照上表语义列 |
| 为了醒目给普通查看按钮上 `brand` | 职责错位：彩虹化起点，后续每个按钮都想争主色 | 行内动作 `tertiary` 或 `tone="info"` | 看表格行内是否出现实心主色 |
| 给 `type` 传 `success` | 类型不匹配：类型不接受该值，编译报错 | 用 `tone="emerald"` | `./scripts/verify.sh typecheck` |
| 纯图标按钮省 `aria-label` | 语义反选：读屏与键盘用户不可辨 | 补 `aria-label` 或 `tooltip` | `grep -rn '<ActionButton' src` 看自闭合标签是否带可访问名 |
