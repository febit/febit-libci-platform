---
name: 安全
description: 安全专题：接入企业安全、密钥与轮换、身份与令牌、传输与入站、审计。
---

# 安全

[← 返回运维索引](README.md)

## 接入企业安全架构

网关 / 认证侧与平台侧分工如下：

| 项       | 网关 / 认证侧                                                                       | 平台侧                                                             |
|----------|-------------------------------------------------------------------------------------|--------------------------------------------------------------------|
| 真实来源 | 覆盖 `X-Real-IP`，剥离外部 `X-Forwarded-*`                                          | `app.http.client-ip.trusted-proxies` 填各跳网段                    |
| 请求标识 | 签发并透传 `X-Request-ID`，见 [observability 的请求标识](observability.md#请求标识) | `app.request-id.trusted-path-prefixes` 只列网关 rewrite 的路径前缀 |
| 认证失败 | 限速、封禁、挑战                                                                    | 记录日志与 `auth_login_failed_total` 指标                          |

设置后，审计记录的来源取自 `trusted-proxies` 声明的网段（验证见 [runbook 的来源地址不对](runbook.md#审计里的来源地址不对)）；401 / 429 记录在网关日志。

## 密钥

| 用途                    | 配置项                                                               | 形态                                                                                          | 生成                      |
|-------------------------|----------------------------------------------------------------------|-----------------------------------------------------------------------------------------------|---------------------------|
| 敏感列加密（每类一组）  | `app.cipher.keys.<purpose>.active`、`versions[].{version, key, alg}` | base64 的 32 字节 AES-256；`alg` 固化算法（当前 `AES_256_GCM`），active 唯一、versions 可多个 | `openssl rand -base64 32` |
| 会话与令牌签名          | `app.auth.jwt.signerKeyId`、`keys[].signer-key` / `verifier-key`     | ES256（P-256）PKCS#8；signer-key 唯一、verifier-key 可多个                                    | 见下                      |
| 数据库、RabbitMQ、Redis | 环境变量                                                             | 口令                                                                                          | 部署方生成                |
| 入站、Runner 令牌       | 控制台签发                                                           | 平台生成                                                                                      | 控制台重置或自助更换      |

```bash
# 各用途 AES-256 加密密钥
for purpose in ci-variable git-instance git-repo job-plan account-mfa; do
  echo "$purpose: $(openssl rand -base64 32)"
done

# ES256 签名密钥对（会话与令牌）
openssl ecparam -name prime256v1 -genkey -noout \
  | openssl pkcs8 -topk8 -nocrypt > jwt-signer.pem
openssl pkey -in jwt-signer.pem -pubout > jwt-verifier.pem
```

### 密钥备份与托管

密钥与数据库、etcd、本地存储备份分离。

- 敏感列加密密钥（`app.cipher.keys.<purpose>.*`）决定历史密文是否可读；签名密钥（`app.auth.jwt.*`）决定已签发令牌是否可验证。
- `versions[]` / `keys[]` 中移除版本后，引用该版本的密文或令牌不可恢复（见[轮换](#轮换)）。

### 敏感列加密

密文与密钥引用作为一个对象同事务落库：

- 密文对象随自身携带密钥引用，不设独立密钥列；同一凭据内多个密文字段各自携带引用。

- 写：由加密服务输出密文对象并整体落库。
- 读：由解密服务按持有者还原；缺 key 或解密失败抛错，不回退明文。
- 覆盖 CI 变量、Git 实例、仓库、作业计划与账号 MFA 等敏感字段。

### 加密密钥轮转

每个用途一组 keys：

- `active`：当前写入版本
- `versions[]`：历史版本
- 新写入用 `active`
- 历史密文按自身 `keyRef.version` 找到对应版本解密

轮转由版本切换与旧版本移除构成：新版本 key 以递增 `version` 加入 `versions[]`，`active` 随之切换；旧版本密文按行重写，`keyRef.version` 与密文同步更新；无密文引用旧版本后移除该 key。

### 签名密钥轮转

签名密钥由 `app.auth.jwt.signerKeyId` 指定唯一签名者：

- `keys[]`：列出全部密钥
- 当前签名者：带 `signer-key` 与 `verifier-key`
- 其余密钥：只带 `verifier-key`，验证历史令牌

平滑轮转不失效已签发令牌：新 key 以新 id 和 `verifier-key` 加入 `keys[]`；`signerKeyId` 切到新 id 后补 `signer-key`；旧 key 保留 `verifier-key` 至其签发的令牌自然过期，随后移除。

私钥泄密时，从 `keys[]` 删除该 key；其签发的令牌立即失效，表现为重登录与 Runner 重登记。

### 轮换

| 触发                 | 对象         | 影响                         | 步骤                                                 |
|----------------------|--------------|------------------------------|------------------------------------------------------|
| 泄漏、离职、合规周期 | 加密列密钥   | 旧密文仍可读，新写入用新版本 | 见[加密密钥轮转](#加密密钥轮转)                      |
| 定期、人员变动       | 令牌签名密钥 | 平滑轮转，已签发令牌继续有效 | 见[签名密钥轮转](#签名密钥轮转)                      |
| 私钥泄密             | 令牌签名密钥 | 该密钥签发的令牌立即失效     | 从 `keys[]` 删除泄密 key → 用户重登录、Runner 重登记 |
| 泄漏                 | Runner 令牌  | 轮换即失效                   | 控制台重置或自助更换                                 |
| 泄漏、三方换绑       | 入站令牌     | 旧代际随版本号递增立即失效   | 控制台重置 → 同步三方 Git 服务                       |

## 身份与令牌

- 登录与 MFA：见 [runbook 的登录渗透监控](runbook.md#登录渗透监控)；网关限流与封禁见 [playbook 的网关规则](playbook.md#网关规则)
- 会话令牌：JWT，TTL 由服务端控制；轮转语义见[轮换](#轮换)
- 登出：客户端丢弃令牌；会话令牌靠 TTL 过期收敛
- 改密码 / 禁用：不吊销已签发令牌，仅 `/auth/renew` 续期路径拒绝
- `issued_credential`：只登记带 `cid` 的长期凭据，不登记会话令牌
- Runner 令牌：控制台重置或自助更换
- job token：不可刷新、不可吊销，TTL 由服务端夹取
- 入站令牌：重置后代际递增，旧代际按 `wv` 校验立即失效。
- 账号删除为软删：写 `deleted_at`；用户名、显示名、密码哈希等 PII 仍保留。

## 传输与入站

- TLS：仅 1.2+，禁用弱套件；到期告警见 [observability 的告警](observability.md#告警)。
- 真实来源：网关信任本层之上的 LB，覆盖 `X-Real-IP`；`trusted-proxies`
  填网关网段。取值链见 [playbook 的来源地址](playbook.md#来源地址)。
- 请求标识：链路规则与信任边界见 [observability 的请求标识](observability.md#请求标识)。
- 入站
  - 只对三方 Git 开放，使用令牌
  - 拒绝压缩体
  - 体积上限见 [playbook 的接口分级与限额评估](playbook.md#接口分级与限额评估)
- 出站（SSRF）
  - 平台主动调三方 Git 服务
  - 目标地址来自管理员为实例配置的 API 地址
  - 用户只传实例 ID，不传 URL
- 日志脱敏：作业变量按定义标记 `masked` 打码；`app.runner.masking.key-patterns` 是按键名做部分匹配的正则列表（`TOKEN` 命中 `MY_TOKEN`），默认空列表；表达式非法时启动失败。

## 依赖与补丁

依赖版本全量在控制台管理员页展示；漏洞扫描与补丁随发布流程提供。

## 审计

审计记录「谁做了什么」。取数与保留见 [reference 的审计取数](reference.md#审计取数)。


