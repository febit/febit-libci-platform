/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/home keys must stay identical to en-US.ts (guarded by test).
export default {
  home: {
    createWizard: {
      action: {
        addMeOwner: {
          label: "将我加为 Owner",
        },
        addOwners: {
          label: "添加 Owner",
        },
        selectTarget: {
          label: "请先选择目标空间",
        },
      },
      feedback: {
        createdProject: {
          title: "项目已创建",
        },
        createdSpace: {
          title: "项目空间已创建",
        },
        invalidNamePath: {
          desc: "名称无法生成有效路径，请手动填写路径",
        },
        noCreateChild: {
          desc: "当前空间无创建子空间权限，请改选其他空间",
        },
        noCreateProject: {
          desc: "无创建项目权限",
        },
      },
      filters: {
        owners: {
          placeholder: "选择额外的 Owner 账号",
        },
        targetSpace: {
          label: "目标空间",
          placeholder: {
            admin: "留空则在根空间创建顶级空间",
            projectUser: "选择要创建项目的空间",
            user: "选择要创建子空间的目标空间",
          },
        },
      },
      owner: {
        divider: {
          project: "项目 Owner",
          space: "空间 Owner",
        },
      },
      props: {
        name: {
          placeholder: "请输入名称",
        },
        path: {
          autoGen: {
            label: "将自动生成：{slug}",
          },
          label: "路径",
          placeholder: "请输入路径",
        },
        description: {
          placeholder: "请输入描述",
        },
      },
      title: {
        project: "新建项目",
        space: "新建项目空间",
      },
    },
    landing: {
      emptyActivity: "这里展示置顶项目的最近动态；未置顶时展示其他项目动态。",
      tabActivity: "最近活动",
      unknownActor: "未知操作者",
      unknownProject: "未知项目",
    },
    overview: {
      empty: {
        noMatch: "未找到匹配的流水线。",
      },
      recentPipelines: "最近流水线",
    },
    preferences: {
      desc: "个性化你的工作台。",
      option: {
        decorativeAnimations: "装饰性动画",
        decorativeAnimationsHint: "界面中的装饰性动效。",
        highlightAuto: "自动（跟随系统）",
        highlightHint: "YAML / JSON 等代码块的语法配色。自动跟随主题。",
        highlightTheme: "代码高亮主题",
        showPageHeaderDesc: "页面描述",
        showPageHeaderDescHint: "在页面标题下方显示说明文字。",
        theme: "主题",
        themeDark: "深色",
        themeHint: "控制整体界面的浅色 / 深色外观。",
        themeLight: "浅色",
        themeSystem: "跟随系统",
      },
      section: {
        appearance: {
          title: "外观",
        },
        code: {
          title: "代码",
        },
      },
    },
    profile: {
      admin: "管理员",
      desc: "查看与维护你的账号信息。",
      editProfile: "编辑资料",
      empty: {
        noProfile: "暂无账号资料",
      },
      feedback: {
        noProfileError: {
          desc: "当前账号资料缺失",
        },
        pwdMismatch: {
          desc: "两次输入的新密码不一致",
        },
      },
      group: {
        account: "账号",
        security: "安全",
        time: "时间",
      },
      member: "成员",
      mfa: {
        desc: "开启后登录需额外输入验证码。",
        disable: {
          confirm: "确认关闭",
          desc: "关闭后仅需密码登录。请输入当前验证码确认。",
          title: "关闭两步验证",
        },
        disabled: "未开启",
        disableLabel: "关闭两步验证",
        enable: "开启两步验证",
        enabled: "已开启",
        enrolledAt: "绑定时间",
        enroll: {
          confirm: "确认开启",
          desc: "扫描二维码，输入身份验证器生成的 6 位验证码。",
          props: {
            secret: {
              label: "密钥",
            },
          },
          secretHint: "可手动输入，验证码每 30 秒刷新。",
          title: "开启两步验证",
        },
        feedback: {
          disabled: {
            title: "两步验证已关闭",
          },
          enabled: {
            title: "两步验证已开启",
          },
        },
        statusLabel: "两步验证",
      },
      status: {
        pwdDisabled: {
          tooltip: "请填写原密码、新密码及确认新密码",
        },
      },
      title: "我的账号",
    },
    projects: {
      action: {
        star: {
          label: "关注",
        },
        pin: {
          label: "置顶",
        },
        unstar: {
          label: "取消关注",
        },
        unpin: {
          label: "取消置顶",
        },
        loadMore: {
          label: "加载更多",
        },
      },
      allSpaces: "全部空间",
      count: "已显示 {shown} / 共 {total} 个项目",
      createProject: "新建",
      empty: {
        noMatch: "未找到匹配的项目。",
      },
      emptyHint: "还没有项目，创建一个开始吧",
      enter: "打开项目",
      feedback: {
        starred: {
          title: "已关注",
        },
        unstarred: {
          title: "已取消关注",
        },
        pin: {
          title: "已置顶",
        },
        unpin: {
          title: "已取消置顶",
        },
        pinFailed: {
          title: "置顶操作失败",
        },
        pinLimit: {
          desc: "最多置顶 {max} 个项目",
        },
        reorderFailed: {
          title: "置顶顺序保存失败",
        },
      },
      pinned: {
        add: "添加置顶",
        searchPlaceholder: "搜索项目",
      },
      dragHandle: {
        label: "拖动调整顺序",
      },
      spaceTree: "项目空间",
    },
  },
};
