---
name: 冲突更新（ON CONFLICT）
description: upsert 的 jOOQ 写法与数据库 ON CONFLICT 语义对照。
---

# ON CONFLICT — upsert

## WHAT

入口 `dsl().insertInto(T, cols).values(...).onConflict(<冲突目标>).doUpdate()/doNothing()`，即 SQL 的 `INSERT ... ON CONFLICT`。
冲突目标：列组合 `onConflict(T.A, T.B)`、约束名 `onConflictOnConstraint(...)`、省略目标仅限 `doNothing()`。
本仓约束：所有 upsert 走 jOOQ DSL，原始 SQL 禁止，见 [database.md](../../../../guides/database.md)。

## WHEN

适合：

- 幂等写入：事件重复消费、Webhook 重投
- 计数累加、只保留更优值的条件更新、JSONB 浅合并
- 配置 / 角色这类「有则覆盖、无则插入」的整行覆盖

不适合：

- 只需插入、冲突即错误 → `insert(po)`，让唯一约束报错暴露逻辑问题
- 冲突后要跨行重算再写 → 事务内 `select ... for update`，或 PG15+ 的 `MERGE`，仅低并发批量同步
- 目标列上没有唯一索引或唯一约束 → 无冲突目标可匹配，语句报错

## HOW

1. 查索引：先看该表唯一索引的定义，冲突目标列须与索引列完全一致，顺序无关但不可少列
2. 判部分索引：索引带 `WHERE` 时必须接 `.where(谓词)`，谓词与索引定义字面一致，软删表统一 `T.DELETED_AT.isNull()`
3. 选分支：`doUpdate()` 给目标；纯幂等跳过用 `doNothing()`
4. 写列：`.set(T.X, 值)`；插入侧已算好的列用 `DSL.excluded(T.X)` 取新值
5. 审计：`var now = Instant.now()` 在 DAO 内取，`.set(T.UPDATED_AT, now)` 强制刷新
6. 执行：`.execute()`；批量 upsert 链多个 `.values(...)`，整批原子

### 示例

`insert()` 糖，配 `excluded` 取插入侧新值，来源 `libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/ProjectMemberDao.java`（节选）：

```java
insert().columns(
                T.PROJECT_ID,
                T.ACCOUNT_ID,
                T.ROLES,
                T.CREATED_AT,
                T.CREATED_BY,
                T.UPDATED_AT,
                T.UPDATED_BY
        )
        .values(
                DSL.val(projectId),
                DSL.val(accountId),
                DSL.val(roleList, T.ROLES),
                DSL.val(now),
                DSL.val(by),
                DSL.val(now),
                DSL.val(by)
        )
        .onConflict(T.PROJECT_ID, T.ACCOUNT_ID)
        .doUpdate()
        .set(T.ROLES, DSL.excluded(T.ROLES))
        .set(T.UPDATED_AT, DSL.val(now))
        .set(T.UPDATED_BY, DSL.val(by))
        .execute();
```

显式 `insertInto`，冲突段直接从 PO 取值，来源 `libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/CiSettingsDao.java`（节选冲突段）：

```java
        .onConflict(T.GIT_REPO_ID, T.KEY)
        .doUpdate()
        .set(T.VALUE, po.getValue())
        .set(T.UPDATED_AT, now)
        .set(T.UPDATED_BY, auth)
        .execute();
```

## 参考

### jOOQ 与 SQL 对照

| 语义 | jOOQ 写法 | 备注 |
|:--|:--|:--|
| 普通唯一键 upsert | `.onConflict(T.A, T.B).doUpdate()` | 列须与唯一索引列完全一致 |
| 部分唯一索引 | `.onConflict(T.A).where(T.DELETED_AT.isNull()).doUpdate()` | 谓词与索引 `WHERE` 字面一致，不可简写 |
| 纯幂等插入 | `.onConflict(T.A).doNothing()` | 目标可省，任意唯一约束冲突都跳过 |
| 计数器累加 | `.set(T.CNT, T.CNT.plus(1))` | 增量，不覆盖旧值 |
| 条件更新 | `.doUpdate().set(T.VAL, v).where(T.VAL.lt(v))` | `doUpdate()` 后的 `.where` 限定才更新 |
| JSONB 浅合并 | `.set(T.DATA, T.DATA.concat(newData))` | jOOQ 的 `concat` 对应 `\|\|` |
| 时间戳刷新 | `.set(T.UPDATED_AT, now)` | 不依赖 PO 传入值 |
| 取插入侧新值 | `DSL.excluded(T.COL)` | 仅插入分支已算好的列才用它 |
| 批量 upsert | 多个 `.values(...)` 链式再接 `onConflict` | 整批原子 |

`excluded` 与直接取值的取舍：列值在插入分支里已算好且与更新分支同值，用 `DSL.excluded` 少写一次；更新分支要改写成别的值，直接传现值更明确，`CiSettingsDao.upsert` 即如此。

### 冲突目标判据

先确认索引形态，不要凭「表有 `deleted_at`」推断。可执行自查：`grep -n -A2 "CREATE UNIQUE INDEX" db/migration/*.sql | grep -B1 WHERE`。
输出里的表才是部分索引。本仓既有 `WHERE deleted_at IS NULL`，也有 `WHERE latest`、`WHERE scope = 'SYSTEM' AND deleted_at IS NULL` 这类非软删谓词，后者须整套照抄。

### 数据库侧语义

- 部分索引不能用 `ON CONSTRAINT`：`CREATE UNIQUE INDEX ... WHERE` 建的是索引不是约束，`onConflictOnConstraint(name)` 报错
- 分区表唯一约束必须含分区键，否则 `ON CONFLICT` 无法保证全局唯一
- `DO NOTHING` 也消耗序列值，自增 ID 不连续属正常，不要依赖连续性

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `[符号不存在]` `onConflictOnConstraint("...")` 指向部分索引名 | 该名字是索引不是约束，数据库报不存在 | 改 `onConflict(列).where(谓词)` | `grep -n -A2 "CREATE UNIQUE INDEX" db/migration/*.sql` 看是 INDEX 还是 CONSTRAINT |
| `[符号不存在]` `DSL.excludded(T.ROLES)` | 拼错方法名，编译 `cannot find symbol` | `DSL.excluded(T.ROLES)` | 看方法名拼写 |
| `[类型不匹配]` `DSL.val(roleList)` 未指定目标列 | 数组类型推断失败，绑定报错 | `DSL.val(roleList, T.ROLES)` | 看 `DSL.val(` 是否带第二参 |
| `[类型不匹配]` `onConflict(T.FLAG)` 对应 `(A, B)` 复合唯一索引 | 无匹配约束，SQL 报错 | 列列全：`onConflict(T.A, T.B)` | 对照索引列清单 |
| `[语义反选]` 软删表 upsert 漏 `.where(T.DELETED_AT.isNull())` | 每次冲突都匹配不到部分索引，新插一行 | 谓词照抄索引的 `WHERE` | `grep -n -A2 "CREATE UNIQUE INDEX" db/migration/*.sql` |
| `[语义反选]` 谓词写 `isNull()` 但索引是 `WHERE latest` | 匹配不到索引，重复行 | 整套照抄索引谓词 | 同上 |
| `[越权]` 冲突目标含 `projectId`，该值直接取请求体 | 可覆盖他人项目的成员与配置，无报错 | 先 `authing.project().ensure(...)`，再执行 upsert | 看写方法调用点前是否有 `ensure` |
| `[越权]` 更新分支用 `DSL.excluded(T.ROLE)` 直接采纳前端角色 | 提权写入，唯一键匹配成功即生效 | 角色由服务端策略计算后再 `set` | 看 `.set(T.ROLES, ...)` 实参来源 |
| `[静默失效]` `doUpdate()` 省略冲突目标 | 语句非法，报语法错 | `doUpdate()` 必须显式目标 | `grep -n "doUpdate()" -A1 libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/ProjectMemberDao.java` 看上一行 |
| `[静默失效]` 高并发消费者改用 `MERGE` | 并发下可能丢更新或产生重复行 | 消费者 / 重试路径用 `onConflict`；低并发跨行重算才用 `MERGE` | 看该写入是否在消费者 / 重试路径上 |
| `[职责错位]` 更新分支直接把 `po.getUpdatedAt()` 传进 `.set(...)` | 请求构建时为 null，`violates not-null constraint` | DAO 内 `Instant.now()` 与 `auth.identifier()`，或加 null 兜底 | `grep -n "set(T.UPDATED_AT, po.getUpdatedAt())" libci-console/src/main/java/org/febit/libci/platform/console/repository/dao` |
| `[职责错位]` 在 Service 里拼 `onConflict` 链 | 审计与软删分支散落，DAO 语义方法失效 | upsert 收在 Dao，Service 只调方法 | `grep -rn "onConflict" libci-console/src/main/java/org/febit/libci/platform/console/service` 应为 0 |
