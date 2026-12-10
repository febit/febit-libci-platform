---
name: JSON 序列化用法
description: 读写 JSON、做泛型反序列化或定制 mapper 时读：JacksonUtils 门面、JacksonCodec 契约、JacksonTypes 类型常量与 Jackson 3 的包名边界。
---

# JSON 序列化用法

## WHAT

工具类 `org.febit.lang.jackson.JacksonUtils`：全局 `JacksonCodec` 的静态门面。
组成：`json()` / `prettyJson()` / `yaml()` 取内置 codec；`jsonify(obj)` 与别名 `toJsonString(obj)` 出字符串；`writeTo(Writer \| OutputStream, obj)` 直接写出；`parse*` 族把 `String` 或 `Reader` 转成 `T` / `Map` / `List` / 数组；`to*` 族把任意对象转成这些形态。

接口 `org.febit.lang.jackson.JacksonCodec`：`mapper()` 暴露底层 `ObjectMapper`，`typeFactory()` 与 `typeOf(Type)` 造 `JavaType`，`stringify` / `writeTo` / `parse*` 与门面同名。

工具类 `org.febit.lang.jackson.JacksonTypes`：`FACTORY` 为 `TypeFactory`，另有 `STRING` / `INTEGER` / `MAP` / `MAP_NAMED` / `LIST` / `LIST_STRING` / `ARRAY` / `ARRAY_STRING` 现成常量。

配套：Jackson 3 的数据绑定在 `tools.jackson.databind`，注解仍在 `com.fasterxml.jackson.annotation`；定制入口为 `JacksonStandard.standard(builder)` 与 `JacksonCodecImpl.ofStandard(builder[, customizer])`。

## WHEN

- 适合：MQ 消息体、etcd 值、JSONB 列、JWT claims 的编解码
- 适合：反序列化到泛型类型，如 `List<Foo>` / `Map<String, Bar>`
- 适合：某客户端需要独立命名策略，如 Gitea 的 snake_case
- 不适合：DTO 上的注解组合与构造形态 → [lombok](../../lombok/SKILL.md)
- 不适合：端点输出协议与响应信封 → [web-api](../../spring/references/web-api.md)

## HOW

1. 序列化：`JacksonUtils.jsonify(bean)`，写流用 `writeTo(out, bean)`
2. 简单反序列化：`JacksonUtils.parse(text, Foo.class)`，无匹配内容返回 `null`
3. 泛型反序列化：`JacksonUtils.parse(text, JacksonTypes.FACTORY.constructCollectionType(List.class, Foo.class))`
4. 对象转可落库的 Map：`JacksonUtils.toNamedMap(bean)`，即 `Map<String, Object>`
5. 反序列化到已存在的结构：`toNamedMap` / `toList` / `to(source, Type.class)`，不复用 `parse` 系列
6. 定制 mapper：`JacksonStandard.standard(JsonMapper.builder()).propertyNamingStrategy(...).build()`

### 示例

写入 JSONB 列，来源 `libci-console/src/main/java/org/febit/libci/platform/console/repository/SysAuditRepo.java`：

```java
po.setData(JacksonUtils.toNamedMap(event.data()));
```

独立 mapper，来源 `libci-clients/src/main/java/org/febit/libci/platform/clients/gitea/config/JsonMapperHolder.java`：

```java
@UtilityClass
class JsonMapperHolder {

    static final JsonMapper MAPPER = JacksonStandard.standard(JsonMapper.builder())
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .build();
}
```

## 参考

### JacksonUtils 方法矩阵

`*` 表示既收 `String` 也收 `Reader`；`to*` 系列收任意源对象。

| 方法 | 产出 |
|:--|:--|
| `json()` / `prettyJson()` / `yaml()` | `JacksonCodec` |
| `jsonify(obj)` / `toJsonString(obj)` | `String`，两者同义 |
| `writeTo(writer \| out, obj)` | 写入目标流，不关闭 |
| `parse*(src, Class<T>)` | `T`，空输入返回 `null` |
| `parse*(src, Type \| JavaType)` | 泛型 `T` |
| `parseToMap(src)` / `parseToNamedMap(src)` | `Map<Object, Object>` / `Map<String, Object>` |
| `parseToList(src)` / `parseToStringList(src)` | `List<Object>` / `List<String>` |
| `parseToArray(src)` / `parseToStringArray(src)` | 数组，可空 |
| `to(source, Class<T> \| Type \| JavaType)` | 换类型 |
| `toMap` / `toNamedMap` / `toList` / `toStringList` / `toArray` / `toStringArray` | 同上的容器形态 |

带泛型参数的重载多接受 `(keyType, valueType)` 或 `JavaType`，用于嵌套泛型。

### 反例速查

| 反例 | 错在哪 | 正确做法 | 自查方式 |
|:--|:--|:--|:--|
| `[符号不存在]` `import com.fasterxml.jackson.databind.ObjectMapper` 后按本仓方式调 `parse` | 该绑定包与 `tools.jackson.databind` 分属两代，方法签名对不上 | 数据绑定改 `tools.jackson.databind` | `grep -rn "com.fasterxml.jackson.databind" libci-console/src/main/java` |
| `[符号不存在]` 把注解也换成 `tools.jackson.annotation` | 注解包未迁移，编译找不到 | 注解继续用 `com.fasterxml.jackson.annotation` | 看 import 是否只有 `annotation` 子包 |
| `[类型不匹配]` `parse(text, List.class)` 强转为 `List<Foo>` | 类型擦除，元素为 `LinkedHashMap`，取用即 `ClassCastException` | 传 `JacksonTypes.FACTORY.constructCollectionType(...)` | 搜 `parse(` 第二参是否为裸容器 `Class` |
| `[类型不匹配]` 把 POJO 传给 `parse(src, ...)` | 该方法收 `String` 或 `Reader`，编译失败 | 用 `to(source, Type.class)` | 看 `parse(` 实参类型 |
| `[语义反选]` 用 `parseToNamedMap` 处理已是 Map 的值 | 走字符串解析路径，结构与预期不符 | 用 `toNamedMap(source)` | 看入参是否已是对象 |
| `[语义反选]` 以为 `jsonify` 输出稳定字段序 | 输出顺序不是契约，前端不得依赖 | 需要固定序时用 `@JsonPropertyOrder` | 看前端是否按字符串比较 JSON |
| `[越权]` 反序列化请求里的 `role` 字段后直接赋权 | 前端可伪造管理员角色，无报错 | 角色取 `auth` 身份，不取请求体 | `grep -rn "setRole\|role(" libci-console/src/main/java/org/febit/libci/platform/console/api` 对照来源 |
| `[越权]` 各通道 mapper 各配一套反序列化目标类型 | 同一消息在 MQ 与 HTTP 得到不同权限字段 | 统一 `JacksonUtils`，隔离只在独立客户端 | `grep -rn "JsonMapper.builder()" libci-clients/src/main/java` 看处数 |
| `[静默失效]` `new ObjectMapper()` 自建实例 | 不带仓内标准配置，字段名与枚举值与全局不一致 | `JacksonUtils.json()` 取全局 codec | `grep -rn "new ObjectMapper(" libci-console/src/main/java` |
| `[静默失效]` 直接把 `parse` 结果当必有值 | 输入 `null` 或空时返回 `null`，NPE 在下游爆 | 调用点判空 | 看 `parse(` 调用点是否有判空 |
| `[静默失效]` 泛型反序列化传 `Class` 而非 `JavaType` | 编译通过，元素静默降级为 `Map` | 传 `JavaType` | 看第二参是否为 `construct*Type(...)` |
| `[职责错位]` 在 Service 内自建 mapper 处理 HTTP 输出 | 绕过端点协议与统一信封 | 输出形态交 [web-api](../../spring/references/web-api.md) | `grep -rn "ObjectMapper\|JsonMapper" libci-console/src/main/java/org/febit/libci/platform/console/api` |
