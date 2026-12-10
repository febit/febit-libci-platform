---
name: JOOQ 代码生成定制
description: 构建期生成 jmodel 代码：codegenJooq 配置、forcedTypes 类型映射、SPI 扩展。
---

# JOOQ 代码生成定制

## WHAT

Gradle 插件 `org.febit.boot.jooq`，提供 `codegenJooq {}`；起内置数据库容器跑迁移脚本，再由 jOOQ 生成代码。
产物：`targetPackage` 下 `jmodel/po` / `jmodel/record` / `jmodel/table`，本仓根包为 `org.febit.libci.platform`。
定制点：`codegenJooq {}` 配置项、`forcedTypes` 列类型映射、`src/codegen-jooq/` 下的 SPI 实现。

## WHEN

适合：

- 新增或变更表结构后重新生成 `jmodel`
- 新增 `varchar` / `jsonb` 列，需映射成枚举或强类型
- 生成类需多实现一个接口、改输出名，或需跳过某些表

不适合：

- 写 DAO 查询 → [SKILL.md](../SKILL.md)
- 改表结构或生成代码本身 → [database.md](../../../../guides/database.md)「Schema 变更」

## HOW

1. 建表：Flyway SQL 落 `db/migration/`，`codegenJooq` 里 `migrationsDir "filesystem:${rootDir}/db/migration"`
2. 配置：`containerDatabase` 定库类型与镜像，`includeSchema` 逐个列出要生成的 schema，`targetPackage` 定输出包
3. 映射：新增枚举 / JSON 列时在 `forcedTypes.mapping` 补一行，见「forcedTypes 写法」
4. 扩展：SPI 实现放 `src/codegen-jooq/java`，并在 `src/codegen-jooq/resources/META-INF/services/` 注册
5. 生成：跑 `generateJooq`，产物覆盖 `jmodel/`

### 示例

构建配置节选，来源 `libci-common/build.gradle`：

```groovy
codegenJooq {
  def DOMAIN_PKG = "${PKG}.common.domain"
  containerDatabase {
    type = DbType.POSTGRES
    image = 'febit/libci-postgres:18-devenv'
  }
  includeSchema = "iam"
  includeSchema = "git"
  includeSchema = "ci"
  migrationsDir "filesystem:${DB_MIGRATION_DIR}"
  targetPackage = "${PKG}.jmodel"
  forcedTypes {
    timeToInstant()
  }
}
```

`PKG = "org.febit.libci.platform"`，`DB_MIGRATION_DIR = file("${rootDir}/db/migration")`。`codegenJooq` 是独立 dependency configuration，不进运行时。

类型映射节选，同文件：

```groovy
add({
  userType = "${LIBCI_SPEC_PKG}.JobSpec"
  converter = "org.febit.libci.platform.common.jooq.LibciSpecConverter.forBean(${LIBCI_SPEC_PKG}.JobSpec.class)"
  includeExpression = ".*\\.job_plan\\.spec"
})

mapping([
    project_member: [
        roles: "json: List<${DOMAIN_PKG}.access.ProjectRole>",
    ],
    account: [
        status: "enum: ${DOMAIN_PKG}.account.AccountStatus",
    ],
])
```

`LIBCI_SPEC_PKG = "org.febit.libci.core.spec"`。

## 参考

### SPI 扩展

接口在 `org.febit.boot.devkit.jooq.runtime.spi`，目录结构镜像 `src/main/`：

| SPI | 作用 | 本仓实现 |
|:--|:--|:--|
| `ImplementsResolver` | 生成类实现哪些接口，按 `context.mode()` 区分 POJO / Record | `TraitsImplResolver`、`AuditablesResolver` |
| `OutputNameResolver` | 输出类名；多实现按 `@Order` 排序 | `OutputNameResolverImpl`，`@Order(Ordered.HIGHEST_PRECEDENCE + 1)`，去掉表名 `t_` 前缀 |
| `TableFilter` | 过滤不生成的表 | 内置 `FlywayExcludeFilter` |

注册文件在 `libci-common/src/codegen-jooq/resources/META-INF/services/`，文件名为 SPI 全限定名，一行一个实现。

### forcedTypes 写法

键为表名 → 列名，写法三选一：

| 写法 | 效果 | 本仓实例 |
|:--|:--|:--|
| `enum: <Enum>` | `varchar` / `text` → 枚举，按 name 序列化 | `status: "enum: ${DOMAIN_PKG}.pipeline.PipelineStatus"` |
| `json: <Type>` | `jsonb` → 强类型 | `roles: "json: List<${DOMAIN_PKG}.access.ProjectRole>"`、`data: "json: Map<String, Object>"` |
| `add({...})` | 任意类型配自定义 Converter，按正则选列 | `LibciSpecConverter.forBean(...)` 命中 `job_plan.spec` |

- `timeToInstant()`：所有 `timestamp` / `timestamptz` 列统一映射 `java.time.Instant`，逐列写反而易漏
- `json: <Type>` 的目标类型须有无参构造、字段可反序列化；`json: Object` 退化为 Map 或原生节点
- 枚举列表用 `json: List<Enum>`，不用 `enum:`，如 `project_member.roles`
- `includeExpression` 是正则，须匹配 `schema.table.column` 全路径
- 全量 `mapping` 清单以 `libci-common/build.gradle` 的 `forcedTypes` 段为准

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `[符号不存在]` `enum:` 指向未创建的枚举类 | 生成代码引用不到该类，编译 `cannot find symbol` | 先建枚举再映射，类名用 `${DOMAIN_PKG}` 下的真实类 | 生成后 `./gradlew :libci-common:compileJava` |
| `[符号不存在]` 把 SPI 实现写成 `org.febit.common.jooq.TableFilter` | 包名不对，编译找不到接口 | 用 `org.febit.boot.devkit.jooq.runtime.spi.TableFilter` | 看实现类的 import |
| `[类型不匹配]` `targetPackage` 写成 `${PKG}` 而非 `${PKG}.jmodel` | 生成物与 DAO 里的 `T` / `PO` import 对不上 | 写 `${PKG}.jmodel` | `grep -n "targetPackage" libci-common/build.gradle` |
| `[类型不匹配]` `json: Object` 后按具体 POJO 取字段 | 实际退化为 Map 或原生节点，编译或强转失败 | 明确写 `json: <Type>` | 生成后看 PO 字段声明类型 |
| `[语义反选]` 枚举列表用 `enum: ProjectRole` | 单值枚举转换器处理不了数组，反序列化失败 | 改 `json: List<ProjectRole>` | 看 `mapping` 中该列前缀是 `enum:` 还是 `json:` |
| `[语义反选]` 新增 `jsonb` 列不补 `json:` 映射 | PO 字段退化为基础类型，调用处手工转换 | `mapping` 补 `col: "json: <Type>"` | 生成后看 PO 字段声明类型 |
| `[越权]` 用 `TableFilter` 隐藏含敏感数据的表来代替鉴权 | 编译期可见性被改，运行期越权判定仍在 | 表照常生成，权限走 `*Authing` 与 `Sql` | 看 SPI 实现是否按用户身份过滤 |
| `[越权]` 把带凭据的配置列映射成可序列化 `json` 后随 PO 输出 | 凭据进入日志或响应，无报错 | 映射保留类型，但输出前脱敏 | 看 PO 的 `toString` 是否被打印 |
| `[静默失效]` `migrationsDir` 未指向 `db/migration` | 生成库里没有表，`jmodel/` 缺新表 | 指到仓库根 `db/migration` | `grep -n "migrationsDir" libci-common/build.gradle` |
| `[静默失效]` 新增 SPI 实现未注册 services 文件 | 编译通过、生成结果无变化 | 按 SPI 全限定名建文件，一行一个实现 | `ls libci-common/src/codegen-jooq/resources/META-INF/services/` |
| `[静默失效]` `includeExpression` 省掉 schema 段 | 正则匹配不到该列，静默走默认类型 | 写 `.*\.table\.column` | 生成后看该列类型是否仍是默认 |
| `[职责错位]` 手写生成类补字段而不改迁移 | 下次 `generateJooq` 覆盖，改动丢失 | 改 Flyway SQL 再生成 | `git status` 看 `jmodel/` 是否被覆盖回来 |
