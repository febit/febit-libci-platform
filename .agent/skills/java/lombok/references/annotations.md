---
name: 注解组合与边界
description: 决定一个 Java 模型类上挂哪些 Lombok 注解时读：存取器与构造器的组合、fluent 访问、非空注解的选型、工具类形态与它们的边界。
---

# 注解组合与边界

## WHAT

`lombok` 在本仓承担四件事：生成存取器、生成构造器、把类改造成不可变或工具类、生成日志字段。
组成：

- `@lombok.Getter` / `@lombok.Setter`：字段或类级存取器，`@Setter` 用 `AccessLevel` 收窄可见性
- `@lombok.RequiredArgsConstructor`：`final` 与 `@NonNull` 字段的构造器
- `@lombok.Accessors(fluent = true)`：存取器去掉 `get` / `set` 前缀，配 `@Getter` 用
- `@lombok.With`：不可变单字段派生，返回新实例
- `@lombok.NonNull`：运行期非空断言，抛 `NullPointerException`
- `@lombok.experimental.UtilityClass`：私有构造器、`final` 类、方法转静态
- `lombok.extern.slf4j.Slf4j`：生成 `private static final Logger log`，与 `@UtilityClass` 叠加时同样转静态

配套：仓库根 `lombok.config` 管全局开关，`copyableAnnotations` 决定字段注解能否带到生成的构造器参数上；`jakarta.validation.constraints` 负责外部入参校验，`org.jspecify.annotations.Nullable` 负责静态可空标注，三者责任不同。

## WHEN

- 适合：可变入参 Form、出参 VO、携数据的枚举、纯静态工具类
- 适合：Spring 组件的构造器注入
- 不适合：不可变值对象 → 直接用 `record`，组件自带访问器
- 不适合：需要 JSON 直出字段名与枚举值的场景 → [febit](../../febit/SKILL.md) 的序列化约定
- 不适合：构造前要校验或多可选参数 → [builder](builder.md)

## HOW

1. 不可变优先：`record` 表达值对象，不叠 `@Getter`，组件访问器由编译器生成
2. 可变入参：`@lombok.Getter` `@lombok.Setter` 标在类上；不写构造器，靠隐式无参构造器供 Spring 与 Jackson 绑定
3. 组件注入：`final` 字段加 `@lombok.RequiredArgsConstructor`，不写 `@Autowired`
4. 枚举携数据：`@lombok.Getter` 加 `@lombok.RequiredArgsConstructor`；需要可变参数或归一化时才手写构造器
5. fluent 访问：`@lombok.Getter` 加 `@Accessors(fluent = true)`；调用变 `x()`，只用于内部领域类型，参与序列化的类不加，否则 Jackson 认不出 getter
6. 非空：构造器参数与 builder 参数用 `@lombok.NonNull`；Form 与 VO 字段改用 `@NotNull` 与 `@Nullable`
7. 单字段派生：组件标 `@lombok.With`，调用方拿新实例，原实例不变
8. 工具类：`@lombok.experimental.UtilityClass` 标在类上，方法仍是普通静态方法声明
9. 日志：类上标 `@Slf4j`，用生成的 `log` 字段，不手写 `LoggerFactory.getLogger(X.class)`；日志规范见 [reliability](../../../../guides/reliability.md)

### 示例

携数据的 fluent 枚举，来源 `../../../../../libci-common/src/main/java/org/febit/libci/platform/common/domain`（节选）：

```java
@lombok.Getter
@Accessors(fluent = true)
@lombok.RequiredArgsConstructor
public enum ProjectActivityType implements IEnumNameValued, OperationType {

    PROJECT_CREATED(ProjectActivityObjectType.PROJECT, OperationAction.CREATE, OperationOutcome.SUCCESS,
            OperationSeverity.NORMAL),
    PROJECT_ARCHIVED(ProjectActivityObjectType.PROJECT, OperationAction.UPDATE, OperationOutcome.SUCCESS,
            OperationSeverity.ELEVATED),
    ;
}
```

不可变状态记录，来源 `libci-workflow-contract/src/main/java/org/febit/libci/platform/workflow/contract/state/PipelineState.java`（节选）：

```java
@lombok.Builder(
        toBuilder = true,
        builderClassName = "Builder"
)
public record PipelineState(
        PipelineStatus status,
        int stageCount,
        @lombok.With int stageIid,
        Instant initiatedAt,
        @Nullable Instant startedAt,
        @Nullable Instant completedAt,
        @lombok.With
        @Nullable String canceledBy
) {
}
```

## 参考

### 注解一览

| 注解 | 作用 | 用在哪 |
|:--|:--|:--|
| `@lombok.Getter` | 生成 `getX()`，fluent 时生成 `x()` | 类级，覆盖全部字段 |
| `@lombok.Setter` | 生成 `setX()` | 仅 Form 与 VO |
| `@lombok.RequiredArgsConstructor` | `final` 与 `@NonNull` 字段构造器 | Spring 组件、枚举 |
| `@lombok.Accessors(fluent = true)` | 去前缀的存取器 | 内部领域类型 |
| `@lombok.With` | 单字段派生新实例 | record 组件或字段 |
| `@lombok.NonNull` | 运行期断言 | 构造器与 builder 参数 |
| `@lombok.experimental.UtilityClass` | 私有构造器、`final` 类、静态方法 | 纯工具类 |
| `@Slf4j` | 生成 `private static final Logger log` | 有日志输出的类 |

### lombok.config

仓库根 `lombok.config` 是全局约定，`config.stopBubbling = true` 表示不再向上层目录找配置。

| 配置项 | 作用 | 少了会怎样 |
|:--|:--|:--|
| `lombok.copyableAnnotations += org.springframework.beans.factory.annotation.Qualifier` | 字段上的 `@Qualifier` 带到 `@RequiredArgsConstructor` 生成的构造器参数 | 注解只留字段上，Spring 按类型注入到另一个候选 bean，装配错但不报错 |
| `lombok.jacksonized.jacksonVersion += 3` | `@Jacksonized` 按 Jackson 3 生成注解 | 生成 Jackson 2 注解，与仓内 `tools.jackson` 对不上 |
| `lombok.addLombokGeneratedAnnotation = true` | 生成代码带 `@lombok.Generated` | 覆盖率把样板代码计入，数字失真 |
| `lombok.addSuppressWarnings = true` | 生成代码带 `@SuppressWarnings` | 静态检查报生成代码的告警 |

新增「字段上的注解需要影响构造器参数」的场景，先加进 `copyableAnnotations`。

### 三个同名 NonNull

| 写法 | 语义 | 用在哪 |
|:--|:--|:--|
| `@lombok.NonNull` | 运行期断言，抛 NPE | 构造器参数、builder 参数 |
| `org.jspecify.annotations.NonNull` | 仅静态分析 | 方法返回、泛型参数 |
| `jakarta.validation.constraints.NotNull` | Bean 校验，返回 400 | Form 与 VO 字段 |

写全名区分，不靠 import 推断。

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `[符号不存在]` 写 `@lombok.Accessors(fluent = true, prefix = " get")` | `prefix` 不收带空格的值，且 fluent 下无意义 | 只写 `fluent = true` | 看注解参数拼写 |
| `[符号不存在]` 用简单名 `@NonNull` 又同时 import 三个同名包 | 编译器无法解析歧义 | 三处都写全名 | 看 import 区是否同时引入多个 `NonNull` |
| `[类型不匹配]` `@lombok.Setter(AccessLevel.PRIVATE)` 标在 Spring 绑定 Form | 绑定器无法写字段，请求体得到默认值 | Form 用类级 `@lombok.Setter` 默认可见性 | 发一个带字段的 JSON 请求看是否绑定 |
| `[类型不匹配]` 枚举字段声明为 `List` 却用 `@RequiredArgsConstructor` 接 varargs | 构造器参数类型不符，编译失败 | 手写构造器做 `Set.of(accesses)` | 看字段类型与构造器形参 |
| `[语义反选]` DTO 上挂 `@Accessors(fluent = true)` | Jackson 只认 `getX()` / `isX()`，属性从 JSON 里整体消失 | fluent 只用于内部领域类型 | 请求一次端点看 JSON 是否缺字段 |
| `[语义反选]` 把 `org.jspecify.annotations.NonNull` 当请求校验 | 只做静态分析，运行期不抛错也不返回 400 | 用 `jakarta.validation.constraints.NotNull` | 看约束注解包名 |
| `[越权]` 领域记录上挂 `@Setter` 后允许覆盖 `projectId` | 归属字段被就地改写，可跨项目读写 | 记录不可变；归属变更走专用命令 | `grep -rn "@lombok.Setter" libci-common/src/main/java/org/febit/libci/platform/common/domain/` |
| `[越权]` 把 `AccessToken` 字段留在 DTO 上由 `@Getter` 暴露 | 凭据随响应序列化外泄 | 出参 VO 不含凭据字段 | 看 VO 字段集是否含 `token` / `secret` |
| `[静默失效]` Form 字段标 `@lombok.NonNull` | 字段被收进构造器参数，隐式无参构造器消失 | 改 `@NotNull` 加 `@Nullable` | 对 Form 发空 JSON 请求体，应 400 而非绑定失败 |
| `[静默失效]` 类上标 `@lombok.Getter` 又对个别字段手写 getter | 与生成的方法签名重复，编译报 `Duplicate method` | 删手写，交给注解 | 编译期报错 |
| `[职责错位]` 手写 `LoggerFactory.getLogger(X.class)` 又标 `@Slf4j` | 类改名后日志名不跟着变，且字段重名编译失败 | 类上标 `@Slf4j`，直接用生成的 `log` | `grep -rn "LoggerFactory.getLogger" libci-console/src/main/java` |
| `[职责错位]` 配置类自己 `new` 依赖而非构造器注入 | 绕过 `@Validated`，属性变更与校验不生效 | `final` 字段加 `@lombok.RequiredArgsConstructor` | `grep -rn "@Autowired" libci-console/src/main/java libci-workflow/src/main/java` |
