---
name: 项目动态发布规范
description: 写或改项目动态发布时读。职责是 data 载荷、发布时机与对象身份快照；系统级审计与动态查询不在本 skill。
---

# 项目动态

> 入口：接口 `Activities` 与 `ProjectActivityDataBuilder`；data 在 libci-common 与 libci-console 两域，路径见 reference
> 定位：写操作成功后发布一条项目动态，actor 与派发时机由门面兜底，发布方只交非敏感 data 与对象快照
> 不用它：系统级审计 → 接口 `Audits`；动态列表与统计 → `ProjectActivityApi`

## 子技能

- **[项目动态发布](references/activities.md)** — data 定义、`ProjectActivityType` 四参、落库派生、前端渲染
  进：新增动态类型、给已有类型补字段、接入发布点
  不进：系统审计、只读查询

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:--|:--|
| ① | `publish` 只在真实事务内调用，无事务改 `publishAfterCommit` | 源操作随后失败，动态已落库，列表出现脏记录 |
| ② | `*Data` 只放展示元数据，不放变量值 / token / 密码 | 明文随 `JacksonUtils.toNamedMap` 全量落库 |
| ③ | 事件只带一个 `actor`，通常不手填；仅主体不是调用者的流程显式声明，`null` 回落到当前调用者 | 未声明时按调用者补齐，机器令牌与未认证为空；已声明原样保留，缺 IP 才补本跳 IP |
| ④ | 新增 `ProjectActivityType` 常量给满 `objectType` / `action` / `outcome` / `severity` | 编译失败，`RequiredArgsConstructor` 只生成四参构造 |
| ⑤ | 对象身份用 `ObjectRef` 快照，`label` 随事件落库 | 手写 id 或空 label，动态列表对象列为空 |

## 决策

| 你的情况 | 用哪个 | 该新建抽象还是就地写 |
|:--|:--|:--|
| 新的业务动作要留痕 | 新增 `*Data` record 与 `ProjectActivityType` 常量 | 新建，一动作一类型 |
| 同一动作取值不同 | 复用已有 `*Data` 字段 | 就地 |
| 调用点在 `@Transactional` 方法内 | `activities.publish(...)` | 就地 |
| 定时任务 / MQ 消费，无事务 | `activities.publishAfterCommit(...)` | 就地 |
| 对象无项目归属 | 接口 `Audits` 与 `SysAuditEvent` | 不新建项目动态 data |

## 自己验

- `grep -rn "\.publish(\|\.publishAfterCommit(" libci-console/src/main/java/org/febit/libci/platform/console/repository`：逐个确认所在方法带 `@Transactional`，或调用 `publishAfterCommit`
- `grep -n "JacksonUtils.toNamedMap" libci-console/src/main/java/org/febit/libci/platform/console/repository/ProjectActivityRepo.java`：确认 data 全量序列化，回看 `*Data` 字段无敏感值
- `./gradlew :libci-common:compileJava`：新增常量缺 `severity` 时在此失败
