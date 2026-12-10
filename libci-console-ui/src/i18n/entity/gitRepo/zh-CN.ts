/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/gitRepo keys must stay identical to en-US.ts (guarded by test).
export default {
  gitRepo: {
    action: {
      copyPath: {
        label: "复制路径",
      },
      unbind: {
        label: "解绑",
        confirm: {
          message: "确认从项目解绑「{name}」？",
        },
      },
      link: {
        label: "手动关联",
      },
    },
    props: {
      cmdbUid: {
        label: "CMDB 资产标识",
      },
      description: {
        placeholder: "请输入仓库描述",
      },
      instanceId: {
        label: "Git 实例",
      },
      name: {
        placeholder: "请输入仓库显示名",
      },
      path: {
        placeholder: "如 group/repo，可多级",
      },
      sourceAttrs: {
        homeUrl: {
          label: "主页地址",
        },
        namespaceId: {
          label: "命名空间 ID",
        },
        namespacePath: {
          label: "命名空间路径",
        },
        orgId: {
          label: "组织 ID",
        },
        orgPath: {
          label: "组织路径",
        },
        gitRepoId: {
          label: "源仓库 ID",
        },
        rootNamespaceId: {
          label: "根命名空间 ID",
        },
        rootNamespacePath: {
          label: "根命名空间路径",
        },
      },
      urlHttp: {
        label: "HTTP",
      },
      urlHttps: {
        label: "HTTPS",
      },
      cloneUrl: {
        placeholder: "粘贴克隆地址",
        add: "添加克隆地址",
        overwrite: "已存在同类型的克隆地址，确定覆盖？",
        removeConfirm: "确认删除克隆地址「{url}」？",
        prefixError: "地址需以 ssh://、http:// 或 https:// 开头，或为 {'user@host:path'}",
        formatError: "克隆地址格式不正确",
      },
      urlSsh: {
        label: "SSH",
      },
      sshKeyCredential: {
        privateKey: {
          label: "私钥",
          placeholder: "粘贴私钥全文",
        },
        passphrase: {
          label: "私钥口令",
          placeholder: "留空表示无口令",
        },
      },
      passwordCredential: {
        username: {
          label: "用户名",
        },
        password: {
          label: "密码 / 访问令牌",
          placeholder: "支持密码或个人访问令牌（PAT）",
        },
      },
    },
  },
};
