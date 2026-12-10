---
name: 配置属性
description: 写或改 Spring Boot 配置属性时读：record 绑定、默认值落点、嵌套校验、启动不变量与注册方式。
---

# 配置属性

## WHAT

`@ConfigurationProperties` record：`org.springframework.boot.context.properties.ConfigurationProperties` 按 prefix 把 yaml 绑到不可变 record。
组成：`@Validated` 触发绑定期校验，默认值写在 yml 基线，嵌套 record 表达分组，compact 构造器守跨字段不变量。
配套：`@ConfigurationPropertiesScan` 注册 bean，`jakarta.validation.constraints` 提供单字段约束。

## WHEN

- 适合：模块级可调项，如超时 / 批大小 / 并发 / 重试 / 间隔，要求配置错就启动失败
- 适合：需要默认值、分组、跨字段关系
- 不适合：零散值也进 `*Props`，`@Value` 被 ArchUnit 门禁 `no_value_annotation` 禁止
- 不适合：运行期要热更新 → 落数据库读模型，启动属性在容器启动后不再重绑

## HOW

1. 类注解：`@Validated` 标类，`@ConfigurationProperties(prefix = "app.biz.job-fetch")` 定前缀，实际值按模块取真实键
2. 类型：一律 `record`，构造绑定，不写 setter
3. 默认值：写 yml 基线，不落 Java。模块自有 props 随模块分发；指向其它服务的连接目标与凭据留消费方基线或环境变量；消费方 `spring.config.import` 按 common、模块、服务顺序列出，未 import 的模块默认值不生效
4. 组件类型：数值 / 布尔一律包装类型（`Integer` / `Long` / `Boolean` / `Double`），禁 primitive 兜底 `0` / `false`
5. 必填：每个组件标 `@NotNull`，可空语义才用 `@Nullable`；`Duration` / `String` 同样标 `@NotNull`
6. 单字段校验：`jakarta.validation.constraints`，如 `@Min(1)` / `@Positive` / `@NotBlank`
7. 嵌套分组：声明嵌套 `record`；外层组件加 `@Valid` 与 `@NotNull`
8. 跨字段不变量：compact 构造器比较，先判空，因为构造器早于校验执行；违反抛 `IllegalArgumentException`，消息带属性全名
9. 注册：新增模块在所属应用的 `@ConfigurationPropertiesScan` 里补 `config.Anchor`，漏挂由 `PlacementRulesTest` 抓

### 示例

配置 record，来源 `libci-integration-modules/runner-coordinator/src/main/java/org/febit/libci/platform/runner/coordinator/config/JobFetchProps.java`（节选）：

```java
@Validated
@ConfigurationProperties(prefix = "app.biz.job-fetch")
public record JobFetchProps(
        @NotNull Duration timeout,
        @NotNull Duration pollTimeout,
        @NotNull @Positive Integer candidateFetchLimit,
        @NotNull Duration cooldownBase,
        @NotNull Duration cooldownCap,
        @Valid @NotNull H2Props h2
) {
    public JobFetchProps {
        if (cooldownBase != null && cooldownCap != null
                && cooldownBase.compareTo(cooldownCap) > 0) {
            throw new IllegalArgumentException(
                    "app.biz.job-fetch.cooldown-base (" + cooldownBase
                            + ") must not exceed cooldown-cap (" + cooldownCap + ')');
        }
    }
}
```

对应 yml，来源 `libci-integration-modules/runner-coordinator/src/main/resources/libci-runner-coordinator.yml`（节选）：

```yaml
app.biz.job-fetch:
  timeout: 15s
  poll-timeout: 5s
  candidate-fetch-limit: 64
  cooldown-base: 2s
  cooldown-cap: 60s
  h2:
    url: jdbc:h2:mem:libci_scheduled_job;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE;QUERY_CACHE_SIZE=64
    username: sa
    password: ""
    max-connections: 8
```

## 参考

### 注解全集

| 注解 | 作用 | 何时使用 |
|:--|:--|:--|
| `@ConfigurationProperties` | 按 prefix 绑定 | 每个 `*Props` |
| `@Validated` | 绑定期触发 jakarta 校验 | 类上有任何约束时必须 |
| `@Valid` | 级联内层约束 | 嵌套 record 带约束时 |
| `@NestedConfigurationProperty` | 元数据标记嵌套，绑定不依赖它 | 可选；与 `@Valid` 同用 |
| `jakarta.validation.constraints.*` | 单字段约束 | 每个组件至少 `@NotNull`，有取值范围再加 `@Min` / `@Positive` |

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `[符号不存在]` 用 `@Value` 读配置 | `no_value_annotation` 门禁失败，配置无法校验 | 收进 `*Props`，各应用各自扫描 Anchor | `grep -rn "@Value(" libci-integration-modules/runner-coordinator/src/main/java` 应无输出 |
| `[符号不存在]` 写 `@DefaultValue("1")` | 该类无此注解，编译失败 | 默认值写 yml 基线 | `grep -rn "@DefaultValue" libci-integration-modules/runner-coordinator/src/main/java` |
| `[类型不匹配]` 组件写 primitive `int` | 缺配置静默变 `0`，配置错也不报 | 改 `Integer` 加 `@NotNull` | `grep -rnE '^\s+(int\|long\|boolean\|double) ' --include='*Props.java' libci-integration-modules/runner-coordinator/src/main/java` |
| `[类型不匹配]` `Duration` 字段写 `@Min(1)` | `@Min` 不支持 `Duration`，校验器启动报错 | 用 `@NotNull`，范围放 compact 构造器 | 看 `@Min` 所在组件类型 |
| `[语义反选]` compact 构造器直接比较可能为空的组件 | 构造早于校验，缺键时抛 NPE 而非绑定错误 | 判空后再比较 | 看 compact 构造器首行 |
| `[语义反选]` `cooldownBase` 大于 `cooldownCap` 时取较小值兜底 | 配置错被静默纠正，真实意图丢失 | 抛 `IllegalArgumentException`，消息带属性全名 | `./gradlew :libci-runner-coordinator:test --tests '*JobFetchPropsTest'` |
| `[越权]` 连接凭据写进模块自有 yml 并随模块分发 | 凭据被所有消费方读取 | 留消费方基线或环境变量，不下沉模块 | 看模块 yml 是否含 `password` 实际值 |
| `[越权]` 进程内 H2 注册成 `@Primary DataSource` | 覆盖 PostgreSQL 主库，读写串库 | 独立 bean 加 `@Qualifier` | `grep -rn "@Primary" --include='*.java' libci-integration-modules/runner-coordinator/src/main/java` 看是否落在 `DataSource` bean 上 |
| `[静默失效]` 组件漏 `@NotNull` | 缺配置绑成 `null`，运行期 NPE 偏离启动点 | 每个组件标 `@NotNull` | `grep -c "@NotNull" libci-integration-modules/runner-coordinator/src/main/java/org/febit/libci/platform/runner/coordinator/config/JobFetchProps.java` 与组件数比对 |
| `[静默失效]` 嵌套 record 有 `@Positive`，外层组件没 `@Valid` | 内层约束不级联，非法值静默通过 | 外层组件加 `@Valid` | 看外层组件注解里是否含 `@Valid` |
| `[职责错位]` 配置类写成可变类带 setter | 启动后仍可被改写，失去不可变 | 改 `record` | 看 `*Props` 声明 |
| `[职责错位]` 整体打印 `*Props` | record 的 `toString` 带出全部组件值，含密码 | 不整体打印，或重写 `toString` 排除敏感项 | `grep -rn "log\..*props" libci-integration-modules/runner-coordinator/src/main/java` |
