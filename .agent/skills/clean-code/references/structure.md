---
name: 类边界范式
description: 类边界的判据：一个类的字段就是它的协作契约，判什么留给新类还是留在原地，以及构造方式的取舍。
---

# 类边界范式

> 判据：一个类的字段读下来属于同一件事；出现第二件事时，先判它是协作方还是该独立成类。

## 判据

- 判据句式见 [health-and-anti-rot](health-and-anti-rot.md)。
- **字段同生命周期**：形态=字段不同时构造或失效；成立条件=读字段推不出它们属于同一件事；排除条件=协作者少于三个且语义同源时不必强分。
- **协作者注入而非自建**：形态=方法体内 `new` 外部组件或静态持有依赖；成立条件=替换实现要改调用点；排除条件=框架托管对象由容器注入。
- **判定与执行分层**：形态=同一个类既决定下一步又执行它；成立条件=改动判定会牵动执行细节；排除条件=两三行且无分支的方法不必再抽。
- **可选参数多时用 builder**：形态=构造参数多且互相不影响；成立条件=调用点只能靠 `true`、`null` 猜语义；排除条件=必填参数少时直接构造器注入。

## 示例

### Java

```java
@Accessors(fluent = true)
@RequiredArgsConstructor(staticName = "of")
public class HeartbeatLease<K> {
    @NonNull private final Lease lease;
    @NonNull private final CaffeineThrottle<K> throttle;
    @NonNull private final EtcdAccessor<K, HeartbeatShared> accessor;
    private final long leaseTtlSeconds;
}
```

- **字段即协作契约**：租约客户端、节流器、状态存取三者围着一个租约的生命周期，全部 `final` 构造器注入。
- **静态工厂取代构造函数**：`staticName = "of"` 让调用点读成 `HeartbeatLease.of(...)`。
- **判定不留在本类**：是否「卡住」的告警与 debouncer 放在 `StageLifecycle`，本类只回答租约是否在活。

- **编排者持有编排所需**：它编排的各个 Store 与生命周期组件同层注入。
- **复杂构建集中一处**：可选组件及其参数由 builder 一次配齐。

### TypeScript

- 契约与其构造器同处：窄类型与它的构造器在同一个 domain 文件。
- 测试专用转换器迁出：测试工具放在 `test-utils`，生产模块不因测试便利放宽归一化。

## 边界与例外

- **两三个字段不必强分**：协作者少于三个且语义同源时，单独成类只增加跳转。
- **builder 不滥用**：必填参数少就直接构造器注入，避免必填项被 builder 掩盖。
- **框架托管对象不自行注入**：Spring Bean 的生命周期交给容器，不自造静态持有。
