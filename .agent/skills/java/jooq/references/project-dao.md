---
name: Dao 基类与语义方法
description: Dao 该继承哪个基类、用哪个语义方法，以及审计形参与软删的写法。
---

# Dao 基类与语义方法

## WHAT

基类 `org.febit.common.jooq.BaseDao<TB, PO, R>`：提供 `T` 表常量、`dsl()`、`mapper()`、`conf()`、`pkType()`。
可继承点：`BaseQueryDao` 只读、`BaseReadWriteDao` 增改查，同在 `org.febit.libci.platform.common.jooq`；`BaseCrudDao` 含删除，在 commons，`AccountDao` 直接用。
能力按接口拆开：`IQueryDao` 查询、`IInsertDao` 插入、`IUpdateDao` 更新、`IDeleteDao` 删除，可单独实现任意组合。
语义方法：条件用 `Condition` 或 `SearchForm` 表达，直接返回 `PO` / `List<PO>` / 字段值 / 计数 / `Page`，省掉手写 `select` 与结果映射。

## WHEN

适合：

- 按主键 upsert、部分字段更新、软删
- 表列表分页检索，条件声明见 [search-form.md](search-form.md)

不适合：

- JOIN / 聚合 / 子查询 → [query-advanced.md](query-advanced.md)
- 跨表权限判定 → 先由 `Sql` 工具类算出 `Condition`，再喂给语义方法
- 进程内数据库或缓存 → 各自的客户端，不走这套基类

## HOW

1. 建类：`extends BaseReadWriteDao<Txxx, XxxPO, Long, XxxRecord>`，构造器 `super(conf)`；只读表用 `BaseQueryDao`
2. 查询：条件逐个传进 `findBy` / `listBy` / `findFieldBy` / `countBy` / `existsBy`
3. 写入：整行用 `insert(po)` / `update(po)`，部分字段用 `updateFieldBy(field, value, cond...)` 或 `dsl().update(T)` 加 null 守卫
4. 删除：软删写私有 `deleteBy(subject, conditions)`，不改接口；只有确实要物理删的表才 `implements IDeleteDao`
5. 审计：写方法末位形参接身份对象，`Instant.now()` 在 Dao 内取，不向调用方要时间戳

### 示例

只读一条，来源 `libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/CiVarNamespaceDao.java`：

```java
@Nullable
public CiVarNamespacePO findByProjectAndName(Long projectId, String name) {
    return findBy(
            T.PROJECT_ID.eq(projectId),
            T.NAME.eq(name),
            T.DELETED_AT.isNull()
    );
}
```

部分字段更新，同文件（节选）：

```java
public int updateBase(Long id, @Nullable String name, @Nullable String description, AuthSubject auth) {
    var now = Instant.now();
    var step = dsl().update(T)
            .set(T.UPDATED_AT, now);
    if (name != null) {
        step.set(T.NAME, name);
    }
    step.set(T.UPDATED_BY, auth.identifier())
            .where(
                    T.ID.eq(id),
                    T.DELETED_AT.isNull()
            );
    return step.execute();
}
```

软删，同文件：

```java
public int deleteById(Long id, AuthSubject subject) {
    return dsl().update(T)
            .set(T.DELETED_BY, subject.identifier())
            .set(T.DELETED_AT, Instant.now())
            .where(
                    T.ID.eq(id),
                    T.DELETED_AT.isNull()
            )
            .execute();
}
```

## 参考

### 查询方法

来自 `IBasicQueryDao` 与 `IQueryDao`。`conditions` 指 `Condition...`，逐条 AND。

| 方法 | 返回 | 说明 |
|:--|:--|:--|
| `findById(id)` | `PO` | 按主键查一条 |
| `findBy(conditions)` / `findBy(form)` | `PO` | 按条件 / SearchForm 查一条 |
| `findFieldBy(field, conditions)` | 单字段值 | 只投影一列，免整 PO 映射 |
| `listBy(conditions)` / `listBy(form)` | `List<PO>` | 查列表 |
| `listByIds(ids)` | `List<PO>` | 按主键批量，集合参数须先判空 |
| `listFieldBy(field, conditions)` | `List<单字段>` | 只取一列 |
| `listAll()` | `List<PO>` | 全表，无条件下用 |
| `countBy(conditions)` / `countBy(form)` | `long` | 计数 |
| `existsBy(conditions)` / `existsBy(form)` | `boolean` | 存在性判断 |
| `page(pagination, form)` | `Page<PO>` | 分页，排序走白名单 |
| `page(pagination, form, mapper)` | `Page<V>` | 分页并直接映射成 VO |
| `page(table, pagination, orders, mapper)` | `Page<V>` | 自定义表 / 条件的分页，勿手写 limit、offset |

`findBy` / `listBy` / `existsBy` 的 `cond` 重载还接受 `List<Condition>`，适合条件动态拼装。

### 写入与删除

| 方法 | 返回 | 说明 |
|:--|:--|:--|
| `insert(po)` / `insert(Collection<PO>)` | `void` | 整行插入，主键由 DB 默认值或 PO 给 |
| `insert()` | `InsertSetStep<R>` | 等价 `dsl().insertInto(T)`，供 upsert 用 |
| `update(po)` / `update(Collection<PO>)` | `int` | 按主键更新全部列 |
| `updateFieldBy(field, value, conditions)` | `int` | 只写目标列，其余列不动 |
| `update()` | `UpdateSetFirstStep<R>` | 等价 `dsl().update(T)`，供部分更新用 |
| `deleteById(id)` / `deleteByIds(ids)` | `int` | 物理删除，仅 `IDeleteDao` 有 |
| `deleteBy(conditions)` | `int` | 物理删除，仅 `IDeleteDao` 有 |

`insert()` / `update()` 是绑好 `T` 的入口，两者之后都接标准 jOOQ 步骤链，upsert 见 [on-conflict.md](on-conflict.md)。

### 审计形参

- 身份对象恒为末位形参，`AuthSubject` 或 `AppAuth` 皆可，后者由 Repo 注入
- 只调 `identifier()` 与 `sid()`，不接整个上层对象；`Instant.now()` 在 DAO 内取
- 部分更新时 null 表示「不改」：`if (name != null) step.set(...)`

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `[符号不存在]` 只继承 `BaseReadWriteDao` 却调 `deleteById` | `cannot find symbol`，该基类不含 `IDeleteDao` | 自己写软删方法，或基类换 `BaseCrudDao` | `grep -n "extends Base" libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/CiVarNamespaceDao.java` 与调用点比对 |
| `[符号不存在]` 构造器漏 `super(conf)` | `T` 与 `dsl()` 为 null 语境，启动即失败 | 构造器首行 `super(conf)` | `grep -n "super(conf)" libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/CiVarNamespaceDao.java` |
| `[类型不匹配]` `findFieldBy(T.NAME, cond)` 接收处声明为 `PO` | 返回单字段值，`incompatible types` | 接收处写字段类型 | 看接收处声明类型 |
| `[类型不匹配]` `listByIds(null)` | 形参为非空集合，运行期 NPE | 入口判空早返 `List.of()` | 看调用点是否可能为 null |
| `[语义反选]` `existsByProjectAndName` 只写 `PROJECT_ID` 与 `NAME` | 已删行仍被判为存在，名称校验误报冲突 | 追加 `T.DELETED_AT.isNull()` | `grep -n "DELETED_AT.isNull()" libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/CiVarNamespaceDao.java` 与 `existsBy` 分支比对 |
| `[语义反选]` `updateFieldBy` 期望顺带刷审计 | 只写目标列，`updated_at` / `updated_by` 保持原值 | 需刷审计就用 `dsl().update(T).set(...)` | 看该方法是否显式 `set(T.UPDATED_AT, ...)` |
| `[越权]` 查询条件里的 `projectId` 直接取请求体 | 可查他人项目数据，无报错 | 作用域由 `*Authing` 与后端回填，见 [web-api](../../spring/references/web-api.md) | `grep -rn "setProjectId" libci-console/src/main/java/org/febit/libci/platform/console/api` 看来源 |
| `[越权]` 审计身份从请求参数传入 | 调用方可冒充他人写入审计列 | 身份取 `auth.identifier()` | 看写方法末位形参与调用点实参 |
| `[静默失效]` 软删表用 `update(po)` 整行更新 | `updated_at` 被 PO 里的旧值写回，时间不前进 | `dsl().update(T).set(...)` 只写目标列 | 更新前后查 `updated_at` 是否递增 |
| `[静默失效]` `listByIds(ids)` 直接透传空集合 | `IN ()` SQL 语法错 | 空集合早返 `List.of()` | `grep -n "isEmpty" libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/CiVarNamespaceDao.java` 与 `in(` 调用点比对 |
| `[职责错位]` 在 Repo 里拼 `Condition` 后直接调 `dsl()` | 事务与测试边界移到 Repo，Dao 语义方法被绕过 | 条件收进 Dao，Repo 只调语义方法 | `grep -n "dsl()" libci-console/src/main/java/org/febit/libci/platform/console/repository/*.java` |
| `[职责错位]` 为一次软删新建 `IDeleteDao` 实现 | 物理删接口被暴露，误用即删行 | 私有软删方法，接口保持不变 | `grep -rn "implements IDeleteDao" libci-console/src/main/java` 看是否有对应物理删需求 |
