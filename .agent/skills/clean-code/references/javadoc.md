---
name: 详细档 Javadoc 写法
description: 公共 API / 工具类 / 共享 composable 的详细档 Javadoc 与 JSDoc 写法：契约、返回值语义、字段动机写到哪一层。
---

# 详细档 Javadoc 写法

> 判据：注释承载签名、命名与类型都表达不了的后果。

进入本篇的前提：目标是一处调用方只读头注释的代码，如公共接口、共享工具、他人会直接 import 的 composable。内部实现按极简档处理，不在本篇范围。

## 判据

- 判据句式见 [health-and-anti-rot](health-and-anti-rot.md)。
- **能被代码推翻**：形态=名字、返回值语义或约束已变而注释未改；成立条件=调用方按注释做分支会写错；排除条件=无法随代码同步维护的注释不写。
- **写后果不写动作**：形态=注释复述校验步骤；成立条件=读者想知道的是失败与空值语义；排除条件=签名与类型已说清的内容不重复。
- **写缺口不写常识**：形态=只写调用方猜得到的约束；成立条件=默认值、单位或失效情形不写就会误用；排除条件=私有方法与组件内部按极简档。
- **说不清就不写**：形态=一句话讲不清适用条件与失效情形；成立条件=注释成了第二份模糊契约；排除条件=该补的是命名或结构，不是注释。

## 示例

### Java

**方法级写返回值与失败语义。**

```java
/**
 * 归一化引用
 *
 * @return 归一化后的 ref；非法 ref 返回 {@code null}
 */
@Nullable
String normalizeRef(String url, String ref, @Nullable CredentialsProvider credentials);
```

- `@return` 写空值情形，而不是重复方法名已说的「归一化」。
- `@Nullable` 与 `@return` 的 `{@code null}` 成对出现：注解给编译器，注释给人。
- 同接口的 `fetch` 不写 Javadoc，名字与签名已够，加了是复述。

**字段级写存在动机。**

```java
/** 卡住告警专用 debouncer（独立于推进 debouncer，key 不冲突） */
private final CaffeineDebouncer<StageStub> stuckDebouncer;
```

- 类名已说「是 debouncer」，注释补的是为什么另开一个：与推进用的 debouncer 的 key 空间必须隔离。
- 「为什么另有一个同类型实例」是名字表达不了的，这类解释正属必要注释。

### TypeScript

**导出函数级写禁令与允许位置。**

```ts
/**
 * 项目内成员权限码。**业务代码勿直接传字面量** —— 用 `@/domain/project-scopes` 的 `ProjScope.Xxx`。
 *
 * 字面量只允许出现在铺平表（`ProjScope` / `devkit/permissionCatalog`）内，其余一律走常量。
 */
export declare function memberCode(c: string): MemberCode;
```

- 一段 JSDoc 同时给出不要怎么做、该怎么做、例外在哪。
- 同文件 `adminCode` 不重复论证，一句「理由同 `memberCode`」加自身差别即可。

## 边界与例外

- **仅详细档如此**。私有方法、Service 与组件内部按极简档，命名不够就改名。
- **Javadoc 不是文档站替身**：结构性说明、教程式示例、变更历史不进注释。
- **License 头与 TODO 标记**按仓库既有约定处理，本篇不论。
