---
name: 反馈与错误呈现
description: 发回执与通知、呈现错误或给破坏性操作加确认时读。覆盖三通道入口、错误域到通道的映射、errorsToCaller 的归属与确认分级；不含字段错误落点。
---

# 反馈与错误呈现

## WHAT

唯一入口是 `useFeedback()`，出处 `src/shared/composables/useFeedback.ts`，对外只有三个通道：回执 `message`、通知 `notify`、决策 `modal`。
通道不由调用方挑：传 `AppError` 时先看它自带的 `channel`，没有才由 `decideChannel` 与 `decideSeverity` 裁决，依据只有错误域、错误码、`severity` 覆盖值三样。
唯一的例外是字段错误：域为 `validation` 时通道判为 `inline`，不进任何通道，直接落 `fieldSink`。

## WHEN

适合：

- 操作成功或失败后要给人回执
- 错误需要用户留意，甚至给重试入口
- 需要用户表态才能继续，如权限不足、名称冲突
- 破坏性操作要二次确认或严格输入确认

不适合：

- 字段错误 → [table-and-forms](table-and-forms.md) 的 `LcFormItem`
- 页面内持续存在的错误态 → `FetchState` 的 `error` 分支

## HOW

1. 取入口：`const { message, notify, modal } = useFeedback()`
2. 传错误对象：能拿到 `AppError` 就整对象传入，让 `decideChannel` 裁决
3. 传文案：纯业务回执用字符串或 `FeedbackMessageOptions`，不伪造错误码
4. 判呈现归属：设 `errorsToCaller: true` 时必须自行渲染，无处内联就不要设
5. 加确认：按「参考」的确认分级选通道

### 示例

纯回执的调用形态，不含提交编排：

```ts
const { message } = useFeedback();
message({ kind: "success", message: t("feat.home.createWizard.feedback.createdSpace.title") });
```

## 参考

### 三通道

| 通道 | 方法             | 原语            | 用途                           |
|:-----|:-----------------|:----------------|:-------------------------------|
| 回执 | `message(input)` | `NMessage`      | 极轻、非阻断、顶部居中         |
| 通知 | `notify(input)`  | `NNotification` | 需留意，右上角，可带 `onRetry` |
| 决策 | `modal(opts)`    | `NDialog`       | 阻塞，返回 `Promise<boolean>`  |

`message` 与 `notify` 接受字符串、对应 Options 或 `AppError`；`modal` 接受 `FeedbackModalOptions` 或 `AppError`。

### 错误域到通道

| 错误域       | 判定来源                                                                                                      | 通道                                             |
| :----------- | :------------------------------------------------------------------------------------------------------------ | :----------------------------------------------- |
| validation   | 422，域为 `validation`                                                                                        | inline，落 `fieldSink`，不进通知                 |
| permission   | 403，域为 `permission`                                                                                        | modal，配只读态                                  |
| 冲突         | `isConflictError` 判 `CONSOLE_NAME_CONFLICT` / `PERSISTENCE_DB_UNIQUE_CONFLICT` / `CONSOLE_MEMBER_LAST_OWNER` | modal                                            |
| transport    | 断网、超时、401、5xx                                                                                          | notify，`useFetch` 附 `retryable` 与 `onRetry`   |
| business     | 404、405 及其余 4xx 带 `code`                                                                                 | notify，按严重度定样式                           |

HTTP 错误在 `normalizeError` 阶段就按状态码定好 `channel`：403 走 modal，422 走 inline，其余 notify，故上表对传输错误直接成立。业务侧自造的 `AppError` 没有 `channel`，才轮到 `decideChannel` 按域裁决。

`inline` 是本文件唯一不接手的通道：`showError` 遇到即返回，靠 `fieldSink` 落到控件旁，没人接就静默。

`decideChannel` 顺序：冲突码 → 域固定通道 → `info` 严重度走 `message`，其余走 `notify`。
`decideSeverity` 顺序：`err.severity` → 冲突 `warn` → `CONSOLE_PROJECT_SPACE_NOT_EMPTY` 为 `info` → 域为 business 且 `httpStatus ≥ 500` 升 `critical` → 按域兜底。

### 严重度与去重

| 严重度           | 呈现   | ttl |
|:-----------------|:-------|:----|
| critical / error | 红色   | 6s  |
| warn             | 黄色   | 4s  |
| info             | 信息色 | 3s  |

同一 `code|httpStatus|message` 组合在 3s 内只呈现一次，由 `useFeedback` 内部去重；同码不同文案不会互相抑制。

### 重试入口

不由业务写：`ActionButton` 的 `action` 与 `useFetch` 在 transport 域失败时自动补 `retryable` 与 `onRetry`，其余域没有重试入口。

### errorsToCaller 的默认值

| 入口            | 默认    | 含义                                 |
|:----------------|:--------|:-------------------------------------|
| `useFetch`      | `false` | 框架弹                               |
| `useMutation`   | `false` | 框架弹，字段错误仍优先落 `fieldSink` |
| `useFormAction` | `true`  | 框架不弹，调用方必须呈现             |
| `ActionButton`  | `true`  | 同上                                 |

设了 `errorsToCaller: true` 却无人渲染 = 既不弹也不显示，由 `src/test/feedback-guardrails.test.ts` 守卫。

### 破坏性操作分级

| 等级 | 场景                                   | 确认方式                                                                |
|:-----|:---------------------------------------|:------------------------------------------------------------------------|
| 高   | 删除项目、改项目路径、撤最后一个 Owner | `modal` 加输入目标标识，`isStrictConfirmMatched` 严格匹配，并列影响清单 |
| 低   | 取消执行、停用实例、移除记录           | `ActionButton` 的 `confirm` 加 `confirmTitle`，或 `PopConfirm`          |

### 原语替代

| 想做       | 用          | 不用                |
|:-----------|:------------|:--------------------|
| 极轻回执   | `message()` | `useMessage()`      |
| 需留意通知 | `notify()`  | `useNotification()` |
| 阻塞决策   | `modal()`   | `useDialog()`       |

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 字段错误走 `notify` | 语义反选：打断填写流，用户看不出哪个字段错 | `fieldSink` 到 `LcFormItem` | 搜 `notify` 调用点是否带 422 分支 |
| 设 `errorsToCaller: true` 后不渲染 | 静默失效：错误既不弹也不显示 | 渲染 `state.error`，或改回默认 | `./scripts/verify.sh test`，feedback-guardrails 失败即此 |
| 业务页 `if (err.code === ...)` 分支弹文案 | 职责错位：新码无词条，只能显示后端原始 message | 在 `error` 命名空间加同名键，交 `resolveErrorMessage` | `grep -rn "error.code" src --include=*.vue` |
| 冲突自动重试 | 语义反选：覆盖他人刚写入的结果 | 交 `modal` 让用户决策 | 看冲突分支是否调用 `retry` |
| 高危删除只用 `confirm` 气泡 | 职责错位：少一次输入校验，误删不可逆 | `modal` 加 `isStrictConfirmMatched` | `grep -rn "isStrictConfirmMatched" src/views` |
| 写 `message(err)` 想让错误走轻回执 | 语义反选：传 `AppError` 时通道由 `decideChannel` 决定 | 纯回执传字符串或 Options | 看该错误实际出现在哪个位置 |
