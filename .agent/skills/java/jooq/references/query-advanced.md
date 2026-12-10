---
name: 分页 / 聚合 / 子查询
description: 语义方法覆盖不到时的分页、聚合、子查询与结果映射写法。
---

# 分页 / 聚合 / 子查询

## WHAT

场景：语义方法只能表达单表与条件，多表、聚合、子查询要自己拼 DSL。
落点：全部写在 Dao 内，用 `dsl()` 逃生口；Repo 只调 Dao 的语义方法，不出现 jOOQ 类型。
能力：分页 `page(...)`、聚合 `groupBy` 配 `fetchMap`、跨表判定 `in(select ...)`、结果映射。
分页与排序：`Pagination` 由 Controller 绑定，排序走 `SearchForm` 白名单，Dao 内不手写 `limit` / `offset`。

## WHEN

适合：

- 列表检索要分页、排序，且条件由 `SearchForm` 声明
- 按状态、按天等维度出计数
- 跨表权限或归属判定，如「该项目下我可见的 pipeline」
- 语义方法拿不到所需列，需要投影或聚合

不适合：

- 单表一两个条件 → `findBy` / `listBy`，见 [project-dao.md](project-dao.md)
- 只是想把两表字段拼一起 → 先确认能否用两条查询再内存合并
- 进程内数据库或缓存 → 各自的客户端

## HOW

1. 分页：`dao.page(pagination, form)` 拿 `Page<PO>`，Repo 用 `.map(VO::of)` 转 VO；自定义查询用 `page(table, pagination, orders, mapper)`
2. 聚合：`dsl().select(key, DSL.count()).from(T).where(...).groupBy(key).fetchMap(key, DSL.count())`
3. 跨表判定：`field.in(dsl.select(col).from(t).where(...))`，整体用 `DSL.or` / `DSL.and` 包；判定抽成 `Sql` 静态方法返回 `Condition`
4. 映射：聚合与单列用 `fetchMap` / `fetchOne(field)`，整行才 `fetchInto(PO.class)`
5. 软删：聚合与子查询同样带 `T.DELETED_AT.isNull()`，与普通查询同口径

### 示例

按状态计数，来源 `libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/PipelineDao.java`：

```java
public Map<PipelineStatus, Integer> countByStatus(Long projectId, @Nullable Collection<Long> gitRepoIds) {
  var condition = T.PROJECT_ID.eq(projectId);
  if (gitRepoIds != null && !gitRepoIds.isEmpty()) {
    condition = DSL.and(condition, T.GIT_REPO_ID.in(gitRepoIds));
  }
  return dsl().select(T.STATUS, DSL.count())
      .from(T)
      .where(condition)
      .groupBy(T.STATUS)
      .fetchMap(T.STATUS, DSL.count());
}
```

跨表可见性判定，来源 `libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/Sql.java`：

```java
public static Condition hasProjectAccess(DSLContext dsl, Field<Long> projectId, Long accessBy) {
    var member = TProjectMember.PROJECT_MEMBER;
    var project = TProject.PROJECT;
    return DSL.or(
            projectId.in(
                    dsl.select(member.PROJECT_ID)
                            .from(member)
                            .where(member.ACCOUNT_ID.eq(accessBy))
                            .and(member.PROJECT_ID.in(
                                    dsl.select(project.ID)
                                            .from(project)
                                            .where(project.DELETED_AT.isNull())
                            ))
            ),
            projectId.in(
                    dsl.select(project.ID)
                            .from(project)
                            .where(project.DELETED_AT.isNull())
                            .and(project.VISIBILITY.in(
                                    Visibility.PUBLIC,
                                    Visibility.INTERNAL
                            ))
            )
    );
}
```

## 参考

### 分页重载

| 签名 | 用途 |
|:--|:--|
| `page(Pagination, SearchForm)` | 标准列表检索，返回 `Page<PO>` |
| `page(Pagination, SearchForm, RecordMapper<R, V>)` | 检索并直接映射 VO，省一次全量转换 |
| `page(TableLike, Pagination, orders, mapper)` | 自定义表 / 条件的分页，替代手写 limit |

`Pagination` 为 `org.febit.lang.protocol.Pagination`，`Page` 为 `org.febit.lang.protocol.Page`；取行用 `getRows()`，总数用 `getMeta().getTotal()`。

### 聚合要点

- 分组键先落变量：`ProjectActivityDao.countByDay` 写 `var day = T.CREATED_AT.cast(LocalDate.class)`，`select` / `groupBy` / `fetchMap` 三处复用同一个表达式
- `fetchMap(keyField, valueField)` 收成 `Map`，键重复时后者覆盖前者
- 单值聚合用 `fetchCount()` / `fetchOne(field)`，不套 `Map`

### 子查询要点

- 子查询列须与外层字段同类型：`projectId.in(select(member.PROJECT_ID))`
- 判定复用在两个以上 Dao 时，收进 `@UtilityClass` 的 `Sql`，避免 join 条件各写一遍
- 优先 `in(select ...)` 而非显式 join：不产生重复行，无需 `distinct`

### 映射选择

- 整行 → `fetchInto(PO.class)`
- 单列 → `fetchOne(field)`
- 键值对 → `fetchMap(k, v)`
- 自定义形状 → `fetch(RecordMapper)`

`fetchInto` 靠列名对齐 PO 字段。列缺失时静默留空，部分字段查询不要用 `fetchInto`。

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `[符号不存在]` Repo 里写 `dsl()` | 该层无 jOOQ 上下文，编译失败 | 查询收进 Dao，Repo 只调语义方法 | `grep -ln "import org.jooq" libci-console/src/main/java/org/febit/libci/platform/console/repository/*.java` 应为空 |
| `[符号不存在]` `fetchMap(T.STATUS)` 少传值参 | 无此重载，编译失败 | `fetchMap(T.STATUS, DSL.count())` | 看 `fetchMap(` 实参个数 |
| `[类型不匹配]` 子查询列类型与外层字段不一致 | 报 `operator does not exist` | 两侧同为 `Field<Long>` 等具体类型 | 对照 `select(col)` 与外层 `field` 的泛型 |
| `[类型不匹配]` `fetchMap` 两侧聚合列类型不一致 | 外层字段与聚合结果泛型不同，编译失败 | 两侧统一为同一具体类型 | 对照 `DSL.count()` 与外层字段的泛型，勿凭推断改接收类型 |
| `[语义反选]` 可见性判定的 `DSL.or` 写成 `DSL.and` | 两个分支同时满足才可见，结果恒空 | 成员分支与公开分支取 OR | 看 `hasProjectAccess` 的组合方法名 |
| `[语义反选]` 可见性分支漏 `project.DELETED_AT.isNull()` | 已删项目仍授权其资源 | 两支都带软删条件 | `grep -c "DELETED_AT.isNull()" libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/Sql.java` 应为 2 |
| `[越权]` `hasProjectAccess` 的 `accessBy` 取请求体 | 前端可指定他人身份查看私有项目 | `accessBy` 由端点回填 `auth.sid()` | `grep -rn "setAccessBy" libci-console/src/main/java/org/febit/libci/platform/console/api` 看回填点 |
| `[越权]` 分页结果直接返回，不做作用域过滤 | 可翻到他人项目的数据 | `form` 带 `accessBy`，`apply` 内追加可见性条件 | 看 Filter 是否实现 `apply` |
| `[静默失效]` Dao 里手写 `.limit(n).offset(m)` 做搜索分页 | total 需另算，且与前端分页参数脱钩 | `page(pagination, form)` 或 `page(table, ...)` | `grep -n "limit(\|offset(" libci-console/src/main/java/org/febit/libci/platform/console/repository/dao` |
| `[静默失效]` 分页后在内存里 `subList` | 全表加载，行数大时内存与耗时双爆 | 分页下推到 SQL | `grep -rn "subList" libci-console/src/main/java/org/febit/libci/platform/console/repository` |
| `[静默失效]` 聚合查询漏软删条件 | 统计含已删行，与列表数不一致 | 与普通查询同口径带 `DELETED_AT.isNull()` | 对比同表 `countBy` 与聚合结果 |
| `[职责错位]` 分组键在多处重复构造表达式 | 改口径时漏改一处，键与值不匹配 | 先落 `var key = ...` 再复用 | `grep -c "cast(LocalDate" libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/ProjectActivityDao.java` 应为 1 |
| `[职责错位]` `fetchInto(PO.class)` 接部分字段查询 | 缺失列静默留空，前端显示空值 | 部分列用 `fetchMap` / mapper | 核对 `select(...)` 列与 PO 字段集 |
