---
name: 真依赖容器测试
description: 测试要真 PostgreSQL、真 etcd 或真 Valkey 才成立时读。职责是让容器按需起停、每个用例拿到干净状态，并让真依赖用例只在需要它时付出 Docker 成本。
---

# 真依赖容器测试

## WHAT

入口 `@RealPostgresTest`、`@RealValkeyTest`、`EtcdClusterExtension`，栈为 Testcontainers。共用判据：被测行为离开真实依赖就不成立。

- Dao 真库档：`@RealPostgresTest` 等价 `@ExtendWith(PostgresDbExtension.class)`。不开 Spring。每用例取关闭自动提交的连接，用后回滚。按参数类型注入 `XxxDao` 或 `Configuration`
- 全栈真库档：`extends AppTestBase`。基类用 `@DynamicPropertySource` 把 DataSource 指向 `PostgresTestServer` 单例容器，并关掉 Spring 自带 Flyway，避免与容器内迁移重复
- etcd 状态机档：`@RegisterExtension static EtcdClusterExtension` 起单节点集群。真实 store 与 lifecycle 由 Harness 装配，只 mock 读模型 Repo 与延迟队列
- Valkey 档：`@RealValkeyTest` 等价 `@ExtendWith(ValkeyExtension.class)`。不开 Spring。按参数注入 `StringRedisTemplate`，每用例前 `flushDb`
- 配套造数：`SeedData.insertOne(dao, json)` 与 `insertAll` 由 JSON 造 PO，落库后主键回写进 PO

## WHEN

- 适合：jOOQ 语义、软删条件、唯一约束、派生列默认值 → Dao 真库档
- 适合：上下文与真库叠加后的整链路，如自动填充与提交 → 全栈真库档
- 适合：CAS 状态机、watch 推进、跨 store 顺序 → etcd 状态机档
- 适合：Redis 写入形态、计数、字段级 TTL → Valkey 档
- 不适合：算法与分支 → [junit](junit.md)
- 不适合：端点准入且不关心持久化 → [spring](spring.md)
- 不适合：种子数据的声明规则 → [testing.md](../../../guides/testing.md)

## HOW

1. 选档：只碰 SQL 用 Dao 真库；要上下文叠加用全栈真库；要 CAS 与 watch 用 etcd 档；只碰 Redis 用 Valkey 档
2. Dao 真库档：类上 `@RealPostgresTest`，方法直接声明 `AccountDao dao` 或 `Configuration` 参数，由扩展按类型注入
3. 全栈真库档：`extends AppTestBase` 并标 `@Tag("integration")`，用例只放 `libci-console`
4. etcd 档：`@RegisterExtension static` 挂 `EtcdClusterExtension`，镜像 `quay.io/coreos/etcd:v3.5.14`，装配收进 `LifecycleHarness.wire(client)`
5. Valkey 档：类上 `@RealValkeyTest`，方法参数声明 `StringRedisTemplate redis`；连接与容器都不自建，扩展不暴露地址
6. 推进：`LifecycleWatcher` 按 tick 驱动，`maxTicks` 兜底，不用 `Thread.sleep`
7. 隔离：Postgres 每用例回滚；etcd 每用例生成唯一 `pipelineId`，残留会让 `putIfAbsent` 冲突；Valkey 每用例 `flushDb`
8. 造数：`SeedData.insertOne(dao, json)`，声明规则见 [testing.md](../../../guides/testing.md)「种子数据」
9. 命令：Postgres 与 Valkey 档在 `./gradlew :libci-console:test`，etcd 档在 `./gradlew :libci-workflow:test`，都要 Docker；全栈真库跑 `./gradlew :libci-console:integrationTest`

### 示例

Dao 真库档，来源 `libci-console/src/test/java/org/febit/libci/platform/console/repository/dao/AccountDaoTest.java`：

```java
@RealPostgresTest
class AccountDaoTest {

  private static AccountPO seedAlive(AccountDao dao, String username, boolean enabled, String displayName) {
    return SeedData.insertOne(dao, """
        {"username": "%s", "displayName": "%s", "status": "%s", "passwordHash": "hash-1"}
        """.formatted(username, displayName, enabled ? "ACTIVE" : "BLOCKED"));
  }

  @Test
  void findValidByUsernameRequiresEnabledAndAlive(AccountDao dao) {
    var ok = seedAlive(dao, "alice", true, "Alice");
    seedAlive(dao, "bob", false, "Bob");
    assertEquals(ok.getId(), dao.findValidByUsername("alice").getId());
    assertNull(dao.findValidByUsername("bob"));
  }
}
```

全栈真库档，来源 `libci-console/src/test/java/org/febit/libci/platform/console/repository/dao/ProjectDaoIntegrationTest.java`：

```java
@Tag("integration")
class ProjectDaoIntegrationTest extends AppTestBase {

  @Autowired
  ProjectDao projectDao;

  @Test
  void realPostgresRoundTripThroughSpringContext() {
    var po = new ProjectPO();
    po.setSpaceId(10L);
    po.setRootSpaceId(10L);
    po.setName("it");
    po.setPath("it");
    po.setFullPath("g/it");
    po.setCreatedBy("it");
    po.setUpdatedBy("it");
    projectDao.insert(po);

    var saved = projectDao.findByFullPath("g/it");
    assertNotNull(saved);
    assertEquals(Visibility.PRIVATE, saved.getVisibility());
  }
}
```

etcd 档，来源 `libci-workflow/src/test/java/org/febit/libci/platform/workflow/lifecycle/LifecycleMainFlowTest.java`：

```java
class LifecycleMainFlowTest {

  @RegisterExtension
  static final EtcdClusterExtension cluster = EtcdClusterExtension.builder()
      .withClusterName("lifecycle")
      .withNodes(1)
      .withImage("quay.io/coreos/etcd:v3.5.14")
      .build();
  static final AtomicLong pidGen = new AtomicLong(1000);

  // 用例按状态转移逐条追加
}
```

## 参考

### 档位对照

| 档 | 起什么 | 隔离手段 | 归哪个任务 |
|:--|:--|:--|:--|
| Dao 真库 | jOOQ 与 JDBC 连接，无 Spring | 每用例连接关闭自动提交，用后回滚 | 默认 `test`，需 Docker |
| 全栈真库 | Spring 上下文加 PostgreSQL 容器 | Rabbit 由基类桩住，Flyway 由容器侧跑一次 | `integrationTest`，需 `@Tag("integration")` |
| etcd 状态机 | 单节点 etcd 集群，无 Spring | 每用例唯一 `pipelineId` | 默认 `test`，需 Docker |
| Valkey | 单例 Valkey 容器，无 Spring | 每用例 `flushDb` | 默认 `test`，需 Docker |

Postgres 与 Valkey 的容器都是进程内单例：整个测试 JVM 只起一个、只跑一次迁移，JVM 退出时销毁，多个用例类复用同一实例。etcd 档的集群由 `EtcdClusterExtension` 起停。

### 测试件

| 测试件 | 位置 | 用途 |
|:--|:--|:--|
| `PostgresDbExtension`、`@RealPostgresTest` | `libci-test-support/src/main/java/org/febit/libci/platform/test/db/` | 每用例连接加回滚，按类型注入 Dao 或 `Configuration` |
| `SeedData` | 同目录 | 由 JSON 文本造 PO，id 落库回写 |
| `PostgresTestServer` | 同目录 | 单例容器，迁移只跑一次 |
| `ValkeyExtension`、`@RealValkeyTest` | 同目录 | 单例容器加每用例 `flushDb`，参数注入 `StringRedisTemplate` |
| `ValkeyTestServer` | 同目录 | Valkey 容器与地址装配 |
| `AppTestBase` | `libci-console/src/test/java/org/febit/libci/platform/console/` | 全栈档底座，复用 Postgres 单例并指向真库 |
| `LifecycleHarness` | `libci-workflow/src/test/java/org/febit/libci/platform/workflow/lifecycle/` | 状态机用例的生产拓扑装配 |
| `LifecycleWatcher` | 同目录测试类内的嵌套类 | 按 tick 把 pipeline 推到终态 |

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| 叠 `@Transactional` 到 `@RealPostgresTest` | 类型不匹配：该档不开 Spring，注解不生效，回滚由 JDBC 连接负责 | 只靠扩展回滚，不加 Spring 事务注解 | 看类上是否两注解并存 |
| 把 `findValidByUsername` 当 `findById` 用，忽略 enabled 与 alive | 语义反选：可见性分层混用，查不到或反向命中 | 按可见性层级选方法，见示例 | `grep -rn "findValidBy" libci-console/src/test` |
| 断言查到数据即通过，不断归属 | 越权：无报错，前序或他人数据也算命中 | 断言按 owner 等归属字段过滤 | `grep -rn "findAll()" libci-console/src/test` |
| `@BeforeAll` 里插共享前置数据 | 静默失效：每用例结束回滚，前置行对后例不可见 | 每个用例自己造数据 | 看 `@BeforeAll` 是否 insert |
| 断言里硬编码自增 id | 静默失效：主键由库生成，跨运行不稳定 | 用 `insertOne` 返回值取 id | `grep -rn "assertEquals(1L," libci-console/src/test` |
| 手写 PO 全字段造数据 | 职责错位：加列后每个用例都要改，且容易漏必填列 | `SeedData.insertOne(dao, json)` | 搜测试里的 `new XxxPO()` |
| 复刻派生逻辑填 `fullPath` 一类列 | 职责错位：与生产实现漂移，测的是复刻件 | 照表约束直接写目标形状 | 看用例里是否有拼路径代码 |
| 复用同一个 `pipelineId` | 静默失效：残留触发 `putIfAbsent` 冲突 | 每用例从 `AtomicLong` 取 id | 看 id 是否来自自增生成器 |
| `@RealValkeyTest` 里另起自己的 Redis 连接 | 静默失效：读的是另一份实例，扩展的 `flushDb` 管不到，残留跨用例累积 | 只用参数注入的 `StringRedisTemplate` | 看方法体是否出现 `new LettuceConnectionFactory` 或 `GenericContainer` |
| 用 `Thread.sleep` 等 watch 推进 | 静默失效：慢机器没推进完，快机器白等 | tick 驱动或 `join` 加超时 | `grep -rn "Thread.sleep" libci-workflow/src/test` |
| 全栈真库档（`extends AppTestBase` 且连真库）漏标 `@Tag("integration")` | 职责错位：它被默认 `test` 扫到，全栈档混进快速档，`integrationTest` 反而漏掉它 | 类上补标签，文件放 `libci-console/src/test/java` | `grep -rln "extends AppTestBase" libci-console/src/test` 列候选，逐个看是否触达真库 |
