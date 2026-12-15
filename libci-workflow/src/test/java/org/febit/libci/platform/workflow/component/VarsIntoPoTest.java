/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component;

import org.junit.jupiter.api.Test;

import org.febit.libci.engine.predefined.Predefined;
import org.febit.libci.platform.common.domain.common.PasswordCredential;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.git.GitInstanceBaseUrls;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.GitRepoSourceAttrs;
import org.febit.libci.platform.jmodel.po.GitInstancePO;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class VarsIntoPoTest {

    @Test
    void intoGitInstance_gitlabDerivesServerVars() {
        var vars = Vars.initial();
        var inst = new GitInstancePO();
        Long instanceId = 9999L;
        inst.setId(instanceId);
        inst.setKind(GitInstanceKind.GITLAB_CE);
        inst.setSlug("acme");
        inst.setName("Acme Git");
        inst.setBaseUrls(new GitInstanceBaseUrls(
                "https://gitlab.example.com",
                "https://api.gitlab.example.com",
                "http://gitlab.example.com",
                "https://gitlab.example.com",
                "ssh://git@gitlab.example.com"
        ));
        inst.setCmdbUid("cmdb-1");
        Vars.into(vars, inst);

        assertEquals(instanceId.toString(), String.valueOf(LibciExtraPredefined.LIBCI_GIT_INSTANCE_ID.get(vars)));
        assertEquals("GITLAB_CE", String.valueOf(LibciExtraPredefined.LIBCI_GIT_INSTANCE_PRODUCT.get(vars)));
        assertEquals("acme", LibciExtraPredefined.LIBCI_GIT_INSTANCE_SLUG.get(vars));
        assertEquals("Acme Git", LibciExtraPredefined.LIBCI_GIT_INSTANCE_NAME.get(vars));
        assertEquals("https://gitlab.example.com", LibciExtraPredefined.LIBCI_GIT_INSTANCE_WEB_BASE_URL.get(vars));
        assertEquals("https://api.gitlab.example.com", LibciExtraPredefined.LIBCI_GIT_INSTANCE_API_BASE_URL.get(vars));
        assertEquals("ssh://git@gitlab.example.com", LibciExtraPredefined.LIBCI_GIT_INSTANCE_REPO_BASE_URL_SSH.get(vars));
        assertEquals("http://gitlab.example.com", LibciExtraPredefined.LIBCI_GIT_INSTANCE_REPO_BASE_URL_HTTP.get(vars));
        assertEquals("https://gitlab.example.com", LibciExtraPredefined.LIBCI_GIT_INSTANCE_REPO_BASE_URL_HTTPS.get(vars));
        assertEquals("cmdb-1", LibciExtraPredefined.LIBCI_GIT_INSTANCE_CMDB_UID.get(vars));

        assertEquals("https://gitlab.example.com", Predefined.CI_SERVER_URL.get(vars));
        assertEquals("GitLab", Predefined.CI_SERVER_NAME.get(vars));
        assertEquals("gitlab.example.com", Predefined.CI_SERVER_HOST.get(vars));
        assertEquals("gitlab.example.com", Predefined.CI_SERVER_FQDN.get(vars));
        assertEquals("https", Predefined.CI_SERVER_PROTOCOL.get(vars));
        assertEquals("443", Predefined.CI_SERVER_PORT.get(vars));
        assertEquals("https://api.gitlab.example.com/api/v4", Predefined.CI_API_V4_URL.get(vars));
        assertEquals("https://api.gitlab.example.com/api/graphql", Predefined.CI_API_GRAPHQL_URL.get(vars));
    }

    @Test
    void intoGitInstance_nonGitlabSkipsApiUrls() {
        var vars = Vars.initial();
        var inst = new GitInstancePO();
        inst.setId(9999L);
        inst.setKind(GitInstanceKind.GITHUB);
        inst.setSlug("gh");
        inst.setName("GitHub");
        inst.setBaseUrls(new GitInstanceBaseUrls(
                "https://github.com",
                "https://api.github.com",
                "http://github.com",
                "https://github.com",
                "git@github.com"
        ));
        inst.setCmdbUid("cmdb-2");
        Vars.into(vars, inst);
        assertEquals("GitHub", Predefined.CI_SERVER_NAME.get(vars));
        assertNull(Predefined.CI_API_V4_URL.get(vars));
        assertNull(Predefined.CI_API_GRAPHQL_URL.get(vars));
    }

    @Test
    void intoGitRepoSetsProjectAndSourceAttrs() {
        var vars = Vars.initial();
        var repo = new GitRepoPO();
        Long repoId = 9999L;
        repo.setId(repoId);
        repo.setName("myrepo");
        repo.setPath("myrepo");
        repo.setDefaultBranch("main");
        repo.setCmdbUid("repo-cmdb");
        repo.setProjectId(77L);
        repo.setUrlHttps("https://git.example.com/myrepo.git");
        repo.setUrlSsh("git@git.example.com:myrepo.git");
        repo.setUrlHttp(null);
        var src = new GitRepoSourceAttrs();
        src.setRepoId(555L);
        src.setNamespaceId(9L);
        src.setHomeUrl("https://git.example.com/myrepo");
        src.setNamespacePath("acme");
        src.setRootNamespacePath("acme");
        src.setOrgId(3L);
        src.setOrgPath("acmeorg");
        src.setRootNamespaceId(4L);
        repo.setSourceAttrs(src);

        Vars.into(vars, repo);

        assertEquals("https://git.example.com/myrepo.git", Predefined.CI_REPOSITORY_URL.get(vars));
        assertEquals("myrepo", Predefined.CI_PROJECT_NAME.get(vars));
        assertEquals("myrepo", Predefined.CI_PROJECT_PATH.get(vars));
        assertEquals("myrepo", Predefined.CI_PROJECT_PATH_SLUG.get(vars));
        assertEquals("main", Predefined.CI_DEFAULT_BRANCH.get(vars));
        assertEquals("main", Predefined.CI_DEFAULT_BRANCH_SLUG.get(vars));
        assertEquals("repo-cmdb", LibciExtraPredefined.LIBCI_GIT_REPO_CMDB_UID.get(vars));
        assertEquals(repoId.toString(), String.valueOf(LibciExtraPredefined.LIBCI_GIT_REPO_ID.get(vars)));
        assertEquals("77", String.valueOf(LibciExtraPredefined.LIBCI_PROJECT_ID.get(vars)));

        assertEquals("555", String.valueOf(Predefined.CI_PROJECT_ID.get(vars)));
        assertEquals("9", String.valueOf(Predefined.CI_PROJECT_NAMESPACE_ID.get(vars)));
        assertEquals("https://git.example.com/myrepo", Predefined.CI_PROJECT_URL.get(vars));
        assertEquals("acme", Predefined.CI_PROJECT_NAMESPACE.get(vars));
        assertEquals("acme", Predefined.CI_PROJECT_ROOT_NAMESPACE.get(vars));
        assertEquals("3", String.valueOf(LibciExtraPredefined.LIBCI_GIT_ORG_ID.get(vars)));
        assertEquals("acmeorg", LibciExtraPredefined.LIBCI_GIT_ORG_NAME.get(vars));
        assertEquals("4", String.valueOf(LibciExtraPredefined.LIBCI_GIT_ROOT_NAMESPACE_ID.get(vars)));
    }

    @Test
    void intoGitRepoWithPasswordCredentialPrefersHttpUrlOverSsh() {
        var vars = Vars.initial();
        var repo = new GitRepoPO();
        repo.setName("myrepo");
        repo.setPath("myrepo");
        repo.setUrlHttps(null);
        repo.setUrlHttp("http://git.example.com/myrepo.git");
        repo.setUrlSsh("git@git.example.com:myrepo.git");
        repo.setPasswordCredential(new PasswordCredential(
                new CryptoKeyRef("git-repo", "v1"), "oauth2", new CipherBlob("iv", "ct")
        ));
        repo.setSourceAttrs(new GitRepoSourceAttrs());

        Vars.into(vars, repo);

        assertEquals("http://git.example.com/myrepo.git", Predefined.CI_REPOSITORY_URL.get(vars));
    }

    @Test
    void intoGitRepoWithoutCredentialPrefersSshUrlOverHttp() {
        var vars = Vars.initial();
        var repo = new GitRepoPO();
        repo.setName("myrepo");
        repo.setPath("myrepo");
        repo.setUrlHttps(null);
        repo.setUrlHttp("http://git.example.com/myrepo.git");
        repo.setUrlSsh("git@git.example.com:myrepo.git");
        repo.setSourceAttrs(new GitRepoSourceAttrs());

        Vars.into(vars, repo);

        assertEquals("git@git.example.com:myrepo.git", Predefined.CI_REPOSITORY_URL.get(vars));
    }
}
