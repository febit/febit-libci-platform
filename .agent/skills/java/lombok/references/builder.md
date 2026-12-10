---
name: 构造器模式（Lombok Builder）
description: 判断该用位置传参还是 Builder，以及写 @lombok.Builder 变体时读：命名、默认值、私有化、派生与继承链的形态。
---

# Lombok Builder

## WHAT

注解 `lombok.Builder`：在类型或构造器上生成建造者类，`build()` 收敛出实例。
组成：`builderClassName` 定类名，`builderMethodName` 定入口方法名，`access` 定可见性，`toBuilder` 让实例反向产出 builder；组件级 `@lombok.Builder.Default` 给缺省值，参数级 `@lombok.NonNull` 做早失败。
配套：`lombok.extern.jackson.Jacksonized` 让 Jackson 经 builder 反序列化；`lombok.experimental.SuperBuilder` 处理继承链，也是与 `@NoArgsConstructor` 并存的唯一解。

## WHEN

- 适合：字段多且传参序列不可猜，如 `token` / `secret` / `path` 任意排列
- 适合：多可选参数、需默认值、需基于已有实例派生若干字段
- 适合：构造前要集中校验，外部不该直接调构造器
- 不适合：两三个惯例序参数，如 `from, to`、`x, y` → 位置传参
- 不适合：Spring 绑定的可变入参 → `@lombok.Getter` `@lombok.Setter`；同时要 builder 就配 `@lombok.NoArgsConstructor` 与 `@SuperBuilder`
- 不适合：record 的常规 JSON 往返 → Jackson 走规范构造器，`@Jacksonized` 非必需

## HOW

1. 先判档：惯例序成立 → 位置传参；惯例失效 → builder；再往上 → 类型上的静态工厂
2. 基础：`@lombok.Builder(builderClassName = "Builder")` 标在 record 或类上，注解写全名
3. 默认值：组件写 `@lombok.Builder.Default`，裸初始化值对 builder 无效
4. 早失败：builder 参数写 `@lombok.NonNull`，缺参即抛
5. 私有化：`access = AccessLevel.PRIVATE` 加 `builderMethodName = "internalBuilder"`，对外只手写工厂方法，把默认值与不变量校验放在工厂里
6. 派生：`toBuilder = true` 改多字段，组件上 `@lombok.With` 改单字段
7. 继承链：父子都标 `@lombok.experimental.SuperBuilder`，子类 builder 才含父类字段
8. 反序列化：类上没有无参构造器又要 JSON 进出时加 `@Jacksonized`；record 略过

### 示例

经 builder 反序列化，来源 `libci-console/src/main/java/org/febit/libci/platform/console/model/activity/data/ProjectArchivedData.java`：

```java
@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record ProjectArchivedData() implements ProjectActivityData {

    public static class Builder implements ProjectActivityDataBuilder {
    }
}
```

record 只用 builder 构造，来源 `libci-integration-modules/runner-coordinator/src/main/java/org/febit/libci/platform/runner/coordinator/model/job/JobRequestForm.java`（节选）：

```java
@lombok.Builder(
        builderClassName = "Builder"
)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record JobRequestForm(
        @Nullable String token,
        @Nullable String systemId,
        @Nullable String lastUpdate,
        @Nullable Session session
) {
}
```

builder 与无参构造器并存，来源 `libci-console/src/main/java/org/febit/libci/platform/console/model/pipeline/PipelineTriggerForm.java`（节选）：

```java
@lombok.Getter
@lombok.Setter
@lombok.NoArgsConstructor
@lombok.experimental.SuperBuilder
public class PipelineTriggerForm {

    @NotNull
    private Long gitRepoId;
}
```

## 参考

### 选项一览

| 选项 | 作用 | 何时用 |
|:--|:--|:--|
| `builderClassName` | 建造者类名 | 需固定为 `Builder` 或要写嵌套子类时 |
| `builderMethodName` | 入口静态方法名 | 一个类有两个 builder，私有那个改名 |
| `access` | builder 可见性 | 与公开工厂配对时设 `PRIVATE` |
| `toBuilder = true` | 实例产出 builder | 多字段派生，如状态机转移 |
| `@Builder.Default` | 组件缺省值 | 任何带初始值的组件 |
| `@Jacksonized` | 经 builder 反序列化 | 类无无参构造器且要 JSON 反序列化 |
| `@SuperBuilder` | 继承链 builder | 父子类都要 builder；也是与 `@NoArgsConstructor` 并存的唯一解 |

### 位置传参 / builder / 静态工厂

这些形态不是并列选项，上档只在下档失效时启用。

| 档 | 启用信号 | 例 |
|:--|:--|:--|
| ① 惯例序位置传参 | 生态既有的参数序、顺序颠倒即荒谬、元组自身有名字、领域固定搭配 | `compare(a, b)`、`Password(u, p)`、`from, to`、`min, max` |
| ② `@lombok.Builder` | 超惯例长度、惯例外参数混入、同类型无惯例、多可选、需默认值、需派生 | `token, secret, id, path` |
| ③ 类型上的静态工厂 | 改变了什么：给默认值、做校验、收敛返回类型、前置动作 | `X.of(raw)` 归一入参 |

② 的分界不在参数个数，在序列是否已成习惯。③ 必须建在被构造类型自身，纯 pass-through 恒为负收益。
自检三问：删掉它谁受损、内联后可读性是否下降、不抽会出什么具体损害。三问皆无即不建。

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `[符号不存在]` 写 `@Builder(builderClassName = "Builder")` 用简单名 | 编译报 `builderClassName cannot be "Builder" when using @Builder; use @lombok.Builder or choose another builder class name.` | 写全名 `@lombok.Builder(builderClassName = "Builder")`，或另取 builder 类名 | `grep -rnE '^@Builder\(' libci-console/src/main/java libci-workflow-contract/src/main/java` 应为 0 |
| `[符号不存在]` 写 `@lombok.Builder.DefaultValue` | Lombok 无此注解，`cannot find symbol` | 用 `@lombok.Builder.Default` | 看注解全名 |
| `[类型不匹配]` 在 record 上写 `@lombok.Builder` 又手写同签名构造器 | builder 生成全参构造器，签名冲突 | 去掉手写构造器 | 看 record 体是否声明构造器 |
| `[类型不匹配]` `builderMethodName` 写成非法标识符 | 编译报非法方法名 | 用合法标识符，如 `internalBuilder` | 看注解参数值 |
| `[语义反选]` 为 `from, to` 这类惯例对加 builder | 序列本就可猜，builder 把显式传参换成冗长链式 | 位置传参 | 看 builder 调用是否只按声明顺序走一遍 |
| `[语义反选]` 组件有初始值但不标 `@Builder.Default` | builder 无视初始化值，产出 `0` 或 `null` | 补 `@lombok.Builder.Default` | 看带初始值的组件是否标了该注解 |
| `[越权]` 公开 builder 允许直接设置 `projectId` / `role` | 任一路径都能构造越权对象 | 私有化 builder，公开工厂里校验并回填身份 | 看 `builder()` 是否被类外直接调用 |
| `[越权]` `toBuilder = true` 的实例来自他人数据，派生后直接入库 | 身份与归属字段被复制，写成另一条记录 | 派生前清空身份字段，或在工厂里重填 | 看 `toBuilder()` 调用点是否紧接身份回填 |
| `[静默失效]` 类上 `@Builder` 又叠 `@NoArgsConstructor` | builder 所需全参构造器不生成，编译报构造器不可用 | 换 `@lombok.experimental.SuperBuilder`，或去掉无参构造 | `grep -rn "NoArgsConstructor" libci-console/src/main/java/org/febit/libci/platform/console/model/pipeline/PipelineTriggerForm.java` 与 `@SuperBuilder` 成对出现 |
| `[静默失效]` builder 对外公开，校验只写在调用点 | 任一路径都能产出非法对象 | 私有化 builder，公开工厂里统一校验 | 看 `builder()` 是否被外部直接调用 |
| `[职责错位]` 工厂只是参数到 builder 的搬运 | 显式传参变成隐式传参，没有新增保障 | 就地 builder，或改成位置传参 | 看工厂体是否只有 `builder().x(x).build()` |
| `[职责错位]` 有继承却两边都写 `@lombok.Builder` | 子类 builder 不含父类字段，赋值后丢失 | 两边都改 `@SuperBuilder` | 看子类 builder 方法是否覆盖父类组件 |
