---
name: Mockito 替身与取证
description: 需要在不起容器的用例里替换协作者、取下游入参或断协作顺序时读。职责是让替身只覆盖被测代码真会走到的路径，并让「调了没」「传了什么」「先后如何」各有确切表达。
---

# Mockito 替身与取证

## WHAT

框架 `org.mockito`，接 JUnit 5 的入口是 `MockitoExtension`。

- 组成：`@Mock` 声明替身、`@InjectMocks` 装被测对象、`@Spy` 包真实实例、`@Captor` 提公共捕获器、`ArgumentCaptor.forClass` 做局部捕获、`verify` 与 `inOrder` 断协作，`@MockitoSettings(strictness = LENIENT)` 放宽严格模式
- 边界：`@MockitoBean` 不是 Mockito 的注解，属 Spring 测试上下文，见 [spring](spring.md)
- 判据归属：手写 `mock()` 与注解式的取舍、桩与断言的边界、禁用 `RETURNS_MOCKS` 的理由见 [testing.md](../../../guides/testing.md)「Mock 范式」；本文件只给形态

## WHEN

- 适合：单元档，协作者是接口或可替换的服务
- 适合：断「传给下游的对象长什么样」，而不只是返回什么
- 适合：协作先后本身是契约，如先落库再发事件
- 不适合：断 Spring 上下文里某个 bean 被替换 → [spring](spring.md)
- 不适合：数据对象本身 → 用真实对象加 static 工厂

## HOW

1. 装配：类上 `@ExtendWith(MockitoExtension.class)`，`@Mock` 字段加 `@InjectMocks`；注解式与手写 `mock()` 的取舍见 [testing.md](../../../guides/testing.md)「Mock 范式」
2. 桩：只打被测路径上真会读到的值；数据 PO 与 record 默认用真实对象，字段多到构造调用失去可读性时才 `mock(XxxPO.class)` 且只桩被读的访问器
3. 宽松模式：`@MockitoSettings(strictness = Strictness.LENIENT)` 只在桩由 `@BeforeEach` 造、被多个用例共享时加
4. 局部捕获：`var form = ArgumentCaptor.forClass(X.class); verify(api).create(any(), form.capture());` 之后断 `form.getValue()` 的字段
5. 公共捕获：同一类型在多个用例出现时提为 `@Captor` 字段，避免每处重复声明
6. 顺序：`inOrder(a, b).verify(a).x(); inOrder.verify(b).y();`，不要把多个 `verify` 的书写顺序当契约
7. 未发生：`verify(api, never()).patch(any(), anyString(), any())`
8. 次数：默认 `verify` 即恰好一次，要表达至少一次须显式 `atLeastOnce()`
9. 深桩：链式调用逐处打桩不现实时，在类上显式 `answers = Answers.RETURNS_DEEP_STUBS` 并注释理由

### 示例

装配与捕获，来源 `libci-console/src/test/java/org/febit/libci/platform/console/gitea/service/GiteaBotServiceTest.java`：

```java
@ExtendWith(MockitoExtension.class)
class GiteaBotServiceTest {

  @Mock
  private GiteaAdminUserApi adminUserApi;
  @Mock
  private GiteaUserTokenApi userTokenApi;

  @InjectMocks
  private GiteaBotService service;

  @Test
  void issueBotCreatesUserAndIssuesScopedToken() {
    stubSuccessfulCreation();
    var vo = service.issue(PROJECT_ID, form());
    assertEquals(BOT_USERNAME, vo.getUsername());

    var createForm = ArgumentCaptor.forClass(GiteaUserCreateForm.class);
    verify(adminUserApi).create(any(), createForm.capture());
    assertEquals(BOT_USERNAME, createForm.getValue().username());

    var tokenForm = ArgumentCaptor.forClass(GiteaUserTokenCreateForm.class);
    verify(userTokenApi).create(any(), eq(BOT_USERNAME), tokenForm.capture());
    assertThat(tokenForm.getValue().scopes()).containsExactly("read:repository");
  }
}
```

顺序断言来源 `libci-integration-modules/webhook/src/test/java/org/febit/libci/platform/webhook/service/GitEventHandlerTest.java`：`inOrder(eventLogRepo, bus, eventMetrics)` 后依次 `verify`，断先记录再投递。

## 参考

### 替身工具

| 测试件 | 位置 | 用途 |
|:--|:--|:--|
| `StubValidatorContext` | `libci-common/src/test/java/org/febit/libci/platform/common/validation/` | 校验器的 `ConstraintValidatorContext` 替身，不必每处重搭 `when` |

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| 纯单测里用 `@MockitoBean` | 职责错位：只在 Spring 上下文替换 bean，无上下文时不生效且无提示 | 单元档用 `@Mock` | 看类上是否有 `@SpringBootTest` 或基类 |
| 只用 `@Mock` 忘 `@ExtendWith` | 符号未注入：字段全为 null，NPE 指向被测字段，看着像生产缺陷 | 补扩展注解 | `grep -L "MockitoExtension" $(grep -rlw "@Mock" libci-console/src/test)` |
| `when(spy.method())` 打桩 | 类型不匹配：准备桩时真实调用一次，参数是 `any()` 就是 null，多半当场抛错 | `doReturn(...).when(spy).method(...)` | 看 `@Spy` 附近的桩写法 |
| 靠多个 `verify` 的书写顺序表达先后 | 语义反选：顺序不是契约，读起来像约束实际没有 | `inOrder(...)` | 看同方法内是否连写多个 `verify` 且注释提顺序 |
| 全局打开 `LENIENT` | 静默失效：掩盖桩了没用，被测分支可能根本没走 | 只在共享桩处局部加 | 看注解是否落在每个类上 |
| 断言写 `verify(x, times(1))` 表意 | 冗余：默认即恰好一次，不改变行为 | 可省略；至少一次须显式 `atLeastOnce()` | 搜 `times(1)` |
| 把权限判断 mock 成恒 true | 越权：无报错，越权路径被测成通过 | 用真实权限对象或补 deny 分支断言 | `grep -rn "thenReturn(true)" libci-console/src/test` |
