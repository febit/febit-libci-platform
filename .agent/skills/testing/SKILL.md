---
name: 测试规范
description: 写或改测试时读。职责是按被测行为选对测试档并让它在本地与 CI 跑得通，后端分单元、契约、表驱动、Spring 上下文、真依赖容器，前端分 jsdom、Browser Mode、E2E；组织、命名、断言、种子数据与 Mock 范式归 guides/testing.md。
---

# 测试

> 入口：JUnit 5 与 Mockito　`@TableTest`　`AppTestBase`　Testcontainers　Vitest 与 Playwright
> 定位：按「测什么」选档，档选错则测不到或恒通过。不用它：组织、命名、断言、种子数据、Mock 范式 → [testing.md](../../guides/testing.md)

## 子技能

- **[junit](references/junit.md)** — 用例骨架：包镜像、类名、`@Nested`、契约、`@Tag`、运行命令
  用：写任何后端测试、判用例落点；不用：替身 → mockito，多组输入 → tabletest
- **[mockito](references/mockito.md)** — `@Mock` 装配、`ArgumentCaptor` 取证、`verify` 与 `inOrder`
  用：不起容器的替身与协作取证；不用：上下文内 bean 替换 → spring
- **[tabletest](references/tabletest.md)** — `@TableTest` 表结构、单元格语法、`expectXxx` 列、可加行清单
  用：同规则多组等价输入且列同构；不用：列混类型或有状态转移 → 经典方法
- **[spring](references/spring.md)** — `AppTestBase` 预桩、`MockMvc` 端点准入、`MockRestServiceServer` 客户端、`IResponseAssert`
  用：事务、过滤链、参数绑定、端点准入、声明式客户端；不用：连真库 → containers
- **[containers](references/containers.md)** — Dao 真库与全栈真库、etcd 状态机、Valkey、Harness、`SeedData`
  用：jOOQ 语义、软删、约束、派生列、CAS 与 watch、Redis 写入与 TTL；不用：只验端点准入 → spring
- **[frontend](references/frontend.md)** — jsdom、Browser Mode、E2E 的配置与命令、组件底座、几何宿主、拦截前缀
  用：写 `*.test.ts`、`*.browser.test.ts`、`*.e2e.ts`；不用：组件规范 → [naiveui](../frontend/naiveui/SKILL.md)

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:--|:--|
| ① | 全栈真库用例只放 `libci-console` 并标 `@Tag("integration")` | 漏标签被默认 `test` 扫到，全栈档混进快速档 |
| ② | `@SpringBootTest` 只经 `libci-console` 的 `AppTestBase` 使用 | 其他模块无 `@SpringBootConfiguration`，上下文起不来；无测试依赖的模块编译即报找不到注解 |
| ③ | Browser Mode 的 `css` 必须为 `true` | 几何断言量到内容高度，恒通过 |
| ④ | 断言 flex 链自建宿主并 `host.appendChild(wrapper.element)`，不用 `attachTo` | 宿主退化为 flex 父级的父级 |
| ⑤ | E2E 拦截只圈 `/api/v1/` 前缀 | dev server 模块请求被拦，页面白屏 |

## 决策

| 你的情况 | 用哪个 | 该新建抽象还是就地写 |
|:--|:--|:--|
| 只验算法与分支 | 单元档，普通 JUnit 类 | 就地，不建基类 |
| 验 JSON 契约、多态回读、`of()` 默认值 | 纯 JUnit 契约用例，先看有无 `*SerializationTest` | 就地加行；无同类才新建类 |
| 同规则多组等价输入 | `@TableTest`，先看有无表可加行 | 就地加行；列混类型或有状态转移时不要新建表 |
| 验 jOOQ 语义、软删、SQL | Dao 真库档 `@RealPostgresTest` | 就地，用例跟随所在模块 |
| 验 CAS 状态机、watch 推进 | etcd 状态机档，`EtcdClusterExtension` 加 Harness | 就地，装配提 Harness |
| 验 Redis 写入、计数、字段级 TTL | Valkey 档 `@RealValkeyTest`，参数注入 `StringRedisTemplate` | 就地，隔离由扩展 `flushDb` |
| 验安全与事务、上下文整链路 | `AppTestBase` 系（外部依赖已 Mock），不标 `@Tag("integration")`；只有全栈真库用例才标 | 就地，放 `src/test/java` 同包 |
| 同一断言链重复、失败信息要领域上下文 | 自定义 AssertJ，先看 `IResponseAssert` | 同时成立才新建；一次性判断就地写 |
| 前端纯逻辑、契约、结构 | `src/**/*.test.ts`，jsdom | 就地，不建浏览器档 |
| 前端量几何或装配后行为 | `src/**/*.browser.test.ts` 或 `e2e/*.e2e.ts` | 就地，形态照真实文件 |

## 坑

| 反例 | 错在哪 / 你会看到 | 正确做法 |
|:--|:--|:--|
| 符号不存在 / 类型不匹配：已移除注解当可用符号，注解标在不适配目标 | `cannot find symbol`，编译期即断 | 编译核对符号与目标类型，再写用例 |
| 语义反选：断言写成恒真条件，把「应有」写成「可有可无」 | 编译通过、测试恒通过，缺陷漏网 | 断言取反须失败，再定稿 |
| 越权：只断「能查到」，不断数据归属 | 无报错，查到他人数据也算通过 | 断言补归属字段，用他人主体复测 |
| 静默失效：桩在 `@BeforeEach` 造但被测分支没走到 | 编译通过、无异常，覆盖率是假的 | 开 strict stubs 加 `verify` 证分支 |
| 职责错位：把筛选参数当普通查询字段就地处理 | 无报错，绕过白名单或参数异常 | 走边界用例，断言过滤生效 |

## 自己验

- `./gradlew test`：默认档，含 Dao 真库、Valkey 与 etcd 用例，需 Docker；全栈真库标 `@Tag("integration")` 不在内，另跑 `./gradlew :libci-console:integrationTest`
- `cd libci-console-ui && ./scripts/verify.sh`：按脚本内 `PHASES` 顺序跑完全部门禁阶段，失败即停；`test:browser` 与 `test:e2e` 属可选阶段，需点名
- `.libci/devkit coverage check`：低于 `.libci/devkit-cli/coverage-baseline.json` 即失败，定位用 `coverage analyze`
