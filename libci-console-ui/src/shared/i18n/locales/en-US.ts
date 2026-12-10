/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// Key structure must stay identical to zh-CN (a test guards this).

export default {
  base: {
    action: {
      archive: {
        label: "Archive",
      },
      copy: {
        label: "Copy",
        tooltip: "Copy",
      },
      unarchive: {
        label: "Unarchive",
      },
    },
  },
  cmp: {
    copy: {
      status: {
        copied: {
          label: "Copied to clipboard",
        },
        failed: {
          label: "Copy failed (clipboard unavailable)",
        },
        nothing: {
          label: "Nothing to copy",
        },
      },
    },
    enumSelect: {
      placeholder: "Please select",
    },
    dateRangePicker: {
      placeholder: "Select date range",
    },
    feedback: {
      action: {
        gotIt: {
          label: "Got it",
        },
      },
      requestId: "Request ID: {id}",
      titleError: "Something went wrong",
      titleInfo: "Notice",
      titleWarn: "Warning",
    },
    keywordSearch: {
      placeholder: "Search keywords",
    },
    popConfirm: {
      action: {
        delete: {
          label: "Delete",
        },
      },
    },
    pullToLoad: {
      loadedAll: "All loaded",
      loadedMore: "More loaded",
      loading: "Loading…",
      loadingMore: "Load more…",
      updated: "Updated",
    },
    state: {
      action: {
        retry: {
          label: "Retry",
        },
      },
    },
    tableToolbar: {
      action: {
        clearFilters: {
          label: "Clear filters",
        },
      },
    },
    tableView: {
      action: {
        next: {
          label: "Next",
        },
        prev: {
          label: "Previous",
        },
        refresh: {
          label: "Refresh",
        },
        retry: {
          label: "Retry",
        },
      },
      count: "Items {start}–{end} of {total}",
      cursorLoaded: "{total} loaded",
      cursorLoadMore: "Load more",
      cursorEnd: "All loaded ({total})",
      empty: "No data",
      loadFailed: "Failed to load",
      loading: "Loading table…",
      notFound: "Resource not found",
      serverError: "Server error",
    },
    time: {
      daysAgo: "1 day ago | {n} days ago",
      hoursAgo: "1 hour ago | {n} hours ago",
      justNow: "Just now",
      minutesAgo: "1 minute ago | {n} minutes ago",
      running: "Running",
      yesterday: "Yesterday",
    },
    traceLogViewer: {
      action: {
        ansiToggle: {
          label: "ANSI color: on / off",
        },
        backToLatest: {
          label: "Back to latest",
        },
        channelFilter: {
          label: "Filter by output channel",
        },
        closeSearch: {
          label: "Close search",
        },
        loadEarlier: {
          label: "Load earlier logs",
        },
        nextMatch: {
          label: "Next match",
        },
        prevMatch: {
          label: "Previous match",
        },
        reconnect: {
          label: "Reconnect",
        },
        searchToggle: {
          label: "Search / Collapse",
        },
        textFilter: {
          label: "Text filter (show only lines containing keywords)",
        },
        timeOptions: {
          label: "Time display options",
        },
        wrapToggle: {
          label: "Wrap / Horizontal scroll",
        },
      },
      channelFiltered: "{n} lines filtered by channel",
      earlierLoaded: "Earlier loaded",
      emptyLogs: "No log content.",
      feedback: {
        loadEarlierFailed: {
          title: "Failed to load earlier logs",
        },
        realignFailed: {
          title: "Failed to reload the latest logs; live streaming stopped",
        },
        streamInterrupted: {
          title: "Live stream interrupted",
        },
      },
      liveLines: "{live} live lines (about {total} total)",
      liveNewLines: "New live lines",
      liveReceiving: "Receiving live",
      loadingLogs: "Loading logs",
      option: {
        allChannels: {
          label: "All",
        },
        internalEvents: {
          label: "Internal events",
        },
        local: {
          label: "Local",
        },
        milliseconds: {
          label: "Milliseconds",
        },
        precision: {
          label: "Precision",
        },
        seconds: {
          label: "Seconds",
        },
        showDate: {
          label: "Show date",
        },
        stderr: {
          label: "Standard error",
        },
        stdout: {
          label: "Standard output",
        },
        timezone: {
          label: "Timezone",
        },
      },
      pullEarlier: "Load earlier",
      reachedBottom: "Reached the end",
      reachedTop: "Reached the beginning",
      searchPlaceholder: "Search logs…",
      textFilterPlaceholder: "Type keywords to filter log lines…",
      textFiltered: "{n} lines filtered by text",
      totalLines: "{total} lines",
    },
    codeView: {
      empty: "(No content)",
    },
  },
};
