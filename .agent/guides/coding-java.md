---
name: 代码约定：Java
description: Java 代码约定：空安全、命名、风格、卫语句与禁令。
---

# 代码约定：Java

> 相邻：[code-comment](code-comment.md) 注释、[reliability](reliability.md) 错误处理与日志、
> [jooq skill](../skills/java/jooq/SKILL.md) DAO、[febit skill](../skills/java/febit/SKILL.md) 框架契约、
> [lombok skill](../skills/java/lombok/SKILL.md) Lombok 范式、[clean-code skill](../skills/clean-code/SKILL.md) 命名与函数范式、
> [json.md](../skills/java/febit/references/json.md) JSON 用法

## 一、空安全：分层策略

**业务代码包**——除 POJO 包（见下）外的所有包：默认非空。

- 每个包 `package-info.java` 声明 `@NullMarked`。
- 允许 `null` 的参数 / 可能返回 `null` 的方法显式 `@Nullable`；DAO `findXxx` 默认标 `@Nullable`。
- 未标注即非空。

**POJO 包**——`model/` 下的 VO/DTO/Form/State/Event 与 `domain/` 下的领域模型/状态枚举：默认可空。

- `package-info` 不声明 `@NullMarked`。
- 字段 / 参数主动标 `@Nullable`；仅恒定非空才标 `@lombok.NonNull`，范围含必选主键、`@Builder` 必选项、`of()` 必选参数。

**注解来源**：`@Nullable`/`@NullMarked` → `org.jspecify.annotations.*`，禁 `jakarta`/`javax`；运行期非空校验 →
`@lombok.NonNull`。注解选型总表见 [validation.md](../skills/java/spring/references/validation.md)，
含 `jakarta` 入参约束、`lombok.NonNull`、`jspecify` 可空与包级标记。

**`@NonNull` / `@Builder` 必须写完整名 `@lombok.X`、不 `import`**。

- `@lombok.NonNull` 是运行期断言。
  - 易与 `org.jspecify.annotations.NonNull` 同名混淆；后者同包 `@Nullable`，仅静态分析，非运行期断言。
  - `jakarta.validation.constraints.NotNull` 亦同名，属 Bean 校验。
- `lombok.Builder` 与 `@Builder` 生成的同名 `Builder` 内部类冲突。

其余首层注解低风险、 **可 `import lombok.X;`**，写完整名亦可，如 `Getter`/`Setter`/
`RequiredArgsConstructor`/`AllArgsConstructor`/`With`。仅 **嵌套**注解始终可 `import`，如
`lombok.extern.*` 的 `@Slf4j`/`@Jacksonized`、`lombok.experimental.*` 的 `@Accessors`/`@SuperBuilder`/`@UtilityClass`。
详见 [lombok skill](../skills/java/lombok/SKILL.md)「红线」。

## 二、命名

- 方法：动词接宾语，宾语不重复类名词根。`get(key)`、`find(name)`、`isReady()`、`run(ctx)`、`execute(task)`。不用
  `getCachedValue`/`findByName`/`isStateReady`/`executeTask`。
- 名字反推行为须一致，名字即契约； **改名前先做反推校验**、列出受影响调用点，待用户选定方案再落地。

## 三、风格

编码 / 换行 / 缩进 / 行宽由 `.editorconfig` 强制。

- 折行形态：调用 / record 组件 / 方法签名 / 注解属性一行一个且 `)` 独占一行；日志参数、枚举常量表、成对常量 `k, v` 保持成组；
  `if`/`for`/`try` 头部 `)` 贴尾。
- 局部变量用 `var`；集合 `List.of()`/`Map.of()`。
- Lombok 注解清单 / 选型 / 禁 `@Data` / 优先 record 见 [lombok skill](../skills/java/lombok/SKILL.md)；Builder
  深入见 [builder.md](../skills/java/lombok/references/builder.md)。
- 空安全 / 集合 / 并发 / OOP 通用套路见 [clean-code](../skills/clean-code/SKILL.md)
  与 [febit-lang](../skills/java/febit/references/lang.md)，此处不重复。

### POJO 构造范式：工厂转换 vs 装配

- **工厂转换，单源到值对象**：`static XxxVO of(...)`，逐字段 `setXxx` 装配，例如 `of(SourcePO po)`、
  `of(Map<Status,Integer> counts)`。
- **非转换的多字段装配 / 聚合**：`@Builder`，必选字段标 `@lombok.NonNull`，例如从 `root + children + metrics` 聚合
  `XxxVO`。
- **跨层散装**：`new + setXxx()`。
- 意图优先于字段数量：转换用 `of()`，装配聚合用 `@Builder`。禁止 `@Data`，见「五、禁令」；
  选型与坑见 [lombok skill](../skills/java/lombok/SKILL.md)。

### 构造形态判据：惯例序 / builder / 静态工厂

- **按顺序取用，上档只在下档失效时启用**：① 惯例序位置传参，默认，如 `username, password`、`x, y, z`、`from, to`；② `@Builder`，序列
  **不可猜**、多可选、需默认值、需 copy-with 时才上；③ 类型上的静态工厂，用于需命名场景 / 兜底 / 不变量校验 / 返回类型收敛。
- 位置传参 vs `@Builder` 的分界 **不在参数个数**，在 **序列是否已成习惯**，
  即可猜性；数字阈值只作提醒信号、不作判据。信号、例外清单与失效条件见 [builder.md](../skills/java/lombok/references/builder.md)。
- **静态工厂建在被构造类型自身**，如 `X.of(...)`， **不得旁挂** `XxxUtils` / `XxxFactory` 类——旁挂即消费方持构造
  API，同类型两套入口、两处演进；工厂须"改变至少一件事"，纯 pass-through 不建，即参数到 builder 再到 build 的空转。
- **引入机制的举证责任在抽象方**：惯例默认可信，主张加 builder / 工厂 / 包装者须说出「不这么做会出什么具体错」。
- **反向举证同责**：判「机制多余 / 该删」须给出 **不依赖使用计数**的损害——「当前无调用点 / 无消费者」不构成证据；机制可为
  **扩展预留**、为 **形态统一**而存在，现状不是终点。删掉它的理由只能是「它有具体害处」或「形态取向已变」，不能是「现在没人用」。

## 四、卫语句

非平凡前置检查优先卫语句提前返回；多条件各自独立，不合并。

## 五、禁令

- 魔法值，用常量 / 枚举
- 吞异常，捕获须记日志 / 重抛 / 转错误码三者之一；只 `log` 不带异常对象亦算吞
- `if/for/while` 无大括号
- `switch` 漏分支。穷尽 switch **表达式**与 sealed 模式匹配由编译器兜底， **不得加 `default`**，加了会掩盖新增枚举 / sealed
  子类时的编译错误；仅传统 statement switch 需 `default`
- 用 `keySet()` 遍历再按 key 取 value。取值用 `entrySet()`；只遍历键本身才用 `keySet()`
- 可变出参，如 `boolean[]`/`AtomicReference`，改用语义化 record
- 注释不合规，如复述 / 分段 / 裸 TODO，见 [code-comment](code-comment.md)
- 集合初始化不指定大小
- `@Data`：隐含 `@ToString`，会把 token / 密钥等敏感字段拼进 `toString()`；改用 `@Getter` + `@Setter`，装配聚合用 `@Builder`。
  其余隐含坑见 [lombok skill](../skills/java/lombok/SKILL.md)。
- **Form 入参字段用包装类型** `Boolean` / `Integer` / `Long`，不用基本类型 `boolean` / `int` / `long`。
  - 基本类型以默认值兜底，无法区分「客户端未传」与「显式传 `false`/`0`」。
  - 凡「省略取默认 vs 显式置值」需可区分的字段，用基本类型即成 bug。
  - 必选标 `@NotNull`，可选标 `@Nullable`，均不依赖默认值。
  - 范例见 [validation.md](../skills/java/spring/references/validation.md)。
  - **VO/DTO 出参不受此限**：值必定存在，如 `boolean admin`、`int avatarRevision`。
- 裸 `ObjectMapper`。必须走 `JacksonUtils`/`JacksonCodec` 封装，否则丢失统一配置，涉及命名策略、模块注册、null/时区
- Jackson V2 **运行时**包，即 `com.fasterxml.jackson.databind` / `core`——统一 V3 `tools.jackson.*`
- 字符串 `equals` 反推枚举，应直接用枚举类型，勿以字符串比较驱动枚举映射
- 多行文本 / 内嵌 JSON、YAML 用 Text Block，即 `"""…"""`，勿用 `+` 或 `\n` 拼接

> **注解包是例外**：`com.fasterxml.jackson.annotation.*` 在
> Jackson 3 中仍是该包名，不属 V2 违规，涵盖 `@JsonIgnore` / `@JsonPropertyOrder` / `@JsonCreator` 等。
> JSON 序列化 **用法**，含 JacksonUtils
> 速查、泛型反序列化、跨通道一致 → [json.md](../skills/java/febit/references/json.md)。

## 项目附加条款

类型命名：

| 类型        | 模式                 | 位置             |
|-------------|----------------------|------------------|
| PO          | `*PO.java`           | `jmodel/po/`     |
| Record      | `*Record.java`       | `jmodel/record/` |
| Table       | `T*`                 | `jmodel/table/`  |
| DTO/VO/Form | `*DTO`/`*VO`/`*Form` | `model/`         |
| Props       | `*Props.java`        | `config/`        |

### 配置扫描锚点

`@ConfigurationPropertiesScan` 的 `basePackageClasses` 用一个类来定位要扫描的 **根包**。各模块放置一个空标记接口
`Anchor`， **置于本模块配置属性的扫描根包下**，即其 `@ConfigurationProperties` 类所在包的公共父包，主应用逐个引用。

```java
public interface Anchor {
}
```
