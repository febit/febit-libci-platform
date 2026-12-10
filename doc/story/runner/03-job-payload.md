---
name: 作业载荷契约
description: 拉取作业 201 响应体的字段契约、平台实际取值与「作业定义到载荷」的映射；新增或调整下发字段、排查「作业跑起来不对」时读。
---

# User Story: 作业载荷契约

> 端点、状态码与观测点见 [02-protocol](02-protocol.md)；认领资格见 [01-job-dispatch](01-job-dispatch.md)。载荷键名取官方作业结构。

## Story

**作为** 执行端 **我希望** 拉取作业返回的载荷按官方作业结构给出完整可执行上下文 **以便** 标准 Runner
无需解析平台自有格式即可检出代码、跑脚本、回收构件；字段缺失时有明确的回落行为

## 顶层字段总览

| 字段              | 平台取值                            | 未给时执行端行为       |
|-------------------|-------------------------------------|------------------------|
| `id`              | 必给，作业尝试标识                  | 无法回报，作业不可用   |
| `token`           | 必给，作业令牌                      | 无法回报，作业不可用   |
| `allow_git_fetch` | 必给，恒为 `true`                   | 回落为执行端默认       |
| `job_info`        | 必给                                | 展示与指标缺失         |
| `git_info`        | 必给                                | 无法检出代码           |
| `runner_info`     | 必给，仅 `timeout`                  | 回落到 Runner 自身默认 |
| `variables`       | 必给，预定义 + 作业变量             | 脚本缺少上下文         |
| `steps`           | 必给，按脚本内容生成                | 无脚本可执行           |
| `image`           | 必给                                | 执行器按自身默认处理   |
| `services`        | 必给，无服务时为空数组              | 无服务                 |
| `artifacts`       | 必给，无构件时为空数组              | 不上传构件             |
| `cache`           | 必给，无缓存时为空数组              | 不用缓存               |
| `dependencies`    | 必给，无依赖时为空数组              | 无依赖构件可下载       |
| `credentials`     | 恒为空数组（凭据内嵌在 `git_info`） | 用 `git_info` 内嵌凭据 |
| `features`        | 必给                                | 能力按缺失处理         |
| `secrets`         | 有密钥才给                          | 不注入密钥             |
| `hooks`           | 有钩子才给                          | 不执行钩子             |
| `run`             | 不下发                              | 走 `steps` 脚本执行    |
| `inputs`          | 不下发                              | 输入为空               |
| `policy_options`  | 不下发                              | 非策略作业             |
| `suspend_options` | 不下发                              | 不挂起                 |

除 `allow_git_fetch` 这类 primitive 恒出现外，其余字段「有值才出现」：不出现等价于官方零值，不下发 `null`。

## 场景 1：作业身份与队列上下文

### 触发条件

执行端收到 `201` 作业载荷。

### 业务规则

- `id` 是 **作业尝试**维度的标识：同一次作业定义的重跑是新的 `id`，重跑不复用旧令牌。
- `job_info` 的平台取值：`name`、`stage`、`pipeline_id`、`project_id`、`project_name`、`project_full_path`、`namespace_id`、
  `root_namespace_id`、`organization_id`、`instance_name`、`instance_id`、`user_id`（平台无用户主体，恒 `0`）、
  `time_in_queue_seconds`（作业被认领前的排队秒数，取非负，时钟漂移归零）。
- 队列指标 `queue_size`、`queue_depth`、`project_jobs_running_on_instance_runners_count` 取 `0`：平台不据此调度，执行端只用于展示。
- `job_info.tag_list` 不下发：它只影响 Runner 日志里的 `job_tags` 展示，不参与认领。
- 平台自有标识只以 `id` 与 `token` 出现，不把内部主键塞进 `job_info`。
- `runner_info.timeout` 必给正数，等于作业声明超时（不含收尾脚本）；作业声明「永不超时」时取平台构建超时上限。执行端据此设置脚本总超时。

### 验收标准

- [ ] 载荷含 `id`、`token`、`job_info`、`git_info`、`steps`、`variables`
- [ ] `runner_info.timeout` 为正数；声明 `timeout: 2h` 时为 `7200`，声明永不超时时等于平台构建超时
- [ ] `job_info.user_id` 为 `0`，`time_in_queue_seconds` 不为负
- [ ] 作业排队 3 秒后拉取 → `time_in_queue_seconds` 约为 `3`
- [ ] 重跑作业 → 新载荷 `id` 与 `token` 均变化

## 场景 2：仓库与提交

### 触发条件

执行端据载荷检出代码。

### 业务规则

- 平台取值：`repo_object_format` 为 `sha1`；`refspecs` 为 `["+<ref>:<ref>"]`；`depth` 未配置克隆深度时为 `-1`，配置了则取该值；
  `protected` 取该引用是否为受保护引用。
- `git_info.repo_url` 内嵌仓库读取凭据时，用户名与口令做 URL 编码，保证 `@`、`:` 等字符不破坏 URL。
- `ref_type` 只有 `branch` 与 `tag` 两种取值，由引用名判定；`ref` 为可检出引用（分支名或标签名）。
- `credentials` 恒为空数组：凭据只出现在 `repo_url`，不额外下发凭据对象。

### 验收标准

- [ ] 分支作业 → `ref_type` 为 `branch`；标签作业 → `tag`
- [ ] 凭据含 `@` 或 `:` → 编码后仍可被 `git clone` 直接使用
- [ ] 未配置克隆深度 → `depth` 为 `-1`，执行端完整克隆
- [ ] `credentials` 为空数组，`repo_url` 含编码后的凭据

## 场景 3：执行内容

### 触发条件

执行端开始跑脚本。

### 业务规则

- `steps` 的平台生成规则：`before_script` 与 `script` 合并为一个 `script` 步骤（本项在前），`when` 为 `on_success`，
  `allow_failure` 取作业定义；`after_script` 独立成步骤，`when` 为 `always` 且 `allow_failure` 为真。
- 步骤 `timeout` 为正数秒：`script` 步骤取作业声明超时，`after_script` 步骤取平台固定的收尾超时。
- `image` 与 `services` 同结构：`name`、可选 `alias`（服务多别名时取第一个）、`command`、`entrypoint`、`ports`、`variables`、
  `pull_policy`、`executor_opts`。
- 镜像拉取策略的键是单数 `pull_policy`，值为字符串数组（如 `["if-not-present"]`）；写成复数会被执行端静默忽略。
- 执行器专属选项放 `executor_opts`：`docker` 支持 `platform`、`user`；`kubernetes` 支持 `user`。
- `run`（步骤化执行）不下发：官方形态是 **JSON 字符串**（内容为步骤列表），与含脚本的 `steps` 互斥；语义未对齐时下发会让执行端把作业判为无效，因此省略。
- `inputs` 不下发：执行端的 `$[[ inputs.* ]]` 展开为空。

### 验收标准

- [ ] `before_script` 与 `script` 合并进同一个 `script` 步骤，顺序为先 `before_script`
- [ ] `after_script` 步骤 `when` 为 `always`，脚本失败时仍执行
- [ ] 每个步骤 `timeout` 大于 `0`
- [ ] 配置镜像拉取策略 → 载荷出现在 `pull_policy` 中，执行端按策略拉取
- [ ] 载荷不含 `run`；只写 `run` 的作业定义不产生可执行步骤

## 场景 4：变量与密钥

### 触发条件

执行端装配环境变量。

### 业务规则

- 变量键为 `key` / `value` / `public` / `file` / `masked` / `raw`；平台取值 `public=false`、`raw=true`，`file` 与 `masked`
  由变量定义决定。
- `masked=true` → 值在日志中出现时被替换为掩码；这是日志脱敏的唯一开关，`public` 不参与掩码。作业令牌以掩码变量（
  `CI_JOB_TOKEN`）下发，脚本打印它只会得到 `[MASKED]`。封存（不可回读）的变量即使定义时未勾选掩码，也按掩码下发。部署还可配置一组键名表达式做二次判断：命中的变量在组装载荷时补成掩码，默认不启用，判断只匹配键名、不看值。
- `public=false` → 该变量不注入服务容器与 Kubernetes 服务侧环境；平台对所有变量统一取 `false`，变量只进主执行环境。
- `raw=true` → 值已展开，执行端不再二次展开。
- `file=true` → 值写入临时文件，脚本拿到的是文件路径。文件型变量不自动打码，需要脱敏时须同时勾选掩码（与官方一致）。
- `secrets` 是「名称 → `{file}`」映射，只下发布尔标志，值由执行端从密钥管理系统读取；平台不下发密钥明文。
- 预定义变量（提交、项目、作业、Runner 维度）与自定义变量在同一集合内下发，执行端不区分来源。

### 验收标准

- [ ] 变量集合包含预定义变量与作业自定义变量，键不重复
- [ ] 标记为掩码的变量 → 值在作业日志中不出现明文
- [ ] 文件型变量 → 脚本拿到的值是文件路径，文件内容为变量值
- [ ] `secrets` 中不含密钥值，只有名称与 `file` 标志

## 场景 5：构件、缓存与依赖

### 触发条件

作业声明产物、缓存或上游依赖。

### 业务规则

- `artifacts` 至多一条：`name`、`untracked`、`paths`、`exclude`、`when` 取作业定义；`artifact_type` 为 `archive`，
  `artifact_format` 取默认归档格式，`expire_in` 取定义中的原始时长表达式。
- 未声明构件 → `artifacts` 为空数组，执行端不上传。
- `cache` 至多一条：`key`（平台已展开）、`untracked`、`policy`（`pull` / `push` / `pull-push` / 空）、`paths`、`when`、
  `fallback_keys` 取作业定义。
- `dependencies` 每个「有可用于下游的构件」的上游依赖一条：`id` 为上游作业标识，`name` 为上游作业名，`artifacts_file` 给
  `filename` 与 `size`。
- `dependencies[].token` 是该上游作业的作业令牌，只能下载该作业的构件，不能用于主作业或其他作业。
- 被依赖作业的 `.env` 类报告内容由平台合并进变量集合，不作为构件下发。导入值不自动打码，与官方一致：上游 `.env`
  里放的密钥会随变量进入作业环境，打印即入日志。

### 验收标准

- [ ] 配置构件路径 → `artifacts[0].paths` 与配置一致，`when` 与配置的时机一致
- [ ] 未配置构件 → `artifacts` 为空数组
- [ ] 配置缓存策略 `pull` → `cache[0].policy` 为 `pull`
- [ ] 作业声明依赖某上游作业且有构件 → `dependencies` 含该作业，其令牌可下载该作业构件
- [ ] 用 `dependencies[].token` 下载主作业构件 → `403`

## 场景 6：钩子与能力开关

### 触发条件

作业定义声明钩子，或执行端读取平台能力。

### 业务规则

- `hooks` 平台只生成 `pre_get_sources_script`（检出前钩子），`script` 为命令数组；未配置则整段省略。`post_get_sources_script`
  是官方保留值，平台不生成。
- `features` 必给：`trace_sections` 为 `true`（分段日志）；`token_mask_prefixes` 含作业令牌的 JWT 头部前缀（兜住截断的令牌）；
  `failure_reasons` 为空数组（不限制失败原因）；`tracing` 省略（未启用链路追踪）。
- `policy_options` 与 `suspend_options` 属平台未启用的能力，载荷省略；启用时键为 `execution_policy_job` /
  `policy_name` / `policy_variables_override_allowed` / `policy_variables_override_exceptions` 与 `suspend_on_success` /
  `suspend_on_failure` / `runtime_environment_key`。

### 验收标准

- [ ] 配置检出前钩子 → `hooks` 出现 `pre_get_sources_script` 且脚本顺序与配置一致
- [ ] 未配置钩子 → 载荷省略 `hooks`，执行端不报错
- [ ] 载荷始终含 `features`，`trace_sections` 为 `true`，`tracing` 不出现

## 字段映射：作业定义到载荷

| 作业定义         | 载荷字段                                            | 说明                                                 |
|------------------|-----------------------------------------------------|------------------------------------------------------|
| `before_script`  | `steps[name=script].script`                         | 与 `script` 合并，本项在前                           |
| `script`         | `steps[name=script].script`                         | 与 `before_script` 同步骤                            |
| `after_script`   | `steps[name=after_script]`                          | 独立步骤，`when=always`、允许失败                    |
| `timeout`        | `steps[name=script].timeout`、`runner_info.timeout` | 两处同值，执行端以总超时兜底                         |
| `allow_failure`  | `steps[name=script].allow_failure`                  | 只作用于主脚本步骤                                   |
| `image`          | `image`                                             | `docker.platform` / `docker.user` 进 `executor_opts` |
| `services`       | `services[]`                                        | `alias` 取首个别名                                   |
| `artifacts`      | `artifacts[0]`                                      | 单条归档，报告类产物另行提取                         |
| `cache`          | `cache[0]`                                          | 单条缓存                                             |
| `needs` / 依赖   | `dependencies[]`                                    | 仅包含有可用构件的上游作业                           |
| `hooks`          | `hooks[0]`                                          | 只支持检出前钩子                                     |
| `secrets`        | `secrets`                                           | 只下发名称与 `file` 标志                             |
| 变量与预定义变量 | `variables[]`                                       | 已展开，`raw=true`、`public=false`                   |
| `retry`          | 无                                                  | 重试由作业执行真相的持有方推进，不进载荷             |

## 业务规则

- 载荷是 **认领时刻的快照**：下发后作业定义变更不影响本次载荷，重新下发走新的作业尝试与新的令牌。
- 字段要么给值要么省略，不下发 `null`：执行端以零值判断缺失，`null` 与空值语义不同会造成歧义。
- 载荷不含平台内部标识、内部状态枚举与内部 URL：除 `id`、`token`、`git_info.repo_url`、构件入口与依赖令牌外不暴露平台拓扑。
- 新增字段一律按官方键名下发；平台专有扩展只允许放在官方保留之外的新键，且执行端缺省时作业仍可执行。

## 非目标

- 作业状态推进、重试、超时与取消（见 [design/workflow 状态机](../../design/mechanisms/workflow/01-state-machine.md)
  与 [守护与纠错](../../design/mechanisms/workflow/03-guard.md)）。
- 变量优先级、变量展开算法与 `masked` 的判定规则。
- 执行器内部行为：镜像拉取实现、日志分段渲染、缓存上传下载协议。
