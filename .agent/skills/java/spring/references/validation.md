---
name: 入参校验
description: 写或改入参校验时读：jakarta 标准约束、本仓自定义约束、Validator 形态与前端同口径。
---

# 入参校验

## WHAT

Bean Validation 在本仓：`jakarta.validation.constraints` 标准约束；`org.febit.libci.platform.common.validation` 自定义约束 `@Slug` / `@Name` / `@NamespaceName` / `@GitCommitSha` / `@GitRef` / `@EcmaSafeId`。
自定义约束形态：`@Constraint(validatedBy = XxxValidator.class)` 注解，配 `XxxValidator implements ConstraintValidator`，规则实现在 `ValidateUtils.verifyXxx`。
配套：`@Valid` 触发级联；可空声明用 `org.jspecify.annotations.Nullable`，禁 `jakarta` / `javax` 同名注解；`libci-console-ui/src/validation/core.ts` 是前端镜像，长度上限常量在 `FieldLimits` 与 `core.ts` 各有一份。

## WHEN

- 适合：Form / Request 字段的必填、长度、字符集
- 不适合：纯长度 → `@Size(max = FieldLimits.MAX_*_LENGTH)`
- 不适合：运行期非空断言 → `@lombok.NonNull`
- 不适合：跨字段关系 → 类级约束或 compact 构造器

## HOW

1. Form 形态：需要后端回填或分步 setter 的用 `@Getter @Setter` 类；整体反序列化的只读请求体可用 record
2. 必填：`@NotNull` / `@NotBlank`；可空：`@Nullable` 加 `@Size(max = ...)`
3. 字符集：`@Slug` / `@Name` / `@NamespaceName` / `@GitCommitSha` / `@GitRef`，不再叠同义 `@Pattern`
4. 新增约束四件：`common/validation/Xxx.java`、`XxxValidator.java`、`ValidateUtils.verifyXxx`、前端 `core.ts`
5. Validator 的 null 语义：`isValid` 首行 `null` 返回 `true`，空值交给 `@NotNull` / `@NotBlank`
6. 违规文案：走 `ValidateUtils.reportViolation(context, message)`，不自行拼 `ConstraintViolationBuilder`
7. 同口径：后端 `max()` 默认与前端 `MAX_*_LENGTH` 一致，是否通过一致，文案可不同

### 示例

Form，来源 `libci-console/src/main/java/org/febit/libci/platform/console/model/git/GitInstanceCreateForm.java`（节选）：

```java
@lombok.Getter
@lombok.Setter
public class GitInstanceCreateForm {

    @NotBlank
    @Slug
    private String slug;

    @NotBlank
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    private String name;

    @Nullable
    @Size(max = FieldLimits.MAX_DESC_LENGTH)
    private String description;
}
```

Validator，来源 `libci-common/src/main/java/org/febit/libci/platform/common/validation/SlugValidator.java`：

```java
@Override
public boolean isValid(@Nullable String value, ConstraintValidatorContext context) {
    if (value == null) {
        return true;
    }
    var violation = ValidateUtils.verifySlug(value, min, max);
    if (violation.isPresent()) {
        ValidateUtils.reportViolation(context, violation.get());
        return false;
    }
    return true;
}
```

## 参考

### 约束全集

| 约束 | 校验内容 | 默认上限 |
|:--|:--|:--|
| `@Slug` | 小写字母数字与 `-`，首尾非 `-` | `min = 1`、`max = 120` |
| `@Name` | ASCII 展示名，首尾字母数字 | `max = 120` |
| `@NamespaceName` | 字母数字、空格、`- _ / $ { }`，首尾非空格 | `min = 1`、`max = 64` |
| `@GitCommitSha` | hex 的 commit sha | `lengths = {40, 64}` |
| `@GitRef` | 分支或 tag ref，拒绝 commit sha | 无长度参数 |
| `@EcmaSafeId` | `Long` ID 大于 0 且不超过 ECMAScript 安全整数 | `FieldLimits.MAX_ECMA_SAFE_LONG` |

规则实现集中在 `ValidateUtils`：`verifySlug` / `verifySlugOrId` / `verifyName` / `verifyNamespaceName` / `verifyLength` / `verifyHex` / `verifyGitCommitSha`。

### 前后端同口径

| 规则 | 后端 | 前端 |
|:--|:--|:--|
| name | `@Name` → `ValidateUtils.verifyName` | `name()` → `verifyName` |
| slug | `@Slug` → `ValidateUtils.verifySlug` | `slug()` → `verifySlug` |
| namespaceName | `@NamespaceName` → `ValidateUtils.verifyNamespaceName` | `namespaceName()` → `verifyNamespaceName` |
| gitRef | `@GitRef` → `GitRefValidator` | `gitRef()` → `verifyGitRef` |

长度口径：后端 `String.length()` 计 UTF-16 单元，前端 `graphemeLength()` 计字素簇；name / slug / namespaceName 均为 ASCII-only，差异不可达。

### 新增约束判据（扩展触发）

- 抽取：两个以上 Form 共用同一字符集，或前端需要镜像
- 抽取：规则处于用户输入边界，前后端必须同口径
- 不抽：单处使用 → 就地 `@Size` / `@Pattern`
- 复用：`ValidateUtils` 已有 helper 时直接调用，不包装成注解

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `[符号不存在]` 从 `jakarta.validation.constraints` 引 `@Slug` | 该包无此注解，编译失败 | 引 `org.febit.libci.platform.common.validation.Slug` | 看 `@Slug` 的 import 行 |
| `[符号不存在]` 用 `javax.validation.constraints.NotNull` | 本仓用 jakarta 命名空间，编译或运行期不生效 | 改 `jakarta.validation.constraints.NotNull` | `grep -rn "javax.validation" libci-console/src/main/java` |
| `[类型不匹配]` `@GitCommitSha` 标在 `Long` 字段 | 约束只接 `String`，校验器抛 `UnexpectedTypeException` | 字段改 `String` | 看注解所在字段声明类型 |
| `[类型不匹配]` `@Size` 标在 `Boolean` 字段 | 校验器报类型不支持 | 布尔用 `@NotNull` | 看 `@Size` 所在字段类型 |
| `[语义反选]` Validator 里 `null` 返回 `false` | 可选字段被误判必填 | `null` 让行，交给 `@NotNull` | 看 `isValid` 首行 |
| `[语义反选]` `@Slug` 字段再叠不同上限的 `@Size` | 两处上限打架，命中哪个取决于校验顺序 | 上限只留在 `@Slug(max = ...)` | 同字段搜多个长度约束 |
| `[越权]` 只靠 `@Slug` 校验项目 id 后直接查库 | 合法格式不等于有权访问，可越权读他人项目 | 资源鉴权走 `*Authing.ensure` | 看端点方法体是否出现 `ensure(` |
| `[越权]` 新增约束时用前端传来的正则做 `Pattern` | 前端可放宽规则绕过字符集校验 | 规则写死在 `ValidateUtils` 并同步前端 | 看注解是否接收动态 pattern 参数 |
| `[静默失效]` Validator 只 `return false` 不写 violation | 前端收到空文案，无法定位违规字段 | 用 `ValidateUtils.reportViolation` | 看 `isValid` 的 `false` 分支 |
| `[静默失效]` Service 方法标了约束却没加 `@Validated` | 方法级校验不生效，非法值穿透 | 类上标 `@Validated`，或注入 `Validator` 显式调用 | 看服务类注解与 `Validator` 注入 |
| `[职责错位]` 用 `@lombok.NonNull` 当请求校验 | Bean Validation 不触发，非法值穿透 | 用 `jakarta` 约束 | `grep -rn "lombok.NonNull" libci-console/src/main/java/org/febit/libci/platform/console/model` |
| `[职责错位]` 同一表单既写 `@Pattern` 又写自定义约束 | 两套正则漂移，报错文案不一致 | 字符集只留自定义约束一处 | `grep -rn "@Pattern" libci-console/src/main/java/org/febit/libci/platform/console/model` 应为 0 |
