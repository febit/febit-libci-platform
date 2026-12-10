---
name: 配置类与 Bean 装配
description: 把第三方类型暴露成 bean、注册框架扩展点或加条件装配时读：配置类位置与注解、具名 bean 与注入配对、生命周期收口、条件与顺序。
---

# 配置类与 Bean 装配

## WHAT

注解 `org.springframework.context.annotation.Configuration`：把一个类声明成 bean 定义源，类里标 `@Bean` 的方法各产出一个 bean。
组成：`proxyBeanMethods = false` 关掉 CGLIB 代理；`@Bean(name = ...)` 具名；`@Bean(destroyMethod = ...)` 收口销毁；`@Qualifier` 按名注入；`@ConditionalOnClass` 与 `@ConditionalOnWebApplication` 按运行环境开关；`@Profile` 按本地替身开关；`@Order` 定同类型集合内的顺序。
配套：`org.febit.boot.util.Priority` 提供 `HIGH` / `NORMAL` / `LOW` / `LOWER` 常量，`org.febit.libci.platform.boot.util.LibciBeanNaming` 在启动类定 bean 名规则。

## WHEN

- 适合：第三方类型要进容器，如 `Client`、`JwtCodec`、`Declarables`
- 适合：注册框架扩展点，如 `JsonMapperBuilderCustomizer`、`DefaultConfigurationCustomizer`、`ResponseBodyAdvice`
- 适合：同一类型要多个具名实例，如多套 Rabbit 拓扑
- 不适合：本仓自有类 → 直接 `@Component` 加构造注入
- 不适合：可配置项绑定与校验 → [props](props.md)

## HOW

1. 位置：放模块 `config/` 包，命名 `<用途>Config`
2. 注解：`@Configuration(proxyBeanMethods = false)`；配置类自身要注入依赖时配 `@lombok.RequiredArgsConstructor` 与 `final` 字段
3. 具名：多实例场景用 `@Bean(name = X)`，把 `X` 定义在同一配置类的 `public static final` 常量里，注入侧写 `@Qualifier(X)`
4. 生命周期：持有连接、线程池、客户端的 bean 标 `@Bean(destroyMethod = "close")`
5. 条件：只表达「运行环境可能不具备该能力」，如 `@ConditionalOnClass(ResponseBodyAdvice.class)`；业务开关走配置属性
6. 扩展点：实现框架的 `XxxCustomizer` / `ResponseBodyAdvice` / `BeanPostProcessor` 时直接标 `@Configuration`，框架按类型收集，不再包一层 `@Bean`
7. 顺序：多个实现共存时写 `@Order(Priority.HIGH)`，用常量不用数字
8. 本地替身：`@Profile("local")` 标在替身实现上，主实现不标

### 示例

第三方客户端与生命周期，来源 `libci-workflow/src/main/java/org/febit/libci/platform/workflow/config/EtcdConfig.java`（节选）：

```java
@Configuration(proxyBeanMethods = false)
@lombok.RequiredArgsConstructor
public class EtcdConfig {

  private final EtcdProps props;

  @Bean(destroyMethod = "close")
  public Client etcdClient() {
    var builder = Client.builder()
            .endpoints(props.endpoints())
            .connectTimeout(Duration.ofMillis(props.connectTimeoutMillis()))
            .keepaliveTimeout(Duration.ofMillis(props.keepaliveTimeoutMillis()));
    return builder.build();
  }
}
```

具名 bean 与注入同源常量，来源 `libci-workflow/src/main/java/org/febit/libci/platform/workflow/config/rabbit/DelayConfig.java` 与同包 `DelayedJobRabbitConfig.java`（节选）：

```java
public static final String READY_EXCHANGE_NAME = "delayQueueReadyExchange";

@Bean(name = READY_EXCHANGE_NAME)
public TopicExchange readyExchange() {
  return new TopicExchange(props.readyExchange(), true, false);
}

@Bean
public Declarables delayedJobTopology(
    @Qualifier(DelayConfig.READY_EXCHANGE_NAME)
    TopicExchange readyExchange,
    LifecycleAdvanceProps props
) {
  var queue = QueueBuilder.durable(props.delayQueue().job()).build();
  var binding = BindingBuilder.bind(queue)
          .to(readyExchange)
          .with(LifecycleConst.RoutingKeys.DELAYED_JOB);
  return new Declarables(List.of(queue, binding));
}
```

## 参考

### 装配注解

| 注解 | 作用 | 何时用 |
|:--|:--|:--|
| `@Configuration` | bean 定义源 | 每个 `*Config` |
| `proxyBeanMethods = false` | 关掉 CGLIB 代理，bean 方法互调不再是同一实例 | 默认写上，需要方法互调时去掉 |
| `@Bean` | 产出一个 bean，方法名即 bean 名 | 第三方类型与扩展点 |
| `@Bean(name = ...)` | 显式 bean 名 | 同类型多实例 |
| `@Bean(destroyMethod = ...)` | 容器关闭时回调 | 持有外部资源 |
| `@Qualifier` | 按名或限定符注入 | 与 `@Bean(name = ...)` 配对 |
| `@ConditionalOnClass` | 类路径有该类才装配 | 可选依赖 |
| `@ConditionalOnWebApplication` | 仅在 servlet web 应用装配 | 只对 Web 有意义的扩展点 |
| `@Profile` | 指定 profile 才装配 | 本地替身 |
| `@Order` | 同类型集合内排序 | 多实现 |

### 与组件注解的分工

| 场景 | 用 | 不用 |
|:--|:--|:--|
| 本仓自有类 | `@Component` / `@Service` / `@Repository` 加构造注入 | `@Bean` |
| 第三方类型 | `@Bean` | 手写包装类仅为让它进容器 |
| 框架扩展点 | 实现接口并标 `@Configuration` | `@Bean` 再包一层 |
| 可配置项 | `@ConfigurationProperties` record | `@Value` 逐字段 |

字段注入要带到构造器参数，靠 [`lombok.config` 的 `copyableAnnotations`](../../lombok/references/annotations.md#lombokconfig)。

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `[符号不存在]` 写 `@Bean(name = X)` 但 `X` 未定义 | 编译报 `cannot find symbol` | 常量定义在 `@Bean` 所在类 | `grep -rn "@Bean(name =" libci-workflow/src/main/java/org/febit/libci/platform/workflow/config` 对照常量声明 |
| `[符号不存在]` 用 `@ConditionalOnClass` 标本仓自有类 | 条件注解不适用该场景，装配行为不可预期 | 环境能力才用条件注解 | 看条件注解入参是否为本仓类 |
| `[类型不匹配]` 同类型多实例不写 `@Qualifier` | 启动报 `NoUniqueBeanDefinitionException` | 注入侧写同一常量 `@Qualifier(X)` | `grep -rn "@Qualifier(\"" libci-workflow/src/main/java` |
| `[类型不匹配]` 配置类字段用可变类型却无 setter | 绑定不到依赖，启动报无候选 bean | `final` 字段加 `@RequiredArgsConstructor` | 看配置类字段是否 final |
| `[语义反选]` `proxyBeanMethods = false` 的配置类里 `@Bean` 方法互调 | 不经代理，每次新建实例，两个注入点拿到不同对象 | 改为参数注入，或去掉 `proxyBeanMethods = false` | 配置类内搜同名方法自调用 |
| `[语义反选]` 用 `@ConditionalOnClass` 当业务开关 | 依赖恰好存在就永远装配，配置项形同虚设 | 业务开关进 `*Props` | 看条件注解入参是否为本仓自己的类 |
| `[越权]` `@Profile("local")` 标在主鉴权实现上 | 生产环境该能力整体缺失，鉴权被绕过 | 主实现不标，替身单独标 | `grep -rn "@Profile" libci-console/src/main/java/org/febit/libci/platform/console/auth` |
| `[越权]` 把 `*Authing` 写成 `@Bean` 供端点直接取 | 绕过构造器注入，鉴权实例来源不可追 | 本仓自有类用 `@Component` 加构造注入 | `grep -rn "@Bean" libci-console/src/main/java/org/febit/libci/platform/console/auth` |
| `[静默失效]` 资源型 bean 漏 `destroyMethod` | 容器关闭时连接不释放，进程退出挂住 | `@Bean(destroyMethod = "close")` | 看返回 `Client` / 线程池 / 流的 `@Bean` |
| `[静默失效]` 新增 SPI 实现标了 `@Component` 却没注册为扩展点 | 框架按类型收集不到，扩展静默失效 | 实现接口并标 `@Configuration` | 看实现类上的注解 |
| `[职责错位]` `@Order(1)` 写数字 | 与 `Priority` 常量体系脱节，插新实现时相对顺序漂移 | `@Order(Priority.HIGH)` | `grep -rn "@Order(" libci-console/src/main/java` 看是否出现数字 |
| `[职责错位]` 配置类里自己 `new` 依赖 | 配置绕过 `@Validated`，属性变更与校验都不生效 | 构造器注入 `*Props` | 看配置类是否出现 `new XxxProps(` |
