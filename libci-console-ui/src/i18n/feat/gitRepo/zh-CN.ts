/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/gitRepo keys must stay identical to en-US.ts (guarded by test).
export default {
  gitRepoAdminList: {
    action: {
      view: {
        label: "查看详情",
        tooltip: "查看详情",
      },
    },
    detail: {
      title: "代码仓库详情 · {name}",
      sections: {
        lifecycle: "生命周期",
        overview: "基本信息",
        source: "代码源信息",
        urls: "访问地址",
      },
      urlHome: "主页",
      urlHttp: "HTTP",
      urlHttps: "HTTPS",
      urlSsh: "SSH",
    },
    desc: "跨项目检索代码仓库。",
    empty: {
      noMatch: "未找到匹配的仓库。",
      none: "暂无仓库",
    },
    filters: {
      archived: {
        placeholder: "请选择归档状态",
      },
      deleted: {
        placeholder: "请选择删除状态",
      },
    },
    title: "代码仓库",
  },
  projectGitRepos: {
    action: {
      copyId: {
        label: "复制 ID",
      },
      pin: {
        label: "置顶",
      },
      unpin: {
        label: "取消置顶",
      },
      loadMore: {
        label: "加载更多",
      },
      unarchive: {
        label: "解归档",
      },
    },
    count: "已加载 {shown} / 共 {total} 个仓库",
    desc: "项目关联的代码仓库。",
    pinned: {
      add: "添加置顶",
      searchPlaceholder: "搜索仓库",
    },
    dragHandle: {
      label: "拖动以排序",
    },
    empty: {
      noMatch: "未找到匹配的仓库。",
      none: "暂无关联仓库",
      allPinned: "当前页仓库均已置顶在上方「已置顶」分组",
    },
    unbind: {
      confirm: {
        title: "解绑仓库",
        message: "确认解绑「{name}」？解绑后该仓库将不再出现在项目中。",
      },
    },
    lifecycle: {
      archive: {
        title: "归档仓库",
        desc: "归档后将停用该仓库的流水线触发。",
        confirm: {
          title: "归档仓库",
          message: "归档「{name}」将吊销仓库凭据、停用订阅并注销 Runner；解归档后需重新配置。",
        },
        success: "仓库已归档",
      },
      unbind: {
        title: "解绑仓库",
        desc: "解除项目与该仓库的关联。",
        confirm: {
          label: "确认解绑",
          tooltip: "需与仓库完整路径一致（忽略首尾空格）",
          pathHint: "请输入仓库完整路径以确认。",
          pathMismatch: "需与仓库完整路径一致（忽略首尾空格）",
        },
        success: "仓库已解绑",
      },
      unarchive: {
        confirm: {
          title: "解归档仓库",
          message: "解归档「{name}」后，凭据、订阅与 Runner 需重新配置。确认继续？",
        },
      },
      check: {
        webhooks: {
          title: "Webhook 订阅",
          empty: "暂无订阅",
        },
        credentials: {
          title: "凭据",
          empty: "暂无有效作用域凭据",
        },
        runners: {
          title: "Runner",
          empty: "暂无 Runner",
        },
      },
      task: {
        title: "清理清单",
        intro: "需分两步清理以下项。",
        checking: "正在核对…",
        noItems: "无需清理，可直接{action}",
        progress: "已完成 {done}/{total} 项",
        prepare: "开始清理",
        ready: "可执行{action}",
        close: "关闭",
        state: {
          webhooks: {
            pending: "待禁用",
            running: "禁用中",
            done: "已禁用",
            failed: "禁用失败",
          },
          credentials: {
            pending: "待吊销",
            running: "吊销中",
            done: "已吊销",
            failed: "吊销失败",
          },
          runners: {
            pending: "待注销",
            running: "注销中",
            done: "已注销",
            failed: "注销失败",
          },
          auth: {
            pending: "待授权",
            running: "授权中",
            done: "已授权",
            failed: "授权失败",
          },
          cleanup: {
            pending: "待清理",
            running: "清理中",
            done: "已清理",
            failed: "清理失败",
          },
          finalArchive: {
            pending: "待归档",
            running: "归档中",
            done: "已归档",
            failed: "归档失败",
          },
          finalUnbind: {
            pending: "待解绑",
            running: "解绑中",
            done: "已解绑",
            failed: "解绑失败",
          },
        },
      },
      step: {
        authorize: "授权 Git 平台",
        cleanupQuickLink: "清理 Git 平台授权",
        revokeCredentials: "吊销作用域凭据",
        disableWebhooks: "停用订阅",
        deregisterRunners: "注销 Runner",
        archive: "归档仓库",
        unlink: "解绑仓库",
      },
      failure: {
        title: "操作未完成",
        message: "「{step}」失败，后续步骤已停止。",
        refresh: "重试",
        reconfirm: "重新确认",
      },
      preflight: {
        title: "核对失败",
        message: "部分前置数据未能加载，请重试后再继续。",
        retry: "重新核对",
      },
      props: {
        never: "永不过期",
        noTags: "无标签",
      },
      reauth: {
        message: "需完成 Git 平台授权才能解绑。",
        issue: "重新授权",
      },
    },
    feedback: {
      unbound: {
        title: "仓库已解绑",
      },
      unarchived: {
        title: "仓库已解归档",
      },
      pin: {
        title: "已置顶",
      },
      unpin: {
        title: "已取消置顶",
      },
      pinFailed: {
        title: "置顶失败",
      },
      pinLimit: {
        desc: "最多置顶 {max} 个仓库",
      },
      reorderFailed: {
        title: "排序失败",
      },
      credentialPartialSaved: {
        title: "部分凭据已保存，请检查未通过的部分",
      },
    },
    section: {
      extra: "附加信息",
      link: "关联信息",
      cloneAddr: "仓库地址",
      credential: "凭据",
      connection: "连接信息",
    },
    credential: {
      hint: "凭据类型由克隆地址协议决定。",
      sshTitle: "SSH 凭据",
      passwordTitle: "密码凭据",
      sshRemoveConfirm: "确认删除该 SSH 凭据？删除后将改用仓库默认凭据拉取代码。",
      pwdRemoveConfirm: "确认删除该账号密码凭据？",
      none: "填写克隆地址后显示凭据。",
      addSsh: "添加 SSH 凭据",
      addPwd: "添加账号密码凭据",
      discard: "放弃修改",
      undo: "撤销",
      notConfigured: "尚未配置访问凭据",
      sshConfigured: "已配置私钥（{type}）",
      sshConfiguredNoType: "已配置私钥",
      pwdConfigured: "已配置账号：{username}",
      tokenConfigured: "已配置访问令牌",
      reenterSecret: "私钥或密码不会再次显示。修改时请重新填写。",
      pendingRemove: "保存后将删除该凭据。",
    },
    quickLink: {
      title: "快捷关联仓库",
      trigger: {
        label: "快捷关联",
      },
      step: {
        auth: "授权",
        select: "选择仓库",
        review: "确认信息",
        credential: "确认凭据",
      },
      auth: {
        instancePlaceholder: "选择 Git 实例",
        pickHint: "仅列出已启用快捷关联的实例",
        scopeUpgraded: "授权范围不足，请重新授权",
        expired: "授权已过期，请重新授权",
        start: "开始授权",
        instanceRequired: "请先选择 Git 实例",
        unsupportedKind: "该 Git 实例类型不支持快捷关联",
      },
      select: {
        searchPlaceholder: "搜索仓库",
        search: "搜索",
        selectHint: "请选择一个仓库后继续",
        empty: "未找到可关联的仓库",
        noAdmin: "需要仓库维护者权限",
        alreadyImported: "已经关联过",
        boundChecking: "正在核对已关联的仓库…",
        boundFailed: "无法核对已关联仓库，可能重复关联。",
        private: "私有",
        next: "下一步",
        gitRepoRequired: "请先选择一个仓库",
        selected: "已选：{name}",
      },
      review: {
        desc: "信息已自动填写，确认后继续。",
        credentialPending: "访问令牌将在下一步生成。",
        confirm: "确认并授权",
        continue: "继续",
      },
      credential: {
        cloneUrl: "克隆地址",
        username: "用户名",
        token: "访问令牌",
        tokenOnce: "请及时复制令牌并妥善保存。",
        confirm: "确认并关联",
      },
      confirm: {
        success: "仓库已关联。",
      },
      webhook: {
        failed: "仓库已关联，但 Webhook 未配置，推送不会触发流水线。",
      },
      discard: {
        title: "放弃本次授权？",
        message: "访问令牌已创建，仓库尚未关联。关闭不会撤销令牌。",
        confirm: "放弃并关闭",
      },
      action: {
        reAuth: {
          label: "重新授权",
        },
        back: {
          label: "上一步",
        },
      },
      handoff: {
        received: "已收到授权结果，正在继续…",
        noSession: "授权会话已失效，请重新授权。",
        timeoutTitle: "未收到授权结果",
        timeout: "授权未完成，请重试。",
        useInline: "在当前页重新授权",
      },
      callback: {
        processing: "正在完成授权…",
        processingHint: "请保持本页开启。",
        missingParams: "授权已过期，请重新授权",
        failedTitle: "授权未完成",
        exchangeFailed: "获取访问令牌失败",
        backHome: "返回首页",
        closeTab: "关闭本页",
        handoffTitle: "授权已完成",
        handoffForwarded: "请返回原窗口继续关联",
        handoffUnsupported: "请在原窗口重新授权",
        signInRequired: "授权需要有效登录会话，请重新登录。",
      },
    },
  },
  projectGitRepoHome: {
    title: "{name}",
    back: "返回仓库列表",
    archivedBanner: "该仓库已于 {date} 归档。您可以查看文件、克隆和解绑，但不能触发流水线或修改仓库设置。",
    archivedBannerNoDate: "该仓库已归档。您可以查看文件、克隆和解绑，但不能触发流水线或修改仓库设置。",
    archivedReadonly: "仓库已归档，需解归档后编辑",
    header: {
      noDefaultBranch: "未设置",
    },
    actions: {
      trigger: "触发流水线",
      star: "加星",
      unstar: "取消加星",
      enter: "进入仓库",
      openHome: "前往仓库主页",
    },
    overview: {
      branchTitle: "分支",
      tagTitle: "标签",
      commitsTitle: "最近提交",
      noBranches: "暂无分支",
      noTags: "暂无标签",
      noCommits: "暂无提交记录",
      defaultBranchOption: "默认分支",
      filterRefs: "过滤分支或标签",
      noMatchRefs: "未找到匹配的分支或标签",
      loadMore: "加载更多",
      commitCount: "已显示 {shown} / {total} 条",
      refresh: "刷新",
      source: {
        local: "平台",
        gitHost: "远程",
        localNoBranchFilter: "平台记录不按分支筛选",
        configure: "去配置",
      },
    },
    settings: {
      defaultBranch: "默认分支",
      defaultBranchHint: "未设置时，使用仓库自身的默认分支。",
      basic: "基本信息",
      sourceAttrs: "源属性",
      danger: "危险操作",
      archive: "归档仓库",
      archiveHint: "归档将清理凭据、订阅与 Runner。",
      unlink: "解绑仓库",
      deleteHint: "解绑将清理 Git 平台集成，仓库与流水线历史保留。",
    },
    feedback: {
      saved: "仓库设置已保存",
      defaultBranchUpdated: "默认分支已更新",
    },
  },
};
