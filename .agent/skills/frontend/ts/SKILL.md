---
name: 前端 TypeScript 层
description: 加文案、改 i18n key 或处理错误展示时读，职责是让词条只在一处归属并可查：命名空间收拢、双语同步、错误码到文案集中映射。缺任一项都表现为静默回退成 key 串；不含组件占位符形态与 key 点分层级判定。
---

# 前端 TypeScript 层

> 入口：`registerMessages` / `src/i18n/<ns>/{zh-CN,en-US}.ts` / `resolveErrorMessage`
> 定位：框架无关的文案层，词条按命名空间收拢，错误码到文案的映射只有一份；key 点分层级见 [i18n-keys](../../../guides/i18n-keys.md)

## 子技能

- **[i18n](references/i18n.md)** — 文件布局、双层合并、审计盲区、改名流程、文案规范
  进：加改词条 / 批量改名 / 写校验文案 → 漏进来则 key 串静默回退，改名漏半
  不进：错误码正向范式与枚举 → 去 [clean-code/errors](../../clean-code/references/errors.md)
  去哪看：审计项与盲区、批量改名三坑、文案角色分档

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:-----|:---------------|
| ① | 词条只放 `src/i18n/<ns>/{zh-CN,en-US}.ts`，经 `src/i18n/index.ts` 的 `registerMessages` 接线 | 新目录漏接线，整批词条静默丢失，界面显示 key 串 |
| ② | 加改 key 必须 `zh-CN` 与 `en-US` 同步 | 缺一半静默回退 key 串，不报错 |
| ③ | 改完跑 `./scripts/verify.sh i18n:audit`，再 `grep` 兜底 | 动态拼 key 与测试内引用不在审计视野 |
| ④ | 业务页不判 `error.code` 分支 | 新码无词条显示后端原始 message，同一动作两种语气 |
| ⑤ | 共享组件 i18n 默认占位符在渲染期取值 | 写进 `props.default` 后切语言不更新 |

## 决策

| 你的情况 | 用哪个 | 该新建抽象还是就地写 |
|:---------|:-------|:---------------------|
| 出现新文案 | `grep` 现有词条，有同义复用 | 就地加键；不要为单条文案建命名空间 |
| 语义位不够 | 扩 `hint` / `desc` / `confirm` 位 | 就地扩结构；不要新建词条文件 |
| 新增业务错误 | `error` 命名空间加同名键，同步 `errors.ts` | 就地扩 error；不要建错误专属空间 |
| 想新建命名空间 | 先判是否成套领域实体词条 | 何时不要：单条文案、一次性流程、页面名或组件名做顶层都就地；顶层是闭集 |
| 校验文案 | `validation` 命名空间 | 就地；不进 base |

## 坑

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 同一文案多页各建一份 | 职责错位：改一处漏一处，两处不一致 | 复用同 key 或 `@:` linked | `grep -rn "<文案>" src/i18n` 看命中数 |
| 一次性文案塞进 `base` / `cmp` | 职责错位：通用层污染，归属反查失效 | 留所属实体命名空间 | `grep -rn "一次性" src/i18n/base` |
| 页面名当顶层命名空间 | 职责错位：顶层闭集被破坏，新增页面就改目录 | 按领域实体划分 | 看顶层目录名是否为页面名 |
| 无变体的 key 加 `.default` | 职责错位：通用值与专属值同体，分叉要拆两处 | 有变体才加 | `grep -rn "\.default" src/i18n` 对照有无变体 |
| 新词条写进 `zh-CN.ts` 后提交 | 静默失效：en 显示 key 串 | 同路径补 `en-US.ts` | 切 en-US 看该处 |

## 自己验

- `cd libci-console-ui && ./scripts/verify.sh i18n:audit`：缺 key、结构不一致、命名违规在此暴露
- `./scripts/verify.sh typecheck`：词条导入路径错在此暴露
- `grep -rn "<改动的 key>" src`：兜住动态拼 key 与测试内引用
