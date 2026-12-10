---
name: 查询表单（SearchForm）
description: 用 SearchForm 声明筛选条件、限定前端可排序字段、追加运行期条件，完成单表列表查询。
---

# SearchForm

## WHAT

接口 `org.febit.common.jooq.SearchForm`：由 Filter 类实现。
方法：`toConditions(dsl)` 先收集字段注解条件、再追加 `apply`；`apply(dsl, consumer)` 是运行期条件的扩展口。
注解：14 个条件注解加 `@OrderMappingBy` / `@CriterionMapping`，全在 `org.febit.common.jooq.annotation` 包，是顶层注解不是嵌套类。仓内 Filter 统一写 `import org.febit.common.jooq.annotation.*;`。
特性：字段注解转成 `Condition`，排序只认白名单，`Pagination` 独立入参。`@Hidden` 属 Swagger，不是筛选注解。

## WHEN

适合：

- 单表列表与检索：等值、多选、模糊、区间、软删
- 前端可排序，但只限白名单字段

不适合：

- JOIN、聚合、子查询 → `dsl()` 裸写，见 [query-advanced.md](query-advanced.md)
- 固定一两个条件、无排序 → `listBy(...)` / `findBy(...)`
- 运行期条件，如项目权限、可见范围 → 仍用 SearchForm，条件写进 `apply`
- 非 `libci-console` 模块 → 无该注解层

## HOW

1. Filter：`implements SearchForm`，字段标条件注解
2. 排序：`*OrderMapping` 字段标 `@CriterionMapping`，Filter 类上标 `@OrderMappingBy`
3. 调用：`dao.page(pagination, form)` / `dao.countBy(form)`；自定义 DAO 方法复用 `form.toConditions(dsl())`
4. 运行期条件：重写 `apply`。注解条件按字段声明序在前，`apply` 追加在后，全部 AND
5. 身份字段：标 `@Hidden` 不标条件注解，在 `apply` 里转成后端可见性条件

### 示例

筛选类，来源 `libci-console/src/main/java/org/febit/libci/platform/console/model/pipeline/PipelineFilter.java`（节选）：

```java
@lombok.Getter
@lombok.Setter
@OrderMappingBy(PipelineOrderMapping.class)
public class PipelineFilter implements SearchForm {

    @Nullable
    @Positive
    @Equals(TPipeline.Columns.PLAN_ID)
    private Long planId;

    @Nullable
    @In(TPipeline.Columns.GIT_REPO_ID)
    private List<Long> gitRepoIds;

    @Nullable
    @Hidden
    private Long accessBy;

    @Override
    public void apply(DSLContext dsl, Consumer<Condition> consumer) {
        if (accessBy == null) {
            return;
        }
        consumer.accept(Sql.hasProjectAccess(dsl, TPipeline.PIPELINE.PROJECT_ID, accessBy));
    }
}
```

排序映射，来源 `libci-console/src/main/java/org/febit/libci/platform/console/model/pipeline/PipelineOrderMapping.java`（节选）：

```java
@lombok.Getter
public class PipelineOrderMapping {

    @CriterionMapping(TPipeline.Columns.IID)
    private Integer iid;
    @CriterionMapping(TPipeline.Columns.CREATED_AT)
    private Instant createdAt;
    @CriterionMapping(TPipeline.Columns.STARTED_AT)
    private Instant startedAt;
}
```

## 参考

### 条件注解全集

`col` 取 `T<Table>.Columns.<FIELD>`。字段可叠加 `@Nullable` 与 jakarta 校验注解，如 `@Positive`。

| 注解 | 生成条件 | 生效条件 |
|:--|:--|:--|
| `@Equals(col)` | `col = ?` | 非 null、非空串 |
| `@In(col)` | `col IN (?...)` | 非 null、非空集合 |
| `@NotIn(col)` | `col NOT IN (?...)` | 非 null、非空集合 |
| `@Contains(col)` | `col LIKE %v%` | 非 null、非空串 |
| `@NotContains(col)` | `col NOT LIKE %v%` | 非 null、非空串 |
| `@StartsWith(col)` | `col LIKE v%` | 非 null、非空串 |
| `@EndsWith(col)` | `col LIKE %v` | 非 null、非空串 |
| `@Keyword({col...})` | 多列 `LIKE %v%` 取 OR，不拆词 | 非 null、非空串、至少一列 |
| `@GreaterThan(col)` | `col > ?` | 非 null |
| `@GreaterEquals(col)` | `col >= ?` | 非 null |
| `@LessThan(col)` | `col < ?` | 非 null |
| `@LessEquals(col)` | `col <= ?` | 非 null |
| `@IsNull(col)` | `true` 生成 `IS NULL`，`false` 生成 `IS NOT NULL` | Boolean 非 null |
| `@IsNotNull(col)` | `true` 生成 `IS NOT NULL`，`false` 生成 `IS NULL` | Boolean 非 null |

### 注解细节

- `ignoreCase`：`@Equals` / `@Contains` / `@NotContains` / `@StartsWith` / `@EndsWith` / `@Keyword` 可开；标在非文本字段抛 `IllegalArgumentException: ignoreCase is only supported for text fields: <field>`
- `@Equals` 开 `ignoreCase` 后走 `toString()`，只适合字符串列
- `@In` / `@NotIn`：字段类型须 `Collection` 或对象数组，否则抛 `UnsupportedOperationException: Unsupported type for 'In', only collections and object arrays are accepted: <field>`
- 空值：`CriterionMapping.ignoreEmpty` 默认 true，空串 / 空集合 / 空数组一律跳过；语法糖不暴露关闭开关
- `@Keyword` 空列：字段跳过，仅留 WARN `Skip search Keyword field: {}, since 'values' & 'names' are empty.`
- `@CriterionMapping.value` 覆盖列名；`table` 指定表别名；`names` / `values` 提供多列

### 排序

- 声明：Filter 类上 `@OrderMappingBy(Mapping.class)`，Mapping 字段上 `@CriterionMapping(T<Table>.Columns.X)`
- 请求：`Pagination.sorts` 为 `Sort{property, direction}`，`property` 取 Mapping **字段名**而非列名，`direction` 缺省 `asc`
- 未命中或 Filter 未标 `@OrderMappingBy`：`SortUtils.resolve` 抛 `IllegalArgumentException: Not support sort by property: <name>`
- 自行调用：`SortUtils.resolve(pagination.getSorts(), form)` 得 `List<OrderField<?>>`

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `[符号不存在]` `class X extends SearchForm` | `no interface expected here` | `implements SearchForm` | `grep -rn "extends SearchForm" libci-console/src/main/java` 应为 0 |
| `[符号不存在]` 用 `@Column` 标排序字段 | 该注解不在 jOOQ 注解包，编译找不到 | 用 `@CriterionMapping` | `grep -rn "@Column(" libci-console/src/main/java/org/febit/libci/platform/console/model` 应为 0 |
| `[符号不存在]` 从 `org.febit.common.jooq.Equals` 导入条件注解 | 注解实际在 `annotation` 子包，编译报 `cannot find symbol` | `import org.febit.common.jooq.annotation.*;` | `grep -rnE '^import org\.febit\.common\.jooq\.(Equals\|In\|NotIn\|Contains\|Keyword\|GreaterThan\|LessThan\|IsNull\|IsNotNull\|OrderMappingBy\|CriterionMapping);' libci-console/src/main/java/org/febit/libci/platform/console/model` 应为 0，通配符导入不算 |
| `[类型不匹配]` `@In` 标在 `Long` 单值字段 | 抛 `UnsupportedOperationException: Unsupported type for 'In', only collections and object arrays are accepted` | 字段改 `List<Long>`；单值用 `@Equals` | `grep -n "@In\b" libci-console/src/main/java/org/febit/libci/platform/console/model/pipeline/PipelineFilter.java` 对照字段声明 |
| `[类型不匹配]` 非文本字段开 `ignoreCase = true` | 抛 `IllegalArgumentException: ignoreCase is only supported for text fields` | 去掉该参数 | 看 `@Equals(ignoreCase = true)` 所在字段类型 |
| `[语义反选]` `@IsNotNull` 当「恒查非空列」 | 传 `false` 生成 `IS NULL` | 按语义选 `@IsNull` 或 `@IsNotNull` | 看字段默认值是否 `Boolean.FALSE` |
| `[语义反选]` 多字段各标 `@Contains` 求「任一词命中」 | 字段间 AND，每列都要命中 | `@Keyword({colA, colB})`，多列取 OR | `grep -c "@Contains" libci-console/src/main/java/org/febit/libci/platform/console/model/pipeline/PipelineFilter.java` 大于 1 时核对语义 |
| `[语义反选]` `@Keyword` 只传一列或不传列 | 单列等价于 `@Contains`；不传列字段被跳过 | 单列用 `@Contains`；多列列全 | 看 `@Keyword(` 内列数；日志查 `Skip search Keyword field` |
| `[越权]` 前端传 `projectId` 当筛选字段 | 可查其他项目数据，无报错 | `@Hidden` 字段加 `apply` 内 `Sql.hasProjectAccess(...)` | `grep -n "accessBy" libci-console/src/main/java/org/febit/libci/platform/console/model/pipeline/PipelineFilter.java`，身份字段不得带条件注解 |
| `[越权]` 身份字段标 `@Equals` 由前端直接指定 | 身份可伪造，白名单形同虚设 | 身份由端点回填，只参与 `apply` | `grep -rn "setAccessBy" libci-console/src/main/java/org/febit/libci/platform/console/api` 看回填点 |
| `[静默失效]` `apply` 构造 condition 却没 `consumer.accept(...)` | 编译通过，条件静默丢失 | 每个分支都 accept | `grep -c "consumer.accept" libci-console/src/main/java/org/febit/libci/platform/console/model/pipeline/PipelineFilter.java` 与分支数比对 |
| `[静默失效]` 空集合以为照常生成 `IN` | `ignoreEmpty=true` 直接跳过，结果偏多 | 入口判空早返，或让调用方感知 | 看 `@In` 字段的上游是否可能为空集合 |
| `[静默失效]` `String` 字段不 `trim` | 纯空格参与 `LIKE '%  %'`，命中不到 | 入口 `trim`，空串再判 | `grep -rn "trim()" libci-console/src/main/java/org/febit/libci/platform/console/api` |
| `[职责错位]` `apply` 内自造查询，如 `dsl().selectFrom` | 绕过 Filter 条件与排序白名单 | 只往 consumer 追加条件 | `grep -n "dsl()\." libci-console/src/main/java/org/febit/libci/platform/console/model/pipeline/PipelineFilter.java` 应为 0 |
| `[职责错位]` Filter 放排序或分页字段 | 与 `Pagination` 职责重叠，排序绕过白名单 | 排序走 `pagination.sorts` | `grep -n "sorts" libci-console/src/main/java/org/febit/libci/platform/console/model/pipeline/PipelineFilter.java` 应为 0 |
| `[职责错位]` `sorts` 传列名 `created_at` | 抛 `Not support sort by property` | 传字段名 `createdAt` | 对照前端传参名与 Mapping 字段名 |
