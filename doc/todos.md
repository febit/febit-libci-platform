---
name: 待办项
description: 未来时待办、长期巡检与已知问题；排期与未修项的唯一落点，已完成由代码回答。
---

# 待办项

## 长期巡检

+ 对齐跨端契约：API 语义、表单与 VO、校验、错误码、权限
+ 对齐表达与体验：格式对仗、术语、UX 一致性、国际化与文案动词
+ 评估 DDL 索引：参照 Dao、SQL DSL、Filter 与 OrderMapping
+ 排查监控指标、日志规范化、IResponse message 与异常处理

## 已知问题

+ 签发凭据到期预警扫描器
  - 影响面：台账已有到期查询，无定时任务、通知出口与幂等键，查询无生产消费者。
  - 需要：定时扫描并按作用域聚合，以凭据 id 与阈值档幂等；只覆盖台账中明确的长期凭据，短期令牌不进台账。
  - 关联：[issued-credential](design/domains/01-identity/issued-credential.md)

+ 指向受保护命名空间的作业未做部署授权与审批
  - 影响面：部署只校验 MANUAL 与服务间权限，受保护命名空间的审批字段尚无名单、批准数与自批约束。
  - 需要：console 落白名单与审批规则，等待批准表达为与状态正交的标识，命名空间与作业侧一起改。
  - 关联：[ci-variable](design/domains/02-integration/ci-variable.md)、[protected-manual-job](design/mechanisms/workflow/09b-protected-manual-job.md)

+ 步骤化执行 `run` 未支持
  - 影响面：`run` 不参与载荷组装，写了也不提示，作业空跑成功。
  - 需要：定义支持面与互斥规则，按官方步骤列表下发，并在作业定义层拒绝超范围写法。
  - 关联：[runner payload 场景 3](story/runner/03-job-payload.md)
