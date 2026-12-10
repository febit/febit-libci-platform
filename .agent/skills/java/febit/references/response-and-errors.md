---
name: 统一响应与错误码
description: 写方法返回值或定义错误码时读：IResponse 信封的构造与收窄、IErrors 枚举契约、断言方法、状态码与日志级别。
---

# 统一响应与错误码

## WHAT

接口 `org.febit.lang.protocol.IResponse<T>`：响应信封。实现类 `Response`，`@JsonDeserialize(as = Response.class)` 定死反序列化目标。
组成：工厂 `ok()` / `ok(data)` / `ok(httpStatus, data)` / `failed(code, message)`；取值 `getStatus()` / `getCode()` / `getMessage()` / `getData()` 与别名 `status()` / `code()` / `message()` / `data()`；判定 `isSuccess()` / `isFailed()` / `isFailedWithStatus(int)`；变换 `map` / `mapIfPresent` / `cleanData` / `or` / `orElse` / `orElseGet`。

接口 `org.febit.boot.util.IErrors`：错误码契约。
组成：`name()` 即前端拿到的 `code`，`getStatus()` 即 HTTP 状态，`getLogger()` 给日志级别；默认方法 `response` / `exception` / `failed`，断言族 `whenNull` / `whenEmpty` / `whenBlank` / `whenFalse` / `whenFailed` / `when404` / `whenException`。
配套：嵌套枚举 `IErrors.Logger`，常量 `OFF` / `TRACE` / `DEBUG` / `INFO` / `WARN` / `ERROR`；实现接口后直接写 `Logger.WARN`。

枚举 `org.febit.boot.util.Errors`：全局错误码 `BAD_REQUEST` / `ILLEGAL_ARG` / `CONSTRAINT_UNIQUE` / `CONSTRAINT_INTEGRITY` / `UNAUTHORIZED` / `FORBIDDEN` / `NOT_FOUND` / `NOT_SUPPORTED` / `SYSTEM`。

异常 `org.febit.lang.protocol.BusinessException`：`exception(...)` 的产物，带 `status` 与 `code`。

## WHEN

- 适合：状态变更返回值，失败要带稳定 `code` 供前端判定
- 适合：模块级可枚举业务失败，如 `LifecycleErrors` / `ConsoleErrors`
- 不适合：纯查询 → `Optional<T>`；纯计算 → 直接返回 `T`
- 不适合：端点权限注解与路由 → [web-api](../../spring/references/web-api.md)

## HOW

1. 定返回类型：状态变更 `IResponse<Void>`，带数据 `IResponse<T>`，纯查询 `Optional<T>`
2. 造失败态：`XxxErrors.X.response("文案 {0}", arg)` 后直接 `return`
3. 造异常：`XxxErrors.X.failed("文案 {0}", arg)` 在 void 上下文抛，等价 `throw XxxErrors.X.exception(...)`
4. 断言前置条件：`whenNull` / `whenFalse` / `whenBlank` / `whenEmpty`，失败即抛 `BusinessException`
5. 收窄泛型：`cleanData()` 清数据留状态，`map(...)` 改数据，`mapIfPresent(...)` 仅在有数据时改
6. 定义枚举：`implements IErrors`，两个 final 字段 `status` 与 `Logger logger`，单参构造器委托 `Logger.DEBUG`

### 示例

自定义错误码，来源 `libci-workflow/src/main/java/org/febit/libci/platform/workflow/LifecycleErrors.java`（节选）：

```java
@lombok.Getter
@lombok.RequiredArgsConstructor
public enum LifecycleErrors implements IErrors {

    LIFECYCLE_PIPELINE_NOT_FOUND(404),
    LIFECYCLE_STAGE_NOT_FOUND(404, Logger.WARN),
    LIFECYCLE_PIPELINE_STATE_CONFLICT(409, Logger.INFO),
    ;
    private final int status;
    private final Logger logger;

    LifecycleErrors(int status) {
        this(status, Logger.DEBUG);
    }
}
```

返回失败态，来源 `libci-console/src/main/java/org/febit/libci/platform/console/api/JobTraceApi.java`：

```java
return Errors.ILLEGAL_ARG.response("before and after are mutually exclusive");
```

前置条件断言，来源 `libci-console/src/main/java/org/febit/libci/platform/console/repository/ProjectRepo.java`：

```java
ConsoleErrors.CONSOLE_PROJECT_NOT_FOUND.whenNull(po, "Project not found: {0}", id);
```

收窄失败态，来源 `libci-console/src/main/java/org/febit/libci/platform/console/api/PipelineApi.java`：

```java
if (stub == null) {
    return triggered.cleanData();
}
return ok(repo.requireVOById(stub.pipelineId()));
```

## 参考

### 断言与方法全集

| 方法 | 条件 | 行为 |
|:--|:--|:--|
| `whenNull(obj, pattern, args...)` | `obj == null` | 抛 `BusinessException` |
| `whenFalse(expr, pattern, args...)` | `expr` 为 false | 抛 |
| `whenBlank(cs, pattern, args...)` | 字符串空或全空白 | 抛 |
| `whenEmpty(cs \| collection, pattern, args...)` | 字符串空串或集合空 | 抛 |
| `whenFailed(fallible, pattern, args...)` | `isFailed()` | 抛 |
| `whenFailed(response)` | `isFailed()` | 抛，消息取自该响应 |
| `whenFailedExclude404(response)` | 失败且状态非 404 | 抛 |
| `when404(response, pattern, args...)` | 状态为 404 | 抛 |
| `whenException(action, pattern, args...)` | 动作抛异常 | 抛，原因为 cause |
| `response(pattern, args...)` | — | 返回失败 `IResponse`，code 取枚举名 |
| `exception(pattern, args...)` | — | 返回 `BusinessException` |
| `failed(pattern, args...)` | — | 直接抛，返回 void |

### 状态码约定

| 状态码 | 语义 | 可重试 |
|:--:|:--|:--:|
| 403 | 鉴权不足 | 否 |
| 404 | 资源不存在 | 否 |
| 400 | 入参非法或状态机非法转移 | 瞬态可 |
| 409 | CAS 或乐观锁冲突 | 瞬态可 |
| 422 | 持久不可纠正，需人工介入 | 否 |
| 500 | 系统级，`Errors.SYSTEM` | 视原因 |

枚举常量名即 `code`。改名属破坏性变更，前端按它判定。

### 日志级别

| 级别 | 场景 |
|:--|:--|
| `Logger.DEBUG` | 高频瞬态失败，如 CAS 冲突、查无此项；接口默认级别 |
| `Logger.TRACE` | 仅本地排查用 |
| `Logger.INFO` | 普通业务拒绝，需留痕但非故障 |
| `Logger.WARN` | 需人工跟进的异常状态 |
| `Logger.ERROR` | 持久不可纠正 |
| `Logger.OFF` | 明确不记日志 |

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `[符号不存在]` `throw Errors.X.response(...)` | `IResponse` 不是 `Throwable`，报 `incompatible types` | 要抛改 `exception(...)` | `grep -rn "throw .*\.response(" libci-console/src/main/java` |
| `[符号不存在]` 实现 `IErrors` 后 `import org.slf4j.Logger` | `Logger.DEBUG` 在该类不存在，编译失败 | 用继承来的 `IErrors.Logger`，删 import | 看该枚举 import 区是否含 `org.slf4j.Logger` |
| `[类型不匹配]` `whenEmpty(flag, ...)`，`flag` 为 `Boolean` | 无匹配的重载，编译报 `no suitable method` | 布尔条件改 `whenFalse` | 看实参声明类型 |
| `[类型不匹配]` `whenFailed(response)` 传 `Boolean` | 实参无 `isFailed()`，编译失败 | 传 `IResponse`，布尔改 `whenFalse` | 看调用点实参类型 |
| `[语义反选]` 把 `whenFailedExclude404` 当 `whenFailed` | 404 失败被静默放过，调用方继续走成功路径 | 全量失败用 `whenFailed` | 看方法名是否带 `Exclude404` |
| `[语义反选]` 混用 `IResponse.failed(code, msg)` 与 `Errors.X.failed(msg)` | 一个造响应、一个直接抛，接收者不同 | 造响应用接口工厂，抛出用枚举方法 | 看调用点接收者是接口还是枚举常量 |
| `[越权]` 资源归属失败抛 `Errors.UNAUTHORIZED` | 401 触发前端登出，实际是访问他人资源被拒 | 资源鉴权走 `*Authing.ensure`，错误码取 `ConsoleErrors.CONSOLE_ACCESS_DENIED` | `grep -rn "Errors.UNAUTHORIZED" libci-console/src/main/java` 看语义 |
| `[越权]` 文案占位符传 `auth.sid()` 或 token | 身份凭据进响应体，可被前端与日志读取 | 占位符只传资源 id 或只读标签 | 看 `response(...)` 实参来源 |
| `[静默失效]` 文案写 `"Not found: {}"` | `{}` 原样输出，参数未替换 | 改 `{0}`，多参依次 `{1}` | `grep -rnE '"[^"]*\{\}[^"]*"' libci-console/src/main/java` |
| `[静默失效]` 调用 `response(...)` 后不 `return` | 失败态被丢弃，方法继续走成功路径 | 直接 `return` 该响应 | 看调用点后续是否还有语句 |
| `[静默失效]` 失败分支写 `result.cleanData(); return IResponse.ok();` | 失败被洗成 200，前端按成功解析 | `return result.cleanData();` | 看失败分支是否出现 `IResponse.ok()` |
| `[职责错位]` 端点类内定义业务错误枚举 | code 散落端点，前端判定无稳定来源 | 枚举收进模块 `util/`，如 `ConsoleErrors` | `grep -rn "implements IErrors" libci-console/src/main/java/org/febit/libci/platform/console/api` |
