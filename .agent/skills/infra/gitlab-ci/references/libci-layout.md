---
name: 本仓 CI 配置布局
description: 新增或改 .libci 文件时读：目录职责、命名、入口写法、复用机制与反例。
---

# 本仓 CI 配置布局

## WHAT

CI 配置入口 `.gitlab-ci.yml` 与 `.libci/` 目录树。
组成：`lib` 函数库与环境基类，`rules` 场景，`templates` 环境文件，`devkit` 工具入口。
特性：按职责分层，引用单向，复用机制按作用域选择。

## WHEN

- 适合：新增或改场景、环境基类、函数库，定位文件与检查入口职责
- 不适合：写具体构建命令 → `libci-console-ui/scripts/verify.sh`、Gradle、pnpm、`docker/build.sh`；判断该不该分层 → [SKILL.md](../SKILL.md)

## HOW

1. 分层按对象归到对应文件：触发与作业进场景，镜像与缓存进环境基类，shell 函数进函数库，装配与准入进入口
2. 分清准入与触发：入口 `workflow` 决定该 ref 建不建流水线，场景 `rules` 决定作业跑不跑
3. 新场景在 `.libci/rules/check.yml` 同形态文件写 `.with-rules` 与作业，作业 `extends` 一个环境基类
4. 新环境在 `../../../../../.libci/lib/10.env.yml` 写镜像、缓存、变量与 `before_script` 装配清单
5. 新函数在 `../../../../../.libci/lib/01.fn.yml` 只定义函数，由环境基类用 `!reference` 插入并按清单调用
6. 入口只改四件事：`include`、`stages`、`default`、`workflow`
7. 新增以路径直接执行的入口，提交前确认文件模式是 `100755`
8. 不做专门重构，改到哪顺手收敛该处偏离

### 示例

入口，来自 `.gitlab-ci.yml`：

```yaml
include:
  - local: '.libci/lib/*.yml'
  - local: '.libci/rules/*.yml'

stages:
  - check
  - test
  - coverage
  - build
  - package

default:
  interruptible: true
  retry:
    max: 1
    when:
      - runner_system_failure
      - stuck_or_timeout_failure

workflow:
  rules:
    - if: $CI_PIPELINE_SOURCE == 'merge_request_event'
    - if: $CI_COMMIT_TAG =~ /^v\d/
    - if: $CI_COMMIT_BRANCH && $CI_COMMIT_REF_PROTECTED == 'true'
    - if: $CI_PIPELINE_SOURCE == 'web'
    - when: never
```

环境基类，来自 `../../../../../.libci/lib/10.env.yml`：

```yaml
.jvm-api:
  image: eclipse-temurin:25-jdk-noble
  variables:
    # Kept separate from the project .gradle; must never point at the project .gradle directory
    GRADLE_USER_HOME: $CI_PROJECT_DIR/.gradle-home
  cache:
    key:
      files:
        - gradle/libs.versions.toml
        - gradle/wrapper/gradle-wrapper.properties
    paths:
      - .gradle-home/caches
      - .gradle-home/wrapper
  before_script:
    - !reference [ .gradle, lib ]
    - ensure_git
    - init_gradle_home .libci/templates/gradle/gradle.properties
```

场景，来自 `.libci/rules/check.yml`：

```yaml
.with-rules: &with-rules
  rules:
    - if: $CI_PIPELINE_SOURCE == 'merge_request_event'
    - if: $CI_COMMIT_REF_PROTECTED == 'true'
    - if: $CI_COMMIT_TAG =~ /^v\d/
    - if: $CI_PIPELINE_SOURCE == 'web'

backend:lint:
  <<: *with-rules
  extends: .jvm-api
  stage: check
  script:
    - ./gradlew spotlessCheck
```

## 参考

### 目录

- `.gitlab-ci.yml` — 入口，include 装配、stages、default、workflow 准入
- `../../../../../.libci/lib/01.fn.yml` — 函数库，`.gradle` 与 `.pnpm` 两组 shell 函数
- `../../../../../.libci/lib/10.env.yml` — 环境基类，`.jvm-api` / `.console-ui` / `.devkit` / `.docker`
- `.libci/rules/check.yml` — 场景，merge 与 push 检查
- `.libci/rules/release.yml` — 场景，正式版发布
- `.libci/templates/gradle/` — 被 CI 复制进环境的文件
- `.libci/devkit` — 开发者工具入口，可执行
- `.libci/devkit-cli/` — devkit 的实现与单测

`include` 用 glob 引入 `lib/*.yml` 与 `rules/*.yml`，文件名数字前缀表层序，被引用者在前。
`stage` 是入口定义的全局阶段序，不是分类轴，一个场景的作业可以挂到不同 stage。

### 命名

| 位置 | 命名 | 说明 |
|:-----|:-----|:-----|
| 入口 | `.gitlab-ci.yml` | 装配、准入、阶段序 |
| 函数库文件 | `01.fn.yml` | functions 简写 |
| 环境基类文件 | `10.env.yml` | environment 简写 |
| 函数库片段 | `.gradle` / `.pnpm` | 构建工具链 |
| 环境基类 | `.jvm-api` / `.console-ui` / `.devkit` / `.docker` | 产物运行环境 |
| 场景文件 | `check.yml` / `release.yml` | 场景名 |
| 触发集合锚点 | `.with-rules` | 各场景统一角色名 |
| 作业 | `<作用域>:<动作>` | `backend:lint` / `console-ui:test` |

函数库片段按构建工具链分，环境基类按产物命名，片段名与环境基类名不交叉，片段名不带类型后缀。
锚点名跨文件不冲突，锚点在各自文件解析期展开，不为避冲突加场景前缀。

### 全局实践

| 实践 | 收益 |
|:-----|:-----|
| 触发条件用 `$CI_PIPELINE_SOURCE` / `$CI_COMMIT_REF_PROTECTED` / `$CI_COMMIT_TAG` | 改分支命名不用改 CI |
| 可调参数集中到 `variables` | 改一处即生效 |
| `before_script` 只做装配，校验与构建归 `script` | 准备与执行分离 |
| `cache.key.files` 指向 lock 文件或版本清单 | 依赖未变即命中 |
| 制品设 `expire_in` | 产物不无限堆积 |
| 入口设 `interruptible`，项目开 auto-cancel | 新推送自动取消旧流水线 |
| 凭据走项目或群组变量，masked 加 protected | 不进配置，可轮换 |

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:-----|:-------|:---------|:---------|
| 在 `.libci/rules/check.yml` 写 `extends: .jvm-missing` | GitLab 报 base not found，作业不生成 | 用 `../../../../../.libci/lib/10.env.yml` 已有基类 | `grep -n "extends:" .libci/rules/*.yml` |
| 把 `variables` 写成 YAML 列表 | 配置校验失败，变量不进作业环境 | 写成键值映射 | `grep -n -A4 "variables:" .libci/lib/1.env.yml` |
| 用 `only` 或 `except` 代替 `rules` | 同一 ref 在入口与作业两处判定，行为漂移 | 统一用 `rules` | `grep -n "only:" .libci/rules/*.yml` 和 `grep -n "except:" .libci/rules/*.yml` |
| 在 `.libci/rules/release.yml` 的 `.with-rules` 加 web 触发 | 无报错，web 流水线也能推镜像 | 保留 `$CI_COMMIT_TAG` 单一门槛 | `grep -n "if:" .libci/rules/release.yml` |
| 在 `rules.if` 硬编码分支名 | 改分支名后作业静默不跑 | 用 `$CI_PIPELINE_SOURCE` 与 `$CI_COMMIT_REF_PROTECTED` | `grep -n "if:" .libci/rules/check.yml` |
| 把 `cache.key.files` 指向构建产物 | key 始终不变，旧依赖被反复复用 | 指向 lock 文件或版本清单 | `grep -n -A5 "cache:" .libci/lib/1.env.yml` |
| 去掉 `artifacts.expire_in` | 无报错，包产物无限堆积 | 设置过期时间 | `grep -n "expire_in" .libci/rules/*.yml` |
| 把 `stage` 当分类轴 | 同场景作业被强行放到同一阶段 | stage 用入口全局阶段序 | `grep -n "stage:" .libci/rules/*.yml` |
