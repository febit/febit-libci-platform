---
name: DSL 格式与命名
description: jOOQ 语句的换行、缩进与语义化方法命名规格。
---

# DSL 格式与命名

## WHAT

对象：DAO 方法体内 jOOQ 语句的换行、缩进，以及语义化方法的命名前缀。
性质：纯书写规格，不改语义。

## WHEN

写或改 DAO 方法体时按此落笔，评审时用它判「这行该不该拆」。单条无条件查询如 `findById(id)` 无可拆内容。

## HOW

1. 链式调用：每个 `.method(...)` 独占一行，从 `.where` 到 `.fetch` 逐层下移
2. 条件：`where(...)` / `findBy(...)` / `deleteBy(...)` 内一个条件一行，逗号收尾
3. 组合：多条件先用 `DSL.and(c1, c2)` 或 `DSL.or(c1, c2)` 收成一个，再传给 `where`
4. 长参数：参数竖向排，缩进等于调用行缩进加 8，右括号回落调用行缩进，嵌套逐层递进
5. 命名：方法名以返回形态起头，条件部分用 `By` 后接业务语义，如 `findByProjectAndName`

### 示例

多条件组合，来源 `libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/CiVarNamespaceDao.java`：

```java
public boolean existsByProjectAndName(Long projectId, String name, @Nullable Long excludeId) {
    var condition = DSL.and(
            T.PROJECT_ID.eq(projectId),
            T.NAME.eq(name),
            T.DELETED_AT.isNull()
    );
    if (excludeId != null) {
        condition = DSL.and(condition, T.ID.ne(excludeId));
    }
    return existsBy(condition);
}
```

更新链，同文件：

```java
step.set(T.UPDATED_BY, auth.identifier())
        .where(
                T.ID.eq(id),
                T.DELETED_AT.isNull()
        );
return step.execute();
```

## 参考

### 命名对照

| 返回形态 | 前缀 | 本仓实例 |
|:--|:--|:--|
| 单条 PO | `findBy` | `findByProjectAndName`、`findByRepoKey` |
| 单字段 | `findBy` | `findProjectIdById`、`findValueByRepoKey` |
| 多条 PO | `listBy` | `listByIds`、`listByPairs`、`listLatestByPipelineId` |
| 布尔 | `existsBy` | `existsByProjectAndName` |
| 计数 | `countBy` | `countByStatus`、`countByDay` |
| 分页 | `page` | 与基类方法同名，不另起名 |
| 单列更新 | `update` | `updateFieldBy` 属基类，不重定义 |

命名以业务语义结尾，不用 `getXxx` / `queryXxx`。

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `[符号不存在]` 写 `DSL.AND(...)` | jOOQ 无该方法，编译失败 | `DSL.and(...)` | 看方法名首字母大小写 |
| `[符号不存在]` 在 Filter 里写 `DSL.and` 却不引 `org.jooq.impl.DSL` | 编译报 `cannot find symbol` | 补 import，或用已导入的静态入口 | 看文件 import 区 |
| `[类型不匹配]` `DSL.and` 传入 `List<Condition>` | 只收 `Condition...`，编译失败 | 先转数组，或逐条展开 | 看实参声明类型 |
| `[类型不匹配]` `where(DSL.or(...))` 结果当 `OrderField` 用 | 返回 `Condition`，类型不符 | 只传给 `where` 类方法 | 看接收处声明类型 |
| `[语义反选]` `where(T.A.eq(a).and(T.B.eq(b)))` | 条件层级不可见，加第三个条件时整行重写 | `where(DSL.and(T.A.eq(a), T.B.eq(b)))` | `grep -n "\.and(" libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/CiVarNamespaceDao.java` |
| `[语义反选]` 想表达 OR 却写 `DSL.and` | 条件全部要求命中，结果恒空 | 用 `DSL.or` 包两支 | 看组合方法名与业务语义 |
| `[越权]` 语义方法名带 `ByProject` 却只用 `PROJECT_ID` 当装饰 | 调用方以为有归属校验，实际无 | 条件里显式带身份分支，见 [search-form.md](search-form.md) | 对照方法名与 `condition` 里的身份来源 |
| `[越权]` 把 `auth.identifier()` 作为查询条件由调用方传入 | 可冒充他人筛选审计列 | 身份在 DAO 内取，调用方只传资源 id | 看写方法末位形参与调用点 |
| `[静默失效]` `.where(a).orderBy(b).fetch()` 全压一行 | 无报错；diff 里看不出条件增删 | 每个 `.` 独占一行 | `git diff` 看语句区块是否整段重排 |
| `[静默失效]` 两条件同排，加第三条件时漏改缩进 | 无报错；嵌套后宽度溢出、可读性失真 | 一参一行，缩进等于调用行加 8 | `awk 'length > 100' libci-console/src/main/java/org/febit/libci/platform/console/repository/dao/CiVarNamespaceDao.java` |
| `[职责错位]` 方法名 `getActivePipelines` | 与基类命名体系割裂，调用处无法按前缀检索 | `listByPairs` / `listLatestByPipelineId` | `grep -rnE "public .* get[A-Z]" libci-console/src/main/java/org/febit/libci/platform/console/repository/dao` |
| `[职责错位]` 语义方法体内自造查询替代 Dao 条件链 | 软删与审计分支绕过，调用方无感知 | 条件链留在 Dao，方法名与实现一致 | 看方法体是否出现裸 `dsl().selectFrom` |
