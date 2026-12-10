/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// feat/system keys must stay identical to zh-CN.ts (guarded by test).
export default {
  gitInstance: {
    desc: "Register and govern hosted Git instances.",
    empty: {
      noMatch: "No matching Git instances found.",
      none: "No registered Git instances yet",
    },
    filters: {
      enabled: {
        placeholder: "Select enabled status",
      },
      kind: {
        placeholder: "Select kind",
      },
    },
    title: "Git Instances",
    quickLinkConfig: {
      readiness: {
        app: "App: {clientId}",
        missing: "Not configured",
        owner: "Token owner: {owner}",
        prefix: "Prefix: {prefix}",
        title: "Prerequisites",
      },
      section: {
        hint: "Configure and enable quick connect to link Git repositories from a project.",
        oauth: "App authorization",
        admin: "Admin credentials",
        adminTokenHint: "Requires the write:admin scope to manage Bot accounts.",
        gitlabScopeHint: "Grant the api and read_user scopes in the GitLab OAuth app.",
        bot: "Bot configuration",
        botImmutableHint: "Bot naming settings are immutable after submission.",
      },
    },
  },
  gitInstanceCreate: {
    feedback: {
      connected: {
        title: "Git instance connected",
      },
    },
    title: "Connect Git Instance",
  },
  gitInstanceEdit: {
    accessTitle: "Access addresses",
    action: {
      finish: {
        label: "Finish setup",
      },
      saveNext: {
        label: "Save & continue",
      },
    },
    hint: {
      afterCreate: "Instance created. Complete the access URLs and authorization setup.",
    },
    tab: {
      admin: "Admin credentials",
      basic: "Basic info",
      oauth: "App authorization",
      quickLink: "Quick connect",
    },
    feedback: {
      readyToEnable: {
        title: "Saved. Prerequisites are ready",
      },
      savedNext: {
        title: "Saved. Continue with {next}",
      },
      updated: {
        title: "Git instance updated",
      },
    },
    title: "Edit Git Instance · {slug}",
  },
  systemInfo: {
    title: "System Info",
    desc: "Platform runtime and dependency status.",
    export: "Export",
    empty: "The system returned no information.",
    hidden: "Hidden",
    notPresent: "—",
    sensitive: "Sensitive",
    category: {
      "application": "Application",
      "runtime-jvm": "Runtime / JVM",
      "runtime-memory": "Runtime / Memory",
      "runtime-threads": "Runtime / Threads & GC",
      "runtime-cpu": "Runtime / CPU",
      "os-system": "OS / System",
      "env": "Environment Variables",
      "sysProps": "System Properties",
      "middleware-postgres": "PostgreSQL",
      "middleware-rabbitmq": "RabbitMQ",
      "rabbitmq-listeners": "RabbitMQ / Listeners",
      "middleware-etcd": "etcd",
      "middleware-redis": "Redis",
      "eventbus": "Event Bus",
      "business-tokens": "Business / Tokens",
      "business-local-storage": "Business / Local Storage",
      "business-job-trace": "Business / Job Trace",
      "business-avatars": "Business / Avatars",
      "business-webhook-retry": "Business / Webhook Retry",
      "business-lifecycle": "Business / Lifecycle",
      "framework-core": "Frameworks / Core",
      "framework-deps": "Frameworks / Dependencies",
      "framework-febit": "Frameworks / febit Libs",
      "classpath": "Classpath",
    },
    connectivity: {
      OK: "OK",
      DEGRADED: "Degraded",
      UNREACHABLE: "Unreachable",
    },
    filters: {
      entries: {
        placeholder: "Filter entries",
      },
      keys: {
        placeholder: "Filter keys",
      },
    },
  },
  systemRunner: {
    desc: "Manage global runners.",
    title: "System Runners",
  },
  systemVariable: {
    desc: "Maintain system-level CI variables.",
    title: "System Variables",
  },
};
