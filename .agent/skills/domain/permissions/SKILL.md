---
name: 权限模型
description: 写或改端点准入、访问点、前端权限门控时读。职责是准入注解、资源实例鉴权、权限码拼接与判定；登录认证与数据行过滤不在本 skill。
---

# 权限模型

> 入口：`@Permissions.*` 与 `@AnonymousApi`，后端 `Access` 枚举，前端 `domain/permission.ts`
> 定位：注解管端点准入，`*Authing` 管资源实例，权限码由 `AccessVO` 拼出，项目判定唯一委托 `permissionStore.canInProject`
> 不用它：登录与令牌 → `libci-boot` 模块；项目动态与审计 → [activities](../activities/SKILL.md)

## 子技能

- **[访问点与权限码](references/permissions.md)** — 访问点枚举、端点注解、`AccessVO` 下发、权限码拼接与判定
  进：新增访问点、给端点选注解、写前端门控
  不进：资源实例判定 → [运行时鉴权](references/authing.md)
- **[运行时鉴权](references/authing.md)** — `*Authing` 组件、`ensure` 与 `has`、缓存、非 HTTP 通道鉴权
  进：给端点加资源级阻断、新增受保护资源、非 HTTP 通道鉴权
  不进：访问点定义 → [访问点与权限码](references/permissions.md)

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:--|:--|
| ① | 访问点在 `libci-common` 的 `domain/access` 枚举里加，前端不编造权限码 | 拼出的权限码不在 `permissionStore.codes`，门控恒 false |
| ② | 端点须有方法级 `@Permissions.*`，或类 / 方法标 `@AnonymousApi` | 请求被拒，日志 `Missing permission`，解析结果 `FORBIDDEN_ABSENT` |
| ③ | 资源级阻断用 `ensure` | 手写 `has` 加抛错时错误码与 `ACCESS_DENIED` 不一致 |
| ④ | 隐藏成员关系时用 `*_NOT_FOUND`，不用 403 | 非成员得到 403，等于确认资源存在，可被枚举 |
| ⑤ | 项目级判定唯一权威是 `permissionStore.canInProject` | 各 store 自实现项目判定，`project:this:` 未解析即恒 false |
| ⑥ | `project:this:*` 无项目上下文一律 false | 放行通用权限集即越权读他人项目 |

## 决策

| 你的情况 | 用哪个 | 该新建抽象还是就地写 |
|:--|:--|:--|
| 项目区端点 | `@Permissions.BasicUser`，资源级再 `ensure` | 就地 |
| 仅超管端点 | `@Permissions.Admin` | 就地 |
| 维护区端点 | `@Permissions.Admin` 与 `@Permissions.Maintenance` 叠加 | 就地，两者是 OR |
| 匿名可达端点 | `@AnonymousApi` | 就地，不新增匿名权限项 |
| 前端按权限显示按钮或菜单 | 项目页 `useProjectScope().can(ProjScope.Xxx)`，后台 `AdminScope.Xxx` | 就地，权限码从常量表取 |
| 访问点不存在 | 后端 `Access` 枚举加常量，重新发布 | 新建访问点，不写前端字面量 |

## 自己验

- `grep -rn "@Permissions\.\|@AnonymousApi" libci-console/src/main/java/org/febit/libci/platform/console/api`：逐 mapping 核对注解块，`Admin` / `Maintenance` 叠加时注解数会多于 mapping 数，不用数量比对
- `cd libci-console-ui && pnpm test -- src/domain/permission.test.ts src/domain/project-scopes.test.ts src/domain/admin-scopes.test.ts src/stores/permission.test.ts src/stores/access.test.ts src/test/permission-code-guardrails.test.ts`：拼接、常量值、fail-closed 与散落字面量在此守护
- `grep -rn "\.ensure(" libci-console/src/main/java/org/febit/libci/platform/console/api`：确认位于方法体首行
