---
name: 表驱动测试
description: 把一条规则的多组等价输入写成表格时读。职责是让规则矩阵在报告里一行一个用例、失败信息自带输入，并让列保持同构到不需要解释。
---

# 表驱动测试

## WHAT

注解 `org.tabletest.junit.TableTest`：等价 `@ParameterizedTest` 加 `@ArgumentsSource`，纯 Jupiter 参数，不注册扩展也不换引擎。

- 组成：表格写在 Text Block 里，首列 `Scenario` 只作显示名不绑形参，其余列按位置绑形参；报告粒度为行
- 依赖：根 `build.gradle` 给所有模块 `testImplementation 'org.febit:febit-commons-test'`，该库以 `api` 暴露 `tabletest-junit` 与 `junit-jupiter-params`，版本由 febit-common 的 platform 锁定，模块不必单独声明

## WHEN

- 适合：git 规则匹配、名称与格式校验、枚举语义映射、路由与命名规则
- 适合：列同构，每列只有一种类型，断言结构一致仅数据不同
- 不适合：列混多种枚举、有状态转移、方法体异构、期望值本身是中文消息
- 不适合：替代 `for (values())` 全量巡检，除非补了覆盖率断言或在类注释声明新增值需补行
- 判断细则见 [testing.md](../../../guides/testing.md)

## HOW

1. 类名仍以 `Test` 结尾，一个方法挂一张表；方法体内只做解析与断言
2. 首列写 `Scenario`，英文名词短语；关系类写成关系式，如 `ANT single star does not cross segments`；表内 `//` 注释与表内容用英文，表外 Java 注释用中文
3. 输入列与形参同名同序；输出列用 `expectXxx` 或 `expectedXxx`，不用裸 `expected` / `valid`；方法名直陈断言，如 `reportsFlags`、`matchesRef`，语义清晰的 API 名可保留
4. 断言统一加 `.as("pattern=%s ref=%s", pattern, ref)`，失败信息才自含输入
5. 单元格：空即 `null`；`[]` 即空列表；需表达空白串用引号 `"   "`，引号内原样保留
6. 列表参数用 `List<String>` 列，体内 `split(",")` 解析，不用 `@TypeConverter`
7. 多场景只断输出子集时合并为一张表，未断言的列留空，形参用包装类型区分「不检查」与「断言 false」
8. 恒定列，永远 true 或 false：删去。留空不等于字段默认值，空单元格是 `null`，不触发生产代码的字段默认，测默认值要另建对象。输入是运行时计算，如 Base64、随机 UUID、`now()`：该用例留经典方法
9. 跑单个类：`./gradlew :libci-common:test --tests '*RefMatcherTest*'`
10. 改完表跑 `./gradlew spotlessApply`：列宽靠手写对齐，格式化器不改表格列宽

### 示例

规则矩阵，来源 `libci-common/src/test/java/org/febit/libci/platform/common/git/RefMatcherTest.java`：

```java
@TableTest("""
        Scenario                                 | pattern   | matchType | ref             | expectMatch
        EXACT requires full equality             | main      | EXACT     | main            | true
        EXACT rejects trailing slash             | main      | EXACT     | main/           | false
        // full match, not find: covering a prefix requires .*/main
        REGEX rejects prefix                     | main      | REGEX     | refs/heads/main | false
        ANT single star stays within one segment | release/* | ANT       | release/1.0     | true
        """)
void singleRuleSemantics(String pattern, ProtectedRef.MatchType matchType, String ref, boolean expectMatch) {
    assertThat(matchesRef(List.of(rule(pattern, matchType)), null, ref))
            .as("pattern=%s type=%s ref=%s", pattern, matchType, ref)
            .isEqualTo(expectMatch);
}
```

列名与空单元格，来源 `libci-common/src/test/java/org/febit/libci/platform/common/validation/NameValidatorTest.java`：

```java
@TableTest("""
        Scenario           | input   | max | expectValid
        null is valid      |         | 64  | true
        normal name passes | my-name | 64  | true
        blank rejected     | "   "   | 64  | false
        too long rejected  | abcd    | 3   | false
        """)
void isValid(String input, int max, boolean expectValid) {
    var anno = mock(Name.class);
    when(anno.max()).thenReturn(max);
    validator.initialize(anno);
    assertThat(validator.isValid(input, context)).as("input=%s max=%s", input, max).isEqualTo(expectValid);
}
```

## 参考

### 仓内索引

同一条规则多组输入时，先看这一域是否已有表可加行，再决定新建。

| 主题 | 代表类 |
|:--|:--|
| git 引用与规则 | `RefMatcherTest`、`GitRefsTest` |
| 名称与格式校验 | `NameValidatorTest`、`NamespaceNameValidatorTest`、`SlugValidatorTest`、`GitCommitShaValidatorTest`、`ValidateUtilsTest` |
| 认证与主体 | `ProjectRoleTest`、`ResourceTypeTest`、`SubjectKindTest`、`AccountKindTest`、`JwtDescriberTest`、`AppAuthImplTest` |
| 路由与命名 | `WebhookRoutingTest`、`WebhookPathsTest`、`RabbitNamingTest` |
| 系统信息与 CI 选项 | `SystemInfoSupportTest`、`CiOptionTest` |
| 头像 | `AvatarCropTest`、`AvatarImageFormatTest` |

### 单元格语法

| 写法 | 含义 |
|:--|:--|
| 空单元格 | `null` |
| `"   "` | 由双引号包裹，内容原样，不裁空白 |
| `''` | 空串 |
| `[]` | 空列表 |
| `[EXACT=main, PREFIX=feature/]` | 列表字面量，元素按逗号切 |
| `'{"alg":"HS256"}'` | 整格含双引号时用单引号包裹，否则 `TableTestParseException` |
| 全角空格 | 可字面写入，不被当分隔空白；制表符与首尾空白无法在单元格表达，该用例留经典方法 |
| `[k: v]` | `:` 是 TableTest 的映射语法，自定义 DSL 分隔符改用 `=`，否则抛 `TableTestParseException` |

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| 输出列写 `expected` 或 `valid` | 语义反选：含糊名读不出断什么，一表多输出时更甚 | 改 `expectXxx` | `grep -rnw "expected" $(grep -rl "@TableTest" libci-common/src/test)` |
| 断言不带 `.as(...)` | 静默失效：失败只报行名与 expected/but was | 加 `.as("col=%s ...", ...)` | 看表方法的断言链 |
| 单元格直接写 `{"alg":"HS256"}` | 类型不匹配：双引号被判解析错误 | 整格用单引号包裹 | 报 `TableTestParseException` |
| 自定义 DSL 分隔符写成 `:` | 符号不存在：`TableTestParseException` | 改用 `=` | 报错原文匹配 `TableTestParseException` |
| 一列混多种枚举类型 | 类型不匹配：列不纯，强转丢类型安全 | 拆表或留经典方法 | 看列类型的声明 |
| 用 `@TypeConverter` 解析列表 | 职责错位：解析逻辑藏进转换器，表变难读 | `List<String>` 列加体内 `split(",")` | 搜 `@TypeConverter` |
| 同一函数多组输入拆成多张表 | 职责错位：输出子集不同本可合并，拆开后重复列 | 合并单表，未断言列留空 | 看同方法附近是否有第二张表 |
| 表方法体内 lambda 形参与外部形参同名 | 符号不存在：编译报错，报点不在表上 | 改名 | 看 lambda 参数名 |
| `for (values())` 巡检直接改成显式行 | 语义反选：丢失新增枚举值自动覆盖 | 补覆盖率断言，或类注释声明新增值需补行 | 看类注释与表内是否有全量断言 |
| 只断布尔结果，不断归属字段 | 越权：无报错，错误对象也算通过 | 输出列加归属字段 | 看输出列是否只有 true 和 false |
