/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/runner keys must stay identical to en-US.ts (guarded by test).
export default {
  runner: {
    action: {
      copy: {
        label: "复制",
      },
      create: {
        title: "注册 Runner",
      },
      delete: {
        confirm: "确认删除 Runner「{name}」（ID {id}）？其令牌将失效，不再接收作业。",
      },
      edit: {
        title: "编辑基本信息",
      },
      maintenance: {
        title: "Runner 运维",
      },
      register: {
        label: "注册",
      },
      rotate: {
        confirm: "轮换令牌？旧令牌立即失效，请更新 Runner 配置。",
      },
    },
    empty: {
      noMatch: "未找到匹配的 Runner。",
      none: "暂无 Runner，点击「注册」开始。",
    },
    feedback: {
      copied: {
        title: "注册令牌已复制",
      },
      created: {
        title: "Runner 已注册",
      },
      deletedOne: {
        title: "Runner 已删除",
      },
      missingId: {
        message: "无法识别 Runner，请重新打开",
      },
      missingProjectId: {
        message: "缺少项目信息，请重新打开",
      },
      missingGitRepoId: {
        message: "缺少仓库信息，请重新打开",
      },
      notFound: {
        message: "未找到 Runner",
      },
      rotated: {
        title: "注册令牌已轮换",
      },
      updated: {
        title: "Runner 已更新",
      },
    },
    props: {
      ariaDelete: {
        label: "删除",
      },
      ariaExpand: {
        label: "详情",
      },
      ariaMaintain: {
        label: "维护",
      },
      ariaToken: {
        label: "令牌",
      },
      createdBy: {
        label: "创建人",
      },
      description: {
        placeholder: "请输入描述",
      },
      disabled: {
        label: "停用",
      },
      executor: {
        label: "执行器",
      },
      filterAllEnabled: {
        label: "全部状态",
      },
      filterAllLevels: {
        label: "不限访问级别",
      },
      footerRegister: {
        label: "注册",
      },
      generating: {
        label: "正在生成令牌…",
      },
      gotIt: {
        label: "知道了",
      },
      group: {
        environment: {
          label: "环境",
        },
        ops: {
          label: "运维",
        },
        ownership: {
          label: "归属",
        },
      },
      id: {
        label: "ID",
      },
      labelAccessLevel: {
        label: "访问级别",
      },
      labelDescription: {
        label: "描述",
      },
      labelEnabled: {
        label: "启用",
      },
      labelLocked: {
        label: "锁定",
      },
      labelMaintenanceNote: {
        label: "维护备注",
      },
      labelRunUntagged: {
        label: "运行未打标作业",
      },
      labelTimeout: {
        label: "最大超时（秒）",
      },
      labels: {
        label: "标签",
      },
      locked: {
        label: "锁定",
      },
      lockedHintProject: {
        hint: "锁定到本项目，不外借给其他项目/组",
      },
      lockedHintGitRepo: {
        hint: "锁定到当前仓库，仅该仓库使用",
      },
      lockedHintSystem: {
        hint: "锁定到注册范围，不外借给其他项目/组",
      },
      maintenance: {
        label: "运维信息",
      },
      maintenanceNote: {
        placeholder: "请输入维护备注",
      },
      name: {
        label: "名称",
        placeholder: "请输入 Runner 名称",
      },
      platform: {
        label: "平台/架构",
      },
      runUntaggedHint: {
        hint: "开启后该 Runner 可领取无标签作业；关闭时只领取标签匹配的作业。",
      },
      runUntaggedProtected: {
        hint: "受保护 Runner 仅在受保护分支或标签上运行无标签作业",
      },
      scope: {
        label: "作用域",
      },
      shell: {
        label: "Shell",
      },
      status: {
        label: "状态",
      },
      timeout: {
        placeholder: "留空时使用系统默认值",
      },
      token: {
        hint: "立即复制令牌并配置到 Runner。旧令牌已失效。",
        tab: {
          command: {
            doc: "官方文档：使用认证令牌注册",
            label: "注册命令",
          },
          raw: {
            label: "仅令牌",
          },
          toml: {
            doc: "官方文档：高级配置",
            label: "TOML 配置",
          },
        },
        title: "Runner 注册令牌",
      },
      validUntil: {
        label: "有效期至：",
      },
      version: {
        label: "版本",
      },
    },
    status: {
      enabled: {
        hint: "注册后是否立即启用",
        label: "启用",
      },
    },
  },
};
