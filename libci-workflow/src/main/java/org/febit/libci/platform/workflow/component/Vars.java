/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.eclipse.jgit.revwalk.RevCommit;
import org.febit.boot.util.Errors;

import org.febit.libci.engine.var.VarsHeap;
import org.febit.libci.engine.var.VarsHeapImpl;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.GitRepoSourceAttrs;
import org.febit.libci.platform.common.git.GitRefs;
import org.febit.libci.platform.common.git.GitShas;
import org.febit.libci.platform.jmodel.po.GitInstancePO;
import org.febit.libci.platform.jmodel.po.GitRepoPO;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.time.Instant;
import java.util.List;

import static org.febit.lang.util.Defaults.collapse;
import static org.febit.lang.util.Defaults.nvl;
import static org.febit.libci.engine.predefined.Predefined.CI;
import static org.febit.libci.engine.predefined.Predefined.CI_API_GRAPHQL_URL;
import static org.febit.libci.engine.predefined.Predefined.CI_API_V4_URL;
import static org.febit.libci.engine.predefined.Predefined.CI_BUILDS_DIR;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_AUTHOR;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_AUTHOR_EMAIL;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_AUTHOR_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_BEFORE_SHA;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_BRANCH;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_DESCRIPTION;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_MESSAGE;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_REF_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_REF_SLUG;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_SHA;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_SHORT_SHA;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_TAG;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_TIMESTAMP;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_TITLE;
import static org.febit.libci.engine.predefined.Predefined.CI_DEFAULT_BRANCH;
import static org.febit.libci.engine.predefined.Predefined.CI_DEFAULT_BRANCH_SLUG;
import static org.febit.libci.engine.predefined.Predefined.CI_PIPELINE_CREATED_AT;
import static org.febit.libci.engine.predefined.Predefined.CI_PIPELINE_TRIGGERED;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_DIR;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_ID;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_NAMESPACE;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_NAMESPACE_ID;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_NAMESPACE_SLUG;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_PATH;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_PATH_SLUG;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_ROOT_NAMESPACE;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_ROOT_NAMESPACE_SLUG;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_URL;
import static org.febit.libci.engine.predefined.Predefined.CI_REPOSITORY_URL;
import static org.febit.libci.engine.predefined.Predefined.CI_SERVER_FQDN;
import static org.febit.libci.engine.predefined.Predefined.CI_SERVER_HOST;
import static org.febit.libci.engine.predefined.Predefined.CI_SERVER_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_SERVER_PORT;
import static org.febit.libci.engine.predefined.Predefined.CI_SERVER_PROTOCOL;
import static org.febit.libci.engine.predefined.Predefined.CI_SERVER_URL;
import static org.febit.libci.engine.predefined.Predefined.CI_SERVER_VERSION;
import static org.febit.libci.engine.predefined.Predefined.CI_SERVER_VERSION_MAJOR;
import static org.febit.libci.engine.predefined.Predefined.CI_SERVER_VERSION_MINOR;
import static org.febit.libci.engine.predefined.Predefined.CI_SERVER_VERSION_PATCH;
import static org.febit.libci.engine.predefined.Predefined.GITLAB_CI;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_EVENT_ID;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_INSTANCE_API_BASE_URL;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_INSTANCE_CMDB_UID;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_INSTANCE_ID;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_INSTANCE_NAME;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_INSTANCE_PRODUCT;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_INSTANCE_REPO_BASE_URL_HTTP;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_INSTANCE_REPO_BASE_URL_HTTPS;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_INSTANCE_REPO_BASE_URL_SSH;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_INSTANCE_SLUG;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_INSTANCE_WEB_BASE_URL;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_ORG_ID;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_ORG_NAME;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_REPO_CMDB_UID;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_REPO_ID;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_ROOT_NAMESPACE_ID;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_PROJECT_ID;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_VAR_NAMESPACE;

@Slf4j
@UtilityClass
public class Vars {

    private static final String PROJECT_DIR_DEFAULT = "/builds";
    private static final String GITLAB_COMPAT_VERSION = "16.11.0";
    private static final List<String> GITLAB_COMPAT_VERSION_PARTS
            = List.of(GITLAB_COMPAT_VERSION.split("\\."));

    public static VarsHeap<?> initial() {
        var vars = VarsHeapImpl.create();
        CI.set(vars, true);
        GITLAB_CI.set(vars, true);
        CI_PROJECT_DIR.set(vars, PROJECT_DIR_DEFAULT);
        CI_BUILDS_DIR.set(vars, PROJECT_DIR_DEFAULT);
        CI_PIPELINE_CREATED_AT.set(vars, Instant.now());
        CI_PIPELINE_TRIGGERED.set(vars, true);

        CI_SERVER_VERSION.set(vars, GITLAB_COMPAT_VERSION);
        CI_SERVER_VERSION_MAJOR.set(vars, GITLAB_COMPAT_VERSION_PARTS.get(0));
        CI_SERVER_VERSION_MINOR.set(vars, GITLAB_COMPAT_VERSION_PARTS.get(1));
        CI_SERVER_VERSION_PATCH.set(vars, GITLAB_COMPAT_VERSION_PARTS.get(2));
        return vars;
    }

    public static void into(VarsHeap<?> vars, GitRepoPO repo) {
        var repoUrl = selectRepoUrl(repo);
        Errors.ILLEGAL_ARG.whenEmpty(repoUrl, "repo url is absent, gitRepoId=%s", repo.getId());

        CI_REPOSITORY_URL.set(vars, repoUrl);
        CI_PROJECT_NAME.set(vars, repo.getName());
        CI_PROJECT_PATH.set(vars, repo.getPath());
        CI_PROJECT_PATH_SLUG.setSlug(vars, repo.getPath());

        var defaultBranch = repo.getDefaultBranch();
        if (defaultBranch != null) {
            CI_DEFAULT_BRANCH.set(vars, defaultBranch);
            CI_DEFAULT_BRANCH_SLUG.setSlug(vars, defaultBranch);
        }

        LIBCI_GIT_REPO_CMDB_UID.set(vars, repo.getCmdbUid());
        LIBCI_GIT_REPO_ID.set(vars, repo.getId());
        LIBCI_PROJECT_ID.set(vars, repo.getProjectId());

        into(vars, repo.getSourceAttrs());
    }

    private static String selectRepoUrl(GitRepoPO repo) {
        if (repo.getPasswordCredential() != null) {
            return collapse(repo.getUrlHttps(), repo.getUrlHttp(), repo.getUrlSsh());
        }
        return collapse(repo.getUrlHttps(), repo.getUrlSsh(), repo.getUrlHttp());
    }

    private static void into(VarsHeap<?> vars, GitRepoSourceAttrs attrs) {
        CI_PROJECT_ID.set(vars, nvl(attrs.getRepoId(), 0L));
        CI_PROJECT_NAMESPACE_ID.set(vars, nvl(attrs.getNamespaceId(), 0L));
        CI_PROJECT_URL.set(vars, attrs.getHomeUrl());
        CI_PROJECT_NAMESPACE.set(vars, attrs.getNamespacePath());
        CI_PROJECT_NAMESPACE_SLUG.setSlug(vars, attrs.getNamespacePath());
        CI_PROJECT_ROOT_NAMESPACE.set(vars, attrs.getRootNamespacePath());
        CI_PROJECT_ROOT_NAMESPACE_SLUG.setSlug(vars, attrs.getRootNamespacePath());

        LIBCI_GIT_ORG_ID.set(vars, nvl(attrs.getOrgId(), 0L));
        LIBCI_GIT_ORG_NAME.set(vars, attrs.getOrgPath());
        LIBCI_GIT_ROOT_NAMESPACE_ID.set(vars, nvl(attrs.getRootNamespaceId(), 0L));
    }

    public static void into(VarsHeap<?> vars, GitInstancePO instance) {
        var baseUrls = instance.getBaseUrls();
        CI_SERVER_URL.set(vars, baseUrls.web());

        LIBCI_GIT_INSTANCE_ID.set(vars, instance.getId());
        LIBCI_GIT_INSTANCE_PRODUCT.set(vars, instance.getKind());
        LIBCI_GIT_INSTANCE_SLUG.setSlug(vars, instance.getSlug());
        LIBCI_GIT_INSTANCE_NAME.set(vars, instance.getName());
        LIBCI_GIT_INSTANCE_WEB_BASE_URL.set(vars, baseUrls.web());
        LIBCI_GIT_INSTANCE_API_BASE_URL.set(vars, baseUrls.api());
        LIBCI_GIT_INSTANCE_REPO_BASE_URL_SSH.set(vars, baseUrls.repoSsh());
        LIBCI_GIT_INSTANCE_REPO_BASE_URL_HTTP.set(vars, baseUrls.repoHttp());
        LIBCI_GIT_INSTANCE_REPO_BASE_URL_HTTPS.set(vars, baseUrls.repoHttps());
        LIBCI_GIT_INSTANCE_CMDB_UID.set(vars, instance.getCmdbUid());

        injectServerVars(vars, instance);
    }

    private static void injectServerVars(VarsHeap<?> vars, GitInstancePO instance) {
        var baseUrls = instance.getBaseUrls();
        CI_SERVER_NAME.set(vars, serverKindName(instance.getKind()));
        var web = baseUrls.web();
        if (StringUtils.isNotBlank(web)) {
            try {
                var uri = URI.create(web);
                var host = uri.getHost();
                if (host != null) {
                    CI_SERVER_HOST.set(vars, host);
                    CI_SERVER_FQDN.set(vars, host);
                }
                var scheme = uri.getScheme();
                if (scheme != null) {
                    CI_SERVER_PROTOCOL.set(vars, scheme);
                    var port = uri.getPort();
                    if (port <= 0) {
                        port = "https".equals(scheme) ? 443 : 80;
                    }
                    CI_SERVER_PORT.set(vars, String.valueOf(port));
                }
            } catch (IllegalArgumentException e) {
                log.warn("[Vars] invalid web base url, keep instance meta only: {}", web, e);
            }
        }
        // Only GitLab-family instances expose these compatible endpoints.
        var api = baseUrls.api();
        if (instance.getKind().name().startsWith("GITLAB") && StringUtils.isNotBlank(api)) {
            var base = StringUtils.stripEnd(api, "/");
            CI_API_V4_URL.set(vars, base + "/api/v4");
            CI_API_GRAPHQL_URL.set(vars, base + "/api/graphql");
        }
    }

    private static String serverKindName(GitInstanceKind kind) {
        return switch (kind) {
            case GITLAB_CE, GITLAB_PREMIUM, GITLAB_ULTIMATE -> "GitLab";
            case GITHUB -> "GitHub";
            case GITEA_CE, GITEA_CLOUD, GITEA_ENTERPRISE -> "Gitea";
            case OTHERS -> kind.name();
        };
    }

    public static void into(VarsHeap<?> vars, RevCommit commit) {
        CI_COMMIT_SHA.set(vars, commit.getName());
        CI_COMMIT_SHORT_SHA.set(vars, GitShas.shortSha(commit.getName(), GitShas.CI_SHORT_LENGTH));
        CI_COMMIT_TIMESTAMP.set(vars, commit.getAuthorIdent().getWhenAsInstant());

        var message = nvl(commit.getFullMessage(), "");
        CI_COMMIT_MESSAGE.set(vars, message);
        var segments = StringUtils.split(message, "\n", 2);
        // An empty message is legal in git (`--allow-empty-message`): commons-lang answers null or an empty array,
        // so both the title and the description fall back to "" instead of indexing past the end.
        CI_COMMIT_TITLE.set(vars, segments == null || segments.length == 0 ? "" : segments[0]);
        CI_COMMIT_DESCRIPTION.set(vars, segments == null || segments.length <= 1 ? "" : segments[1].stripLeading());

        var author = commit.getAuthorIdent();
        var authorValue = author.getName() + " <" + author.getEmailAddress() + ">";
        CI_COMMIT_AUTHOR.set(vars, authorValue);
        CI_COMMIT_AUTHOR_EMAIL.set(vars, author.getEmailAddress());
        CI_COMMIT_AUTHOR_NAME.set(vars, author.getName());

        if (CI_COMMIT_BEFORE_SHA.isAbsent(vars)) {
            var parents = commit.getParents();
            if (parents != null && parents.length > 0) {
                CI_COMMIT_BEFORE_SHA.set(vars, parents[0].getName());
            } else {
                CI_COMMIT_BEFORE_SHA.set(vars, GitShas.ZERO);
            }
        }
    }


    private static String stripRefPrefix(String ref) {
        var shortName = GitRefs.shortName(ref);
        if (!shortName.equals(ref)) {
            return shortName;
        }
        return Strings.CS.removeStart(ref, GitRefs.REFS);
    }

    public static void injectCommitSha(VarsHeap<?> vars, @Nullable String sha) {
        if (StringUtils.isBlank(sha)) {
            return;
        }
        CI_COMMIT_SHA.set(vars, sha);
        CI_COMMIT_SHORT_SHA.set(vars, GitShas.shortSha(sha, GitShas.CI_SHORT_LENGTH));
    }

    public static void injectNamespace(VarsHeap<?> vars, @Nullable String namespace) {
        if (StringUtils.isBlank(namespace)) {
            return;
        }
        LIBCI_VAR_NAMESPACE.set(vars, namespace.trim());
    }

    /**
     * The heap stores unset as an empty string. A blank value here is an absent idempotency key, not
     * a real one: keeping it would dedupe unrelated plans onto a single row.
     */
    @Nullable
    public static String traceId(VarsHeap<?> vars) {
        return StringUtils.trimToNull(LIBCI_EVENT_ID.get(vars));
    }

    public static VarsHeap<?> injectRef(VarsHeap<?> vars, @Nullable String ref) {
        if (StringUtils.isBlank(ref)) {
            return vars;
        }

        CI_COMMIT_REF_NAME.set(vars, ref);
        CI_COMMIT_REF_SLUG.setSlug(vars, ref);

        var shorted = stripRefPrefix(ref);
        if (isCommitId(shorted)) {
            CI_COMMIT_SHA.set(vars, shorted);
            CI_COMMIT_SHORT_SHA.set(vars, GitShas.shortSha(shorted, GitShas.CI_SHORT_LENGTH));
            return vars;
        }
        if (GitRefs.isTagRef(ref)) {
            CI_COMMIT_TAG.set(vars, shorted);
        } else {
            CI_COMMIT_BRANCH.set(vars, shorted);
        }

        return vars;
    }

    public static void injectRefKind(VarsHeap<?> vars, @Nullable String resolvedRef) {
        CI_COMMIT_REF_NAME.set(vars, resolvedRef);
        if (StringUtils.isBlank(resolvedRef)) {
            return;
        }
        var shorted = stripRefPrefix(resolvedRef);
        if (isCommitId(shorted)) {
            CI_COMMIT_BRANCH.setNull(vars);
            return;
        }
        if (GitRefs.isTagRef(resolvedRef)) {
            CI_COMMIT_TAG.set(vars, shorted);
            CI_COMMIT_BRANCH.setNull(vars);
        } else {
            CI_COMMIT_BRANCH.set(vars, shorted);
        }
    }

    public static boolean isCommitId(String ref) {
        return GitShas.isCommitId(ref);
    }

}
