---
name: 前端 Vue 层
description: 写页面、定布局、加路由、接取数、声明端点、改主题、排查构建或做原型时读。职责是让新功能先落在正确的布局壳与状态 Scope，再按既有 composable 取数写数；不含组件契约、反馈通道与 i18n 文案落位。
---

# 前端 Vue 层

> 入口：`defineApi` / TableSource / `useMutation` / `useFetch` / `useProjectScope` / `src/layouts/` / `src/router/`
> 定位：四框架先定归属再套骨架，取数走 composable，状态按 L0 到 L3 分层

## 子技能

责任域七分。按「进」的失败信号命中，不按目录读。

- **[layout-and-routing](references/layout-and-routing.md)** — 四框架归属、页面骨架、路由、项目上下文
  进：新增功能漏定框架 → 页面落在错误布局壳，数据串台
  不进：权限门控与状态归属 → [permission-and-state](references/permission-and-state.md)

- **[permission-and-state](references/permission-and-state.md)** — `can` / `canAny`、brand 码、角色梯度、L0 到 L3
  进：门控或状态放错层 → 入口不可达或切项目串台
  不进：后端权限码语义 → [permissions](../../domain/permissions/SKILL.md)

- **[api-dsl](references/api-dsl.md)** — `defineApi` 工厂、类型四槽、编译期守卫、schema
  进：手写 `http.get` → 绕过类型守卫，读到 `undefined` 无报错
  不进：消费端点 → [data](references/data.md)

- **[data](references/data.md)** — 数据源、`useMutation`、`useFetch`、筛选栏
  进：列表取数或写操作 → 自己管 loading 时缓存与重试全失效
  不进：表格渲染 → [naiveui](../naiveui/SKILL.md)

- **[theme](references/theme.md)** — 令牌、尺度阶梯、无障碍
  进：写死色值或间距 → 切暗色不跟随
  不进：按钮着色语义 → [naiveui/action-button-theme](../naiveui/references/action-button-theme.md)

- **[build](references/build.md)** — 环境矩阵、构建命令、Devkit 门控
  进：产物行为与本地不一致 → 环境开关散落
  不进：测试分档 → [testing/frontend](../../testing/references/frontend.md)

- **[prototyping](references/prototyping.md)** — 用 `Source` 造数据、五态呈现
  进：后端未就绪要跑原型 → 只造 success 时空态错误态漏测
  不进：正式端点 → [api-dsl](references/api-dsl.md)

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:-----|:---------------|
| ① | `columns` 用 `computed` | 每次渲染重建数组，列宽与筛选态抖动 |
| ② | 跳 `/projects/:fullPath/...` 用字符串 path | 地址栏出现 `%2F`，路由匹配不到 |
| ③ | 框架 C 与 D 不共享 L1 与 L2，切项目按 `fullPath` 重建 L2 | 无报错，页面显示上一个项目的数据 |
| ④ | 取数重试写在 composable，组件不直连 `axios` 或 `fetch` | 缓存、重试、loading 全失效 |

> `.vue` 导入后缀与字段传 getter 的权威在 [coding-vue-ts](../../../guides/coding-vue-ts.md)；v-model 契约、权限码拼接、新增页注册侧边栏的权威在 [spec-libci-ui](../../../libci-spec/ui.md)，本 skill 不复述。

## 决策

| 你的情况 | 用哪个 | 该新建抽象还是就地写 |
|:---------|:-------|:---------------------|
| 新增功能 | 先定框架 A/B/C/D 再套骨架 | 新建：出现第五种框架才加布局壳；不要：同框架照既有页就地 |
| 列表取数 | 现成 TableSource | 新建 composable：同一取数加写编排被多页复用；不要：单页就地用现成 source |
| 一次写操作 | `useMutation` | 新建 composable：多页复用同一写流程；不要：单页就地，不自己管 loading |
| 只读一次 | `useFetch` | 新建：无；不要：单页就地，不包 composable 也不写裸 `try` |
| 新增状态 | 先判 Scope L0 到 L3 | 新建 store：跨页共享且 L1 / L2 既有档放不下；不要：页面内能派生就留 L3 |
| 新增端点 | `defineApi` 加工厂 | 新建：新领域建 `src/api/<域>.ts`；不要：同领域就地加进现有文件 |

## 坑

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 表格容器链缺 `flex: 1` 与 `min-height: 0`，`NTabs` 未逐层补 | 职责错位：高度塌为 0 | 按 [spec-libci-ui](../../../libci-spec/ui.md) 补祖先链 | 看表格区是否空白 |
| 在 D 里调 `useProjectScope` 取项目 | 职责错位：后台无项目作用域，取到空或旧数据 | D 侧自己按 id 取数 | 切到 D 看项目数据是否串台 |

## 自己验

- `cd libci-console-ui && ./scripts/verify.sh typecheck`：路由与 `Source` 类型错在此暴露，早于 build
- 带层级路径跳转后看地址栏：出现 `%2F` 即用了对象式 path
- 新增页面后手点侧边栏：`navGroups` 未注册时页面不可达
