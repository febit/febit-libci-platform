---
name: JUnit 5 用例骨架
description: 写任何后端测试时先读。职责是让用例在仓里放对位置、被正确的任务扫到并长得一致：包镜像、类名后缀、分组层级、夹具分层、契约用例与运行方式。
---

# JUnit 5 用例骨架

## WHAT

框架 `org.junit.jupiter`，断言用 JUnit 原生或 AssertJ。

- 组成：`@Test`、`@Nested` 分组、`@ExtendWith` 挂扩展、`@RegisterExtension` 起容器、`@Tag` 任务分流、`@BeforeEach` 与 `@AfterEach` 管夹具，`@DisplayName` 极少用
- 形态：纯逻辑用例与模型契约用例
- 判据归属：断言选型、`@Nested` 该不该拆、方法名怎么写见 [testing.md](../../../guides/testing.md)「组织」「命名」「断言」；本文件只给仓内落地与可复制骨架

## WHEN

- 适合：一切后端用例的公共骨架，含表驱动与模型契约
- 适合：验 JSON 契约、多态回读、VO 工厂与默认值
- 不适合：替身与捕获 → [mockito](mockito.md)
- 不适合：一条规则多组输入 → [tabletest](tabletest.md)
- 不适合：起 Spring 上下文 → [spring](spring.md)
- 不适合：要真 PostgreSQL 或真 etcd → [containers](containers.md)

## HOW

1. 位置：`src/test/java` 下与源码同包镜像，文件名 `<被测类>Test.java`
2. 类名：`<被测类>Test`；`@Nested` 命名与重名冲突的处理见 [testing.md](../../../guides/testing.md)「组织」
3. 分组：`@Nested` 类名取被测资源或动作，如 `ProjectResource`、`List`、`EnsureBot`；同主题才嵌套
4. 夹具：`@BeforeEach` 只放全类共用；单用例数据在方法内造
5. 造数：单用例用内联 builder，同数据复用提私有 static 工厂，跨模块共享才提 Stub 类
6. 断言：原生与 AssertJ 的选型按 guide；响应对象走 `IResponseAssert`，见 [spring](spring.md)
7. 契约：输出形状、往返与多态的写法见下「契约用例」一节
8. 分流：默认 `test` 任务；`@Tag` 的过滤只对配置了该过滤的任务生效，落法见 [testing.md](../../../guides/testing.md)
9. 跑单个：`./gradlew :libci-console:test --tests '*ProjectAuthingTest*'`

### 示例

分组与夹具，来源 `libci-console/src/test/java/org/febit/libci/platform/console/auth/ProjectAuthingTest.java`：

```java
@ExtendWith(MockitoExtension.class)
class ProjectAuthingTest {

  @Mock
  private AuthingCache cache;

  @InjectMocks
  private ProjectAuthing authing;

  @Test
  void myRoles_delegatesToCache() {
    when(cache.projectRoleOf(eq(7L), anyLong())).thenReturn(Set.of(ProjectRole.OWNER));
    assertThat(authing.myRoles(7L)).containsExactly(ProjectRole.OWNER);
  }

  @Nested
  class ProjectResource {

    @Test
    void hasNullProjectDenied() {
      when(cache.resolveProjectId(ResourceType.PROJECT, 99L)).thenReturn(null);
      assertFalse(authing.project().has(PipelineAccess.VIEW, 99L));
    }
  }
}
```

## 参考

模块落点、夹具分层与共享测试件见 [testing.md](../../../guides/testing.md)。

### 契约用例

模型契约用例只断序列化形态与回读结果，不碰业务逻辑。

| 形态 | 写法 | 代表 |
|:--|:--|:--|
| 输出形状 | `JacksonUtils.toNamedMap(form)` 后 `assertJsonPath(...)`，路径写到嵌套字段 | `JobSerializationTest` |
| 往返与多态 | `jsonify` 后 `parse(json, 父类型)`，`assertInstanceOf` 断子类并断判别值 | `GitEventSerializationTest` |
| 缺字段 | 反序列化不抛也不校验，字段为 `null` | `ModelSerializationTest` |
| 工厂与默认值 | `of()` 的每个分支一条，期望值写具体字符串 | `SystemInfoItemVOTest` |
| 无序集合 | `containsExactlyInAnyOrder` | `ModelSerializationTest` |

- 主断言落 JSON 路径，`contains` 只补判别值
- `Set` 的遍历顺序不进契约
- 缺字段用例只证反序列化，校验归 validator 或端点用例

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| 类名不以 `Test` 结尾 | 静默失效：`test` 按类名扫描，一条不跑也无报错 | 改名为 `XxxTest` | 跑单类时提示找不到测试 |
| 测试放 `src/main/java` 或错包 | 符号不存在：不参与编译与扫描，等于没写 | 放 `src/test/java` 并镜像源码包 | `find libci-console/src/main -name "*Test.java"` |
| 在未配过滤的模块用 `@Tag` 想排除用例 | 职责错位：标签过滤只在配了该过滤的任务上生效，其他模块标签无效 | 用条件跳过或拆分模块 | 看标签是否落在配过滤的模块 |
| `@BeforeEach` 里造单用例数据 | 静默失效：共享可变状态，顺序一变互相打翻 | 单用例数据放方法内 | 看 `@BeforeEach` 是否只初始化被测对象与替身 |
| `@Nested` 放与被测类同名的内部类 | 符号不存在：类名冲突，引用须写全限定名 | 冲突时加 `_` 后缀 | 编译报类名歧义 |
| 契约只断一个 `contains` 片段 | 语义反选：其余字段与类型变化都不校验 | 主断言断 JSON 路径与业务字段 | 看断言是否只有 `contains` |
| 多态直接 `parse(json, PushEvent.class)` | 越权类：绕过判别器与父类型契约，判别值配错也能过 | 以父类型解析再 `assertInstanceOf` | 看 `parse` 的第二个参数 |
| 断 `Set` 的遍历顺序 | 静默失效：顺序不属契约，换 JVM 就翻 | `containsExactlyInAnyOrder` | 看集合断言方法 |
| 把校验断言写进序列化契约用例 | 职责错位：校验归 validator 或端点用例 | 契约只断形态与回读 | 看契约用例是否调用 validator |
