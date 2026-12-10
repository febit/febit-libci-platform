---
name: 布局与路由
description: 新增功能要定框架、加路由或套页面骨架时读。覆盖四大布局壳的归属判据、列表页骨架、路由约定与项目上下文装配；不含权限码语义与状态分层。
---

# 布局与路由

## WHAT

入口 `src/layouts/` 与 `src/router/index.ts`：布局壳按一级路由落位，路由决定落到哪个布局，布局决定页面能拿到哪套上下文。

| 布局壳              | 归属     |
|---------------------|----------|
| `LoginLayout`       | 认证     |
| `IndexLayout`       | 个人视角 |
| `ProjectHomeLayout` | 项目内   |
| `AdminAreaLayout`   | 平台运维 |

项目上下文由 `useProjectScope` 在 `ProjectHomeLayout` 装载：解析 `fullPath`、取简报、铺权限码。路由守卫只做登录态、管理员与上下文清理，不解析项目。

## WHEN

适合：

- 新增页面，先判该落在哪个框架
- 加路由、改路径、加导航入口
- 排查项目数据串台、骨架屏、跳转 404

不适合：

- 权限码与状态 Scope → [permission-and-state](permission-and-state.md)
- 组件与表格渲染 → [naiveui](../../naiveui/SKILL.md)
- 编码红线本身 → [coding-vue-ts](../../../../guides/coding-vue-ts.md)

## HOW

1. 判归属：要不要登录、是不是个人视角、要不要项目作用域或后台作用域
2. 加页面组件到对应 `src/views/<区>/`
3. 在 `src/router/index.ts` 对应一级路由的 `children` 加一条带 `name` 的记录
4. 在对应 Layout 的 `navGroups` 注册菜单项，否则侧边栏无入口
5. 需要标题语义化就加 `usePageTitle`
6. 列表页按骨架搭：页头、面板、工具栏、表格四段，顺序固定
7. 项目内跳转的字符串 path 形态见 SKILL.md 红线②

### 示例

项目内跳转：

```ts
router.push(`/projects/${fullPath}/-/pipelines/${p.id}`);
```

列表页骨架，节选自 `src/views/admin/Audit/index.vue`：

```vue
<section class="libci-page libci-audit-page">
  <PageHeader :title="t('feat.audit.title')" :desc="t('feat.audit.desc')" />
  <div class="libci-panel libci-panel--table">
    <LcTableToolbar :source="table">
      <LcTableToolbarFilter name="q">
        <NInput v-model:value="table.filters.q" clearable />
      </LcTableToolbarFilter>
    </LcTableToolbar>
    <LcTableView :columns="columns" :source="table" />
  </div>
</section>
```

## 参考

### 四大布局壳

| 框架 | 路由                        | 布局                | 场景                           |
|:-----|:----------------------------|:--------------------|:-------------------------------|
| A    | `/-/sign-in`                | `LoginLayout`       | 登录与认证，无导航壳           |
| B    | `/`                         | `IndexLayout`       | 个人视角，跨项目聚合           |
| C    | `/projects/:fullPath(.*)/-` | `ProjectHomeLayout` | 项目内，可调 `useProjectScope` |
| D    | `/admin`                    | `AdminAreaLayout`   | 平台运维，可调 `useAdminStore` |

C 与 D 是物理隔离的两个上下文，类型上不可混用。要在 D 看项目数据，走 D 自己的缓存，不借 C 的上下文。

### 页面骨架

| 元素   | 要求                           |
|:-------|:-------------------------------|
| 页头   | `PageHeader`，标题加面包屑     |
| 面板   | `.libci-panel--table` 包表格区 |
| 工具栏 | `LcTableToolbar` 放筛选与操作  |
| 表格   | `LcTableView` 必须占满弹性链   |

面板嵌在 `NTabs` 与 `NTabPane` 内时，两层都要 `flex: 1`。

### 新增页面必做

| 步骤                 | 漏了会怎样                           |
|:---------------------|:-------------------------------------|
| 加页面组件           | 路由指向不存在的模块，构建报错       |
| 路由表加 `name`      | 无法按名跳转，`router.push` 报找不到 |
| `navGroups` 注册菜单 | 页面可达但侧边栏无入口               |
| `usePageTitle`       | 标签页标题恒为默认值                 |

菜单项显隐由 `can(code)` 驱动，无权限的入口不渲染，而不是渲染成禁用。隐藏表达你不必知道它存在，禁用会把权限模型泄露给成员。

### 路由约定

| 约定           | 说明                                               |
|:---------------|:---------------------------------------------------|
| 资源与视图分隔 | `/-/`，仿 GitLab                                   |
| 项目路径       | `/projects/:fullPath(.*)/-/<section>`，可含 `/`    |
| transient 状态 | 放 query，如 `search` / `page` / `sort` / `filter` |
| 不进 URL       | 抽屉内部草稿等瞬时态                               |

### 守卫行为

| 条件                    | 动作                            |
|:------------------------|:--------------------------------|
| `auth.isExpired`        | `auth.logout()`，清脏 token     |
| 已登录未初始化          | `await bootstrapSession()`      |
| 未登录且非登录页        | 跳 `login`，带 `redirect` query |
| `meta.admin` 且非管理员 | 跳 `user-home`                  |
| 离开 `/projects/`       | `projectStore.reset()`          |
| 离开 `/admin`           | `admin.leave()`                 |

### 项目上下文装配

`useProjectScope` 是模块级单例：首个调用方建立 watch，之后所有调用方共用同一份 store，`resolving` 只反映首个调用方的装载态。

1. 监听 `route.params.fullPath`
2. `ProjectsApi.getByFullPath` 取简报，写 `projectStore`
3. `ProjectMembershipsApi.myMembership` 取成员权限，铺平后并入 permission store
4. 切换项目时用序号丢弃在途请求的旧结果，并先还原进入作用域前的全局码
5. `resolving` 为真时渲染骨架，`brief` 提供当前项目，`can` 委托权限 store 判定

失败走 `notifyError(e)`，不留半装配状态。

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 页面加完不注册 `navGroups` | 静默失效：侧边栏无入口，用户以为没上线 | 在对应 Layout 注册 | 手点侧边栏 |
| 抽屉状态塞进 URL | 职责错位：刷新后回到意外状态 | 瞬时态留组件内 | 看 query 是否出现抽屉字段 |
| 自己写 `watch(fullPath)` 取项目 | 职责错位：与编排重复，双请求与串台 | 用 `useProjectScope` | `grep -rn "getByFullPath" src` 应只在 scope 内 |
