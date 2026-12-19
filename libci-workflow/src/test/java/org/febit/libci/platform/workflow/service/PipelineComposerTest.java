/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.service;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.engine.predefined.Predefined;
import org.febit.libci.engine.var.VarsHeap;
import org.febit.libci.platform.common.domain.common.PasswordPlainCredential;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.workflow.component.git.GitFetcher;
import org.febit.libci.platform.workflow.component.git.GitRepoCredentialResolver;
import org.febit.libci.platform.workflow.support.Vars;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_REPO_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PipelineComposerTest {

    @Mock
    private GitRepoCredentialResolver credentialResolver;
    @Mock
    private GitFetcher fetcher;

    @InjectMocks
    private PipelineComposer service;

    private static VarsHeap<?> inputsWithGitRepoRef() {
        var vars = Vars.initial();
        Predefined.CI_REPOSITORY_URL.set(vars, "https://git.example.com/repo.git");
        Predefined.CI_COMMIT_REF_NAME.set(vars, "main");
        LIBCI_GIT_REPO_ID.set(vars, "9999");
        return vars;
    }

    @Test
    void gitRepoRef_normalResolvesRefAndWrapsCredentials() {
        var vars = inputsWithGitRepoRef();
        var repoId = LIBCI_GIT_REPO_ID.requireLong(vars);
        when(credentialResolver.resolve(repoId))
                .thenReturn(new PasswordPlainCredential("u", SecretString.of("p")));
        when(fetcher.normalizeRef(eq("https://git.example.com/repo.git"), eq("main"), any()))
                .thenReturn("refs/heads/main");

        var ref = service.gitRepoRef(vars);

        assertEquals("https://git.example.com/repo.git", ref.url());
        assertEquals("refs/heads/main", ref.normalizedRef());
        assertEquals("refs/heads/main", ref.revision());
        assertInstanceOf(UsernamePasswordCredentialsProvider.class, ref.credentials());
    }

    @Test
    void gitRepoRef_withCommitShaUsesShaAsRevision() {
        var vars = inputsWithGitRepoRef();
        Predefined.CI_COMMIT_SHA.set(vars, "deadbeef");
        when(credentialResolver.resolve(any(Long.class))).thenReturn(null);
        when(fetcher.normalizeRef(eq("https://git.example.com/repo.git"), eq("main"), any()))
                .thenReturn("refs/heads/main");

        var ref = service.gitRepoRef(vars);

        assertEquals("deadbeef", ref.revision());
        assertNull(ref.credentials());
    }

    @Test
    void gitRepoRef_nullNormalizedRefThrowsInvalidRef() {
        var vars = inputsWithGitRepoRef();
        when(credentialResolver.resolve(any(Long.class))).thenReturn(null);
        when(fetcher.normalizeRef(eq("https://git.example.com/repo.git"), eq("main"), any()))
                .thenReturn(null);

        assertThatThrownBy(() -> service.gitRepoRef(vars))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Invalid ref");
    }

    @Test
    void load_missingConfigPathThrows() {
        var vars = inputsWithGitRepoRef();
        assertThatThrownBy(() -> service.load(vars))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(Predefined.CI_CONFIG_PATH.name());
    }

    @Test
    void load_missingServerUrlThrows() {
        var vars = inputsWithGitRepoRef();
        Predefined.CI_CONFIG_PATH.set(vars, ".libci/config.yml");
        assertThatThrownBy(() -> service.load(vars))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(Predefined.CI_SERVER_URL.name());
    }

    @Test
    void load_readsDocumentFromRepository(@TempDir Path repoDir) throws Exception {
        try (Git git = Git.init().setDirectory(repoDir.toFile()).call()) {
            Path configFile = repoDir.resolve(".libci").resolve("config.yml");
            Files.createDirectories(configFile.getParent());
            Files.writeString(configFile, "version: 1\n");
            git.add().addFilepattern(".libci/config.yml").call();
            RevCommit commit = git.commit()
                    .setMessage("add config")
                    .setAuthor("Test", "test@example.com")
                    .setCommitter("Test", "test@example.com")
                    .call();

            var vars = Vars.initial();
            Predefined.CI_REPOSITORY_URL.set(vars, "https://git.example.com/repo.git");
            Predefined.CI_COMMIT_REF_NAME.set(vars, "main");
            LIBCI_GIT_REPO_ID.set(vars, "9999");
            Predefined.CI_CONFIG_PATH.set(vars, ".libci/config.yml");
            Predefined.CI_SERVER_URL.set(vars, "https://git.example.com");
            Predefined.CI_COMMIT_SHA.set(vars, commit.getName());

            when(credentialResolver.resolve(any(Long.class))).thenReturn(null);
            when(fetcher.normalizeRef(anyString(), anyString(), any())).thenReturn("main");
            when(fetcher.fetch(anyString(), anyString(), any()))
                    .thenReturn(Git.open(repoDir.toFile()).getRepository());

            var doc = service.load(vars);

            assertNotNull(doc);
            assertNotNull(doc.resource());
            assertThat(doc.inlined()).containsKey("version");
        }
    }

    @Test
    void load_missingRevisionThrowsSystemError(@TempDir Path repoDir) throws Exception {
        try (Git git = Git.init().setDirectory(repoDir.toFile()).call()) {
            Path configFile = repoDir.resolve(".libci").resolve("config.yml");
            Files.createDirectories(configFile.getParent());
            Files.writeString(configFile, "version: 1\n");
            git.add().addFilepattern(".libci/config.yml").call();
            git.commit()
                    .setMessage("init")
                    .setAuthor("Test", "test@example.com")
                    .setCommitter("Test", "test@example.com")
                    .call();

            var vars = Vars.initial();
            Predefined.CI_REPOSITORY_URL.set(vars, "https://git.example.com/repo.git");
            Predefined.CI_COMMIT_REF_NAME.set(vars, "main");
            LIBCI_GIT_REPO_ID.set(vars, "9999");
            Predefined.CI_CONFIG_PATH.set(vars, ".libci/config.yml");
            Predefined.CI_SERVER_URL.set(vars, "https://git.example.com");
            Predefined.CI_COMMIT_SHA.set(vars, "0".repeat(40));

            when(credentialResolver.resolve(any(Long.class))).thenReturn(null);
            when(fetcher.normalizeRef(anyString(), anyString(), any())).thenReturn("main");
            when(fetcher.fetch(anyString(), anyString(), any()))
                    .thenReturn(Git.open(repoDir.toFile()).getRepository());

            assertThrows(BusinessException.class, () -> service.load(vars));
        }
    }
}
