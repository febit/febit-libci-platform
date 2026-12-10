---
name: 前端规范
description: 写或改前端代码时先读，按改动层分流到 ts、vue、naiveui。覆盖文案与类型、页面与状态、组件与反馈的边界与读取顺序；不含后端改动、编码红线本身与视觉规范取值。
---

# 前端

> 入口：`ts` / `vue` / `naiveui` 三子域，按改动落点分流
> 定位：基建已成型，先找现成封装再自写；跨层命中按 vue → ts → naiveui 顺序读，跳过未命中层；设计意图见 [console-ui 设计](../../../doc/design/modules/console-ui.md)

## 不用它

- 后端 controller / service / repo → [java](../java/)
- 编码红线与命名规范 → [coding-vue-ts](../../guides/coding-vue-ts.md)
- 视觉规范与令牌取值 → [spec-libci-ui](../../libci-spec/ui.md)
- key 点分层级归属 → [i18n-keys](../../guides/i18n-keys.md)

## 子技能

- **[ts](ts/SKILL.md)** — 框架无关的类型与文案层
  进：加改 key / 批量改名 / 错误展示 → 漏进来则 key 串静默回退，同一错误两种语气
  不进：组件占位符切语言不更新 → 那是渲染期取值，去 naiveui
  去哪看：词条布局、双层合并、改名坑、文案规范

- **[vue](vue/SKILL.md)** — 页面、状态、路由、取数、构建、主题
  进：写页面 / 定布局 / 加路由 / 取数 → 漏进来则骨架错位、数据串台、%2F 匹配不到
  不进：组件契约与反馈 → 去 naiveui
  去哪看：框架归属、L0 到 L3 状态、数据源、构建矩阵

- **[naiveui](naiveui/SKILL.md)** — 组件契约、表格表单、反馈、着色
  进：用封装 / 写抽屉 / 发反馈 / 破坏确认 → 漏进来则权限、确认、loading 漏写，错误双重静默
  不进：取数与写操作 → 去 vue
  去哪看：状态机与状态、抽屉接线、反馈通道、tone 语义

## 自己验

- `cd libci-console-ui && ./scripts/verify.sh`：按脚本内 `PHASES` 顺序跑全部门禁阶段，任一失败即停
- 改文案后加跑 `./scripts/verify.sh i18n:audit`
