---
name: 错误契约范式
description: 错误码作为稳定契约的写法：状态码语义、按错误码定日志级别、断言式构造，以及前端按 code 解析文案。
---

# 错误契约范式

> 判据：调用方只看错误码就能决定分支；改名与改状态码都是破坏性变更。

## 判据

- 判据句式见 [health-and-anti-rot](health-and-anti-rot.md)。
- **枚举名即契约**：形态=同名错误码散落多个模块；成立条件=前端与调用方无法按名稳定判定；排除条件=模块间只传 `IResponse` 且不生成前端词条。
- **状态码带重试语义**：形态=语义为不存在却返回 200；成立条件=调用方只能靠判空猜失败类型；排除条件=入参校验由校验层拦截，不入错误枚举。
- **日志级别随错误码**：形态=同一个码在不同调用点配不同级别；成立条件=治理依赖调用方自觉；排除条件=级别可随治理修订，状态码与码名不可改。
- **文案不承载判定**：形态=前端解析后端中文串；成立条件=文案一改分支就失效；排除条件=`CLIENT_ERROR` 的裸异常信息保留为唯一诊断线索。

## 示例

### Java

```java
@lombok.Getter
@lombok.RequiredArgsConstructor
public enum LifecycleErrors implements IErrors {

    // 404 — 资源不存在，可能已被清理
    LIFECYCLE_PIPELINE_NOT_FOUND(404),
    LIFECYCLE_STAGE_NOT_FOUND(404, Logger.WARN),

    // 400 — 缺少必选的业务输入
    LIFECYCLE_JOB_SELECTION_REQUIRED(400),

    // 409 — 乐观锁冲突，可重试
    LIFECYCLE_PIPELINE_CAS_FAILED(409, Logger.INFO),

    // 422 — 状态不允许推进，立即升级且不重试
    LIFECYCLE_PIPELINE_ALREADY_INITIALIZED(422, Logger.INFO),
    LIFECYCLE_PIPELINE_DISALLOWED_BY_STATE(422, Logger.INFO),
    ;
}
```

- **注释承担语义分组**：状态码分组写在枚举上方，一眼看出「422 不重试」这类策略。
- **每个码自带 status**：缺状态码时调用方无法区分不存在与不可纠。
- **级别按码给定**：`LIFECYCLE_STAGE_NOT_FOUND(404, Logger.WARN)` 把需要关注写进定义。
- **断言式构造**：业务侧写
  `LifecycleErrors.LIFECYCLE_STAGE_NOT_FOUND.response("Stage state not found, it may have been cleaned up")`。

形态统一：各模块各持一个枚举，码名带聚合前缀，便于全仓检索。

### TypeScript

```ts
export function resolveErrorMessage(code: string, fallback: string): string {
  // CLIENT_ERROR 的 message 是唯一诊断线索（裸 JS 异常信息），勿被通用文案覆盖：仅当无 message 时回退词条。
  if (code === "CLIENT_ERROR" && fallback) {
    return fallback;
  }
  const key = `error.${code}`;
  return i18n.global.te(key) ? (i18n.global.t(key) as string) : fallback;
}
```

- **key 前缀以实现为准**：词条前缀是 `error.`，不是复数形式。
- **特例先于通用**：`CLIENT_ERROR` 的裸异常信息是唯一诊断线索，命中即保留原文。
- **缺失回退**：未命中词条时用入参 `fallback`，不抛出也不显示空串。

## 边界与例外

- **参数校验不入错误枚举**：入参不合法由校验层拦截，业务错误码只描述领域失败。
- **内部调用可直达**：模块之间传递 `IResponse` 即可，不必为每个码准备前端词条。
- **日志级别不是消费契约**：级别可随治理修订，状态码与码名不可随意改。
