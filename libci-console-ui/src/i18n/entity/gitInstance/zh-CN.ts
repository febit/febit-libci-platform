/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/gitInstance keys must stay identical to en-US.ts (guarded by test).
export default {
  gitInstance: {
    action: {
      clearAdminCredential: {
        confirm: "确认移除管理员令牌？",
      },
      clearOauthCredential: {
        confirm: "确认移除 OAuth 凭据？",
      },
      disable: {
        confirm: "停用后，依赖此实例的项目将受影响。确认停用？",
      },
      enable: {
        confirm: "确认启用？",
      },
      quickLinkEnable: {
        confirm: "确认启用快捷关联？",
        hint: "完成前置配置后可启用",
        label: "启用快捷关联",
        tooltip: "启用快捷关联",
      },
      quickLinkDisable: {
        confirm: "确认停用快捷关联？",
        label: "停用快捷关联",
        tooltip: "停用快捷关联",
      },
    },
    feedback: {
      disabled: {
        title: "Git 实例已停用",
      },
      enabled: {
        title: "Git 实例已启用",
      },
      quickLinkDisabled: {
        title: "快捷关联已停用",
      },
      quickLinkEnabled: {
        title: "快捷关联已启用",
      },
    },
    props: {
      webBaseUrl: {
        label: "Web 访问地址",
        placeholder: "如 https://git.x.com",
      },
      apiBaseUrl: {
        label: "API 地址",
        placeholder: "如 https://api.git.x.com",
      },
      repoBaseUrlHttp: {
        label: "HTTP 仓库地址基址",
        placeholder: "如 http://git.x.com/",
      },
      repoBaseUrlHttps: {
        label: "HTTPS 仓库地址基址",
        placeholder: "如 https://git.x.com/",
      },
      repoBaseUrlSsh: {
        label: "SSH 仓库地址基址",
        placeholder: "如 {'git@git.x.com:'}",
      },
      cmdbUid: {
        label: "CMDB 资产标识",
        placeholder: "资产系统关联标识",
      },
      name: {
        placeholder: "请输入展示名",
      },
      kind: {
        label: "类型",
        placeholder: "选择类型",
      },
      slug: {
        placeholder: "如 gh / gl-ee",
        autoGen: {
          label: "将自动生成：{slug}",
        },
      },
      quickLinkEnabled: {
        label: "快捷关联",
        on: "已启用",
        off: "未启用",
      },
      quickLinkConfig: {
        props: {
          clientId: { label: "Client ID", placeholder: "Git 服务中登记的 OAuth 应用 Client ID" },
          redirectUri: {
            label: "OAuth 回调地址",
            hint: "系统自动生成，请复制到 Gitea / GitLab 的 OAuth 应用配置中登记",
          },
          clientSecret: {
            label: "Client Secret",
            placeholder: "留空则不修改",
            configured: "已配置",
            unset: "尚未配置",
          },
          adminUsername: { label: "管理员账号", placeholder: "Gitea 管理员账号" },
          adminAccessToken: {
            label: "管理员令牌",
            placeholder: "留空则不修改",
            configured: "已配置",
            unset: "尚未配置",
          },
          botUsernamePrefix: { label: "用户名前缀", placeholder: "例如 libci-bot-" },
          botEmailSuffix: { label: "邮箱后缀", placeholder: "例如 {'@example.com'}" },
        },
      },
    },
  },
};
