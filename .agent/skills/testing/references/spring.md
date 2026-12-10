---
name: Spring 上下文与断言
description: 被测行为要 Spring 上下文才成立时读。职责是让上下文起得来、外部依赖在基类一次桩好、请求走真实过滤链、断言能沿响应与 JSON 路径链式展开，并且客户端测试不必为此付出起容器的代价。
---

# Spring 上下文与断言

## WHAT

框架 `org.springframework.test` 加 `org.springframework.boot.test`。

- 组成：`@SpringBootTest` 起全量上下文，`@ActiveProfiles({"local", "local-test"})` 选隔离配置，`@AutoConfigureMockMvc` 注入 `MockMvc`，`@MockitoBean` 按类型或 bean 名替换容器里的 bean，`@DynamicPropertySource` 在起上下文前改属性
- 基座：`AppTestBase` 把上述注解与外部依赖桩清单收在一处，子类只管被测对象
- 客户端测试：`MockRestServiceServer.bindTo(restClientBuilder)` 截获 `RestClient` 请求，`HttpServiceProxyFactory` 造出声明式接口代理，无需上下文
- 断言：`IResponseAssert` 把 `IResponse` 的成功失败、状态码、code、数据与 JSON 路径收成一条链

## WHEN

- 适合：验事务边界、安全过滤链、参数绑定、上下文字段填充
- 适合：验端点准入，即未授权请求是否在碰数据之前被挡下
- 适合：验声明式 HTTP 客户端的请求构造、鉴权头与响应解析
- 适合：响应断言链重复，需要 `IResponseAssert` 或自定义断言，含不起上下文的客户端用例
- 不适合：纯逻辑与协作者替身 → [junit](junit.md) 与 [mockito](mockito.md)
- 不适合：要连真 PostgreSQL 或真 etcd → [containers](containers.md)

## HOW

1. 位置：`@SpringBootTest` 只经 `libci-console` 的 `AppTestBase` 使用，其余模块无聚合上下文，落法见 [testing.md](../../../guides/testing.md)
2. 继承：`extends AppTestBase`，`@Autowired MockMvc`，只对本用例要断言的依赖补 `@MockitoBean`
3. 按名覆盖：同类型多实例时 `@MockitoBean(name = "beanName")`；`@MockitoBean` 没有 `answer` 属性，深桩写 `answers = Answers.RETURNS_DEEP_STUBS`
4. 字段可见性：基类里 `@MockitoBean` 字段留包级可见，子类才能 `assertSame(taskScheduler, context.getBean(TaskScheduler.class))` 断替换生效
5. 端点断言：`mockMvc.perform(get(...)).andExpect(status().is4xxClientError())`，再 `verifyNoInteractions(repo)` 证明没触达数据
6. 客户端：`ApiTestSupport.mockApi(XxxApi.class)` 返回 `Tuple2`，`v1()` 是代理、`v2()` 是 `MockRestServiceServer`；响应体用 Text Block，不要逐行拼接
7. 响应断言：`IResponseAssert.assertThat(resp).isOk().hasStatus(200).hasCode("OK")`，再 `extractingData()`、`extracting(...)` 或 `jsonPath().isEqualTo("$.rows[0].name", "main")`
8. 新增外部依赖时先判它是否在容器启动路径上被调用，是则加进 `AppTestBase` 的预桩清单，并在用到该 bean 的子类里 `assertSame` 断替换生效
9. 断言：同一链重复出现或失败信息要带领域上下文时才新建 `AbstractAssert` 子类，一次性判断就地写 AssertJ

### 示例

基座与预桩，来源 `libci-console/src/test/java/org/febit/libci/platform/console/AppTestBase.java`：

```java
@ActiveProfiles({"local", "local-test"})
@SpringBootTest
@AutoConfigureMockMvc
public abstract class AppTestBase {

    @MockitoBean
    RabbitListenerEndpointRegistry rabbitListeners;

    @MockitoBean
    ConnectionFactory rabbitConnectionFactory;

    @MockitoBean(name = "rabbitDelayQueue")
    RabbitDelayQueue workflowDelayQueue;

    @MockitoBean(name = "webhookRetryDelayQueue")
    RabbitDelayQueue webhookRetryDelayQueue;

    @MockitoBean(answers = Answers.RETURNS_DEEP_STUBS)
    TaskScheduler taskScheduler;

    // Startup-only side effects; no AppTestBase test observes delivery, trace or usage flush.
    @MockitoBean
    EventBus eventBus;

    @MockitoBean
    JobTraceService jobTraceService;

    @MockitoBean
    IssuedCredentialUsageRecorder issuedCredentialUsageRecorder;
}
```

端点准入，来源 `libci-console/src/test/java/org/febit/libci/platform/console/api/ProjectApiTest.java`：

```java
class ProjectApiTest extends AppTestBase {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    ProjectRepo projectRepo;

    @MockitoBean
    ProjectService projectService;

    @Test
    void rejectsAnonymousRequestBeforeReachingRepository() throws Exception {
        mockMvc.perform(get("/api/v1/projects/1"))
                .andExpect(status().is4xxClientError());
        verifyNoInteractions(projectRepo, projectService);
    }
}
```

客户端替身与响应断言，来源 `libci-clients/src/test/java/org/febit/libci/platform/clients/gitea/GiteaBranchApiTest.java`：

```java
@Nested
class List {

    @Test
    void ok() {
        var headers = new HttpHeaders();
        headers.set("X-Total-Count", "1");

        server.expect(requestTo(BASE_URL + "/api/v1/repos/octocat/hello-world/branches?page=1&limit=10"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        [{"name":"main"}]""", MediaType.APPLICATION_JSON).headers(headers));

        IResponse<Page<GiteaBranch>> response = api.list(repoSubject(), Pagination.of(1, 10), null);
        server.verify();
        assertThat(response).isOk()
                .jsonPath()
                .isEqualTo("$.rows[0].name", "main");
    }
}
```

## 参考

### 基类预桩清单

| bean | 类型 | 桩掉的原因 |
|:--|:--|:--|
| `rabbitListeners` | `RabbitListenerEndpointRegistry` | `@EnableRabbit` 在 `ContextRefreshed` 显式 start 每个监听容器，绕过自动启动开关，`auto-startup=false` 形同虚设 |
| `rabbitConnectionFactory` | `ConnectionFactory` | 容器一启动就建连，队列名固定且与开发环境共用，不桩会消费到真实消息 |
| `rabbitDelayQueue`、`webhookRetryDelayQueue` | `RabbitDelayQueue`，按 bean 名 | 延迟队列由 febit-commons-rabbit 自建容器，不经 registry，只能桩 bean 本身 |
| `taskScheduler` | `TaskScheduler`，深桩 | 多个组件在 `@PostConstruct` 里用它自调度并周期查库 |
| `eventBus` | `EventBus` | 启动期投递副作用，用例不观测事件送达 |
| `jobTraceService` | `JobTraceService` | 启动期 trace 推送副作用 |
| `issuedCredentialUsageRecorder` | `IssuedCredentialUsageRecorder` | 启动期用量 flush 副作用 |

隔离分在 `AppTestBase` 的桩与 `libci-console/src/test/resources` 的属性开关，改动外部依赖时都要看，后者逐项含义见 [testing.md](../../../guides/testing.md)。

### 自定义断言

| 判据 | 做法 |
|:--|:--|
| 同一断言链在多个用例重复 | 提为 `AbstractAssert` 子类，给静态入口 `assertThat` |
| 失败信息要带领域上下文 | 领域失败用 `failWithMessage` 拼实际值；单字段相等可转调 `assertThat` |
| 只需读一个字段 | 就地 `assertThat(x.field())`，不建类 |
| 断言后还要继续用 AssertJ | 提取方法返回 `AbstractObjectAssert` |

- `IResponseAssert` 位于 `libci-test-support/src/main/java/org/febit/libci/platform/test/support/`，属 `main` 产物，各模块测试直接可用；`isOk`、`hasStatus`、`hasCode`、`extractingData`、`extracting`、`jsonPath` 均 `return this`
- `JsonPathAssert` 来自 `febit-commons-test`，`jsonPath()` 先把 data 序列化再解析，POJO 根对象不能直接定位 `$.x`

### 测试件

| 测试件 | 位置 | 用途 |
|:--|:--|:--|
| `AppTestBase` | `libci-console/src/test/java/org/febit/libci/platform/console/` | 容器档公共底座 |
| `ApiTestSupport` | `libci-clients/src/test/java/org/febit/libci/platform/clients/gitea/` 与 `.../gitlab/`，各一份 | 按各自 client 配置装配，`mockApi(Class)` 返回代理加 `MockRestServiceServer` |
| `GiteaApiTestFixtures` | `.../clients/gitea/` | 夹具常量 |

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| 在没有测试依赖的模块写 `@SpringBootTest` | 符号不存在：该模块未引 `spring-boot-starter-test`，编译期 `cannot find symbol` | 集成用例放 `libci-console/src/test/java` | `grep -rln "@SpringBootTest" --include=*.java .` 应只有 `AppTestBase` |
| 为一条 SQL 就起上下文 | 职责错位：起整个容器只测一句查询，慢且脆弱 | Dao 语义用 [containers](containers.md) 的 Dao 真库档 | 看用例是否只碰 Dao |
| 子类重复声明基类已桩的 bean | 静默失效：同一 bean 两处覆盖，生效者取决于处理顺序 | 基类已桩的直接用，改行为给 `answers` | 比对类内声明与基类清单 |
| 端点测试只断状态码 | 越权：权限层被绕过、请求实际打到仓储也照样通过 | 加 `verifyNoInteractions(...)` | 看断言里是否有 `verify` |
| 用 `@MockBean` | 符号不存在：Spring Boot 4 起已移除该注解 | 改 `@MockitoBean` | 编译报 `cannot find symbol` |
| 给 `@MockitoBean` 写 `answer` | 类型不匹配：该注解无此属性 | 深桩写 `answers = Answers.RETURNS_DEEP_STUBS` | 编译报找不到属性 |
| 客户端测试拼接响应体 JSON | 静默失效：转义错落难查，长度失真 | Text Block 常量 | 搜密集 `\"` 的行 |
| 每条用例手写 `assertTrue(resp.isSuccess())` 再断 code | 语义反选：链拆成多条断言，失败只报布尔，看不出 code 与 message | `assertThat(resp).isOk().hasCode(...)` | 看端点用例的断言行数 |
| 自定义断言方法返回 `void` | 类型不匹配：无法链式，失败点停在调用处 | 每个方法 `return this` | 看方法签名 |
| 断言类里重新组装对象或做 IO | 职责错位：断言变慢，失败栈偏移到组装处 | 只读 actual，失败用 `failWithMessage` | 看断言类方法体 |
| 一次性判断也建断言类 | 职责错位：维护面变大，复用为零 | 就地写 AssertJ | 看断言类的调用点数量 |
