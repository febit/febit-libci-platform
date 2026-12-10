---
name: 代码约定：Vue 3 与 TypeScript
description: Vue 3 + TS 的跨项目红线与类型/风格约定。
---

# 代码约定：Vue 3 与 TypeScript

> 跨项目成立的 Vue 3 与 TS 红线。相邻：[code-comment](code-comment.md) 注释、[coding-java](coding-java.md) 后端同口径

## 一、通用 Vue/TS 红线：跨项目成立

1. **Teleport 内容用非 scoped 样式**：渲染到 body 的内容脱离 scoped 子树，`h()` 元素不带 `data-v`；写非 scoped 全局
   `<style>` 加项目前缀。主题覆盖同理用组件内非 scoped `<style>`，不在 scoped 块用 `:global()` 变体。
2. **门控决策 prop 的传法**：模板内直接传 `computed` 值；仅在渲染之外被捕获时传 getter `() => v`，否则固化成快照。
3. **破坏性操作须 confirm**：删除 / 移除 / 归档级联等二次确认，写明对象；文案见 [i18n-keys](i18n-keys.md)。
4. **插槽名必须确认**：Vue 对不存在的具名插槽静默丢弃内容，使用组件前核对插槽名。
5. **取数源不自动触发首屏**：分页 / 列表取数组合须显式 `onMounted(reload)`；无自动加载的网格 / 卡片 / 下拉同样显式挂载重载。
6. **大列表虚拟滚动**：只渲染可视区，用虚拟滚动 + `shallowRef` 承载数据。
7. **渲染稳定性**：`v-for` 用业务 id 作稳定 `key`；`:class`/`:style` 就近写在模板里，仅复用、含运算或高频 prop 时抽 computed；
   `v-if` 与 `v-for` 不共元素，频繁切换用 `v-show`。
8. **原生 HTML 控件禁用**：用设计系统组件库；设计系统无对应封装时，允许隐藏文件选择器，由按钮触发，须带 `ref` 与 `accept`。
9. **图标 prop 值须 import**：模板标签可自动注册；`:icon="X"` 与 `h(X)` 必须显式 import。
10. **import `.vue` 带后缀**：缺后缀编译失败。

## 二、类型与风格

> 工具链已强制的配置项不在此重复：TS strict、花括号、对象键引号与折行。

- 可空显式 `T | null`；非空断言 `!` 仅用于断言依据紧邻处。
- 类型护栏只引用不重定义，见 [ts skill](../skills/frontend/ts/SKILL.md)。
- 命名：`use` 前缀组合式函数、PascalCase 组件、事件 `kebab-case`、常量 `UPPER_SNAKE_CASE`。
- `<script setup lang="ts">`；`props` 只读不直改；`computed` 禁止副作用。
- 注释规范见 [code-comment.md](code-comment.md)，无复述 / 分段 / 裸 TODO。
