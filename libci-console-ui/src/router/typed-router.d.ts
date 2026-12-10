import "vue-router";

export type RouteName = keyof import("vue-router").RouteNamedMap;

declare module "vue-router" {
  interface RouteNamedMap {
    "login": undefined;
    "landing": undefined;
    "profile": undefined;
    "preferences": undefined;
    "home": undefined;
    "jobs": undefined;
    "activities": undefined;
    "ci-var-namespaces": undefined;
    "pipelines": undefined;
    "pipeline": { fullPath: string; pipelineId: string };
    "git-repos": undefined;
    "git-repo": { fullPath: string; gitRepoId: string };
    "ci-variables": undefined;
    "members": undefined;
    "runners": undefined;
    "settings": undefined;
    "admin-area": undefined;
    "admin-audit": undefined;
    "admin-space": undefined;
    "admin-accounts": undefined;
    "admin-permissions": undefined;
    "admin-git-instances": undefined;
    "admin-runners": undefined;
    "admin-system-variables": undefined;
    "admin-system-info": undefined;
    "admin-projects": undefined;
    "admin-git-repos": undefined;
    "admin-pipelines": undefined;
    "admin-jobs": undefined;
    "admin-issued-credentials": undefined;
    "admin-holdouts": undefined;
    "gitea-oauth-callback": undefined;
    "gitlab-oauth-callback": undefined;
  }
}
