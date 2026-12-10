/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/admin keys must stay identical to en-US.ts (guarded by test).
export default {
  accountList: {
    title: "用户",
  },
  projectList: {
    title: "项目",
  },
  account: {
    desc: "管理平台内全部账号。",
    empty: {
      noMatch: "未找到匹配的账号。",
      none: "暂无账号",
    },
    filters: {
      status: {
        placeholder: "请选择账号状态",
      },
    },
    resetDesc: "将为账号「{username}」设置一个新密码。",
    resetDone: "密码已重置，请通知该账号使用新密码登录。",
    resetTitle: "重置密码",
  },
  accountCreate: {
    feedback: {
      created: {
        title: "账号已创建",
      },
    },
    title: "新建账号",
  },
  accountEdit: {
    title: "编辑账号 · {name}",
    updatedLabel: "更新时间",
  },
  audit: {
    desc: "平台治理操作的审计轨迹。",
    empty: {
      none: "暂无审计记录",
      noMatch: "未找到匹配的审计记录。",
    },
    filters: {
      actorType: {
        placeholder: "请选择操作者类型",
      },
      date: {
        placeholder: "选择时间范围",
      },
      objectType: {
        placeholder: "请选择对象类型",
      },
      severity: {
        placeholder: "请选择严重级别",
      },
    },
    title: "审计日志",
  },
  issuedCredential: {
    action: {
      byScope: {
        tooltip: "按作用域查询",
      },
      expiring: {
        tooltip: "到期窗口查询",
      },
      findByToken: {
        tooltip: "按令牌查询",
      },
      revoke: {
        confirm: {
          title: "确认撤销凭据「{name}」？撤销后持有者将无法继续使用它。",
        },
        label: "撤销",
      },
    },
    desc: "平台签发的凭据记录，不显示凭据内容。",
    empty: {
      none: "暂无签发记录",
      noMatch: "未找到匹配的签发记录。",
    },
    feedback: {
      revoked: {
        message: "凭据已撤销",
      },
    },
    filters: {
      scopeId: {
        placeholder: "按作用域 ID 筛选",
      },
      scopeType: {
        placeholder: "请选择作用域类型",
      },
      q: {
        placeholder: "搜索名称",
      },
      revoked: {
        active: "仅未撤销",
        all: "全部",
        revoked: "仅已撤销",
      },
      rotationGroup: {
        placeholder: "按代际组筛选",
      },
      signingKeyId: {
        placeholder: "按签名密钥 ID 筛选",
      },
      subjectId: {
        placeholder: "按主体 ID 筛选",
      },
      subjectType: {
        placeholder: "请选择主体类型",
      },
    },
    lookup: {
      action: {
        search: {
          label: "查询",
        },
      },
      hint: "按令牌反查签发记录。",
      notFound: "未找到该令牌对应的签发记录",
      props: {
        token: {
          placeholder: "粘贴完整令牌",
        },
      },
      title: "按令牌查询签发凭据",
    },
    query: {
      action: {
        search: {
          label: "查询",
        },
      },
      byScope: {
        hint: "查看该作用域的全部签发历史。",
        title: "按作用域查询签发凭据",
      },
      empty: "该条件下没有签发记录",
      expiring: {
        hint: "查看截止时间前到期的凭据。",
        props: {
          before: {
            placeholder: "选择截止时间",
          },
        },
        title: "查询到期窗口",
      },
    },
    props: {
      expiresAt: { label: "到期时间" },
      hitsLastHour: "近 1 小时使用 {count} 次",
      issued: { label: "签发时间" },
      lastUsed: { label: "最后使用" },
      name: { label: "名称" },
      neverUsed: "从未使用",
      revokedAt: { label: "撤销时间" },
      rotationGroup: { label: "代际组" },
      scope: { label: "作用域" },
      signingKeyId: { label: "签名密钥 ID" },
      status: { label: "状态" },
      subject: { label: "主体" },
    },
    status: {
      active: "有效",
      expired: "已过期",
      revoked: "已撤销",
    },
    title: "签发凭据",
  },
  grant: {
    existingHint: "已授权 {count} 项，此处仅追加。",
    hintAppend: "将追加 {count} 项权限",
    hintAppendTo: "将向 {name} 追加 {count} 项权限",
    loadingExisting: "加载该账号已有权限…",
    selectAccount: "请选择账号",
    selectCode: "请至少选择一个权限码",
    success: "授权成功",
    titleWith: "授权 · {name}",
  },
  holdout: {
    action: {
      delete: {
        confirm: "确认删除流水线「{pipelineId}」的驻留记录？该记录将被移除，不影响流水线历史。",
      },
      sync: {
        confirm: "确认同步？这条驻留记录将被移除。",
        label: "同步到数据库",
      },
    },
    desc: "清理失败后暂存的状态备份，可人工同步或删除。",
    empty: {
      none: "暂无驻留流水线",
    },
    feedback: {
      deleted: {
        title: "已删除驻留记录",
      },
      synced: {
        title: "已同步到数据库",
      },
    },
    title: "驻留流水线",
  },
  permission: {
    action: {
      batchRemove: {
        confirm: "确认批量移除所选授权？",
      },
    },
    desc: "按账号授予或移除权限。",
    empty: {
      noMatch: "未找到匹配的授权记录。",
      none: "暂无授权记录，点击「授权」添加。",
    },
    filters: {
      account: {
        placeholder: "按账号筛选",
      },
      code: {
        placeholder: "请输入权限码",
      },
    },
    title: "权限管理",
  },
};
