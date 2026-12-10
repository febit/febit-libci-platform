---
name: 可靠性设计指南
description: 可靠性约定：幂等、健壮性原则与日志规范。
---

# 可靠性设计指南

> 禁止项与 [coding-java 五、禁令](coding-java.md#五禁令) 不重叠：本文件管 **状态写入可靠性**，coding-java 管代码写法。

## 一、幂等性（原子状态转换）

状态变更经乐观锁保证幂等：

```text
1. get(key) → 读当前值 + 版本号
2. 前置检查（状态合法？）
3. 原子写入(key, newValue, expectedVersion)：版本号不匹配则失败
4. 写入冲突 → 返回错误，由上层决定重试或终止
```

### 错误处理

**核心规则**：含状态写入、或被其依赖的方法，不得吞错误。

**正例**：每处失败都返回错误

```java
IResponse<Void> complete(TaskId id, Report report) {
  var entry = store.get(id);
  if (entry.isEmpty()) return Errors.NOT_FOUND.response("not found: {0}", id);
  var state = entry.get();
  if (!state.canComplete()) return Errors.INVALID_STATE.response("invalid: {0}", id);
  var rev = store.update(state.version(), state.complete(report));
  if (rev.isEmpty()) return Errors.CONFLICT.response("conflict: {0}", id);
  return IResponse.ok();
}
```

**反例**：缺前置检查与冲突处理，失败静默

```java
void complete(TaskId id, Report report) {
  var state = store.get(id).get();       // 可能 NPE
  store.put(id, state.complete(report)); // 非 RUNNING 也覆盖，冲突静默丢失
}
```

前置检查须覆盖 **存在性**与 **状态合法性** 边界，不得假设输入合法：空集合、缺行、非法状态皆须显式返回。

### 重试策略

写入冲突后需区分可重试与不可重试：

| 类型     | 场景                     | 行为         |
|----------|--------------------------|--------------|
| 可重试   | 乐观锁冲突（竞争条件）   | 有限次数重试 |
| 不可重试 | 业务规则违反（状态非法） | 立即返回错误 |

批量操作部分失败即整体失败，错误须原样上抛，不吞、不降级为部分成功。

## 二、健壮性设计原则

> 健壮性不是「不报错」，是「错在该响处响、炸在该炸处炸」。判据：

- **脆弱范式 silent → loud**：失败须显式暴露。原子写入失败 → 抛异常；分支缺省 → 抛 `Unsupported`；解析失败 → 报错，不回退默认值。
- **作用域收纳**：副作用与可变状态收在最小作用域；须共享时收敛到唯一权威，见 [architecture 分层原则](architecture.md#分层原则)。

> 通用吞异常 / 裸 `Exception` / 可变出参见 [coding-java 五、禁令](coding-java.md#五禁令)。

## 三、日志规范

| 级别    | 用途             | 生产环境 |
|---------|------------------|:--------:|
| `error` | 需立即处理的错误 |    是    |
| `warn`  | 潜在问题         |    是    |
| `info`  | 关键业务步骤     |    是    |
| `debug` | 调试信息         |    否    |

- 使用 Slf4j（`@Slf4j`）
- 日志用 `{}` 占位符，禁字符串拼接
- 禁 `e.printStackTrace()`；禁打印敏感信息
- 写状态失败分支至少一条 error 或 warn，成功步骤用 info
- 排障时能从日志定位到具体请求 / 步骤：带动作或状态、关键 id 与失败原因；跟踪参数随链路透传

## 项目附加条款

本项目基于 ETCD 状态机，原子状态转换通过 **CAS（Compare-And-Swap）** 实现，以 `modRevision` 作为版本号。

- IResponse / IErrors 使用见 [febit skill](../skills/java/febit/SKILL.md)
