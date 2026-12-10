/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// cmp namespace keys must stay identical to en-US.ts (guarded by test).
export default {
  avatar: {
    action: {
      apply: {
        label: "应用",
      },
      cancel: {
        label: "取消",
      },
      change: {
        label: "更换头像",
      },
      remove: {
        confirm: "确认移除头像？移除后需重新上传才能恢复原图。",
        label: "移除头像",
      },
      reupload: {
        label: "重新上传",
      },
      upload: {
        label: "上传图片",
      },
    },
    adjust: "调整头像",
    crop: {
      hint: "拖拽移动或缩放选区。",
    },
    feedback: {
      applied: {
        title: "头像已更新",
      },
      loadFailed: {
        title: "头像加载失败，请重试或重新上传",
      },
      removed: {
        title: "头像已移除",
      },
    },
    title: "头像",
  },
  ciVariable: {
    action: {
      add: {
        label: "新增",
      },
      copy: {
        key: {
          tooltip: "复制变量名到剪贴板",
        },
        value: {
          tooltip: "复制变量值到剪贴板",
        },
      },
      delete: {
        confirm: {
          message: "确认删除变量「{key}」？",
          system: "确认删除系统变量「{key}」（命名空间 {namespace}）？",
        },
      },
      reveal: {
        confirm: {
          title: "将明文展示非隐藏变量值，确认继续？",
        },
        hide: {
          label: "隐藏明文",
        },
        show: {
          label: "显示明文",
        },
      },
    },
    empty: {
      noMatch: "未找到匹配的变量。",
      noGitRepo: "请先选择仓库。",
      none: "暂无变量，点击「新增」添加。",
    },
    feedback: {
      created: {
        title: "变量已创建",
      },
      deleted: {
        title: "变量已删除",
      },
      errorNoGitRepo: {
        title: "请先选择仓库",
      },
      errorProjectNotReady: {
        title: "项目信息还在准备中",
      },
      updated: {
        title: "变量已更新",
      },
    },
    filters: {
      namespace: {
        placeholder: "命名空间",
      },
      kind: {
        placeholder: "类型",
      },
      masked: {
        placeholder: "脱敏",
      },
    },
    props: {
      description: {
        label: "描述",
        placeholder: "请输入变量描述",
      },
      namespace: {
        label: "命名空间",
        placeholder: "选择命名空间",
        optionAll: "全命名空间",
      },
      hidden: {
        desc: "变量值在页面中不可查看",
        label: "隐藏",
      },
      key: {
        label: "变量名",
        placeholder: "如 NPM_TOKEN",
      },
      kind: {
        label: "类型",
      },
      masked: {
        desc: "日志中脱敏展示",
        label: "脱敏",
      },
      protected: {
        desc: "仅受保护分支和标签可用",
        label: "受保护",
      },
      raw: {
        desc: "变量值按原样使用",
        label: "不展开",
      },
      value: {
        label: "变量值",
        placeholder: {
          hidden: "已隐藏：不可查看或修改，仅可删除重建",
          secret: "请输入变量值，将脱敏保存，后续可按权限查看明文",
          update: "留空表示不修改",
          plaintext: "请输入变量值",
        },
      },
    },
    status: {
      hidden: {
        label: "已隐藏",
      },
    },
    title: {
      edit: "编辑变量 · {key}",
      project: {
        new: "新建项目变量",
      },
      gitRepo: {
        new: "新建仓库变量",
      },
      security: "安全与可见性",
      system: {
        new: "新建系统变量",
      },
    },
  },
  commit: {
    files: "{n} 个文件",
    full: "完整 SHA",
    short: "短 SHA",
  },
  drawer: {
    action: {
      draftDiscard: {
        label: "舍弃",
      },
      draftRestore: {
        label: "恢复",
      },
      draftUndo: {
        label: "撤回",
      },
    },
    draft: {
      offer: "草稿自动保存于 {time}，是否恢复？",
    },
  },
  giteaAuth: {
    authorizeFailed: "无法发起 Gitea 授权，请稍后重试。",
  },
  gitlabAuth: {
    authorizeFailed: "获取 GitLab 授权地址失败",
  },
  member: {
    action: {
      invite: {
        label: "邀请",
      },
    },
    feedback: {
      invited: {
        message: "成员已添加",
      },
    },
    props: {
      roles: {
        placeholder: "请选择角色",
      },
    },
    title: {
      edit: "编辑成员",
      invite: "邀请成员",
    },
  },
  passwordStrength: {
    level: {
      fair: "一般",
      strong: "强",
      veryWeak: "很弱",
      weak: "弱",
    },
  },
  pipelineStatus: {
    noPipeline: "无流水线",
  },
  recentErrors: {
    action: {
      clear: {
        label: "清空",
      },
    },
    empty: "暂无错误记录",
    hint: "仅保留本会话最近的 {n} 条",
    requestId: "请求 ID",
    title: "错误与警告",
  },
  refRuleHint: {
    desc: {
      ant: "支持通配符：* 不跨层级，** 可跨层级，? 匹配单个字符。",
      exact: "名称完全一致",
      prefix: "按前缀匹配",
      regex: "正则匹配完整名称",
    },
    examples: {
      doubleStar: "** 可跨层级",
      fullMatch: "正则需匹配完整名称",
      match: "命中",
      miss: "不命中",
      starOneSegment: "* 不跨层级",
      title: "示例",
    },
    title: "匹配方式",
  },
  refSelect: {
    empty: {
      noMatch: "未找到匹配的分支 / 标签",
    },
    placeholder: "搜索或输入分支 / 标签",
    source: {
      label: "数据源",
      local: "本地",
      remote: "远程",
    },
    kind: {
      label: "类型",
      branch: "分支",
      tag: "标签",
    },
  },
  gitRepoPopselect: {
    any: "不限",
    selectedCount: "已选 {n} 个",
  },
  gitRepoSelect: {
    placeholder: "选择仓库",
  },
  selects: {
    action: {
      expandAll: {
        label: "展开全部",
      },
    },
    empty: "暂无可选项",
    namespacePlaceholder: "请选择命名空间",
    gitInstancePlaceholder: "请选择 Git 实例",
    spacePlaceholder: "请选择父空间",
  },
  stageDisplay: {
    props: {
      iid: {
        label: "阶段序号",
      },
      name: {
        label: "阶段",
      },
    },
  },
  stat: {
    all: "总运行",
    canceled: "已取消",
    failed: "失败",
    running: "运行中",
    success: "成功",
  },
  state: {
    compositePick: "请先选择仓库",
    inProgress: "进行中",
    loadFailed: "加载失败",
    loading: "加载中…",
    noNamespace: "暂无命名空间，点击「新建」添加。",
    noMatchNamespace: "未找到匹配的命名空间。",
    noPipeline: "暂无流水线",
    noMatchPipeline: "未找到匹配的流水线。",
    pickGitRepoHint: "点击选择仓库，查看该仓库下的 Runner",
    pickGitRepoVarHint: "点击选择仓库，即可管理该仓库下的 CI 变量",
    selJob: "选择一个作业查看详情",
  },
  topbar: {
    action: {
      backToLanding: {
        label: "返回首页",
      },
      enterAdmin: {
        label: "进入运维区",
      },
      externalLink: {
        confirm: "前往",
      },
      logout: {
        confirm: "退出",
        label: "退出登录",
      },
      newProject: {
        label: "新建项目",
      },
      newSpace: {
        label: "新建项目空间",
      },
      theme: {
        dark: {
          label: "切换到深色模式",
        },
        light: {
          label: "切换到浅色模式",
        },
      },
    },
    adminMode: "运维区",
    externalLinkMessage: "即将在新标签页打开源码仓库。",
    externalLinkTitle: "打开外部链接",
    githubRepo: "源码仓库",
    loggedIn: "已登录",
    logoutMessage: "确认退出当前账号？",
    new: "新建",
    notLoggedIn: "未登录",
    preferences: "偏好设置",
    profile: "我的账号",
    projectSwitch: {
      empty: "暂无项目",
      groupAll: "其他项目",
      groupStar: "已关注的项目",
      groupPinned: "已置顶的项目",
      loadFailed: "加载失败",
      loading: "加载中…",
      tabAll: "全部",
      tabStar: "已关注",
      title: "切换项目",
    },
    recentErrors: "错误与警告",
  },
  userSelect: {
    emptyNoMatch: "未找到匹配的账号",
    minCharsHint: "输入关键字进行搜索。",
    placeholder: "搜索并选择账号",
  },
};
