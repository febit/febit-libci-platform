---
name: 函数形状范式
description: 函数形状的判据：卫语句提前返回、穷尽分支替代条件链、IO 与推进分离、异常边界确定不扩散。
---

# 函数形状范式

> 判据：每个方法只有一层缩进的主线；一次调用能确定的事不外溢，失败路径一眼可见。

## 判据

- 判据句式见 [health-and-anti-rot](health-and-anti-rot.md)。
- **主线清晰**：形态=异常情形未前置返回，主体缩进过深；成立条件=读者要跳过守卫才看到主线；排除条件=资源释放与副作用必达路径用 `try` 与 `finally`。
- **分支穷尽**：形态=状态分发用逐级 `if`；成立条件=新增取值会被条件链静默漏掉；排除条件=外部 SDK 状态集合不受本仓控制，留默认分支。
- **职责单一**：形态=一个方法混两类事；成立条件=重试、推进、日志、业务判定相互污染；排除条件=两三行且无分支的方法不必再抽。
- **边界确定**：形态=异常出口不在名字声明的位置；成立条件=调用方无法判断该捕获还是该收敛；排除条件=异常正常上抛且由上层统一处理。

## 示例

### Java

```java
IResponse<StageState> advanceOnce(StageStub stub) {
    var state = store.find(stub);
    if (state == null) {
        return LifecycleErrors.LIFECYCLE_STAGE_NOT_FOUND.response("Stage state not found, it may have been cleaned up");
    }
    return switch (state.status()) {
        case WAITING -> advanceWaiting(state);
        case RUNNING -> advanceRunning(state);
        case CANCELING -> advanceCanceling(state);
        case SUCCESS, FAILED, CANCELED, SKIPPED -> IResponse.ok(state.value());
    };
}
```

- **卫语句**：查不到 state 立即返回，后续全是非空假设。
- **穷尽 switch**：状态全部取值一次列尽，新增枚举值时这里编译期需要处理。
- **门面与实现分离**：同类的 `advance` 只做重试包装 `advanceHelper.withRetry(stub, this::advanceOnce)`。
- **私有静态小函数**：`warnStuck(stub)` 只做告警。

- **提前返回**：`stop` 在 `shared.isEmpty()` 时立即返回，后续逻辑无须包进 `else`。
- **中断信号优先**：捕获 `InterruptedException` 时先 `Thread.currentThread().interrupt()` 再记录。
- **失败收敛到一个名**：`tryStop` 内部 try-catch 并 `log.warn`，对外声明尽力而为。

### TypeScript

- 纯转换优先：转换函数入参即结果，无 IO。
- 副作用留在调用方：纯函数不承担请求与通知，单测可直接调用。

## 边界与例外

- **需要统一出口时不用卫语句**：涉及资源释放与副作用必达的路径，`try` 与 `finally` 优先于早返回。
- **外部枚举需兜底**：第三方 SDK 的状态集合不受本仓控制，`switch` 要留默认分支。
- **小方法不强拆**：两三行且无分支的方法不必再抽一层。
