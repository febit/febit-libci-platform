---
name: 类型即护栏
description: 用类型在编译期挡住混用与漏分支的判据：brand type、可空标注、判别联合与集中解析函数。
---

# 类型即护栏

> 判据：两个概念能互换位置而编译器不报错，即缺少一道类型；补上它比写注释可靠。

## 判据

- 判据句式见 [health-and-anti-rot](health-and-anti-rot.md)。
- **混用能被拦截**：形态=两个语义不同的字符串标识可互传；成立条件=编译器不报错时业务语义已经错位；排除条件=函数内部临时字符串不做 brand。
- **空值被显式声明**：形态=API 边界可空靠约定而非类型表达；成立条件=调用方不判空即运行期失败；排除条件=`Optional` 与标注二选一，不叠加。
- **漏分支在编译期暴露**：形态=状态分发未穷尽；成立条件=新增取值被静默跳过；排除条件=联合类型成员过多时改判别字段。
- **解析规则只有一处**：形态=拼接或归一化逻辑散落多处；成立条件=两处规则漂移后行为分叉；排除条件=测试工具内的断言不算生产解析。

## 示例

### TypeScript

```ts
import type { Brand } from "@/shared/contract";

export type MemberCode = Brand<string, "MemberCode">;
export type AdminCode = Brand<string, "AdminCode">;
export type PermissionCode = MemberCode | AdminCode;
export type AccessDecision = true | false | string;

export function memberCode(c: string): MemberCode {
  return c.toLowerCase() as MemberCode;
}
```

- **brand type 隔离同构值**：`MemberCode` 与 `AdminCode` 同为字符串，互传即编译错，运行期零开销。
- **构造器承接归一化**：`memberCode` 统一转小写，调用方不各自调用 `toLowerCase`。
- **联合类型表达判定结果**：`PermissionCode` 是二者合集，`AccessDecision` 允许附带拒绝原因字符串。
- **批量解析集中成纯函数**：批量映射只此一份，调用方不各自拼接。

### Java

```java
@Nullable
String normalizeRef(String url, String ref, @Nullable CredentialsProvider credentials);
```

- **可空在两处成对**：返回值与入参都用 `@Nullable` 标注，Javadoc 的 `@return` 同步写明非法入参返回 `null`。
- **空值语义写进契约**：只看签名即知必须判空，不必读实现。

- **可选结果用 `Optional`**：`find(id).isPresent()` 与 `cache.get(key).isEmpty()` 明确表达「可能没有状态」。
- **状态 switch 穷尽**：`switch (state.status())` 一次列完所有状态，新增状态推动调用方补全分支。

## 边界与例外

- **brand type 只在跨层传递时使用**：函数内部的临时字符串不做 brand，标注成本高于收益。
- **`@Nullable` 与 `Optional` 二选一**：API 边界用标注，内部流式处理用 `Optional`，不在一处叠加。
- **联合类型的成员不宜超过三个**：分支过多时改判别字段或独立接口。
