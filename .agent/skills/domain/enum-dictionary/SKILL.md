---
name: 枚举与字典
description: 写或改枚举取值、前端字典时读。职责是形态选择、wire 值契约与 ENUMS 字典对齐；访问点与项目动态类型各有专门 skill。
---

# 枚举与字典

> 入口：接口 `org.febit.lang.IEnumNameValued`，前端字典 `ENUMS` 在 `libci-console-ui/src/components/meta/enums.ts`
> 定位：常量名是字典 key，默认也是 wire 值；新增取值同步后端枚举、字典与词条，判定与渲染代码不改
> 不用它：访问点 → [permissions](../permissions/SKILL.md)；项目动态类型 → [activities](../activities/SKILL.md)

## 子技能

- **[枚举形态与字典](references/enum-dictionary.md)** — 形态、`@JsonCreator` 装配、`ENUMS` 与枚举组件契约
  进：新增枚举、给枚举加值或元数据、前端展示枚举
  不进：私有常量集合且不入 JSON → 直接 `static final`

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:--|:--|
| ① | 枚举常量名即 `ENUMS.<dict>` 的 key，也是默认 wire 值，不改名 | 前端显示原始 key，历史 JSON 反序列化失败 |
| ② | 展示走 `enumLabel`，选值走 `EnumSelect` 系列 | 文案硬编码中文，i18n 缺失，标签色与别处不一致 |
| ③ | 新增取值须同步后端常量、`ENUMS`、`i18n/enum` 各语言词条 | `enumLabel` 回退常量名，页面出现 `PIPELINE_FAILED` |
| ④ | `EnumSelect` / `EnumRadio` 用裸 `v-model` | Vue 警告 `Missing required prop: "modelValue"`，选值不落 |
| ⑤ | 枚举不承载凭据 | 字典随前端包下发，凭据可被读取 |

## 决策

| 你的情况 | 用哪个 | 该新建抽象还是就地写 |
|:--|:--|:--|
| 只需具名常量，无附加数据 | 裸枚举 `implements IEnumNameValued` | 新建枚举 |
| 常量携带等级、权限集等元数据 | getter 与构造参数，需要时加静态工具 | 新建枚举，工具挂枚举 |
| 需要 `type.severity()` 这类直读字段 | `@Accessors(fluent = true)` | 就地，跟随同域枚举风格 |
| 已有域枚举加一个取值 | 就地加常量，写法见 reference | 就地，不新开枚举 |
| 一个常量要按多个 key 解析 | `Maps.mappingMultiKeys(values(), X::name, X::getValue)` | 就地 |
| wire 值要与常量名不同 | 字段加 `@JsonValue` 与 `@JsonCreator` | 就地在枚举内，不改常量名 |

## 自己验

- `cd libci-console-ui && pnpm test -- src/components/meta/enums.test.ts src/shared/components/enum/EnumSelect.test.ts`：顶层命名空间、`label` 契约与组件契约在此守护
- `cd libci-console-ui && pnpm run typecheck && pnpm run i18n:audit`：`satisfies Record<Xxx, EnumItem>` 抓漏项，`enum.*` 文案缺口在此暴露
- `grep -rn "@JsonValue" libci-common/src/main/java/org/febit/libci/platform/common/domain/`：每个命中确认 `of` 按同一值映射
