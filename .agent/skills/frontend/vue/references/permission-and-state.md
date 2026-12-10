---
name: 权限门控与状态分层
description: 加权限门控或判状态该放哪一层时读。覆盖 `can` 与 `canAny` 的判定入口、brand 码护栏、角色梯度与 L0 到 L3 状态 Scope；不含后端权限码语义。
---

# 权限门控与状态分层

## WHAT

入口 `useProjectScope`、`useAccessStore` 与 `src/stores/permission.ts`。权限门控决定某个动作出不出现，看权限码；状态 Scope 决定数据放在哪一层，看生命周期。
门控按上下文分：当前项目组件经 `useProjectScope().can(code)`；无项目上下文或平台码才走 `useAccessStore().can(code)`。真正的判定在 `can`、`canAny`、`canAll` 与 `canInProject`。
权限码是 brand type，`MemberCode` 与 `AdminCode` 混用即编译报错。项目内码取 `ProjScope`，平台码取 `AdminScope`，都由常量表铺平。
状态按层级归档：L0 应用、L0.5 瞬时、L1 上下文、L2 资源、L3 组件本地。层放错表现为数据串台或入口不可达。

## WHEN

适合：

- 给侧边栏项、按钮、表格列加门控
- 判一份新状态该进 store 还是留组件
- 排查切项目后数据串台、写了看不到、权限不生效

不适合：

- 后端权限码的语义与铺平格式 → [permissions](../../../domain/permissions/SKILL.md)
- 项目上下文装配 → [layout-and-routing](layout-and-routing.md)
- 崩溃与降级策略 → [reliability](../../../../guides/reliability.md)

## HOW

1. 取码：从 `ProjScope` 或 `AdminScope` 取常量，不写字面量
2. 判显隐：`can(code)` 为假即不渲染，不改成 `disabled`
3. 组合：store 侧用 `canAny` 与 `canAll`；按钮侧把码交给 `ActionButton` 的 `can`，任一命中再开 `canAny`，契约见 [naiveui/components](../../naiveui/references/components.md)
4. 落状态：先问生命周期，跨页面才进 store，页面内能派生就不建
5. 写后失效：只失效相关 L2，其余靠 realtime 同步
6. 只读态：`permission.setReadonly(true)` 后 `can` 一律为假，页面据此降级

### 示例

项目内判定，节选自 `src/composables/useProjectScope.ts`：

```ts
function can(code: MemberCode): boolean {
  return permission.canInProject(projectStore.projectId, code);
}
```

门控按钮形态见 [naiveui/components](../../naiveui/references/components.md) 的 `ActionButton` 段，本文件不重复片段。

## 参考

### 判定入口

| 入口                            | 语义                                                                |
|:--------------------------------|:--------------------------------------------------------------------|
| `useProjectScope().can(code)`   | 当前项目组件的唯一入口，委托项目权限判定                            |
| `useAccessStore().can(code)`    | 无项目上下文或平台码的入口，按前缀分发：`admin:` 走 admin store     |
| `can(code)`                     | 单个码，驱动显隐                                                    |
| `canAny(codes)`                 | 任一命中                                                            |
| `canAll(codes)`                 | 全部命中                                                            |
| `canInProject(projectId, code)` | 无项目上下文时 `project:this:` 直接 false，否则原样比对             |

`useAccessStore` 的入参是 `string`，内部用 `memberCode` 或 `adminCode` 归一；模板里传字面量也能跑，拼错不会报错，靠常量表与单测守。
平台侧只判前缀与进入态：`useAdminStore().can` 要求已 `enter` 且码以 `admin:` 开头，不区分具体码，后台内细粒度门控由页面自己判。

无权限即不渲染。侧边栏项、按钮、表格列都按 `can` 决定是否出现，最小暴露面。

### 码的形态

| 类型       | 形态                                                      | 来源                                       |
|:-----------|:----------------------------------------------------------|:-------------------------------------------|
| 项目内     | `project:this:<value>`，非 `PROJECT` 资源域加资源域前缀    | `ProjScope`，由 `toProjMemberCodes` 铺平   |
| 项目内角色 | `project:this:role:<role>`                                | `roleToCode(role)`                         |
| 平台       | `perm:` 权限码与 `admin:<模块>:<value>` 后台态             | `AdminScope`，memberCode 与 adminCode 混表 |

`memberCode` 与 `adminCode` 会把码转小写，字面量拼错不会报错，只会静默失效，故一律走常量表。`project:this:` 是占位作用域，由 `canInProject` 的项目上下文守卫保证，判定时不做 id 替换。

### 角色梯度

展示用梯度：`VIEWER` 0、`DEVELOPER` 1、`MAINTAINER` 2、`OWNER` 3。动作权限取角色各自的 `accesses` 集合，前端不用梯度推断。

| 规则       | 说明                                                                       |
|:-----------|:---------------------------------------------------------------------------|
| 导航可见性 | 框架加门控码双重决定，D 的项在 B、C 永不出现                               |
| 项内可见   | 每项绑一个 `code`，为假即不渲染                                            |
| 角色差异   | 由角色 `accesses` 集合决定，如删除项目仅 `OWNER` 有 `ProjectAccess.DELETE` |

管理员不等于项目 Owner。平台管理员在 D 拥有运维项，与任何项目角色无关。角色是账号在某项目内的关系，同一人可在 A 项目是 Owner、B 项目是 Viewer。越权由后端与 `canInProject` 判定，UI 不依赖本地角色推断。

### 状态 Scope

| Scope       | 内容                                                                 | 生命周期         |
|:------------|:---------------------------------------------------------------------|:-----------------|
| L0 应用     | auth、权限码、词典、brand、realtime 总线、feedback 宿主、主题与 i18n | 整个应用         |
| L0.5 瞬时   | 抽屉与对话框临时态，realtime 订阅跟随浮层                            | 浮层关闭即销毁   |
| L1 上下文   | 框架隔离：B 切换器、C 项目、D 运维，互不共享                         | 进入至退出框架   |
| L2 资源     | 项目内实体 store，以 `fullPath` 为 key                               | 显式失效或切项目 |
| L3 组件本地 | 表单草稿、本地 UI 态                                                 | 组件卸载即弃     |

L1 物理隔离是用户态与运维态隔离的根基。L2 以 `fullPath` 寻址，同一项目在 C 与 D 各持一份缓存。

### 持久化与失效

- 持久化只允许 auth 与 session 走 `pinia-plugin-persistedstate`，其余不持久化
- 别在 L3 存应跨组件共享的数据，那是 L2
- 写操作成功后只失效相关 L2，其余视图经 realtime 同步

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| `if (role === "owner")` | 职责错位：角色不是权限机制，换人换项目即错 | `can(ProjScope.Xxx)` | `grep -rn "role ===" src --include=*.vue` |
| 前端自造权限码 | 静默失效：后端没有该码，`can` 恒假，按钮永不出现 | 查 `AccessVO` 后加进常量表 | 对照后端 `AccessVO` |
| `AdminCode` 传给 `permission.canInProject` | 类型不匹配：brand type 编译报错 | 改走 `useAccessStore().can` 按前缀分发 | `./scripts/verify.sh typecheck` |
| `:can-any="codes"` 传数组 | 类型不匹配：`canAny` 是布尔开关 | `:can="codes" :can-any="true"` | `./scripts/verify.sh typecheck` |
| 以为后台按钮按具体 `AdminScope` 逐码校验 | 语义反选：平台侧只判前缀与进入态 | 需要逐码时页面内自行判定 | 换一个未授权的 `AdminScope` 值试按钮 |
| 多码数组配 `can` 却以为任一命中 | 语义反选：`can` 默认要求全部命中，按钮长期不出现 | 需要任一命中时显式开 `canAny` | 用只拥有其中一个码的账号试 |
| 把项目实体存进 L1 | 职责错位：切项目不重建，显示上一个项目数据 | 放 L2，按 `fullPath` 寻址 | 切两个项目对比首屏 |
| 用 `localStorage` 存筛选条件 | 职责错位：违背只持久化 auth 的约束 | 放 query 或组件内 | `grep -rn "localStorage" src/stores` |
