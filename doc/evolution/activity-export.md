---
name: 提案：动态导出的对外取证与标准字段映射
description: 提案：项目动态与系统审计的对外取证导出及 OCSF / ECS 字段映射。
---

# 提案：动态导出的对外取证与标准字段映射

> 关联设计：[08-activity](../design/domains/03-execution/activity.md)
> （项目动态）、[11-audit](../design/domains/04-governance/audit.md)（系统审计）。

## 现状与痛点

- 项目动态只有 `search` 端点：分页、按筛选条件返回 VO 供页面渲染；离线取证只能逐页拉取后自行拼装。
- 系统审计同样只有读接口，无导出。
- 字段语义已按 OCSF 的形状设计（`type` / `action` / `object_*` / `outcome` / `severity`），但没有字段级映射的落点，接 SIEM
  需外部自写映射并自行兜住信封常量。

## 收益

- 合规取证与离线留存自助完成，不再依赖研发手工导数据。
- 外部 SIEM / 日志平台按 OCSF 或 ECS 直接接入，映射口径由平台维护一处。
- 两个审计面（项目动态、系统审计）共用一套映射，避免各写一份。

## 端点契约

- `POST /api/v1/projects/{projectId}/activities/export` —— 复用 `ProjectActivityFilter` 过滤（`types` / `objectTypes` /
  `actions` / `outcomes` / `severities` / `actorTypes` / `from` / `to`），流式返回，不落内存全量；鉴权同 `search`：
  `@Permissions.BasicUser` + `ProjectAccess.VIEW`，且为只读投影。
- `format`（query 参数）：`csv`（存储列平铺，含读取时解析的 `actorName`）| `ocsf`（按 OCSF API Activity 6003 字段级映射）| `ecs`
  （按 ECS 字段级映射）；默认 `csv`。
- 系统审计面同策略：`POST /api/v1/admin/audits/export`，复用 `SysAuditFilter`，鉴权 `@Permissions.Admin`。

## 字段映射（OCSF API Activity 6003 / ECS）

> `6003` 是 **API Activity**（`class_name="API Activity"`、`category_uid=6` / `category_name="Application Activity"`），
> 不是泛化的 "Activity"。本系统「谁对哪个对象做了什么」的审计语义与该类 CRUD 事件对齐，故采用之。
> `type_uid` 是派生字段（`class_uid × 100 + activity_id`），不由业务 `type` 直接映射。
> 「本模型」列混用两类：snake_case 为存储列；`actorName` 为读取时按 `actor_ref` 解析的派生展示名（不落库），导出时一并计算。

| 本模型（存储 / 导出时派生） | OCSF API Activity 6003                                                                                                      | ECS                          | 说明                                                                                                                                                                                               |
|-----------------------------|-----------------------------------------------------------------------------------------------------------------------------|------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `id`                        | `metadata.uid`                                                                                                              | `event.id`                   | 记录唯一标识（OCSF 无独立 record id，归入 `metadata.uid`）                                                                                                                                         |
| `action`                    | `activity_id` / `activity_name`                                                                                             | `event.action`               | 动作动词，受控枚举：`CREATE→1`、`READ→2`、`UPDATE→3`、`DELETE→4`；`EXECUTE` 无受控值，`activity_id` 落 `99(Other)`，原文归 `unmapped.action`                                                       |
| `type`                      | `unmapped.type`                                                                                                             | `labels.type`                | 细事件类型（`PIPELINE_TRIGGERED` 等）无 OCSF/ECS 受控值，保留原文；`type_uid` 由 `activity_id` 派生，不单独映射                                                                                    |
| `object_type`               | `resources[].type`                                                                                                          | `labels.object_type`         | 作用对象类型；OCSF `resource.type_id` 受控枚举无本系统值，落字符串 `type`                                                                                                                          |
| `object_id`                 | `resources[].uid`                                                                                                           | `labels.object_id`           | 异构主键（项目 long / 仓库 id / 命名空间名 / Runner id）；`resources` 为单元素数组                                                                                                                 |
| `object_label`              | `resources[].name`                                                                                                          | `labels.object_label`        | 人类可读标签快照                                                                                                                                                                                   |
| `actor_type`                | `unmapped.actor_type`                                                                                                       | `labels.actor_type`          | `USER→1`；`BOT` / `EXTERNAL` / `SYSTEM` / `ANONYMOUS` 无标准 `actor.user.type_id` 值，保留原文                                                                                                     |
| `actor_ref`                 | `actor.user.uid`                                                                                                            | `user.id`                    | 操作者身份串（`<scope>:<code>`，如 `user:9`）；ECS 无 `actor` 字段组，落 `user.id`                                                                                                                 |
| `actorName`                 | `actor.user.name`                                                                                                           | `user.name`                  | 读取时按 `actor_ref` 解析的展示名（非写时快照）                                                                                                                                                    |
| `severity`                  | `severity_id` / `severity`                                                                                                  | `event.severity`             | OCSF：`NORMAL→1(Informational)`、`ELEVATED→3(Medium)`、`CRITICAL→5(Critical)`；ECS `event.severity` 为 syslog 0–7，另映射 `NORMAL→6(Informational)`、`ELEVATED→4(Warning)`、`CRITICAL→2(Critical)` |
| `outcome`（已存储）         | `status_id` / `status`                                                                                                      | `event.outcome`              | 成败：`SUCCESS → 1(Success)`，`FAILURE`（含 `*_FAILED` / `*_CANCELED`）→ `2(Failure)`；ECS 落 `success` / `failure`                                                                                |
| `source_ip`                 | `src_endpoint.ip`                                                                                                           | `source.ip`                  | 来源 IP；OCSF 归 `src_endpoint`（源端点），非 `device`                                                                                                                                             |
| `created_at`                | `time`                                                                                                                      | `@timestamp`                 | 事件时间（UTC）                                                                                                                                                                                    |
| `data`                      | `unmapped`                                                                                                                  | `labels.*`（扁平化透传）     | 结构化载荷（非敏感，字段名透传）                                                                                                                                                                   |
| `project_id`                | `unmapped.project_id`                                                                                                       | `labels.project_id`          | 租户边界（两标准均无直接字段）；**仅项目面**，系统审计无此列                                                                                                                                       |
| —（导出层填充）             | `class_uid=6003` / `class_name=API Activity` / `category_uid=6` / `category_name=Application Activity` / `metadata.version` | `event.module=libci-console` | 信封常量；`type_uid = class_uid × 100 + activity_id` 派生（`EXECUTE` 时 `activity_id=99`，得 `600399`）；ECS `event.module` 只作数据源标识，不承载对象类型                                         |

## 迁移步骤

1. **映射层先行**：纯函数把存储行映射为两套标准字段（含信封常量），按 `type` 覆盖单测；不放进查询路径，导出与查询互不影响。
2. **导出端点**：`csv` 走存储列平铺（含读取时解析的 `actorName`），`ocsf` / `ecs` 走映射层；流式写，鉴权同读接口，超时与中断按
   HTTP 语义返回。
3. **回写**：落地后把端点契约与映射主干回写 `08-activity` / `11-audit`，映射表的完整形态留在本篇。

## 边界

- 不导出敏感值：`data` 只含非敏感业务上下文，变量值 / `masked` 明文 / 密钥永不入库。
- 不做跨项目聚合导出：租户边界在单项目，跨项目审计视图另建端点。
- 不在导出里做留存策略：留存由 `retention` 窗口与 purge 决定，导出只读取当前可读范围内的事实。
