---
name: 访问点与权限码
description: 写或改端点准入、前端权限门控时读：Access 枚举、注解、AccessVO 与权限码拼接。
---

# 访问点与权限码

## WHAT

接口 `org.febit.libci.platform.common.domain.access.Access`：extends `IEnumNameValued`，唯一方法 `ResourceType resource()`；`getValue()` 来自枚举契约，默认返回 `name()`。访问点即该枚举常量。
枚举 `ProjectAccess` / `SpaceAccess` / `GitRepoAccess` / `RunnerAccess` / `PipelineAccess` / `PipelinePlanAccess` / `JobAccess`：均在 `libci-common` 的 `org.febit.libci.platform.common.domain.access` 包，各自把 `resource()` 固定到一个 `ResourceType`。`RunnerAccess` 常量携带小写 `value`，wire 值随之小写。
注解 `org.febit.libci.platform.common.auth.Permissions`：命名空间注解，自身无 `@Target` 不可直接标注，只承载常量与嵌套注解 `BasicUser` / `Admin` / `Maintenance` / `Runner` / `RunnerJob` / `Internal` / `GitWebhook`，嵌套项均 `@Target(METHOD)`。常量 `ADMIN` 即 `libci:any:admin`，被各 `*Authing` 复用作超管旁路。
注解 `org.febit.boot.permission.AnonymousApi`：外部库 febit-boot 的匿名放行，`@Target({METHOD, TYPE})`；`value=false` 可显式取消从类继承来的匿名。
类 `org.febit.libci.platform.boot.auth.PermissionVerifierImpl`：真实判定入口，决定注解与权限串如何兑换成放行。
类 `AccessVO`：`libci-console` 的 `console.model.auth` 包，`module` 承载 `access.resource()` 的资源域，`value` 承载 `getValue()`，二者拼出前端权限码。
前端 `libci-console-ui/src/domain/permission.ts`：`MemberCode` 与 `AdminCode` brand、`memberCode` / `adminCode`、`toMemberCodes` / `toProjMemberCodes`、`roleToCode(role)`、`filterByPermission`。
前端常量表：`project-scopes.ts` 的 `ProjScope` 管项目内，`admin-scopes.ts` 的 `AdminScope` 管平台后台。

## WHEN

- 适合：新增访问点、给端点选注解、写前端门控
- 不适合：判断「对该实例能不能操作」 → [authing.md](authing.md)
- 不适合：登录、令牌与身份来源 → `libci-boot` 模块
- 不适合：前端权限门控的组件选型 → [permission-and-state.md](../../../frontend/vue/references/permission-and-state.md)

## HOW

1. 加访问点：在 `libci-common` 的 `domain/access` 对应枚举加常量，`resource()` 保持本资源域
2. 选注解：项目区 `@Permissions.BasicUser`，超管 `Admin`，维护区 `Admin` 与 `Maintenance` 叠加，Runner 资源 `Runner`，作业级 `RunnerJob`，内部回调 `Internal`，仓库回调 `GitWebhook`，匿名 `@AnonymousApi`
3. 加资源级：`authing.<资源>().ensure(<Access>, id)`，写法见 [authing.md](authing.md)
4. 下发：成员关系装配时 `accesses.stream().map(AccessVO::of)`；项目 admin 走 `ProjectMembershipVO.ALL_ACCESSES`，空间 admin 走 `SpaceAccess.values()`
5. 前端：项目码加 `ProjScope`，平台码加 `AdminScope`，页面用对应的 `can` 门控
6. 守护：`permission.test.ts` 补拼接断言，`project-scopes.test.ts` 与 `admin-scopes.test.ts` 补常量值断言，`permission-code-guardrails.test.ts` 扫散落字面量

### 示例

访问点转为下发对象，节选自 `libci-console/src/main/java/org/febit/libci/platform/console/model/auth/AccessVO.java`：

```java
public static AccessVO of(Access access) {
  var vo = new AccessVO();
  vo.setModule(access.resource());
  vo.setValue(access.getValue());
  return vo;
}
```

权限码拼接，节选自 `libci-console-ui/src/domain/permission.ts`：

```ts
export function toProjMemberCodes(accesses: AccessVO[]): MemberCode[] {
  const codes: MemberCode[] = [];
  for (const a of accesses) {
    const module = String(a.module ?? "").toUpperCase();
    if (!module) {
      logger.warn("permission", "Access entry without module, skipped", {access: a});
      continue;
    }
    codes.push(module === "PROJECT"
        ? memberCode(`project:this:${a.value}`)
        : memberCode(`project:this:${module.toLowerCase()}:${a.value}`));
  }
  return codes;
}
```

判定，节选自 `libci-console-ui/src/stores/permission.ts`：

```ts
function canInProject(projectId: number | string | null | undefined, code: MemberCode): boolean {
  if (code.includes(":this:") && projectId == null) {
    return false;
  }
  return can(code);
}
```

## 参考

### 注解选择

| 注解 | 用于 | 实际权限项 | `PermissionVerifierImpl` 判定 |
|:--|:--|:--|:--|
| `@Permissions.BasicUser` | 项目区端点、当前用户端点，项目端点再叠加 `ensure` | `libci:any:basic` | 账户主体命中即放行，不查权限表；机器主体只比对其隐式码 |
| `@Permissions.Admin` | 超管端点 | `libci:any:admin` | 账户区端点全量放行；workload-only 机器通道不放行 |
| `@Permissions.Maintenance` | 维护区端点 | `libci:any:maintenance` | 可授予，非 workload 码；只持该串者同样放行，admin 短路优先 |
| `@Permissions.Runner` | Runner 协议端点 | `libci:any:runner` | RUNNER 主体按 kind 命中该串 |
| `@Permissions.RunnerJob` | 作业级端点 | `libci:any:runner-job` | RUNNER_JOB 主体按 kind 命中；runner 令牌进不来 |
| `@Permissions.Internal` | 内部回调端点 | `libci:any:internal` | INTERNAL 主体按 kind 命中该串 |
| `@Permissions.GitWebhook` | Git 仓库 Webhook 回调端点 | `libci:any:git-webhook` | GIT_WEBHOOK 主体按 kind 命中该串 |
| `@AnonymousApi` | 匿名可达端点 | 不产出权限项 | 权限解析前短路为 `ANONYMOUS`，类级标注对全部方法生效 |

判定顺序：匿名或空清单拒绝 → 机器主体按 kind 比对隐式码 → 全 workload 码的端点对账户主体一律拒绝，admin 也不例外 → 含 `basic` 放行 → 持 admin 放行 → 其余任一命中放行。
同一端点标多个 `@Permissions.*` 是 OR 而非 AND，任一权限串命中即过。
缺注解时 febit-boot 判 `FORBIDDEN_ABSENT` 并打 `Missing permission: <Class>#<method>(...)` warn，不会默认匿名可达。

### 权限码格式

| 后端 `AccessVO` | 前端权限码 |
|:--|:--|
| `module=PROJECT`, `value=VIEW` | `project:this:view` |
| `module=GIT_REPO`, `value=MANAGE_INTEGRATION` | `project:this:git_repo:manage_integration` |
| `module=RUNNER`, `value=view` | `project:this:runner:view` |
| `module=PIPELINE_PLAN`, `value=VIEW` | `project:this:pipeline_plan:view` |

- 单段只用于 `module=PROJECT`，其余资源域保留双段
- 整串经 `memberCode()` 小写化，`AccessVO.value` 大小写不统一也不影响结果
- 角色码是唯一不经 `AccessVO` 的码：`roleToCode(role)` 生成 `project:this:role:<role>`，走 `canInProject` 判定
- 权限码字面量只允许出现在 `ProjScope` / `AdminScope` / `devkit/permissionCatalog`，其余代码取常量；三者由 `test/permission-code-guardrails.test.ts` 扫描守护

### 判定链

- `permissionStore.can(code)`：只做 `codes` 存在性判定，`readonly` 为 true 时一律 false，不解析项目前缀
- `permissionStore.canInProject(projectId, code)`：上下文守卫见 SKILL.md 红线⑥，原样比对，不做前缀替换
- `accessStore.can(code)`：`admin:` 前缀先分流 `useAdminStore().can`，其余经 `memberCode` 归一后转调 `canInProject`，项目 id 取自 `projectStore.projectId`
- `useProjectScope().can`：项目页面与业务组件的统一入口，直接转调 `canInProject`；对项目码与 `accessStore.can` 等价，差别只在后者多做 `admin:` 分流与 `memberCode` 归一
- `adminStore.can` 只判 `entered` 与 `admin:` 前缀，不比对具体码；`canManage()` 额外的维护态开关同源
- `perm:` 前缀码，如 `AdminScope.PlatformBasic` / `PlatformAdmin`，不含 `project:this:`，在 `canInProject` 中原样比对 `codes`
- 项目码装载：`useProjectScope.ts` 编排时 `membership.accesses` 经 `toProjMemberCodes` 铺平，再把 `membership.roles` 每一项经 `roleToCode` 并入，取并集而非末项
- 平台码装载：`bootstrapSession` 调 `toMemberCodes(UserApi.mePermissions())`，`perm:` 前缀由 `toMemberCodes` 内部补齐后并入 `codes`
- 列表过滤用 `filterByPermission(items, getCode, can)`，判定函数仍传 `accessStore.can` 或 `useProjectScope().can`
- 按钮门控用 `ActionButton` 的 `:can` 或 `:access-decision`，用法见 [permission-and-state.md](../../../frontend/vue/references/permission-and-state.md)

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| 前端自造 `project:this:git:view` | 后端资源域是 `GIT_REPO`，拼出的权限码永不命中 | 查 `Access` 枚举与 `ProjScope` | `grep -rn "project:this:git:" libci-console-ui/src` |
| `memberCode("project:this:view")` 散落页面 | 拼错静默恒 false | 用 `ProjScope.View` | `cd libci-console-ui && pnpm test -- src/test/permission-code-guardrails.test.ts`，白名单外出现字面量即失败 |
| 项目码直接调 `permissionStore.can(code)` | 跳过 `canInProject` 的项目上下文守卫，无项目时误放行 | 用 `useProjectScope().can` 或 `accessStore.can` | `grep -rn "permissionStore.can(" libci-console-ui/src/views libci-console-ui/src/components` |
| `Access` 实现里写 `module()` | 接口只有 `resource()` 与继承来的 `getValue()`，无 `module()` | 实现 `resource()`，取值用 `getValue()` | `grep -rn "module()" libci-common/src/main/java/org/febit/libci/platform/common/domain/access` |
| `@Permissions.BasicUser` 标在类上 | 注解 `@Target(METHOD)`，编译失败 | 标到方法 | `grep -rn "@Permissions" libci-console/src/main/java/org/febit/libci/platform/console/api` 看所在行 |
| 项目权限码走 `toMemberCodes` | 多补 `perm:` 前缀，与 `project:this:*` 永不相等 | 项目权限码用 `toProjMemberCodes` | `grep -rn "toMemberCodes(" libci-console-ui/src/views libci-console-ui/src/components` |
| 用 `adminStore.can(code)` 判项目码 | 只判 `entered` 与 `admin:` 前缀，不比对具体码，门控失真 | 用 `useProjectScope().can` | `grep -rn "adminStore.can(" libci-console-ui/src/views libci-console-ui/src/components` |
