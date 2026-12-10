---
name: febit-lang 核心类型
description: 需要枚举对外值契约、一次性返回多个值、包装受检异常或复用 API 响应便捷方法时读：Valued、IEnumNameValued、Tuple1..5、UncheckedException、IBasicApi 的真实签名。
---

# febit-lang 核心类型

## WHAT

接口 `org.febit.lang.Valued<T>`：`@FunctionalInterface`，单方法 `T getValue()`；静态 `mapping(V... items)` 与 `mapping(List<V> items)` 按 `getValue()` 建值到元素表。

接口 `org.febit.lang.IEnumNameValued`：`extends Valued<String>`；声明 `String name()`，默认 `getValue()` 返回 `name()`，即枚举名就是对外值。

记录 `org.febit.lang.Tuple1..Tuple5`：组件 `v1`..`v5` 的 `record`，`of(...)` 构造；`Tuple1` / `Tuple2` 另有 `ofNullable(...)`；实现 `Tuple` 与 `Comparable`，有 `clone()`。

异常 `org.febit.lang.UncheckedException`：`extends RuntimeException`，四个公开构造器覆盖无参、消息、原因、消息加原因。

接口 `org.febit.lang.protocol.IBasicApi`：API 实现的响应便捷方法；default `ok()` / `ok(data)` / `created()` / `accepted()`，分别对应 `IResponse.ok()` / `IResponse.ok(data)` / `ok(201, null)` / `ok(202, null)`。

## WHEN

- 适合：枚举对外暴露稳定字符串值，且希望 Jackson 序列化零配置
- 适合：一次返回两个相关值，调用点就近消费，不为它新建 DTO
- 适合：确实无法处理受检异常，又不愿污染方法签名
- 不适合：枚举反序列化 `of(...)` 与前端字典 → [enum-dictionary](../../../domain/enum-dictionary/SKILL.md)
- 不适合：错误码、响应信封与断言 → [response-and-errors](response-and-errors.md)

## HOW

1. 枚举给值：`implements IEnumNameValued`，`getValue()` 即 `name()`；对外值不同才覆写
2. 建值表：`Valued.mapping(values())` 或 `Maps.mappingMultiKeys(values(), X::getValue)`
3. 多返回值：`Tuple2.of(a, b)`，取 `t.v1()` / `t.v2()`，不写 `get1()` 或 `_1`
4. 包装受检异常：`catch` 后 `throw new UncheckedException(e)`，原异常留作 `cause`
5. 端点内返回：实现 `IBasicApi` 后直接 `return ok(data)`，省掉 `IResponse.ok(...)` 前缀

### 示例

枚举赋权与反查表，来源 `../../../../../libci-common/src/main/java/org/febit/libci/platform/common/domain`：

```java
@lombok.Getter
@lombok.RequiredArgsConstructor
public enum Visibility implements IEnumNameValued {

    PRIVATE,
    INTERNAL,
    PUBLIC;

    private static final Map<String, Visibility> MAPPING =
            Maps.mappingMultiKeys(values(),
                    Visibility::name,
                    v -> v.name().toLowerCase()
            );

    @Nullable
    @JsonCreator
    public static Visibility of(String value) {
        return MAPPING.get(value);
    }
}
```

二元组就近消费，来源 `libci-workflow/src/main/java/org/febit/libci/platform/workflow/repository/JobRepo.java`：

```java
@Transactional(rollbackFor = Exception.class)
public List<Tuple2<JobPlanPO, JobPO>> create(PipelinePO pipe, List<JobPlanPO> plans) {
    var pos = new ArrayList<JobPO>(plans.size());
    var tuples = new ArrayList<Tuple2<JobPlanPO, JobPO>>(plans.size());
    for (var plan : plans) {
        var po = construct(pipe, plan);
        pos.add(po);
        tuples.add(Tuple2.of(plan, po));
    }
    dao.insert(pos);
    return tuples;
}
```

端点便捷方法，来源 `libci-console/src/main/java/org/febit/libci/platform/console/api/PipelineApi.java`：

```java
form.setAccessBy(auth.sid());
return ok(repo.search(page, form));
```

## 参考

### 类型清单

| 类型 | 关键成员 | 用途 |
|:--|:--|:--|
| `Valued<T>` | `getValue()`、静态 `mapping` | 值到元素的反查表 |
| `IEnumNameValued` | `name()`、默认 `getValue()` | 枚举名即对外值 |
| `Tuple1..5` | `of(...)`、`v1()`..`v5()` | 临时多返回值 |
| `UncheckedException` | 四个公开构造器 | 受检异常转运行时 |
| `IBasicApi` | `ok` / `created` / `accepted` | 端点响应快捷方法 |

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `[符号不存在]` 写 `role.value()` | `Valued` 只有 `getValue()`，报 `cannot find symbol` | 改 `getValue()` | `grep -rn "\.value()" libci-common/src/main/java/org/febit/libci/platform/common/domain/` |
| `[符号不存在]` 写 `pair.get1()` 或 `pair._1` | `Tuple2` 是 record，无这些方法 | 改 `v1()` / `v2()` | 看调用点访问器名 |
| `[类型不匹配]` `Valued.mapping` 用于 `Valued<Integer>` 但键传 `String` | 建表键类型不符，查表恒 `null` | 键值与 `getValue()` 返回类型一致 | 看 `mapping` 入参元素的 `getValue()` 声明类型 |
| `[类型不匹配]` `IBasicApi.ok(data)` 返回处声明为 `Page` | 实际返回 `IResponse<T>`，编译失败 | 返回类型写 `IResponse<Page<VO>>` | 看方法返回类型是否带 `IResponse` |
| `[语义反选]` `implements Valued<String>` 后期望 JSON 输出该值 | Jackson 按字段序列化，不走 `getValue` | 加 `@JsonValue`，或改用 `IEnumNameValued` 并确认序列化策略 | 请求一次端点看 JSON 形态 |
| `[语义反选]` `UncheckedException` 包住可恢复失败 | 调用方失去分支依据，只能整体失败 | 可恢复就返回 `IResponse` 失败态 | 看 `catch` 块内是否本可返回失败 |
| `[越权]` 用 `Valued.mapping(values())` 建出的角色表直接按请求体角色名赋权 | 前端可传 `OWNER` 提权，无报错 | 角色从 `auth` 与 `*Authing` 取，表只用于展示与校验 | `grep -rn "ProjectRole.of\|ProjectSpaceRole.of" libci-console/src/main/java/org/febit/libci/platform/console/api` |
| `[越权]` 把 `Tuple2` 里的身份组件透传给前端 | 内部 sid 暴露，可被复用伪造请求 | 出站前映射成 VO，只保留展示字段 | 看 `v1()` / `v2()` 是否进入响应对象 |
| `[静默失效]` 普通类也 `implements IBasicApi` | 便捷方法散落非端点类，响应来源难追 | 只给端点类用：`@JsonApiMapping` 的 `*Api` 或 `IGitlabV4Api` 子接口 | 看实现类上是否有 `@JsonApiMapping` 或 `IGitlabV4Api` |
| `[静默失效]` `Tuple2` 跨多层传递 | 组件名无语义，下游把 `v1` 当别的字段读 | 超过两个方法边界就建记录 | 看该变量是否被 `return` 出所在类 |
| `[职责错位]` 用 `UncheckedException` 替代参数校验 | 非法入参变成 500，前端无法按 code 处理 | 入参走 Bean Validation，业务失败走 `*Errors` | `grep -rn "new UncheckedException" libci-console/src/main/java` |
| `[职责错位]` 在枚举里手写 `of(...)` 做权限判定 | 字典类承担鉴权，规则散落 | 判定归 `*Authing`，枚举只管值与反查 | 看枚举 `of(...)` 方法体是否出现 `Access` |
