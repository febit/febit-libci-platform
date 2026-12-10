---
name: JOOQ 用法规范
description: 写或改持久层时读。职责是把迁移生成的表类型作为唯一读写入口：读写只走语义方法，软删、审计与筛选白名单在每处都生效；DDL 与迁移、事务边界、缓存不在本 skill。
---

# JOOQ

> 入口：`codegenJooq {}`　`SearchForm`　`BaseQueryDao` / `BaseReadWriteDao` / `BaseCrudDao`　`dsl()`
> 定位：构建期把迁移脚本生成成 `T` / `PO` / `Record`，运行时以这些生成物为唯一读写入口，语义方法优先、裸写 `dsl()` 只作兜底
> 不用它：缓存、对象存储、进程内存储 → 各自的客户端；非表数据计算 → Service 内完成

## 子技能

责任域内的文档，各自标明是什么、何时进、何时不进、去哪看。按「何时进」命中，不按目录读。

- **[project-dao](references/project-dao.md)** — 基类 `BaseQueryDao` / `BaseReadWriteDao` / `BaseCrudDao` 与 C/R/U/D 方法全集。
  进：新建 Dao、加方法、查方法签名、判该不该实现 `IDeleteDao`。
  不进：只判「放哪、抽不抽抽象」→ 下面决策表。
  去哪看：`references/project-dao.md`，查询与写入方法表在文末「参考」。
- **[search-form](references/search-form.md)** — 接口 `org.febit.common.jooq.SearchForm`、`org.febit.common.jooq.annotation` 下的条件注解、`@OrderMappingBy` 排序白名单。
  进：新建 `*Filter`、写列表检索、前端可筛选、要限制可排序字段。
  不进：固定一两个条件 → `listBy(...)`，纯运行期条件 → `apply`。
  去哪看：`references/search-form.md`，14 个条件注解表在文末「参考」。
- **[dsl-format](references/dsl-format.md)** — 语句换行、参数缩进、`DSL.and` / `DSL.or` 组合、语义方法前缀命名。
  进：落笔写方法体、评审判某行该不该拆。
  不进：生成的 `jmodel/` 代码，格式由 codegen 决定。
  去哪看：`references/dsl-format.md`，命名对照表在文末「参考」。
- **[query-advanced](references/query-advanced.md)** — `page(...)` 三个重载、`groupBy` 配 `fetchMap`、`in(select ...)` 跨表判定、结果映射选型。
  进：列表分页、按维度计数、跨表可见性或归属判定。
  不进：单表一两个条件 → 语义方法。
  去哪看：`references/query-advanced.md`，分页重载与映射选择见文末「参考」。
- **[on-conflict](references/on-conflict.md)** — `onConflict(...).doUpdate()/doNothing()` 写法、冲突目标判据、数据库 upsert 语义对应。
  进：幂等写入、计数累加、配置与角色整行覆盖。
  不进：只插不改 → `insert(po)`，让唯一约束报错暴露逻辑问题。
  去哪看：`references/on-conflict.md`，jOOQ 与 SQL 对照表在文末「参考」。
- **[codegen](references/codegen.md)** — Gradle 插件 `febit.boot.jooq` 的 `codegenJooq {}` 配置、`forcedTypes` 类型映射、`src/codegen-jooq/` SPI。
  进：改完表结构重新生成、新增 `varchar` / `jsonb` 列要映射成枚举或强类型。
  不进：写 DDL 本身 → `database.md`。
  去哪看：`references/codegen.md`，SPI 与 `forcedTypes` 清单在文末「参考」。

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:--|:--|
| ① | 语义方法能覆盖时禁裸写 `dsl().selectFrom(T)` | 编译通过；sugar 侧后来加的软删与白名单兜底不作用于它，两处结果不一致 |
| ② | 软删表每处条件都要显式 `T.DELETED_AT.isNull()` | 无报错；查 / 改 / 统计到已删行，计数虚高 |
| ③ | 多条件用 `DSL.and(c1, c2)` / `DSL.or(...)`，禁 `c1.and(c2)` 链式 | 无报错；条件层级不可见，折叠与 review 失效 |
| ④ | `doUpdate()` 必须显式 `onConflict(列)`；部分唯一索引必须接 `.where(谓词)` | `doUpdate` 省略目标即 SQL 报错；谓词对不上索引则每次冲突新插一行 |
| ⑤ | 集合传给 `in(...)` 前守空 | `IN ()` SQL 语法错 |
| ⑥ | 审计字段在 DAO 内算 `Instant.now()` / `auth.identifier()`，不读 `po.getUpdatedAt()` | 审计列 NOT NULL，传 null 直接 `violates not-null constraint` |

> 禁原始 SQL、禁改生成代码的权威在 [database.md](../../../guides/database.md)；`@Transactional` 标在哪一层、写方法一方法一事务而读方法不标，权威在 [spec-libci-arch.md](../../../libci-spec/arch.md)「专用禁止项」。

## 决策

| 你的情况 | 用哪个 | 该新建抽象还是就地写 |
|:--|:--|:--|
| 单表增删改查 | 语义方法；部分字段更新用 `dsl().update(T)` 配 null 守卫 | 就地，加在已有 Dao |
| upsert | `insert()` 或 `dsl().insertInto(T, cols)`，再接 `onConflict` | 就地 |
| 删除 | 软删走私有 `deleteBy`；物理删才 `implements IDeleteDao` | 就地，不为单个软删新建接口 |
| JOIN / 聚合 / 子查询 | `dsl()` 裸写，收在同一 Dao 内 | 形态出现第二处或跨 Dao 复用时，才抽 `Sql` 工具类 |

## 自己验

- `./gradlew :libci-console:compileJava`：泛型与方法签名错在此暴露
- `grep -n "dsl()\.selectFrom" libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/*.java`：只应出现在语义方法覆盖不到处
- `grep -n "DELETED_AT.isNull()" libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/CiVarNamespaceDao.java` 与同文件 `grep -n "\.where("` 逐条比对
