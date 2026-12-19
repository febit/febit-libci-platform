/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.service;

import org.eclipse.jgit.transport.CredentialsProvider;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.febit.boot.util.Errors;
import org.springframework.stereotype.Service;

import org.febit.libci.engine.Document;
import org.febit.libci.engine.DocumentLoader;
import org.febit.libci.engine.PipelineAssembler;
import org.febit.libci.engine.PipelineEvaluator;
import org.febit.libci.engine.PipelinePlanner;
import org.febit.libci.engine.exception.LibciException;
import org.febit.libci.engine.extern.jgit.JgitRepoUtils;
import org.febit.libci.engine.extern.jgit.JgitRepositoryResourceLoader;
import org.febit.libci.engine.extern.jgit.JgitRepositorySource;
import org.febit.libci.engine.model.plan.PipelinePlan;
import org.febit.libci.engine.model.spec.PipelineSpec;
import org.febit.libci.engine.resource.loader.GenericPathResourceLoader;
import org.febit.libci.engine.util.SlugUtils;
import org.febit.libci.engine.var.VarSupplier;
import org.febit.libci.engine.var.VarsHeap;
import org.febit.libci.platform.common.annotation.VisibleForTesting;
import org.febit.libci.platform.workflow.component.git.GitFetcher;
import org.febit.libci.platform.workflow.component.git.GitRepoCredentialResolver;
import org.febit.libci.platform.workflow.model.WorkflowErrors;
import org.febit.libci.platform.workflow.support.Vars;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.Optional;
import java.util.function.Function;

import static org.febit.lang.util.Defaults.nvl;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_REF_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_SHA;
import static org.febit.libci.engine.predefined.Predefined.CI_CONFIG_PATH;
import static org.febit.libci.engine.predefined.Predefined.CI_PIPELINE_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_ID;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_REPOSITORY_URL;
import static org.febit.libci.engine.predefined.Predefined.CI_SERVER_URL;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_REPO_ID;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class PipelineComposer {

    private final GitRepoCredentialResolver credentialResolver;
    private final GitFetcher fetcher;

    private static String require(VarSupplier vars, String name) {
        var value = vars.get(name);
        WorkflowErrors.WORKFLOW_PLAN_INPUTS_VAR_REQUIRED
                .whenEmpty(value, "Missing required variable when loading profile document: {0}", name);
        assert value != null;
        return value;
    }

    private static PipelinePlan compose(Document doc, VarsHeap<?> inputs) {
        var spec = PipelineAssembler.assemble(doc);
        var run = PipelineEvaluator.builder()
                .spec(spec)
                .baseVars(inputs)
                .build()
                .evaluate();

        CI_PIPELINE_NAME.set(inputs, nvl(run.workflow().name(), "Unnamed"));
        return PipelinePlanner.create(run, inputs)
                .plan();
    }

    public PipelineSpec assemble(VarsHeap<?> inputs) {
        return translate(inputs, PipelineAssembler::assemble);
    }

    public PipelinePlan compose(VarsHeap<?> inputs) {
        return translate(inputs, doc -> compose(doc, inputs));
    }

    @VisibleForTesting
    GitRepoRef gitRepoRef(VarsHeap<?> inputs) {
        var url = require(inputs, CI_REPOSITORY_URL.name());
        var ref = require(inputs, CI_COMMIT_REF_NAME.name());
        var repoId = LIBCI_GIT_REPO_ID.requireLong(inputs);
        var credentials = resolveCredentials(repoId);

        var normalizedRef = fetcher.normalizeRef(url, ref, credentials);
        if (normalizedRef == null) {
            throw WorkflowErrors.WORKFLOW_PIPELINE_INVALID_REF.exception("Invalid ref: {0}", ref);
        }
        Vars.injectRefKind(inputs, normalizedRef);

        var rev = CI_COMMIT_SHA.isAbsent(inputs)
                ? normalizedRef
                : CI_COMMIT_SHA.require(inputs);

        return new GitRepoRef(url, normalizedRef, rev, credentials);
    }

    private @Nullable CredentialsProvider resolveCredentials(Long repoId) {
        var cred = credentialResolver.resolve(repoId);
        return cred != null
                ? new UsernamePasswordCredentialsProvider(cred.username(), cred.password().reveal())
                : null;
    }

    public Document load(VarsHeap<?> inputs) {
        return translate(inputs, Function.identity());
    }

    private <R> R translate(VarsHeap<?> inputs, Function<Document, R> action) {
        try {
            var doc = doLoad(inputs);
            return action.apply(doc);
        } catch (LibciException e) {
            // An IOException cause means unreadable resource, not an invalid profile.
            if (e.getCause() instanceof IOException) {
                log.error("[Workflow] Failed to read profile resource", e);
                throw Errors.SYSTEM.exception("Failed to read profile resource: {0}", e.getMessage(), e);
            }
            throw WorkflowErrors.WORKFLOW_PROFILE_INVALID.exception(
                    "Invalid CI configuration: {0}", e.getMessage(), e
            );
        }
    }

    private Document doLoad(VarsHeap<?> inputs) {
        var entry = CI_CONFIG_PATH.require(inputs);
        var baseUrl = CI_SERVER_URL.require(inputs);
        var ref = gitRepoRef(inputs);

        var projectName = Optional.ofNullable(CI_PROJECT_NAME.get(inputs))
                .or(() -> Optional.ofNullable(CI_PROJECT_ID.get(inputs)))
                .orElseGet(() -> SlugUtils.resolve(ref.url()));

        log.info(
                "[Workflow] Loading profile document url={} ref={} revision={} entry={}",
                ref.url(), ref.normalizedRef(), ref.revision(), entry
        );

        var repo = fetcher.fetch(ref.url(), ref.revision(), ref.credentials());
        var ownedBySource = false;
        try {
            var commit = JgitRepoUtils.findCommitByRef(repo, ref.revision());
            Vars.into(inputs, commit);
            var local = JgitRepositorySource.create(projectName, repo, ref.revision());
            ownedBySource = true;
            try (
                    local;
                    var jgitProjectSourceLoader = JgitRepositoryResourceLoader.builder()
                            .credentialsProvider(ref.credentials())
                            .resolveRepoUrlByBaseUrl(baseUrl, null)
                            .build()
            ) {
                return DocumentLoader.loader()
                        .vars(inputs)
                        .entry(local.resource(entry))
                        .resourceLoader(GenericPathResourceLoader.get())
                        .resourceLoader(jgitProjectSourceLoader)
                        .load();
            }
        } catch (IOException e) {
            log.error(
                    "[Workflow] Failed to load profile document url={} ref={} revision={} entry={}",
                    ref.url(), ref.normalizedRef(), ref.revision(), entry, e
            );
            throw Errors.SYSTEM.exception(
                    "Failed to load profile document url={0} ref={1} entry={2}",
                    ref.url(), ref.normalizedRef(), entry
            );
        } finally {
            // Double close trips JGit's useCnt warning once the source owns the repo.
            if (!ownedBySource) {
                repo.close();
            }
        }
    }

    @VisibleForTesting
    record GitRepoRef(
            String url,
            String normalizedRef,
            String revision,
            CredentialsProvider credentials
    ) {
    }
}
