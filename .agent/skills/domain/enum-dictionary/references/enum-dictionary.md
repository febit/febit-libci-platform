---
name: 枚举形态与字典
description: 写或改枚举取值、前端字典时读：枚举形态、wire 值、ENUMS 与枚举组件契约。
---

# 枚举形态与字典

## WHAT

接口 `org.febit.lang.IEnumNameValued`：外部库 febit-lang 的枚举契约，extends `Valued<String>`。`getValue()` 默认返回 `name()`，自定义时用字段承载值并由 `@JsonValue` 输出。直接 `implements Valued<String>` 的旧枚举，如 `GitEventKind`，同样满足本 skill 约定。
前端字典 `ENUMS`：`libci-console-ui/src/components/meta/enums.ts` 导出的命名空间对象，外层 key 为域内字典名，value 为 `EnumItem` 表。枚举字典内层 key 为后端常量名，布尔字典统一用 `T` / `F`。
接口 `EnumItem`：`libci-console-ui/src/domain/enums.ts` 导出，`label: () => string` 与可选 `value` / `asTag` / `theme` / `color` / `icon` / `iconColor`。`value` 是 key 对应的真实值，类型 `string | number | boolean`。
组件 `EnumSelect` / `EnumDisplay` / `EnumDot` / `EnumRadio`：`libci-console-ui/src/shared/components/enum/` 下的字典组件，props 见「组件契约」。`ColorTag` 在 `shared/components/ui/`，只按文本哈希取色，不读字典。
工具 `enumLabel(options, value, fallback = "")`：与 `EnumItem` 同文件导出。`value` 为空返回 `fallback`，字典缺该 key 时返回 `value` 本身。

## WHEN

- 适合：新增枚举、给域枚举加值、前端展示枚举
- 不适合：私有常量集合，不进 JSON，无展示 → 直接 `static final`
- 不适合：访问点 → [permissions SKILL.md](../../permissions/SKILL.md)；项目动态类型 → [activities SKILL.md](../../activities/SKILL.md)

## HOW

1. 选形态：裸枚举 / 携数据 getter / fluent getter，判据见「形态选择」
2. 实现 `IEnumNameValued`，常量名用 UPPER_SNAKE
3. 定 wire 值：默认 `name()`；要与常量名不同时加字段与 `@JsonValue`
4. 需按字符串反序列化：`Maps.mappingMultiKeys(values(), X::name)`；兼容 wire 值就多传 `X::getValue`，后传 mapper 覆盖先前同名 key，再提供 `@JsonCreator` 静态 `of`
5. 补前端：在 `components/meta/enums.ts` 定义 `const XXX = { ... } as const satisfies Record<Xxx, EnumItem>`，每项 `label: L(...)`，再登记进导出的 `ENUMS`。词条位置见「前端字典结构」
6. 选组件：可编辑用 `EnumSelect` / `EnumRadio`，只读用 `EnumDisplay` / `EnumDot`
7. 加守护：`components/meta/enums.test.ts` 断言顶层命名空间与 `label` 契约，`EnumSelect.test.ts` 断言组件契约；漏项由 `satisfies` 经 `pnpm run typecheck` 兜住

### 示例

形态 A，节选自 `../../../../../libci-common/src/main/java/org/febit/libci/platform/common/domain`：

```java
public enum GitRefKind implements IEnumNameValued {
  BRANCH,
  TAG,
  ;
}
```

形态 B，节选自 `../../../../../libci-common/src/main/java/org/febit/libci/platform/common/domain`：

```java
@lombok.Getter
public enum ProjectSpaceRole implements IEnumNameValued {
  OWNER(3, SpaceAccess.VIEW, SpaceAccess.CREATE_PROJECT),
  USER(0, SpaceAccess.VIEW),
  ;
  private static final Map<String, ProjectSpaceRole> MAPPING =
      Maps.mappingMultiKeys(values(), ProjectSpaceRole::name);
  @JsonCreator
  public static ProjectSpaceRole of(String value) {
    return MAPPING.get(value);
  }
}
```

形态 C，节选自 `../../../../../libci-common/src/main/java/org/febit/libci/platform/common/domain`：

```java
@lombok.Getter
@Accessors(fluent = true)
@lombok.RequiredArgsConstructor
public enum ProjectActivityType implements IEnumNameValued, OperationType {
  PIPELINE_FAILED(ProjectActivityObjectType.PIPELINE, OperationAction.EXECUTE,
      OperationOutcome.FAILURE, OperationSeverity.CRITICAL),
  ;
  private final ProjectActivityObjectType objectType;
  private final OperationAction action;
  private final OperationOutcome outcome;
  private final OperationSeverity severity;
}
```

## 参考

### 形态选择

| 形态 | 用于 | 代价 |
|:--|:--|:--|
| A 裸枚举 | 只需具名常量，wire 值即常量名 | 无附加元数据 |
| B 携数据 | 常量带等级、权限集，需静态工具 | 常量声明变长 |
| C fluent | 需要 `type.severity()` 直读字段 | 与 B 的 getter 风格不同，同域内须统一 |

三形态默认 wire 值都是 `name()`；wire 值与常量名不同不属于形态差异，按第 3 步加 `value` 字段与 `@JsonValue`，并让 `of` 的 mapper 覆盖该值。
形态 B 常配静态集合、`level` / `accesses` 字段与静态工具 `higher` / `has`，按需增删。

### 前端字典结构

- `ENUMS.<dict>` 的 key 是域内字典名，如 `activityType` / `projectRole` / `projectSpaceRole` / `ciVariableScope` / `gitRefKind`
- 枚举字典 key 是后端常量名；布尔字典一律用 `T` / `F` 并在项内带 `value: true|false`
- `value` 字段映射到不同真实值，`EnumSelect` 负责双向转换；`EnumRadio` 只提交 key，字典项带 `value` 时不要用它承载真实值
- `label` 由 `L(ns, key)` 绑定 `enum.<ns>.<key>`，词条在 `libci-console-ui/src/i18n/enum/zh-CN.ts` 与 `en-US.ts`，缺失时返回 key 路径
- 全量 key 清单以 `components/meta/enums.ts` 为准；`components/meta/enums.test.ts` 断言顶层命名空间集合、每项 `label()` 的 key 路径、`T` / `F` 的 `value: true|false`、品牌项的 `icon` 与 `iconColor`

### 组件契约

| 组件 | 用途 | model | 关键 props |
|:--|:--|:--|:--|
| `EnumSelect` | 下拉，单值或多值 | `defineModel`，值与 `EnumItem.value` 双向转换 | `options` / `multiple` / `clearable` / `filterable` / `placeholder` / `disabled` / `size` / `renderLabel` / `renderTag` |
| `EnumDisplay` | 只读展示，按 `asTag` 自动选标签或文本 | 无 | `options` / `value` / `size` / `bordered` / `round` / `closable` / `iconSize` |
| `EnumDot` | 状态色点 | 无 | `options` / `value` / `label` / `size`，数字像素 / `solid` |
| `EnumRadio` | 单选组 | `defineModel`，值即字典 key，不做 `value` 转换 | `options` / `disabled` / `name` / `size` |
| `ColorTag` | 彩色标签容器，颜色由文本哈希派生 | 无 | `label` / `size` / `round` / `bordered` |

`renderEnumDisplay(options, value, opts)` 是 `EnumDisplay` 的 `h()` 包装，供 `EnumSelect` 默认 tag 渲染等非模板场景复用；`EnumDot` 自带色点渲染，不复用它。

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| 常量值改小写，`of` 仍按 `name()` 建映射 | 客户端回传 `view` 解析为 null，后续 NPE | `Maps.mappingMultiKeys(values(), X::name, X::getValue)` 两种 key 都收 | `grep -rn "Maps.mappingMultiKeys" libci-common/src/main/java/org/febit/libci/platform/common/domain/` 看 `of` 的 mapper 是否覆盖承载值字段 |
| 带 `value` 的字典用 `EnumRadio` | 提交的是 key，与后端真实值不等 | 用 `EnumSelect`，或让 key 本身是 wire 值 | `grep -rn "EnumRadio" libci-console-ui/src` 看绑定字典项是否带 `value` |
| 字典项标 `as Record<Xxx, EnumItem>` | 漏项不报错，页面显示原值 | 用 `as const satisfies Record<Xxx, EnumItem>` | `grep -rn "as Record<" libci-console-ui/src/components/meta/enums.ts` 看声明是否 `satisfies` |
| 只改后端枚举，未同步 `ENUMS` 或 `i18n/enum` | 前端缺 key，切语言显示 key 路径 | 同提交补字典项与两份词条 | `cd libci-console-ui && pnpm run typecheck && pnpm run i18n:audit` |
| 手搓 `NSelect` 配 `Object.entries(ENUMS.x)` | 丢 `asTag` / `theme` / `icon`，与别处样式不一致 | 用 `EnumSelect` / `EnumDisplay` | `grep -rn "Object.entries(ENUMS" libci-console-ui/src` |
| 模板里直接渲染 `item.label` | `label` 是函数，渲染函数源码或空白 | 调 `label()`，或交给枚举组件 | `grep -rn "\.label\b" libci-console-ui/src/views` 看是否漏调 `()` |
| 引用不存在的 `ENUMS` 字典名 | `enumLabel` 收到 undefined，回退原始 key | 用已登记的字典名 | `grep -rn "enumLabel(" libci-console-ui/src` 对比 `ENUMS` 里的字典名 |
