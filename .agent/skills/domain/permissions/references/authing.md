---
name: 运行时鉴权
description: 写或改资源级鉴权、新增受保护资源时读：ensure 与 has、缓存、非 HTTP 通道。
---

# 运行时鉴权

## WHAT

类 `ProjectAuthing` / `ProjectSpaceAuthing` / `AuthingCache`：`libci-console` 的 `console.auth` 包；`RealtimeRpcAuthing` 在 `console.realtime`；`JobAuthing` / `RunnerAuthing` 在 `runner-coordinator` 的 `service` 包。
长期凭据有效性走 `common/credential/IssuedCredentialChecker`：接口在 `libci-common`，无 bean；实现在 `libci-boot` 的 `boot.credential`，Boot / Console / Integration 三应用共用。common 不放实现，避免引入 bean。
`ProjectAuthing` 与 `ProjectSpaceAuthing` 是 `@Service`，构造注入 `AppAuth`、`AuthingCache`、`PermissionAuthService`。
项目资源以 `public final ProjectResource<I, A extends Access>` 字段暴露 `ensure` 与 `has`；`ProjectSpaceAuthing.space()` 返回 `SpaceDomain`，提供同名方法。
配套：错误码 `ConsoleErrors.ACCESS_DENIED`，缓存 key 前缀 `authing:*`。

## WHEN

- 适合：给端点加资源级阻断、新增受保护资源、非 HTTP 通道鉴权
- 不适合：访问点、权限码与端点准入 → [permissions.md](permissions.md)
- 不适合：前端权限门控 → [permissions.md](permissions.md)

## HOW

1. 加资源类型：`libci-common` 的 `domain.auth` 包 `ResourceType` 枚举补常量，它是反查分发的 key
2. 加字段：`ProjectAuthing` 加 `public final ProjectResource<I, Access>` 字段，标 `@lombok.Getter`
3. 补反查：`AuthingCache.resolveProjectId` 的 `switch` 补分支，调对应 Repo 的 `findProjectIdById`
4. 端点阻断：方法体首行 `authing.<资源>().ensure(<Access>, id)`
5. 前端同步：该 `Access` 经 `AccessVO` 下发，前端由 `toProjMemberCodes` 拼码

### 示例

资源级阻断，节选自 `libci-console/src/main/java/org/febit/libci/platform/console/api/ProjectActivityApi.java`：

```java
@Permissions.BasicUser
@PostMapping("/search")
public IResponse<KeysetPage<ProjectActivityVO, UUID>> search(
    @PathVariable Long projectId,
    @RequestBody @Valid ProjectActivityFilter form
) {
  authing.project().ensure(ProjectAccess.VIEW, projectId);
  form.setProjectId(projectId);
  return ok(repo.search(PageUtils.clampSize(50), form));
}
```

隐藏成员关系，节选自 `libci-console/src/main/java/org/febit/libci/platform/console/api/ProjectApi.java`：

```java
@Permissions.BasicUser
@GetMapping("/{id}/my-membership")
public IResponse<ProjectMembershipVO> myMembership(@PathVariable Long id) {
  var admin = authing.isAdmin();
  var roles = authing.myRoles(id);
  ConsoleErrors.CONSOLE_PROJECT_NOT_FOUND.whenFalse(
      admin || !roles.isEmpty(),
      "Project not found: {0}", id);
  return ok(ProjectMembershipVO.of(id, admin, roles));
}
```

## 参考

### 组件清单

| 组件 | 作用域 | 判定依据 |
|:--|:--|:--|
| `ProjectAuthing` | 项目及其子资源 | 项目成员角色集合 |
| `ProjectSpaceAuthing` | 空间 | 空间成员单角色 |
| `RealtimeRpcAuthing` | 实时通道订阅与推送 | 复用角色查询，返回 boolean |
| `JobAuthing` | Runner v4 作业端点 | 令牌声明中的 jobId |
| `RunnerAuthing` | Runner 身份端点 | 令牌声明与 subject kind |
| `IssuedCredentialChecker` | 所有入站通道 | 台账行 `revoked_at` / `expires_at` |

### ensure 与 has

| 方法 | 语义 | 用于 |
|:--|:--|:--|
| `ensure(A access, I id)` | 不满足即抛 `ACCESS_DENIED` | 单资源读写的阻断 |
| `has(A access, I id)` | 返回 boolean，不阻断 | 需要自行分支的判定与测试 |

`ProjectResource` 的 `A` 在字段声明处统一为 `Access`，跨资源域访问点能编译通过，但运行期不命中任何角色，表现为恒拒绝。
空间不走 `ProjectResource`：`spaceAuthing.space().ensure(SpaceAccess.VIEW, spaceId)`，`SpaceDomain` 判空间成员单角色。
成员辅助：`isAdmin()` 判平台超管，`myRoles(id)` 返回当前账号在该项目的角色集合。

### 判定链

```text
ensure(access, id)
  ├─ resolveProjectId(ResourceType, id) → null → 拒绝
  ├─ isAdmin() → 放行
  └─ projectRoleOf(projectId, accountId) 任一 role.has(access) → 放行
```

超管通常不是项目成员，先判 `isAdmin()` 才能进项目资源。

### 缓存

| 方法 | 有效期 | 说明 |
|:--|:--:|:--|
| `projectRoleOf(projectId, accountId)` | 5 min | 返回 `Set<ProjectRole>`，单项目可持多角色 |
| `spaceRoleOf(spaceId, accountId)` | 5 min | 非成员返回 null，null 照常入缓存 |
| `resolveProjectId(ResourceType, id)` | 2 min | 不缓存 null，check-then-create 会把新资源判成无项目 |

- 角色变更不主动清缓存，靠过期收敛；要求即时生效的场景不要依赖它
- `resolveProjectId` 的 `switch` 穷尽 `ResourceType`，`SPACE` 分支直接抛 `IllegalArgumentException`，空间走 `ProjectSpaceAuthing`
- `RUNNER` 按 `ScopedRunnerStub` sealed 分支：`System` 返回 null，`Project` 取 projectId，`GitRepo` 经仓库反查

### 非 HTTP 通道

| 通道 | 差异 |
|:--|:--|
| 实时通道 | `AppAuth` 经方法参数传入，无请求作用域可注入；返回 boolean 不抛异常，失败只记 `debug`。`AuthHandler` 只接受 `SubjectKind.isAccount()` 的主体，机器令牌不得开会话 |
| Runner 协议 | 无角色模型，校验令牌声明。`JobAuthing.verify(jobId)` 比对 jobId，不一致或 jobAttempt id 缺失抛 `UNAUTHORIZED`；`RunnerAuthing.verify()` 要求 subject kind 为 Runner，否则抛 `FORBIDDEN`；`compareWithToken` 比对 runnerId，不一致或令牌缺失抛 `INVALID_TOKEN` |
| 凭据台账 | 三通道 Bearer / GitLab header / body token 都在验签后查 `IssuedCredentialChecker.isActive(cid)`；无 `cid` 的 job / internal / 会话令牌不查 |

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `ensure` 写在取数之后 | 先读库再鉴权，未授权请求也能观测资源差异 | 放在方法体首行 | `grep -rn "\.ensure(" libci-console/src/main/java/org/febit/libci/platform/console/api` 看调用位置 |
| `has(...)` 加 `if` 手抛 `ACCESS_DENIED` | 错误码与消息自造，与其他端点不一致 | 直接 `ensure` | `grep -rn "if.*\.has(" libci-console/src/main/java/org/febit/libci/platform/console/api` |
| 跨资源域传访问点 | 编译通过，角色集合不含该访问点，恒拒绝 | 传本资源域访问点 | `grep -rn "\.ensure(" libci-console/src/main/java/org/febit/libci/platform/console/api` 看第一参枚举类型 |
| 新增 `ResourceType` 漏补 `switch` | 编译失败，`the switch expression does not cover all possible input values` | 补分支并调对应 Repo | `./gradlew :libci-console:compileJava` |
| 对 `ResourceType.SPACE` 调 `resolveProjectId` | 直接抛 `IllegalArgumentException` | 空间走 `ProjectSpaceAuthing` | `grep -rn "resolveProjectId" libci-console/src/main/java/org/febit/libci/platform/console/auth` 看调用点资源类型 |
| 非成员的成员关系查询返 403 | 暴露资源存在性 | 用 `*_NOT_FOUND` 返回 404 | `grep -rn "my-membership" libci-console/src/main/java/org/febit/libci/platform/console/api` 看失败分支错误码 |
| 角色变更后依赖缓存立即生效 | 角色缓存 5 min，不主动清理，门控仍按旧角色 | 即时生效场景不要依赖缓存 | `grep -rn "projectRoleOf" libci-console/src/main/java/org/febit/libci/platform/console/auth` 看有效期 |
| 把资源入口禁 DAO 扩到所有 auth 类 | `RealtimeRpcAuthing` 与 `AuthingCache` 无 `ProjectResource` 与 `ensure`，只读反查直连 DAO 是既定形态 | 只对资源入口禁 DAO，实时鉴权与角色缓存保持现状 | `grep -rln "ProjectResource" libci-console/src/main/java/org/febit/libci/platform/console/auth` 看规则对象 |
