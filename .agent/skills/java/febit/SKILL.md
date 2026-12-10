---
name: febit 生态用法
description: 定方法返回值与错误码、做集合转换或 JSON 编解码时读。职责：失败带稳定 code 到前端；集合与序列化只有一套实现，让前端判定与跨通道编解码对得上。边界：权限码、etcd 状态存取与枚举字典不在本 skill。
---

# febit 生态用法

> 入口：`org.febit.lang.protocol.IResponse`　`org.febit.boot.util.IErrors`　`org.febit.lang.util.*`　`org.febit.lang.jackson.JacksonUtils`
> 定位：响应信封、错误码、集合与 JSON 只走这一套，前端判定与跨通道编解码才对得上
> 不用它：分布式锁与状态存取 → [etcd-lock](../../infra/etcd-lock/SKILL.md) / [etcd-state-access](../../infra/etcd-state-access/SKILL.md)；权限码与枚举字典 → [permissions](../../domain/permissions/SKILL.md) / [enum-dictionary](../../domain/enum-dictionary/SKILL.md)

## 子技能

责任域四分：响应与错误码、集合工具、JSON、核心类型。按「何时进」命中，不按目录读。

- **[response-and-errors](references/response-and-errors.md)** — `IResponse` / `BusinessException` / `IErrors` / `Errors` 的构造、断言、状态码与日志级别。
  进：写方法返回值、新增 `*Errors`、抛业务错误。
  不进：端点注解与鉴权 → [web-api](../spring/references/web-api.md)。
  去哪看：`references/response-and-errors.md`，全量方法表与状态码见文末「参考」。
- **[collections](references/collections.md)** — `Lists` / `Sets` / `Maps` / `MapCollectors` / `PatternFormatter` / `Defaults`。
  进：集合收集与映射、按键分组、etcd key 模板、空值兜底。
  不进：查询条件构造 → [jooq](../jooq/SKILL.md)。
  去哪看：`references/collections.md`，全量签名见文末「参考」。
- **[json](references/json.md)** — `JacksonUtils` / `JacksonCodec` / `JacksonTypes` 的序列化、反序列化与泛型 `JavaType`。
  进：读写 JSON、泛型反序列化、MQ 与 etcd 通道编解码。
  不进：DTO 上的注解组合 → [lombok](../lombok/SKILL.md)。
  去哪看：`references/json.md`，方法矩阵见文末「参考」。
- **[lang](references/lang.md)** — `Valued` / `IEnumNameValued` / `Tuple1..5` / `UncheckedException` / `IBasicApi`。
  进：枚举值契约、一次性多返回值、包装受检异常。
  不进：枚举字典与反序列化 → [enum-dictionary](../../domain/enum-dictionary/SKILL.md)。
  去哪看：`references/lang.md`，类型清单见文末「参考」。

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:--|:--|
| ① | 面向调用方的文案占位符写 `{0}`，不写 SLF4J 的 `{}` | 响应体原样带 `{}`，参数没被替换 |
| ② | 业务错误只能出自 `*Errors` 枚举，不写裸文案 | 前端按 `code` 判定失效，同一失败多种文案 |
| ③ | JSON 只经 `JacksonUtils`，不用 `ObjectMapper` 与 `com.fasterxml.jackson.databind` | 同一对象在 MQ、etcd、JWT 三通道字段名不一致，反序列化得 null |
| ④ | `response(...)` 只能 `return`；`exception(...)` 返回异常对象才 `throw`；`failed(...)` 自身直接抛，不再 `throw` | `response` 返回 `IResponse`、`failed` 返回 `void`，误套 `throw` 即编译失败 |
| ⑤ | `cleanData()` 透传失败态，不是成功响应 | 失败被当成功返回，调用方只看到 200 |

> 幂等、失败重试与日志分级的权威在 [reliability.md](../../../guides/reliability.md)。

## 决策

| 你的情况 | 用哪个 | 该新建抽象还是就地写 |
|:--|:--|:--|
| 状态变更返回结果 | `IResponse<Void>`；带数据用 `IResponse<T>` | 就地 |
| 纯查询 | `Optional<T>` 或直接返回值 | 就地，不套 `IResponse` |
| 本模块首个业务错误 | 新建 `XxxErrors implements IErrors` | 抽枚举；同模块复用它加常量，不另建一套 |
| 元素转 Map 或分组 | `Maps.mapping` / `grouping` | 就地，不引 `Collectors` |
| 集合元素变换 | `Lists.collect` 收 Iterator 与数组，`Lists.transfer` 收 Collection | 就地 |
| 空值兜底 | `Defaults.nvl` / `collapse`，`import static` | 就地，不写三元 |

## 自己验

- `grep -rnE "new (ObjectMapper|BusinessException)\(" libci-console/src/main/java libci-workflow/src/main/java`：应无输出
- `grep -rn "throw .*\.response(" libci-console/src/main/java libci-workflow/src/main/java`：应无输出
- `./gradlew :libci-common:compileJava`：泛型收窄与重载选择错在此暴露
