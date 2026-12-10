/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// Convention: parameters use named syntax {name}; new keys must also land in en-US.ts (a test guards this).

export default {
  base: {
    action: {
      archive: {
        label: "归档",
      },
      copy: {
        label: "复制",
        tooltip: "复制",
      },
      unarchive: {
        label: "解档",
      },
    },
  },
  cmp: {
    copy: {
      status: {
        copied: {
          label: "已复制到剪贴板",
        },
        failed: {
          label: "复制失败（剪贴板不可用）",
        },
        nothing: {
          label: "没有可复制的内容",
        },
      },
    },
    enumSelect: {
      placeholder: "请选择",
    },
    dateRangePicker: {
      placeholder: "选择日期范围",
    },
    feedback: {
      action: {
        gotIt: {
          label: "知道了",
        },
      },
      requestId: "Request ID：{id}",
      titleError: "出错了",
      titleInfo: "提示",
      titleWarn: "警告",
    },
    keywordSearch: {
      placeholder: "搜索关键词",
    },
    popConfirm: {
      action: {
        delete: {
          label: "删除",
        },
      },
    },
    pullToLoad: {
      loadedAll: "已加载全部",
      loadedMore: "已加载更多",
      loading: "加载中…",
      loadingMore: "加载更多…",
      updated: "已更新",
    },
    state: {
      action: {
        retry: {
          label: "重试",
        },
      },
    },
    tableToolbar: {
      action: {
        clearFilters: {
          label: "清除筛选",
        },
      },
    },
    tableView: {
      action: {
        next: {
          label: "下一页",
        },
        prev: {
          label: "上一页",
        },
        refresh: {
          label: "刷新",
        },
        retry: {
          label: "重试",
        },
      },
      count: "第 {start}–{end} 条 / 共 {total} 条",
      cursorLoaded: "已加载 {total} 条",
      cursorLoadMore: "加载更多",
      cursorEnd: "已加载全部（{total} 条）",
      empty: "暂无数据",
      loadFailed: "加载失败",
      loading: "表格加载中…",
      notFound: "资源不存在",
      serverError: "服务异常",
    },
    time: {
      daysAgo: "{n} 天前",
      hoursAgo: "{n} 小时前",
      justNow: "刚刚",
      minutesAgo: "{n} 分钟前",
      running: "运行中",
      yesterday: "昨天",
    },
    traceLogViewer: {
      action: {
        ansiToggle: {
          label: "ANSI 颜色：开 / 关",
        },
        backToLatest: {
          label: "回到最新",
        },
        channelFilter: {
          label: "按输出通道过滤",
        },
        closeSearch: {
          label: "关闭搜索",
        },
        loadEarlier: {
          label: "加载更早日志",
        },
        nextMatch: {
          label: "下一个匹配",
        },
        prevMatch: {
          label: "上一个匹配",
        },
        reconnect: {
          label: "重连",
        },
        searchToggle: {
          label: "搜索 / 收起",
        },
        textFilter: {
          label: "文本过滤（仅显示含关键词的行）",
        },
        timeOptions: {
          label: "时间显示选项",
        },
        wrapToggle: {
          label: "折行 / 横向滚动",
        },
      },
      channelFiltered: "通道过滤 {n} 行",
      earlierLoaded: "已加载更早",
      emptyLogs: "暂无日志内容。",
      feedback: {
        loadEarlierFailed: {
          title: "加载更早日志失败",
        },
        realignFailed: {
          title: "重新加载最新日志失败，实时流已停止",
        },
        streamInterrupted: {
          title: "实时流中断",
        },
      },
      liveLines: "实时 {live} 行（历史约 {total} 行）",
      liveNewLines: "实时新行",
      liveReceiving: "实时接收中",
      loadingLogs: "加载日志中",
      option: {
        allChannels: {
          label: "全部",
        },
        internalEvents: {
          label: "内部事件",
        },
        local: {
          label: "本地",
        },
        milliseconds: {
          label: "毫秒",
        },
        precision: {
          label: "精度",
        },
        seconds: {
          label: "秒",
        },
        showDate: {
          label: "显示日期",
        },
        stderr: {
          label: "标准错误",
        },
        stdout: {
          label: "标准输出",
        },
        timezone: {
          label: "时区",
        },
      },
      pullEarlier: "加载更早",
      reachedBottom: "已经到达结尾",
      reachedTop: "已经到达开头",
      searchPlaceholder: "搜索日志…",
      textFilterPlaceholder: "输入关键词过滤日志行…",
      textFiltered: "文本过滤 {n} 行",
      totalLines: "共 {total} 行",
    },
    codeView: {
      empty: "（无内容）",
    },
  },
};
