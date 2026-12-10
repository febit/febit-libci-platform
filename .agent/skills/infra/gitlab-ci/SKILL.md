---
name: CI 配置组织
description: 写或改 .gitlab-ci.yml 与 .libci/** 时读。职责是 CI 配置的分层、复用机制、准入与命名；具体构建命令归 libci-console-ui/scripts/verify.sh、Gradle、pnpm、docker/build.sh，不在本 skill。
---

# CI 配置组织

> 入口：`.gitlab-ci.yml`　`.libci/**`
> 定位：按职责分层组织流水线配置，引用单向，入口只装配与准入，场景只声明触发与作业，环境基类只放运行环境
> 不用它：具体检查与构建命令 → `libci-console-ui/scripts/verify.sh`、Gradle、pnpm、`docker/build.sh`；运行排障 → Runner 与作业日志

## 子技能

- **配置布局** — 是什么：`.libci/` 目录、文件职责与命名
  - 何时用：新增场景、环境基类、函数库前定位文件，核对入口写法
  - 何时不用：判断该不该分层
  - 去哪看：[references/libci-layout.md](references/libci-layout.md)

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:-----|:---------------|
| ① | 场景文件不写 `workflow` | 非保护分支也建流水线，`grep -nE "^workflow:" .libci/rules/*.yml` 有输出 |
| ② | 作业只 `extends` 一个环境基类 | 作业 image 不是 `.jvm-api` 的 `eclipse-temurin:25-jdk-noble`，后项覆盖前项 |
| ③ | 环境基类之间不互相继承 | 改 `.jvm-api` 的 cache 后 `.docker` 同时变，作业 extends 看不出影响面 |
| ④ | 文件内规则集合用 anchor 加 `<<` | 作业在预期 ref 上不跑或多跑，规则来源不可见 |
| ⑤ | 函数库片段只定义函数 | `!reference` 把动作插进每个 `before_script`，apt 安装重复执行 |
| ⑥ | 以路径直接执行的文件为 `100755` | `Permission denied`，`git ls-files -s .libci/devkit` 显示 `100644` |

## 决策

| 你的情况 | 用哪个 | 该新建抽象还是就地写 |
|:---------|:-------|:---------------------|
| 同一文件多作业共享规则 | `.with-rules` anchor 加 `<<` | 就地，不新建隐藏 job |
| 跨文件复用运行环境 | `extends` 单一环境基类 | 新建环境基类，同镜像同缓存不新建 |
| 把 shell 函数插进数组 | `!reference [ .gradle, lib ]` | 就地，不新建脚本文件 |
| 新触发场景 | `.libci/rules/check.yml` 同形态新文件 | 新建场景，同触发条件并入现有场景 |
| 入口堆了具体作业 | 下沉到 `.libci/rules/*.yml` | 就地改文件归属，不新建模板 |
| 新工具链函数组 | `../../../../.libci/lib/01.fn.yml` 新片段 | 新建函数组，单次命令写在 `script` |

## 坑

| 反例 | 你会看到 | 正确做法 |
|:-----|:---------|:---------|
| `cache.paths` 按 `before_script` 的 cwd 写 | `.pnpm-store` 未在 `$CI_PROJECT_DIR` 下命中，依赖反复重装 | 从项目根写路径 |
| 以为 `before_script` 的 `cd` 不影响 `script` | `enter_ui` 后 `script` 已在 UI 目录执行 | 显式 `cd`，或利用 `enter_ui` 的 cd |
| 用 `needs` 表达依赖 | 绕过 stage 门控，依赖图与阶段序不一致 | 用阶段顺序表达依赖 |

## 自己验

- `git ls-files -s .libci/devkit gradlew docker/build.sh libci-console-ui/scripts/verify.sh`
- `grep -nE "^workflow:" .libci/rules/*.yml` 应无输出
- `grep -nE "needs:|extends: \[" .libci/rules/*.yml` 应无输出
