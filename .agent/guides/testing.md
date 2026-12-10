---
name: 测试实践
description: 测试约定：类型与分档、组织命名、断言、种子数据、表驱动、Mock 与集成测试。
---

# 测试实践

> 后端 / 前端测试用法与最小示例见 [testing skill](../skills/testing/SKILL.md)；本文件定义组织、断言与数据的判据与红线。

## 原则

- **遇到疑似 Bug，先指出再测试**：标注 `// FIXME`，不让测试拟合错误行为；写法归 [code-comment](code-comment.md)「值得写的注释」，拟合了错误行为的测试比没有测试更糟，它把缺陷固化成契约
- **可读性优先于规范**：本文件规范僵化损害可读时，如 `@Nested` 强拆反而增加层级，指出冲突并选可读性

## 测试类型

| 类型     | 继承       | 特点                 |
|----------|------------|----------------------|
| 集成测试 | `BaseTest` | 容器 + Mock 外部依赖 |
| 单元测试 | 不继承     | 纯逻辑，不依赖容器   |

## 组织

测试包镜像源码包。

`@Nested` 按功能点分组，判据是主题边界是否真的清楚：同主题用例共享
fixture，拆开后方法名自身就能说明在测什么。数量不是判据——同主题用例嵌套只是多一层缩进，跨主题用例不拆则方法名都要带长前缀。
简单场景无需强行嵌套。

```java
class OrderServiceTest extends BaseTest {
    @Nested class PlaceOrder {
        // 主题边界清晰、拆开方法名才自解释
    }
    @Nested class CancelOrder {
    }
}
```

`@Nested` 类名 **仅在与同包可见类型冲突时才追加 `_` 后缀**。

## 命名

简洁描述行为，不用 `test` 前缀：

```java
void basic() {
    // ...
}
void returns404WhenNotFound() {
    // ...
}
```

## 断言

一句话只下一个判断、且无链式时，用 JUnit 原生断言；AssertJ 留给链式与富语义断言。判据一句话： **换过去以后，参数
只是原有实参的搬运，含换位**——是则换，见下表；要新拼表达式则留：

- 留：`assertThat(x).isEmpty()` → `assertTrue(x.isEmpty())`。JUnit 无 `isEmpty` 对应方法，`x.isEmpty()` 是新拼的表达式，
  层数没少、失败信息还从 `expecting empty but was [..]` 退化成 `expected <true> but was <false>`。
- 别误伤：`assertThat(x.isEmpty()).isTrue()` → `assertTrue(x.isEmpty())` 属「换」——布尔本就该走 `assertTrue`，别因为它
  长得像上面那条就放着不动。

| AssertJ                                        | 原生                                           |
|------------------------------------------------|------------------------------------------------|
| `isNull()` / `isNotNull()`                     | `assertNull(x)` / `assertNotNull(x)`           |
| `isTrue()` / `isFalse()`                       | `assertTrue(x)` / `assertFalse(x)`             |
| `isEqualTo(y)` / `isNotEqualTo(y)`             | `assertEquals(y, x)` / `assertNotEquals(y, x)` |
| `isSameAs(y)` / `isNotSameAs(y)`               | `assertSame(y, x)` / `assertNotSame(y, x)`     |
| `isInstanceOf(C.class)`                        | `assertInstanceOf(C.class, x)`                 |
| `assertThatThrownBy(A).isInstanceOf(C.class)`  | `assertThrows(C.class, A)`                     |
| `assertThatCode(A).doesNotThrowAnyException()` | `assertDoesNotThrow(A)`                        |

- `assertEquals` 的 **期望值在前**，与 AssertJ 相反。
- 数组必须 `assertArrayEquals`。
  - `assertEquals` 按引用比较会恒失败。
  - `assertNotEquals` 对内容相同的两个数组会 **误判通过**。
  - JUnit 无 `assertNotArrayEquals`，留 AssertJ 或用 `assertFalse(Arrays.equals(a, b))`。
- JUnit 无 `assertNotInstanceOf`。
- `assertInstanceOf` / `assertThrows` 返回转型后 / 抛出的对象，接住复用，别再手工强转：
  `var ev = assertInstanceOf(OrderEvent.class, eventConverter.toEvent(c));` 之后直接读 `ev.state()`。

选断言 **先挑最特异的**，别拿布尔断言包一个现成的判断：`assertTrue(x == null)` → `assertNull(x)`、`assertTrue(a.equals(b))`
→ `assertEquals(b, a)`，`assertFalse` 同理换 `assertNotEquals`；`assertTrue(x instanceof C)` →
`assertInstanceOf(C.class, x)`、
`assertTrue(!x)` → `assertFalse(x)`、`assertEquals(true, x)` → `assertTrue(x)`。`assertSame` 只用于 **确实要断同一实例**，
如缓存、`@Mock` 返回同一个对象；值相等一律 `assertEquals`，对 `String` 字面量或装箱数用 `assertSame` 会靠常量池 / 缓存假通过。

其余留 AssertJ：`isEmpty` / `isNotEmpty` / `isZero` / `isPositive` 这类 JUnit 无专用方法的谓词、集合 / 映射的内容与
大小如 `hasSize`、`contains*`、`allMatch`、`anyMatch`，范围与顺序比较如 `isBetween`、`isAfter`、`isLessThan*`，
字符串形态如 `isNotBlank`、`startsWith`、子串 `contains`，Optional 内容如 `hasValue`、`isPresent`，以及异常链上
除 `isInstanceOf` 以外的断言，如 `hasMessage*` / `hasCause*`——单 `isInstanceOf` 换成 `assertThrows` 后还要再补一句
`assertTrue(ex.getMessage().contains(...))`，不如原样。

链式断言，含 `.as(...)` 描述，整体留 AssertJ：JUnit 的 message 形参只吃 `String` / `Supplier<String>`，`.as("col=%s", k)`
这种带格式参数的描述要自己拼 `.formatted(...)`，反而更长。表驱动测试按「约定」一律带 `.as(...)`。

## 种子数据

前置数据按来源分： **平台不变量**，如账号、内置对象，由迁移脚本随库装好，用例直接依赖，不另造一份； **用例数据**
随用例走，按「JSON → PO List → 落库」声明，读写 DAO 都可用；本仓夹具见「项目附加条款」。

- 只声明目标表里 **没有默认值的 NOT NULL 列**，其余列交给 DDL 默认值——与真实 INSERT 的写法一致；键名与 PO
  字段同名，写错键名当场报错，不留给插入时的 NOT NULL 违反。
- 不硬编码 id：落库后生成主键被 jOOQ 回写进 PO，种子返回值直接带 id，也就没有「插完再按唯一列查回」那一次
  往返。
- 不预置成共享数据集：断言里有「全表为空」「恰好 N 行」，任何「一份数据全用例共享」的方案，如预置 SQL 或资源
  文件，都会打掉它们。数据只能随用例声明。
- 派生列，如 `full_path` / 父子 id，照写，形状由表约束决定，不复刻生产的派生逻辑——复刻会与生产漂移。

## Mock 范式

单测默认手写 `mock()` 字段初始化；仅下列情形改用注解式，即 `@ExtendWith(MockitoExtension.class)` 配 `@Mock` 与
`@InjectMocks`：

| 情形                                                | 做法                                                                                                                                         |
|-----------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------|
| 构造参数多、且会随迭代增减                          | `@Mock` + `@InjectMocks`，依赖增减自动跟随                                                                                                   |
| 构造里混真实配置 / 值对象                           | 真实实例上标 `@Spy` 即可参与 `@InjectMocks` 注入，只读取、不参与相等比较时适用；构造复杂或需随用例变化时用 `@Mock` 与 `@BeforeEach` 显式构造 |
| mock 在 `@BeforeEach` 里现场创建 + 手工构造被测对象 | 构造参数全为 mock 且 `@BeforeEach` 只为构造时收敛为 `@Mock` 字段 + `@InjectMocks`；混真实配置/值对象或桩需共享时保留手工构造              |
| 构造调用一眼看得全，协作者少，或 mock 只在方法体内  | 保留 `mock()` 字段初始化——注解样板超过收益                                                                                                   |
| 桩写在 helper / `@BeforeEach` 里被多用例共享        | 保留现状，或显式 `@MockitoSettings(strictness = Strictness.LENIENT)`；预制桩与严格模式冲突，拆桩通常更差                                     |

注解式的附带收益是 STRICT_STUBS 会报“桩了没用”。

改造既有类时若漏写 `@ExtendWith`：

- 症状：mock 全是 null，NPE 指向被测对象字段，如 `this.credentialResolver is null`。
- 根因：看着像生产缺陷，实际是扩展没挂上。
- 动作：补 `@ExtendWith(MockitoExtension.class)`，不要删桩。
- 另：STRICT_STUBS 报「桩了没用」时，才处理多余桩：
  - `verify(never())` 对应的桩
  - 管理员短路分支里够不到的桩
  - 集合返回值的多余桩（Mockito 默认已给空集合）

fixture 是数据 PO / record 时用 **真实对象 + 私有 static 工厂**，不 mock：mock 的默认返回值会掩盖"字段未设 → getter 返回
null"在拆箱处引发的 NPE，DTO 的 `of()` 读可空列即踩过。构造调用里内联的 `mock(X.class)` 提升为字段，注入关系才可见。

桩与断言：只打桩路径上真会读到的值，多余的会被 STRICT_STUBS 报出来。结果用断言表达，`verify` 留给必须发生、且顺序或次数有意义的协作，如
`verify(never())`、`InOrder`。参数值关心与否决定传具体值还是 `any()`。

同一类型的捕获出现在多个用例时提为 `@Captor` 字段；每用例一次、类型各异时保留局部 `ArgumentCaptor.forClass`。

不用 `RETURNS_MOCKS` / `RETURNS_DEEP_STUBS` 让未打桩的调用自动返回
mock——被测代码会走上测试作者没预期的分支，测试变绿却什么都没验证。链式调用逐处打桩不现实时才在类上显式声明并注释理由。不
mock 静态方法：优先改设计。

spy 的桩用 `doReturn(...).when(spy).method(...)`，不用 `when(spy.method()).thenReturn(...)`：后者在准备桩时会真实调用一次该方法，参数是
`any()` 就是 `null`，方法体多半当场抛错。

## 表驱动测试：TableTest

表驱动用 `org.tabletest:tabletest-junit`：`@TableTest` = `@ParameterizedTest` + `@ArgumentsSource`，纯 Jupiter
params，无需注册扩展/引擎；报告粒度为 **行**，每行一个 testcase，显示名取 Scenario 列。

### 何时用

- **同一函数 / 规则 × 多组等价输入到输出**，或输入到布尔——典型"一条规则与 N 个等价断言"。
- **列同构**：每列只有一种类型，枚举 / 布尔 / String / int 由 TableTest 内建按位置转换；列表走 `List<String>` 列加体内解析。
- 断言结构一致，仅数据不同。

### 何时不用

- 同一列混多种类型，如 `access` 列同时是 `UserAccess`/`AdminAccess`/`GuestAccess`——列不纯，强转丢类型安全，留经典方法。
- 输出多字段且断言形态各异，如值相等 vs 身份 `isSameAs`，或 `hasSize` 配 `endsWith` 特例——非纯值矩阵。可拆成「逐字段留空 =
  不检查」的同构列时即可表化；身份比较 / 集合特例仍留经典。
- 有状态转移 / 多步 / 循环计数。
- 方法体异构，如不同分支、不同异常、需 mock 装配。
- 已是反射泛化遍历，表化是降级。
- 期望值本身是 **中文消息**——与"表内容英文"约定冲突，需 token 化或留经典。
- 原 `for (values())` 全量巡检——改成显式行会丢失"新增枚举值自动覆盖"，须补覆盖率断言兜底或在类注释声明"新增枚举值需补行"。

约定、单元格语法、示例与坑见 [tabletest](../skills/testing/references/tabletest.md)；本节只留判据。

## 集成测试

继承 `BaseTest`，`@Autowired` 注入被测对象，`@MockitoBean` 隔离外部依赖。API 测试优先 `MockMvc`。

mock / stub 的响应体 JSON **勿用 `+` 拼接**——用 Text Block 或多行常量，避免转义错误与长度失真。

Record / Props / VO 的测试应覆盖：构造默认值、`of()` 工厂方法、序列化 /
反序列化；写法见 [junit](../skills/testing/references/junit.md) 的「契约用例」。

与「集成测试」的区别在 **是否需要真实外部依赖**，而非是否起 Spring 容器：后者用 Mock 外部依赖，前者连真库或真中间件。
项目侧的用例分档、上下文隔离与夹具布局见 [spec-libci-arch 测试布局与夹具](../libci-spec/arch.md#测试布局与夹具)；基类与命令见本文「项目附加条款」。

## 项目附加条款

> 正文用通用名，此处映射到本仓实现：`BaseTest` → `AppTestBase`；用例数据 → `SeedData`。布局与夹具见 [spec-libci-arch 测试布局与夹具](../libci-spec/arch.md#测试布局与夹具)。

需真实外部依赖的用例按归属分档：全栈真库用 `@Tag("integration")`，默认 `test` 不跑且不挂 `check`；模块内真依赖留在模块 `test`，执行需要 Docker。

| 项目         | 值                                                                                                                                                                          |
|--------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 基类         | `AppTestBase`                                                                                                                                                               |
| 框架         | JUnit 5 Jupiter, Mockito, Spring MockMvc                                                                                                                                    |
| 命令         | `./gradlew :<module>:test`                                                                                                                                                  |
| 集成测试命令 | `./gradlew :<module>:integrationTest`，用 `@Tag("integration")`；任务由 `org.febit.standard-java` 插件按标签预建                                                           |
| Profile      | `local` + `local-test`                                                                                                                                                      |
| 覆盖率门禁   | `.libci/devkit coverage check`，自动发现各模块报告并聚合 TOTAL；默认按 `coverage-baseline.json` 防回退，`--min instruction=70` 可设绝对门槛，`--update-baseline` 抬高门槛  |
| 覆盖率定位   | `.libci/devkit coverage analyze`，列各模块未覆盖指令最多的源文件与行区间，`--package` 过滤包                                                                                |
