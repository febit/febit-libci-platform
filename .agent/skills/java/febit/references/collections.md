---
name: 集合与工具类用法
description: 做集合收集、转换、映射分组、etcd key 模板或空值兜底时读：Lists、Sets、Maps、MapCollectors、PatternFormatter、Defaults 的真实签名与选型。
---

# 集合与工具类用法

## WHAT

`org.febit.lang.util` 下的 `@UtilityClass`，方法全静态：

- `Lists` / `Sets`：从容器收集成 `List` / `Set`，或转换已有集合元素
- `Maps`：把元素集合建成 `Map`，或按键分组
- `MapCollectors`：上面几者的 `Collector` 底座，需要直接接 `Stream` 时才用
- `PatternFormatter<T>`：字面段与命名正则段拼成的模板，做 `String ↔ T` 双向转换
- `Defaults`：`nvl` / `collapse` 空值兜底

## WHEN

- 适合：把集合元素映射成新集合或按其字段建索引、分组
- 适合：etcd 等 KV 存储的 key 由结构化对象生成并反解，与 `KVCodec` 配套见 [etcd-state-access](../../../infra/etcd-state-access/SKILL.md)
- 适合：可选值缺省取默认，且默认值构造有开销
- 不适合：查询条件构造与 SQL 组装 → [jooq](../../jooq/SKILL.md)
- 不适合：collect 中途短路或聚合统计 → `Stream` 加 `MapCollectors`

## HOW

1. 收集：`Lists.collect(src)` 或 `collect(src, mapper)`；`src` 可为 `Iterator` / `Iterable` / `Enumeration` / 数组
2. 转换已有集合：`Lists.transfer(collection)` 或 `transfer(collection, mapper)`，复制成新 `List`
3. 建映射：`Maps.mapping(items, keyMapper)` 或 `mapping(items, keyMapper, valueMapper)`，键冲突后值覆盖前值
4. 一元素多 key：`Maps.mappingMultiKeys(items, mappers...)`，每个 mapper 铺一遍进同一张表
5. 分组：`Maps.grouping(items, keyMapper)` 得 `Map<K, List<T>>`，`groupingSet` 得 `Map<K, Set<V>>`；入参可换 `Stream`
6. key 模板：`PatternFormatter.builder()` 起，`text` 加字面段，`regex(name, pattern)` 加命名捕获段，段名等于目标类型组件名，最后 `build(Type.class)`
7. 空值兜底：`Defaults.nvl(x, fallback)` / `nvl(x, Supplier)` / `collapse(a, b, c...)`

### 示例

key 模板，来源 `libci-workflow-contract/src/main/java/org/febit/libci/platform/workflow/contract/store/Keys.java`（节选）：

```java
STAGES_IN_PIPELINE = PatternFormatter.builder()
        .text(Segments.RUNNING_STAGES)
        .regex("pipelineId", REGEX_NUMBER)
        .text(Segments.STAGE)
        .build(PipelineStub.class);

STAGE = PatternFormatter.builder()
        .text(Segments.RUNNING_STAGES)
        .regex("pipelineId", REGEX_NUMBER)
        .text(Segments.STAGE)
        .regex("stageIid", REGEX_NUMBER)
        .build(StageStub.class);
```

枚举按名建表，来源 `../../../../../libci-common/src/main/java/org/febit/libci/platform/common/domain`：

```java
public static final Set<ProjectSpaceRole> ADMIN_ROLES = Set.of(OWNER, MAINTAINER);
private static final Map<String, ProjectSpaceRole> MAPPING =
        Maps.mappingMultiKeys(values(), ProjectSpaceRole::name);
```

## 参考

### Lists / Sets

| 方法 | 入参 | 产出 |
|:--|:--|:--|
| `Lists.collect(src)` | `Iterator` / `Iterable` / `Enumeration` / 数组，可空 | `List<T>` |
| `Lists.collect(src, mapper)` | 同上外加映射函数 | `List<R>` |
| `Lists.ofArrayList()` / `ofArrayList(t...)` | — | `ArrayList<T>` |
| `Lists.transfer(collection)` | `Collection` 或数组 | `List<T>` |
| `Lists.transfer(collection, mapper)` | 同上 | `List<R>` |
| `Sets.collect(src[, mapper[, creator]])` | 同 `Lists.collect` | `Set<T>` |
| `Sets.transfer(collection[, mapper[, creator]])` | 同 `Lists.transfer` | `Set<T>` |
| `Sets.concurrent()` / `treeSet()` / `treeSet(comparator)` | — | 对应实现的 `Set` |

### Maps

| 方法 | 语义 |
|:--|:--|
| `compute(collection \| array, valueMapper)` | 元素即 key，值由 mapper 算 |
| `mapping(items, keyMapper)` | 元素即 value，键由 mapper 算 |
| `mapping(items, keyMapper, valueMapper)` | 键值都算 |
| `mappingMultiKeys(items, mappers...)` | 多组键铺进同一张表 |
| `grouping(items \| stream, keyMapper[, valueMapper])` | `Map<K, List<V>>` |
| `groupingSet(items \| stream, keyMapper[, valueMapper])` | `Map<K, Set<V>>` |
| `transfer(source, keyTransfer, valueTransfer)` | 键值同时转 |
| `transferValue(source, valueTransfer)` | 只转值 |
| `create(expectedSize)` / `newHashMap(expectedSize)` | 按预期容量预扩容的 `HashMap` |

`items` 收 `Collection` / 数组 / `Stream`，分组系列都收。

### MapCollectors

`overwriting(keyMapper[, valueMapper[, mapFactory]])`：键冲突后者胜。`grouping` / `groupingSet` 同参。`of(...)` 是最底层入口。
`Factories` 提供 `hashMapFactory` / `linkedHashMapFactory` / `treeMapFactory[(comparator)]` / `concurrentMapFactory` 作 `mapFactory`。

### PatternFormatter

| 成员 | 说明 |
|:--|:--|
| `builder()` | 起一个 `Builder`，段索引从 1 起 |
| `Builder.text(s)` | 字面段，不参与捕获 |
| `Builder.regex(pattern)` | 匿名捕获段，段名按索引生成 |
| `Builder.regex(name, pattern)` | 命名捕获段，`name` 对应目标对象属性名 |
| `Builder.build()` | 产出 `PatternFormatter<Map<String, Object>>` |
| `Builder.build(Type.class)` | 产出 `PatternFormatter<Type>` |
| `format(bean \| map)` | 对象 → 字符串，bean 先经 `JacksonUtils.toNamedMap` |
| `parse(text)` | 字符串 → 对象，不匹配返回 `null` |
| `parseRaw(text)` | 字符串 → `Map<String, String>`，不匹配返回 `null` |
| `matches(text)` | 只判是否匹配 |

### Defaults

`nvl(obj, ifNull)` 与 `nvl(obj, Supplier)` 判 `null`；`collapse(obj, defaults...)` 依次取第一个非 `null`，全空返回 `null`。
调用点统一从 `org.febit.lang.util.Defaults` 引入，避免同名类混淆。

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `[符号不存在]` 写 `Lists.toMap(...)` | 该类无 `toMap`，编译失败 | 建表用 `Maps.mapping` | 看方法所属工具类 |
| `[符号不存在]` 写 `Maps.mappingValues(...)` | 该方法不存在，报 `cannot find symbol` | 用 `mapping(items, keyMapper, valueMapper)` | 看 `Maps.` 后的方法名 |
| `[类型不匹配]` 把 `Maps.grouping` 结果强转为 `Map<K, V>` | 值是 `List` / `Set`，取用时 `ClassCastException` | 取 `List` 再遍历 | `grep -rn "grouping" -A3 libci-console/src/main/java` |
| `[类型不匹配]` `Lists.transfer` 传 `Iterator` | 只收 `Collection` 或数组，编译失败 | 改用 `Lists.collect` | 看实参声明类型 |
| `[语义反选]` 以为 `collapse` 会跳过空串 | 空串被当有效值返回，后续判空失效 | 入口先 `trim` 并判空，再 `collapse` | 看 `collapse` 入参来源 |
| `[语义反选]` 以为 `regex("id", ...)` 的段名可随意取 | 段名与目标组件名不一致时该字段恒 `null` | 段名写目标组件名 | 比对 `build(X.class)` 的组件名与 `.regex(` 首参 |
| `[越权]` 以请求体 `accountId` 作 `Maps.mapping` 的键建全局索引 | 跨账号命中他人条目，无报错 | 键取后端 `auth.sid()` | `grep -n "mapping" 建表处` 对照键来源 |
| `[越权]` 把含 token 的 bean 经 `toNamedMap` 写进公开 etcd key | 凭据被任何订阅者读到 | 写库前剔除敏感字段 | 看 `toNamedMap` 实参字段集 |
| `[静默失效]` 用 `Collectors.toMap` 建索引 | 键重复时抛 `IllegalStateException`，运行期才炸 | `Maps.mapping`，覆盖语义 | `grep -rn "Collectors.toMap" libci-console/src/main/java` |
| `[静默失效]` 同一 `Builder` 连续 `build()` 当独立模板用 | `build()` 不清空 `segments`，后建的含前面所有段 | 独立模板新起 builder；前缀链才复用 | 比较两次 `build()` 是否共享前缀 |
| `[静默失效]` `PatternFormatter.parse` 结果直接取用 | 不匹配返回 `null` 而非抛错 | 判空或先用 `matches` | 看 `parse(` 调用点是否有判空 |
| `[职责错位]` 用 `PatternFormatter` 拼 SQL `where` 条件 | 绕过查询白名单，参数拼接风险 | 查询条件走 [jooq](../../jooq/SKILL.md) | `grep -rn "format(" libci-console/src/main/java/org/febit/libci/platform/console/repository/dao` 看用途 |
