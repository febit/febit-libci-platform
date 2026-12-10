/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// entity/jobSpec keys must stay identical to en-US.ts (guarded by test).
export default {
  jobSpec: {
    empty: {
      none: "暂无作业定义",
      notSpecified: "未指定",
    },
    props: {
      afterScript: {
        label: "after_script（作业结束后执行）",
      },
      allowFailure: {
        break: {
          label: "作业失败会中断流水线",
        },
        exitCodesIgnored: {
          label: "（仅退出码 {codes} 可忽略）",
        },
        label: "允许失败",
        noBreak: {
          label: "作业失败不会中断流水线",
        },
      },
      artifacts: {
        archiveName: {
          label: "归档名",
        },
        collectWhen: {
          label: "收集时机",
        },
        exclude: {
          label: "排除",
        },
        expire: {
          label: "保留期限",
        },
        label: "构建产物",
        paths: {
          label: "产物路径",
        },
        reports: {
          label: "报告",
        },
      },
      beforeScript: {
        label: "before_script（作业开始前执行）",
      },
      cache: {
        key: {
          label: "缓存键",
        },
        label: "缓存",
        paths: {
          label: "缓存路径",
        },
        policy: {
          label: "策略",
        },
        pull: {
          label: "仅拉取",
        },
        pullPush: {
          label: "拉取并推送",
        },
        push: {
          label: "仅推送",
        },
        when: {
          label: "生效时机",
        },
      },
      coverage: {
        label: "覆盖率统计正则",
      },
      environment: {
        action: {
          label: "动作",
        },
        label: "部署目标环境",
        name: {
          label: "环境名",
        },
        prepare: {
          label: "准备环境",
        },
        start: {
          label: "启动环境",
        },
        stop: {
          label: "停止环境",
        },
        stopTask: {
          label: "停止作业",
        },
        url: {
          label: "地址",
        },
      },
      idTokens: {
        label: "OIDC 身份令牌",
      },
      image: {
        label: "容器镜像",
      },
      interruptible: {
        label: "可中断",
      },
      needs: {
        label: "前置作业（DAG 依赖）",
      },
      pages: {
        pathPrefix: {
          label: "路径前缀",
        },
        publish: {
          label: "发布到 GitLab Pages",
        },
      },
      parallel: {
        config: {
          label: "并行配置：{value}",
        },
        dimension: {
          label: "维度 {n}",
        },
        matrix: {
          label: "矩阵构建（{count} 种组合）",
        },
        runs: {
          label: "并行启动 {n} 个作业实例",
        },
        runsSimple: {
          label: "并行启动 {n} 个作业实例",
        },
      },
      release: {
        description: {
          label: "描述",
        },
        label: "GitLab Release",
        milestones: {
          label: "里程碑",
        },
        ref: {
          label: "来源引用",
        },
        tag: {
          label: "发布标签",
        },
      },
      resourceGroup: {
        label: "资源组（同组作业串行）",
      },
      retryMax: {
        label: "最多重试 {n} 次",
      },
      rules: {
        allowFailure: {
          label: "允许失败",
        },
        blockPipeline: {
          label: "会阻断流水线",
        },
        default: {
          label: "默认（无匹配时生效）",
        },
        hint: "规则自上而下匹配，命中第一条即生效。",
        index: {
          label: "规则 {n}",
        },
        when: {
          always: {
            label: "无论成败",
          },
          delayed: {
            label: "延迟执行",
          },
          manual: {
            label: "手动触发",
          },
          never: {
            label: "不执行",
          },
          on: {
            label: "前置作业成功时执行",
          },
          onFailure: {
            label: "失败才执行",
          },
        },
      },
      script: {
        label: "script（主脚本）",
      },
      scripts: {
        label: "Shell 脚本",
      },
      secrets: {
        label: "密钥（Vault / File 注入）",
      },
      services: {
        label: "服务容器（如数据库、缓存）",
      },
      startIn: {
        label: "延迟启动（when: delayed）",
      },
      tags: {
        label: "Runner 标签（须全部匹配）",
      },
      timeout: {
        label: "作业超时（覆盖项目 / 流水线）",
      },
      trigger: {
        branch: {
          label: "分支",
        },
        condition: {
          label: "触发条件",
        },
        label: "触发子流水线（跨项目）",
        project: {
          label: "下游项目",
        },
        strategy: {
          label: "策略",
        },
      },
      untrackedFiles: {
        label: "未跟踪文件",
      },
      variables: {
        label: "本作业的 CI 变量",
      },
      when: {
        always: {
          desc: "不论前置作业结果都执行",
          label: "无论成败",
        },
        default: {
          desc: "未指定时的默认行为",
          label: "前置作业成功时",
        },
        delayed: {
          desc: "延迟到指定时间启动",
          label: "延迟执行",
        },
        manual: {
          desc: "需人工点击运行",
          label: "手动触发",
        },
        never: {
          desc: "永不运行该作业",
          label: "不执行",
        },
        notSpecified: {
          label: "未指定",
        },
        onFailure: {
          desc: "前一个作业失败才执行",
          label: "前置作业失败时",
        },
        onSuccess: {
          desc: "前一个作业成功才执行",
          label: "前置作业成功时",
        },
      },
    },
    section: {
      delivery: {
        label: "交付",
        sub: {
          label: "环境、产物、缓存与发布",
        },
      },
      exec: {
        label: "执行",
        sub: {
          label: "镜像、服务、脚本与超时",
        },
      },
      flow: {
        label: "流程控制",
        sub: {
          label: "执行时机、依赖、并行与规则",
        },
      },
    },
  },
};
