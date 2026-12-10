---
name: 项目动态发布
description: 写或改项目动态发布时读：data 定义、常量四参、落库派生、前端渲染。
---

# 项目动态发布

## WHAT

接口 `org.febit.libci.platform.common.activity.Activities`：发布门面。`publish` 在事务内注册提交后派发，无事务时立即派发；`publishAfterCommit` 自起事务取得提交点。
record `org.febit.libci.platform.common.domain.activity.ProjectActivityEvent`：事件载体，实现 `OperationEvent`。字段分项目、事件类型、主体、对象、来源、data，来源见「事件字段来源」。
接口 `org.febit.libci.platform.common.domain.activity.ProjectActivityData`：data 契约，`type()` 协变收窄为 `ProjectActivityType` 并带 `@JsonProperty("type")`。实现类按发布域分两处，每个 record 自带 `Builder`：

- `org.febit.libci.platform.common.domain.activity.data`，libci-common：流水线、部署载荷
- `org.febit.libci.platform.console.model.activity.data`，libci-console：项目 / 成员 / 变量 / 设置 / 仓库 / Runner / Webhook 载荷

接口 `org.febit.libci.platform.common.activity.ProjectActivityDataBuilder`：`ProjectActivityData build()` 与 `default toEvent(long, ObjectRef)`，后者返回 `ProjectActivityEvent.Builder`。
record `org.febit.libci.platform.common.domain.operation.ObjectRef`：对象身份快照，`id` 与 `label` 发布时定格，读取侧不回查。
enum `org.febit.libci.platform.common.domain.activity.ProjectActivityType`：常量携带四参，实现 `OperationType`。
配套：`ActivitiesImpl` 在 libci-boot，落库订阅 `ProjectActivityRepo` 在 libci-console，查询端点 `ProjectActivityApi`。

## WHEN

- 适合：写操作成功后留一条项目动态
- 不适合：无项目归属的系统审计 → 接口 `Audits` 与 `SysAuditEvent`
- 不适合：动态列表与统计 → `ProjectActivityApi`

## HOW

1. 建 data：项目面建在 console 的 `console.model.activity.data`；流水线 / 部署建在 common 的 `domain.activity.data`。record 实现 `ProjectActivityData`
2. 标注：`@Jacksonized` 与 `@lombok.Builder(builderClassName = "Builder")`
3. 挂构建器：嵌套 `public static class Builder implements ProjectActivityDataBuilder`，接口在 common 的 `common.activity` 包
4. 定类型：`type()` 返回 `ProjectActivityType` 常量
5. 加常量：`ProjectActivityType` 补齐 `objectType` / `action` / `outcome` / `severity` 四参
6. 发布：`activities.publish(XxxData.builder().<字段>(值).toEvent(projectId, ObjectRef.of(po)))`
7. 前端：`libci-console-ui/src/views/project/Activities/data.ts` 的 `summarySuffix` 与 `buildDetails` 补该类型

### 示例

data 定义，节选自 `libci-console/src/main/java/org/febit/libci/platform/console/model/activity/data/ProjectCreatedData.java`：

```java
@Jacksonized
@lombok.Builder(builderClassName = "Builder")
public record ProjectCreatedData(
    @lombok.NonNull String name,
    @lombok.NonNull Visibility visibility
) implements ProjectActivityData {
  @Override
  public ProjectActivityType type() {
    return ProjectActivityType.PROJECT_CREATED;
  }
  public static class Builder implements ProjectActivityDataBuilder {
  }
}
```

发布点，节选自 `libci-console/src/main/java/org/febit/libci/platform/console/repository/ProjectRepo.java`：

```java
activities.publish(ProjectCreatedData.builder()
        .name(po.getName())
        .visibility(po.getVisibility())
        .toEvent(po.getId(), ObjectRef.of(po))
);
```

## 参考

### 事件字段来源

| 字段 | 由谁填 |
|:--|:--|
| `projectId` | 发布点传入 |
| `eventType` | `data.type()` |
| `actor` | `ActivitiesImpl.enrich` 注入，调 `ActorResolver.enrich(declared)`；`null` 回落到当前 actor，进程内声明 → 转发身份 → 认证主体投影，机器令牌与无认证为 `null`。来源 IP 补给缺 IP 的主体，转发头里的 IP 一律丢弃 |
| 主体四列 | 由 `actor` 派生：`actorType` 取种类，`actorRef` 存身份串，`actorName` 读取时解析，`sourceIp` 取 actor 来源 |
| `objectType` | `eventType.objectType()` |
| `objectId` / `objectLabel` | `ObjectRef` 快照 |
| `data` | `Builder.build()` 的产物 |

### ObjectRef 工厂

| 工厂 | label 取值 |
|:--|:--|
| `of(PipelinePO)` | `#` 加 iid |
| `of(ProjectPO)` / `of(ProjectSpacePO)` / `of(GitRepoPO)` / `of(RunnerPO)` / `of(GitInstancePO)` | 名称 |
| `of(CiVariablePO)` | 变量 key |
| `of(AccountPO)` | 用户名 |
| `of(String, String)` / `of(Number, String)` / `of(UUID, String)` | 显式传入 |

### 落库派生

- `ProjectActivityRepo.save` 标注 `@OnAppEvent` 与 `@Transactional`
- 事务参数 `REQUIRES_NEW`，`rollbackFor = Exception.class`，与源变更解耦，源操作提交后落库
- 落库字段 `type` / `action` / `outcome` / `severity` 全取自 `event.eventType()` 四分量，发布方不参与
- `type` 按事件类型枚举落库，常量改名即破坏历史数据
- `actorName` 唯一解析入口 `SubjectNames.displayNames`，账号目录 → 身份串；`actor` 为空时整组主体列留空
- `actor` 非空：`actorType` / `actorRef` / `sourceIp` 同时写入；`actorName` 读取时由 `SubjectNames` 解析
- `data` 经 `JacksonUtils.toNamedMap` 全量命名化落库

### 前端渲染

- 动作短语 `verbOf(row)` 在 `libci-console-ui/src/components/meta/activity.ts`，未知类型回退原始 key
- 摘要与明细 `summarySuffix(row)` 与 `buildDetails(row, data)` 在 `libci-console-ui/src/views/project/Activities/data.ts`
- 字典与展示名约定见 [枚举形态与字典 skill](../../enum-dictionary/SKILL.md)

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `implements IProjectActivityDataBuilder` | 该类型不存在，`cannot find symbol` | 用 `common.activity.ProjectActivityDataBuilder` | 看源码是否声明该类型 |
| `data.toEvent(projectId, ref)` | `toEvent` 定义在 Builder，data 实例无该方法 | 用 `builder()` 返回的实例调用 | `grep -rn "\.toEvent(" libci-console/src/main/java/org/febit/libci/platform/console/repository` 看接收者 |
| `type()` 声明返回 `OperationType` | 协变收窄失败，与 `ProjectActivityData.type()` 不兼容 | 返回 `ProjectActivityType` | 看该 `*Data.java` 的 `type()` 签名 |
| `PipelineFailedData.builder().cause(msg)` | record 字段是 `reason`，编译失败 | 按 record 声明传参 | `grep -n "String reason" libci-common/src/main/java/org/febit/libci/platform/common/domain/activity/data/PipelineFailedData.java` |
| `type()` 返回语义相近常量 | 动作短语与 objectType 错配，无报错 | 返回与 data 语义一致的常量 | 对比 `type()` 返回的常量与该 data 类名 |
| 发布点把请求参数 `projectId` 直接传给 `toEvent` | 绕过资源鉴权，动态归属到他人项目 | 先 `authing.project().ensure(...)` 再发布 | `grep -rn "toEvent(" libci-console/src/main/java/org/febit/libci/platform/console/repository` 对比 id 来源 |
| `for` 循环内逐条 `publish` | 一条批量操作产生 N 条动态 | 聚合为一条，data 放计数 | 看 `publish` 是否在循环体内 |
| `ObjectRef.of(String.valueOf(id), null)` | 列表 label 空白 | 用 `ObjectRef.of(po)` | `grep -rn "ObjectRef\.of(.*null" libci-console/src/main/java/org/febit/libci/platform/console/repository` |
| 按主体种类手工挑 IP 或名字 | 规则只在 `ActorResolver` / `SubjectNames`，散写漂移 | 只声明 `actor`，其余交给补齐 | `grep -rn "sourceIp(\|accountId(" libci-console/src/main/java/org/febit/libci/platform/console/repository` |
| `toEvent` 传别的对象 PO | 对象列指向错误实体，无报错 | 传该动态主体的 PO | 对比 `ObjectRef.of` 实参与 data 语义 |
