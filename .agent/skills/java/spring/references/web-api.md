---
name: Web API 端点
description: 写或改 Spring MVC 端点时读：控制器形态、准入与鉴权位置、分页筛选契约、SSE/文件流/图片输出。
---

# Web API 端点

## WHAT

`@JsonApiMapping`：`org.febit.libci.platform.common.web` 下的组合注解，等价于 `@Validated` / `@Controller` / `@ResponseBody` / `@RequestMapping`，默认 `produces = application/json`。
`IBasicApi`：`org.febit.lang.protocol.IBasicApi`，提供 `ok(...)` 构造 `IResponse<T>` 信封。
`Pagination` / `Page`：`org.febit.lang.protocol` 下的分页入参与结果。
配套：`@Tag` 供 OpenAPI 分组，`@Permissions.*` 端点级准入，`*Authing` 资源级鉴权。

## WHEN

- 适合：在 console、runner-coordinator 新增 `*Api` 或端点
- 适合：需要统一信封、分页筛选、SSE、文件流、二进制图片
- 不适合：在 `libci-integration` 装配模块加端点，该模块只做装配
- 不适合：权限码与资源级鉴权 → [permissions](../../../domain/permissions/SKILL.md)、[authing.md](../../../domain/permissions/references/authing.md)
- 不适合：响应信封与错误码 → [febit](../../febit/SKILL.md)、[response-and-errors.md](../../febit/references/response-and-errors.md)

## HOW

1. 类：`@Tag(name = "...")` / `@JsonApiMapping("/api/v1/...")` / `@lombok.RequiredArgsConstructor` / `implements IBasicApi`
2. 依赖：构造器注入 `AppAuth` / `*Authing` / `*Repo` / `*Biz` / `*Service` / `*Assembler`
3. 准入：方法标 `@Permissions.BasicUser` / `Admin` / `Maintenance` / `Runner` / `RunnerJob` / `Internal` / `GitWebhook`；匿名端点标 `@AnonymousApi`
4. 资源级鉴权：方法体首行 `authing.<资源>().ensure(<Access>, id)`
5. 返回：`ok(...)` 包装 `IResponse<T>`，不返回裸对象
6. 路径：集合根 `@PostMapping("")`；子资源动作用 `@PostMapping("/{id}/action")`
7. 搜索：`POST /search`，`Pagination` 不加注解，Filter 加 `@RequestBody @Valid`，作用域字段由后端回填；前端对应 `SEARCH(...)` 工厂，见 [api-dsl.md](../../../frontend/vue/references/api-dsl.md)
8. 固定条数：`Pagination.builder(1, limit).desc(TJob.Columns.ID).build()` 取 `getRows()`，不走分页
9. 输出：按协议选类注解与返回类型，细节见「输出形态」表；非 JSON 不套信封
10. 分组：每个 `*Api` 都标 `@Tag`，非 JSON 类同样要标，缺标即落入 OpenAPI 未分组

### 示例

搜索端点，来源 `libci-console/src/main/java/org/febit/libci/platform/console/api/PipelineApi.java`（节选）：

```java
@Permissions.BasicUser
@Operation(description = "Searches pipeline.")
@PostMapping("/search")
public IResponse<Page<PipelineVO>> search(
        Pagination page,
        @RequestBody @Valid PipelineFilter form
) {
    form.setAccessBy(auth.sid());
    return ok(repo.search(page, form));
}
```

资源级鉴权，同文件：

```java
authing.pipeline().ensure(PipelineAccess.MANAGE, id);
return commands.rerun(id);
```

## 参考

### 输出形态

| 类型 | 类注解 | 返回 | 约束 |
|:--|:--|:--|:--|
| JSON | `@JsonApiMapping` | `IResponse<T>` | 统一信封，前端只认信封 |
| SSE | `@RestController` | `SseEmitter` | `produces = TEXT_EVENT_STREAM_VALUE`，构造时设超时 |
| 文件流 | `@Controller` 加 `@ResponseBody` | `void` | 自设 `Content-Type` / `Content-Disposition` 后写 `HttpServletResponse` |
| 二进制图片 | `@Controller` 加 `@ResponseBody` | `ResponseEntity<byte[]>` | 自设 `Content-Type` / 缓存头，可返 404 |

### 参数绑定

| 场景 | 写法 |
|:--|:--|
| 路径变量 | `@PathVariable Long id`，`UUID` 可直接用，类型即转换契约 |
| 请求体 | `@RequestBody @Valid XxxForm form` |
| 查询参数有默认值 | `@RequestParam(defaultValue = "1") long after`，不必写 `required = false` |
| 可选查询参数 | `@Nullable @RequestParam(required = false)`，标 `@Nullable` |
| 分页 | `Pagination page`，不加注解 |
| 当前身份 | `AppAuth` 经构造器注入 |

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `[符号不存在]` 在端点上写 `@Permissions.BasicUsers` | 该嵌套注解不存在，编译失败 | 用 `@Permissions.BasicUser` | 看注解名拼写 |
| `[符号不存在]` 端点注入 DAO 类型 | 该层无对应 bean，启动报无候选 bean | 只注入 Repo / Biz / Service，边界见 [arch.md](../../../../libci-spec/arch.md) | `grep -n "Dao" libci-console/src/main/java/org/febit/libci/platform/console/api/PipelineApi.java` |
| `[类型不匹配]` JSON 端点返回裸 `Page<VO>` | 声明为 `IResponse` 时编译失败 | `ok(result)` 包成 `IResponse<Page<VO>>` | 看返回类型是否带 `IResponse` |
| `[类型不匹配]` 非 JSON 端点返回 `IResponse<SseEmitter>` | SSE 客户端解析不到事件流 | 返回 `SseEmitter` | 看 SSE 端点返回类型 |
| `[语义反选]` `@RequestBody` 缺 `@Valid` | 字段约束全部不触发，非法入参入库 | 补 `@Valid` | `grep -n "@RequestBody" libci-console/src/main/java/org/febit/libci/platform/console/api/PipelineApi.java` 看是否带 `@Valid` |
| `[语义反选]` 集合根写 `@PostMapping("/")` | 实际路径带尾斜杠，无尾斜杠请求返回 404 | 写 `@PostMapping("")` | `grep -rn 'PostMapping("/")' libci-console/src/main/java/org/febit/libci/platform/console/api` |
| `[越权]` 端点漏 `@Permissions.*` | 请求被默认拒绝，或匿名路径被意外放行 | 补权限注解；匿名端点标 `@AnonymousApi` | `grep -cE "@(Get\|Post\|Put\|Delete\|Patch)Mapping" libci-console/src/main/java/org/febit/libci/platform/console/api/PipelineApi.java` 与 `grep -c "@Permissions" libci-console/src/main/java/org/febit/libci/platform/console/api/PipelineApi.java` 比对 |
| `[越权]` 作用域字段由前端传入而非后端回填 | 前端可指定他人项目，越权查询 | `form.setAccessBy(auth.sid())` | `grep -n "setAccessBy" libci-console/src/main/java/org/febit/libci/platform/console/api/PipelineApi.java` |
| `[静默失效]` 可选查询参数漏 `@Nullable` | 破坏 `@NullMarked` 契约，调用方按非空处理 | 同时标 `@Nullable` 与 `required = false` | 参数签名里搜 `required = false` |
| `[静默失效]` 搜索端点用 `GET` 传条件 | 条件走 query 被忽略，筛选静默失效 | `POST /search`，Filter 走 `@RequestBody` | `grep -rn 'Mapping("/search")' libci-console/src/main/java/org/febit/libci/platform/console/api` 看是否为 POST |
| `[职责错位]` 端点内自行编排跨聚合流程 | 事务与鉴权散落，绕开 `biz` / `service` | 下沉 `biz/` / `service/`，端点方法体只留鉴权与取数 | 看端点方法体是否只有鉴权与取数 |
| `[职责错位]` 大文件下载返回 `byte[]` | 全量读进堆内存，大文件 OOM | 写 `HttpServletResponse` 流式输出 | 看下载端点的返回类型 |
