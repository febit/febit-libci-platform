---
name: 数据库约定
description: 数据库约定：主键、DDL、Schema 变更与 JOOQ 红线。
---

# 数据库约定

> 「禁止原始 SQL」（含进程内 H2 投影例外）与「禁止手动编辑生成代码」的 **唯一权威定义在此**，其他指南只引用不复述。

## 主键

按「id 由谁生成」选型，不按 schema 或写入量：

| 判据                                          | 选型                    |
|-----------------------------------------------|-------------------------|
| 单写入方在事务内由 DB 发号，id 用于引用与展示 | `BIGSERIAL`             |
| 多服务并行生成、落库前就要确定并随消息流动    | `UUID DEFAULT uuidv7()` |

- `BIGSERIAL` 主键的 seq 须预留起始值，勿直接从 1 开始；取值由所在项目的 migration 基线决定，不另编数字

```sql
SELECT setval('{table}_id_seq', 【预留值】);
```

## DDL 规范

### Schema 划分

按「写入方式 + 生命周期 + 保留策略」切分，不按应用归属切：读是共享的，写才是边界。本仓 schema 归属见「项目附加条款」。

### 审计字段

> **审计字段不是全表标配。** 取哪几列由客观性质决定： **写入主体是谁**、 **行是否可变**。逐列判断，禁止整套照抄。

按需从中取列追加：

```sql
created_at TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
updated_at TIMESTAMPTZ  DEFAULT current_timestamp(3) NOT NULL,
created_by VARCHAR(128) DEFAULT ''                   NOT NULL,
updated_by VARCHAR(128) DEFAULT ''                   NOT NULL
```

先回答下列问题，得出该表该取哪几列：

| 问题               | 回答                            | 取用列                                                       |
|--------------------|---------------------------------|--------------------------------------------------------------|
| **写入主体是谁？** | 人工 —— 存在可识别的操作者      | `created_by`；行可变时加 `updated_by`；软删时加 `deleted_by` |
|                    | 系统 / 外部 —— 无可识别的操作者 | **不取任何 `*_by`**                                          |
|                    | 行内已有等价的主体列            | **不取 `created_by`**（重复）                                |
| **行可变吗？**     | 不可变 —— 只追加                | **不取 `updated_at` / `updated_by`**                         |
|                    | 可变                            | `updated_at`（主体为人工时再加 `updated_by`）                |

| 通则                  | 说明                                                 |
|-----------------------|------------------------------------------------------|
| `created_at` 无条件   | 每张表都要的审计字段                                 |
| `*_by` 只跟随人工主体 | 系统推进不写 `created_by`，系统清理不写 `deleted_by` |
| `updated_by` 不得孤立 | 有 `updated_by` 必有 `updated_at`                    |

### 软删除

> **软删是手段，不是默认。** 它把「删除」变成三态、让每个查询多一个条件、把唯一索引变成条件索引，并引入 purge 需求 ——
> 只在收益大于这些代价时才用。

需要支持软删除的表追加：

```sql
deleted_at TIMESTAMPTZ,
deleted_by VARCHAR(128)
```

判据全中才软删。

| # | 判据                                                             |
|:-:|------------------------------------------------------------------|
| 1 | **是独立实体** —— 有自身身份与生命周期，可单独寻址和管理         |
| 2 | **删除不可逆** —— 行内含用户产出或配置，重建成本不为 0           |
| 3 | **存在回收诉求** —— 「删错了找回来」是真实场景，而非理论上的可能 |

任一判据不成立即不软删，常见的有：

| 表                           | 失效判据   | 软删带来的问题                                                                                           |
|------------------------------|:----------:|----------------------------------------------------------------------------------------------------------|
| **关联 / 成员 / 授权关系**   | 非独立实体 | 关系不是实体，其生命周期就是「关系是否存在」；软删把二元判定变成三态，每次判定多一个条件却换不来回收价值 |
| **幂等偏好**（收藏、置顶等） | 删除可逆   | 重新写一条即恢复原状，软删只增加查询负担                                                                 |
| **追加式事实与日志**         | 无回收诉求 | 生命周期由保留期决定，而非由删除动作决定；清理走按时间 purge                                             |
| **被引用的快照与派生数据**   | 非独立实体 | 生命周期绑定引用方，单独软删会让引用方失去自描述；应随引用方一起清理                                     |

| 规则         | 说明                                                            |
|--------------|-----------------------------------------------------------------|
| 可空         | 未删除时为 `NULL`                                               |
| 唯一约束     | 带软删字段的表，唯一索引使用 `WHERE deleted_at IS NULL` 条件    |
| `deleted_by` | 受审计字段的「写入主体是谁」约束：系统清理动作不写 `deleted_by` |

### 索引命名

| 类型     | 命名                           |
|----------|--------------------------------|
| 主键     | `pk_{table}`                   |
| 唯一索引 | `uk_{table}_{col1}_{col2}...`  |
| 普通索引 | `idx_{table}_{col1}_{col2}...` |

- 前缀恒定（`pk_` / `uk_` / `idx_`），后随表名，再后随索引列
- 多列索引：列名按索引声明顺序依次拼接
- 条件（部分）索引：命名同上，DDL 末尾带 `WHERE <predicate>`

### 索引设计

> 索引为「访问模式」而生，不为「列存在」而生：每条索引的正当理由是它被 `WHERE` / `JOIN` / `ORDER BY` / `DELETE`
> 用到；无消费者的索引只增加写放大与存储。

- **列序（ESR）**：等值列在前、排序列居中、范围列在后。复合 `(a,b,c)` 服务 `(a)` / `(a,b)` / `(a,b,c)`，不服务 `(b)` 单列 —— 已有
  `(a,b)` 就勿再建冗余 `(a)`。
- **覆盖索引**：把 `SELECT` 只读列放进 `INCLUDE`，走 index-only scan，免堆回表随机 IO。
- **FK 列必建索引**：PG 不会自动为 FK 建索引；否则子表按父查慢，且 `ON DELETE CASCADE/SET NULL` 须全表扫子表。
- **低基数列不单独建 btree**：`status` 等少量值单列选择性差，可配合部分索引或作复合尾列 `(project_id, status)`。
- **按数据形态选类型**：
  - 只追加 / 时间序表（事件、审计、运行记录）→ **BRIN**：体积与维护远低于
    btree，时间范围扫描极快；依赖列值与堆顺序的物理相关性（回填 / 乱序插入会退化），且不能保证唯一。
  - **分区表的时间索引随清理策略取舍**：按行删除时保留；整区移除时不建行级时间索引。
  - `JSONB` / 数组 / 全文 → **GIN**，用于列内元素与全文检索。
  - 软删 → **部分索引** `WHERE deleted_at IS NULL`。
- **时间字段索引**：`created_at` 须单独建索引——整表级时间清理需要独立列；有独立访问模式的业务语义时间字段豁免。
  `updated_at` 仅在存在 `ORDER BY updated_at` / `WHERE updated_at < ?` 访问模式时建索引；软删列表排序用 `WHERE deleted_at IS NULL` 部分索引。
- **UUIDv7 主键时间对齐可合并时间索引**：`id` 为 `uuidv7()` 且与 `created_at` 有对齐 CHECK 时，`(fk, created_at)` 可与
  keyset 的 `(fk, id)` 合并——把 `created_at` 范围改写为 `id` 范围（`Uuid7.max(from)` / `Uuid7.min(to)` 边界），复用
  `(fk, id DESC)`；须查询显式用 `id` 范围，优化器不会自动做等价改写。
- **分页禁 `OFFSET`**：时间序 feed 用 keyset / seek 分页，配复合 `(created_at DESC, id DESC)` +
  `WHERE (created_at, id) < (?, ?)`，淘汰随页数线性变慢的 `OFFSET`。
- **`ON CONFLICT` 目标索引不得带谓词**：部分唯一索引无法被 `ON CONFLICT (col)` 推断，运行时报
  `there is no unique or exclusion constraint matching the ON CONFLICT specification`。需去重的可空列用完整唯一索引
  （PG 中 `NULL` 互不相等，天然表达「设置时才唯一」）；软删表只能部分索引，须在 `onConflict(...)` 上补同款 `where(...)`。

### 索引治理

- **先加后测再剪**：用 `pg_stat_user_indexes.idx_scan` 查命中，删 `idx_scan = 0` 的死索引（尤其热写表上被盲目添加的）。
- **生产建索引 `CREATE INDEX CONCURRENTLY`**，避免锁表阻塞写入。
- 频繁 `UPDATE` 同一行的热表（如状态翻转）调 `fillfactor` 留 HOT 更新空间。

### 列类型

| 类型                        | 使用场景               |
|-----------------------------|------------------------|
| `TIMESTAMPTZ`               | 所有时间字段           |
| `current_timestamp(3)`      | 时间默认值（毫秒精度） |
| `JSONB DEFAULT '{}'::JSONB` | JSON 字段默认值        |
| `JSONB DEFAULT '[]'::JSONB` | JSON 数组默认值        |
| `VARCHAR(128) DEFAULT ''`   | 字符串默认值           |
| `BOOLEAN DEFAULT FALSE`     | 布尔默认值             |

参与唯一约束的可空列 **不得设占位默认值**（空串 / `0`），让 `NULL` 担「未设置」——否则多行「未设置」会撞唯一约束。

### 敏感列加密

敏感值不以明文落库，范式为「自描述密文对象」：

- 密文列 `xxx JSONB`（可空、无默认），承载密文与密钥引用。
- 密钥引用随密文一起存，不设独立列；同一凭据内多个密文字段各自携带引用，不共享行级引用。
- 写：加密结果整体落库，一次写入一个列。
- 读：由带密钥引用的对象直接解密；缺 key 或解密失败一律抛错，不回退明文。
- keyring 按用途分版本，`active` 指当前版本；轮换时按密文对象重写引用与密文。

本仓密文对象与加解密入口见「项目附加条款」。

## Schema 变更

```text
Flyway SQL  →  JOOQ 代码生成  →  编译验证
```

1. 创建 `V{version}__{description}.sql`
2. 执行 JOOQ codegen 重新生成，参考 [jooq skill](../skills/java/jooq/references/codegen.md)
3. **禁止手动编辑**生成的 `jmodel/po/`、`jmodel/record/`、`jmodel/table/` 文件

SQL 文件规范：开头 `SET search_path`；表 / 列 `snake_case`；禁 `SELECT *`，禁不带列名的 `INSERT` / `UPDATE`。

## JOOQ

| 规则     | 说明                                                                                     |
|----------|------------------------------------------------------------------------------------------|
| **查询** | JOOQ DSL，**禁止原始 SQL**                                                               |
| DAO      | 继承统一基类：只读、读写、需物理删除各取对应基类                                         |
| 类型     | 使用生成的 Table、Record、PO                                                             |
| 事务     | `@Transactional` 标注在 Service / Repository 层                                          |

> 语义化方法 / C-R-U-D 组合 / SearchForm 注解用法见 [jooq skill](../skills/java/jooq/SKILL.md)；codegen
> 见 [codegen.md](../skills/java/jooq/references/codegen.md)。
> **禁止原始 SQL 的唯一例外**：进程内 H2 投影——SQL 与 JDBC 只许出现在隔离的进程内查询实现，不得触达业务表。

## 项目附加条款

| 项目      | 值                                                                                                            |
|-----------|---------------------------------------------------------------------------------------------------------------|
| 数据库    | PostgreSQL                                                                                                    |
| 迁移      | Flyway                                                                                                        |
| 迁移目录  | `db/migration/`（仓库根目录，Flyway 与 JOOQ codegen 共用）；`db/demo/` 为演示数据，仅 quickstart profile 加载 |
| 迁移历史  | Flyway 历史表落 `public`（JDBC `currentSchema=public`），公共 SQL 对象落 `common`，业务 DDL 各自 `SET search_path` |
| 迁移命名  | `V<yyyyMMdd>_<HHmm>__<snake_case>.sql`（如 `V20260606_1400__iam_ddl.sql`）；版本即时间序，禁用 `V1` 递增      |
| JOOQ 生成 | `./gradlew :libci-common:generateJooq`                                                                        |
| 生成位置  | `jmodel/po/`、`jmodel/record/`、`jmodel/table/`                                                               |
| PK 生成   | 默认 `BIGSERIAL`；`UUID DEFAULT uuidv7()` 仅用于「主键」判据的例外情形                                        |

### Schema 归属

| schema     | 内容                                                      |
|------------|-----------------------------------------------------------|
| `common`   | 跨 schema 共享的 SQL 对象（函数 / 过程 / 操作符）          |
| `iam`      | 主体、平台权限码、空间/项目、成员与角色、可见性、账号偏好 |
| `git`      | 外部 Git 的注册（实例/仓库/钩子）与摄取镜像（提交/引用）  |
| `ci`       | 作业运行配置与环境、执行设施（runner）注册                |
| `log`      | 行为记录（项目动态 + 系统审计）与投递日志，按时间 purge   |
| `workflow` | 流水线执行数据（计划快照、运行态、结果与产物）            |

新增表按上述归属落位。

### 密文对象

| 项       | 本仓实现                                                               |
|----------|------------------------------------------------------------------------|
| 载体     | `CipherPayload{CryptoKeyRef keyRef, CipherBlob blob}`                  |
| 解密入参 | `WithCryptoKeyRef`                                                     |
| 写 / 读  | `cipher.encryptUtf8(plaintext, keyId)` / `cipher.decryptUtf8(holder, blob)` |

> SQL 文件规范见 [Schema 变更](#schema-变更)；原始 SQL 与手动编辑生成代码的禁令见 [JOOQ](#jooq)。
