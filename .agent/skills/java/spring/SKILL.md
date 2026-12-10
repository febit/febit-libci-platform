---
name: Spring Boot 用法约定
description: 写 Spring Boot 的装配、配置、端点与校验时读。职责是让装配错在启动期暴露、端点输出协议不串味、校验规则前后端同口径；权限码与响应信封不在本 skill。
---

# Spring Boot 用法约定

> 入口：`@Configuration` / `@Bean` / `@ConfigurationProperties` / `@JsonApiMapping` / `jakarta.validation.constraints`
> 定位：配置错在启动时失败、端点协议不串味、校验规则前后端同口径
> 不用它：响应信封与错误码 → [febit](../febit/SKILL.md)；端点权限码与运行时鉴权 → [permissions](../../domain/permissions/SKILL.md)

## 子技能

责任域四分：装配、配置、端点、校验。按「何时进」命中，不按目录读。

- **[assembly](references/assembly.md)** — `@Configuration` / `@Bean` / `@Qualifier` / 条件装配 / `@Order` / 资源销毁。
  进：第三方类型要进容器、注册框架扩展点、同类型多实例、本地替身。
  不进：本仓自有类 → `@Component` 构造注入，可配置项 → props。
  去哪看：`references/assembly.md`，装配注解表在文末「参考」。
- **[props](references/props.md)** — `@ConfigurationProperties` record 的绑定、默认值、嵌套校验与启动不变量。
  进：新增可配置项、调超时 / 批大小 / 并发 / 重试、加跨字段约束。
  不进：只改 yaml 值，配置项无 `@Value` 例外。
  去哪看：`references/props.md`，注解全集见文末「参考」。
- **[web-api](references/web-api.md)** — `@JsonApiMapping` / `IBasicApi` 的控制器与端点形态、分页筛选契约、SSE / 文件流 / 图片。
  进：新增 `*Api`、加端点、改输出协议。
  不进：权限语义 → permissions，响应体与错误码 → febit。
  去哪看：`references/web-api.md`，输出形态与参数绑定表在文末「参考」。
- **[validation](references/validation.md)** — `jakarta` 标准约束、`@Slug` / `@Name` / `@NamespaceName` / `@GitCommitSha`、前端镜像。
  进：给 Form 加约束、新增自定义约束、改字符集或长度上限。
  不进：运行期非空 → `@lombok.NonNull`。
  去哪看：`references/validation.md`，约束全集与前后端同口径表在文末「参考」；唯一权威见 [validation](../../../guides/validation.md)。

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:--|:--|
| ① | `AppAuth` / `*Authing` / `*Repo` 只经构造器注入 | 方法参数按 ModelAttribute 绑定，拿到无身份实例或直接失败 |
| ② | 配置类有约束时标 `@Validated`，跨字段约束写在 compact 构造器 | 配置错了也能启动，运行期才超时或空指针 |
| ③ | 非 JSON 输出不用 `@JsonApiMapping`，不返回 `IResponse` | 前端 `unwrap` 解析失败，SSE 直接断流 |
| ④ | 搜索端点用 `POST /search`，`Pagination` 不加注解 | 条件走 query 被忽略，或加 `@RequestBody` 后 400 |

## 决策

| 你的情况 | 用哪个 | 该新建抽象还是就地写 |
|:--|:--|:--|
| 第三方类型要进容器 | 模块 `config/` 下 `@Configuration(proxyBeanMethods = false)` 加 `@Bean` | 就地；同类型多实例才用 `@Bean(name = ...)` 具名 |
| 模块新增配置项 | `record` 标 `@Validated`，组件用包装类型加 `@NotNull`，默认值写 yml 基线 | 就地加进该模块已有 `*Props`，不新建配置类 |
| 跨字段关系 | compact 构造器比较后抛 `IllegalArgumentException` | 就地，不引自定义约束 |
| 新增 JSON 端点 | `@JsonApiMapping` 类实现 `IBasicApi` | 就地写进已有 `*Api` |
| SSE / 文件流 / 图片 | `@RestController` 或 `@Controller` 返回 `SseEmitter` / `void` / `ResponseEntity<byte[]>` | 就地，独立类如 `JobTraceSseApi` |
| 规则第二次出现且前端要镜像 | 自定义 `@Xxx` 约束加 `XxxValidator` | 抽约束；单处或纯长度就地 `@Size` |

## 自己验

- `./gradlew :libci-runner-coordinator:test --tests '*JobFetchPropsTest'`：跨字段不变量在构造期生效
- `grep -cE "@(Get|Post|Put|Delete|Patch)Mapping" libci-console/src/main/java/org/febit/libci/platform/console/api/PipelineApi.java` 与 `grep -c "@Permissions" libci-console/src/main/java/org/febit/libci/platform/console/api/PipelineApi.java` 比对：少一个即该端点匿名拒绝
- `grep -rn "@Value(" libci-integration-modules/runner-coordinator/src/main/java`：应无输出
