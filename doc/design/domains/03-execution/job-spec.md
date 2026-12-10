---
name: 领域：作业规约（JobSpec）
description: 作业规约（JobSpec）契约字段的分组语义；仅作配置快照与排查参考，无独立前端视图。
---

# 领域：作业规约（JobSpec）

> 作业规约是一条 CI 作业的完整配置描述——它决定这个作业在何时、以何种环境运行，以及产出什么。
> 字段以 `libci-console-ui/src/api/schema/job-spec.ts` 为准（与后端 workflow-contract 同名同字段，写法见
> [api-dsl](../../../../.agent/skills/frontend/vue/references/api-dsl.md)）。

控制台不渲染 JobSpec，只读取作业运行态（日志 / 尝试 / 状态）。规约用于流水线定义解析与作业计划载荷排查；
本文档记录契约分组，不承诺界面上有对应面板。

## 领域定义

### 执行（Execution）——「怎么跑、在哪跑」

- **name / stage**：作业名与所属阶段。
- **image / services**：运行容器镜像，及与之共享网络的附属服务容器（如数据库）。
- **tags**：Runner 标签，用于匹配具备全部标签的 Runner（决定「在哪跑」）。
- **timeout / start_in**：超时覆盖与延迟启动窗口。
- **variables**：仅作用于本作业的 CI 变量。
- **before_script / script / after_script**：三段脚本。
- **hooks**：拉取源码等生命周期钩子。
- **inherit**：从默认配置继承哪些键。
- **run**：自定义运行函数列表（`Func[]`），非常规脚本路径的扩展点。

### 流程控制（Flow control）——「是否跑、何时跑、跑几次」

- **when**：`on_success` / `on_failure` / `always` / `manual` / `delayed` / `never`。
- **needs / dependencies**：DAG 依赖——本作业需先完成的其它作业，`needs` 可跨阶段提前启动。
- **allow_failure**：失败是否阻断流水线（布尔或 `exit_codes` 形态）。
- **retry**：重试次数与触发条件（`RetryWhen` 枚举）。
- **rules**：基于条件动态决定执行时机、变量与是否跳过。
- **parallel**：并行或矩阵展开，将一个规约实例化为多个具体作业。
- **interruptible**：是否可被新流水线中断。
- **manual_confirmation**：人工确认提示文案（受保护手动作业的确认语义见 workflow 领域）。
- **resource_group**：资源组，限制同组作业并发。

### 交付（Delivery）——「跑完产出什么」

- **environment**：部署目标命名空间，可配 action / 自动回收。
- **artifacts**：构建产物（含 `expire_in` / `expose_as`）。
- **cache**：缓存策略（`pull` / `push` / `pull-push`）。
- **release**：创建 Release（含资产链接）。
- **trigger**：触发下游子流水线。
- **secrets**：运行期注入的密钥。
- **pages**：发布到 Pages。
- **id_tokens**：OIDC 身份令牌，免密访问云资源。
- **coverage**：覆盖率统计正则。

## 逻辑关系

- **归属**：作业隶属于某个阶段；同阶段内默认并行，跨阶段串行。
- **调度链**：`needs` / `dependencies` 与 `when` 共同决定启动条件——前置未完成（或结果不符 `when`）则不启动；
  `needs` 可跨阶段让后段作业提前于前段作业运行。
- **容错传播**：`allow_failure` 与 `retry` 决定失败是否向上传播为流水线失败；`retry` 生成新的 attempt，旧 attempt 保留为历史。
- **条件覆盖**：`rules` 可在运行期覆盖 `when` / `variables` / `interruptible`。
- **展开**：`parallel`（含矩阵）把一个规约展开为多个具体作业实例，共享同一份执行与交付配置。

## 边界

- 作业规约是 **配置快照**，由流水线定义解析产生；控制台只读，不编辑。
- 字段语义对齐 GitLab CI 约定；运行时对每个字段的实际支持度归 workflow 领域，本文只描述契约。
- 运行态（作业实际执行结果、日志、尝试）不属规约范畴，归 [pipeline-job](pipeline-job.md)。
