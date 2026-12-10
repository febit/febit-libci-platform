---
name: Lombok 使用范式
description: 新建或改造 Java 模型类时读。职责是通过不可变与显式注解拿到所需的构造器与访问器，同时不破坏容器与序列化对构造形态的假设；@Data 的禁用理由不在本 skill。
---

# Lombok 使用范式

> 入口：`record`　`@lombok.Getter`　`@lombok.Setter`　`@lombok.RequiredArgsConstructor`　`@lombok.With`　`@Slf4j`　`@lombok.experimental.UtilityClass`　`lombok.config`
> 定位：不可变与显式注解优先，避免隐式三件套带来的敏感字段泄漏与无参构造器被吞
> 不用它：JSON 通道与序列化 → [febit](../febit/SKILL.md)；枚举字典与前端镜像 → [enum-dictionary](../../domain/enum-dictionary/SKILL.md)

## 子技能

责任域二分：类的注解组合、Builder 形态。按「何时进」命中，不按目录读。

- **[annotations](references/annotations.md)** — 存取器与构造器的组合、fluent 访问、`@With`、`@Slf4j`、三个同名非空注解、工具类形态、`lombok.config` 全局约定。
  进：新建 Form VO 枚举工具类、判断该挂哪个注解、字段注解要不要影响构造器参数。
  不进：构造器形态不满足而要考虑建造者 → builder。
  去哪看：`references/annotations.md`，注解一览与 `lombok.config` 见文末「参考」。
- **[builder](references/builder.md)** — `@lombok.Builder` / `@Jacksonized` / `@Builder.Default` / 私有 builder 加公开工厂 / `toBuilder` / `@SuperBuilder`，以及位置传参与 builder 的分界。
  进：字段多、序列不可猜、需默认值与不变量、需基于实例派生。
  不进：两三个惯例序参数 → 位置传参；Spring 绑定的可变入参 → `@Getter @Setter`。
  去哪看：`references/builder.md`，形态分界与选项一览见文末「参考」。

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:--|:--|
| ① | `@lombok.Setter` 只给可变 Form 与 VO | 领域记录被就地改写，状态快照与审计数据失真 |
| ② | `@lombok.NonNull` 不用在 Form 与 VO 字段上 | 该字段被收进构造器参数，无参构造器消失，请求体绑定报 `cannot construct instance ... no Creators` |
| ③ | 类上 `@lombok.Builder` 不与 `@NoArgsConstructor` 直加 | 编译报构造器不可用；两者要并存只能换 `@lombok.experimental.SuperBuilder` |
| ④ | 用 `@lombok.Builder` 时，带初始值的组件写 `@lombok.Builder.Default` | builder 产出 `0` 或 `null`，初始化值不生效 |
| ⑤ | `@lombok.experimental.UtilityClass` 不叠 `@Component` 与 `@Service` | 无实例可注入，启动期报无候选 bean |
| ⑥ | Spring 组件依赖用 `final` 字段加 `@lombok.RequiredArgsConstructor` | 字段注入留可空路径，测试或启动期才暴露 null |

> `@Data` 的禁用理由、`@lombok.Builder` 与 `@lombok.NonNull` 必须写全名、import 白名单的权威在 [coding-java 一](../../../guides/coding-java.md)。

## 决策

| 你的情况 | 用哪个 | 该新建抽象还是就地写 |
|:--|:--|:--|
| 不可变值对象、DTO、状态快照 | `record`；单字段派生加 `@lombok.With`，多字段改加 `toBuilder` | 就地 |
| Spring 绑定的可变入参 Form 与出参 VO | `@lombok.Getter` `@lombok.Setter` 的 `class`，不写构造器 | 就地，不为单个 Form 抽接口 |
| Spring 组件依赖 | `final` 字段加 `@lombok.RequiredArgsConstructor` | 就地 |
| 枚举携数据 | `@lombok.Getter` 加 `@lombok.RequiredArgsConstructor`，需归一时才手写构造器 | 就地 |
| 构造前要校验、多可选参数 | 私有全参构造器加私有 builder，对外公开工厂方法 | 抽工厂，见 builder；一两个惯例序参数仍就地位置传参 |
| 纯静态工具 | `@lombok.experimental.UtilityClass` | 就地，不新建包装类 |

## 自己验

- `grep -rnE "@Data\b|@lombok\.Value\(" libci-console/src/main/java libci-common/src/main/java`：应无输出
- `./gradlew :libci-common:compileJava`：注解组合与 builder 命名冲突在编译期暴露
- `grep -rn "@Autowired" libci-console/src/main/java libci-workflow/src/main/java`：应无输出
