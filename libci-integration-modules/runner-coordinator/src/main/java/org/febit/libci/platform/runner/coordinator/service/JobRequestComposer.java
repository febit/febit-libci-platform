/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import org.febit.lang.util.Lists;
import org.febit.lang.util.Maps;
import org.springframework.stereotype.Service;

import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.engine.var.VarMeta;
import org.febit.libci.engine.var.VarOrigin;
import org.febit.libci.engine.var.VarsHeap;
import org.febit.libci.engine.var.VarsHeapImpl;
import org.febit.libci.platform.common.annotation.VisibleForTesting;
import org.febit.libci.platform.common.auth.RunnerTokenGenerator;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.JobVar;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.git.GitRefs;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.runner.coordinator.component.VariableMasker;
import org.febit.libci.platform.runner.coordinator.config.JobArtifactProps;
import org.febit.libci.platform.runner.coordinator.model.artifact.JobArtifactProjection;
import org.febit.libci.platform.runner.coordinator.model.fetch.RunnerFetchCriteria;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.Artifact;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.ArtifactFormat;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.Cache;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.Dependency;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.DependencyArtifactsFile;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.GitInfo;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.GitInfoRefType;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.GitlabFeatures;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.Hook;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.HookName;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.Image;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.JobInfo;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.RunnerInfo;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.Step;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.StepName;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.Variable;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO.When;
import org.febit.libci.platform.runner.coordinator.model.job.Secret;
import org.febit.libci.platform.runner.coordinator.repository.JobAttemptRepo;
import org.febit.libci.platform.runner.coordinator.repository.JobPlanRepo;
import org.febit.libci.platform.runner.coordinator.repository.PipelineRepo;
import org.febit.libci.platform.runner.coordinator.util.Vars;
import org.febit.libci.platform.workflow.client.WfPipelineApi;
import org.febit.libci.platform.workflow.contract.model.JobStateVO;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.febit.libci.engine.predefined.LibciPredefined.LIBCI_JOB_RETRY_ATTEMPT;
import static org.febit.libci.engine.predefined.LibciPredefined.LIBCI_JOB_RETRY_MAX;
import static org.febit.libci.engine.predefined.LibciPredefined.LIBCI_STAGE_STARTED_AT;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_BEFORE_SHA;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_REF_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_REF_PROTECTED;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_SHA;
import static org.febit.libci.engine.predefined.Predefined.CI_JOB_MANUAL;
import static org.febit.libci.engine.predefined.Predefined.CI_JOB_STARTED_AT;
import static org.febit.libci.engine.predefined.Predefined.CI_JOB_STARTED_AT_SLUG;
import static org.febit.libci.engine.predefined.Predefined.CI_JOB_STATUS;
import static org.febit.libci.engine.predefined.Predefined.CI_JOB_TOKEN;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_ID;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_NAMESPACE_ID;
import static org.febit.libci.engine.predefined.Predefined.CI_PROJECT_PATH;
import static org.febit.libci.engine.predefined.Predefined.CI_REPOSITORY_URL;
import static org.febit.libci.engine.predefined.Predefined.CI_RUNNER_DESCRIPTION;
import static org.febit.libci.engine.predefined.Predefined.CI_RUNNER_EXECUTABLE_ARCH;
import static org.febit.libci.engine.predefined.Predefined.CI_RUNNER_ID;
import static org.febit.libci.engine.predefined.Predefined.CI_RUNNER_REVISION;
import static org.febit.libci.engine.predefined.Predefined.CI_RUNNER_TAGS;
import static org.febit.libci.engine.predefined.Predefined.CI_RUNNER_VERSION;
import static org.febit.libci.platform.runner.coordinator.util.JobTimeouts.SCRIPT_TIMEOUT_DEFAULT_SECONDS;
import static org.febit.libci.platform.runner.coordinator.util.JobTimeouts.jobTokenTtlSeconds;
import static org.febit.libci.platform.runner.coordinator.util.JobTimeouts.resolveTimeoutSeconds;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_BUILD_TIMEOUT;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_DEPTH;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_INSTANCE_ID;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_INSTANCE_NAME;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_ORG_ID;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_ROOT_NAMESPACE_ID;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class JobRequestComposer {

    private final JobArtifactProps artifactProps;
    private final GitRepoCredentialResolver credentialResolver;

    private final JobPlanRepo jobPlanRepo;
    private final JobAttemptRepo attemptRepo;
    private final PipelineRepo pipelineRepo;

    private final StoredValueCipher cipher;

    private final WfPipelineApi pipelineApi;

    private final VariableMasker variableMasker;
    private final RunnerTokenGenerator tokenGenerator;
    private final RunnerFetchCriteriaCache runnerFetchCriteriaCache;

    public JobRequestVO assemble(JobStateVO state, RunnerStub runner) {
        var payload = loadPayload(state, runner);
        var vars = buildVars(payload);
        return toRequest(payload, vars);
    }

    private JobPayload loadPayload(JobStateVO state, RunnerStub runner) {
        var attempt = state.attemptStub();
        var pipeline = pipelineRepo.require(attempt.pipeline());
        var attemptPO = attemptRepo.require(attempt);
        var jobPlan = jobPlanRepo.require(attemptPO.getJobPlanId());
        var dependencies = attemptRepo.listForDependencyArtifacts(
                attemptPO.getPipelineId(),
                attemptPO.getStageIid(),
                jobPlan.getRelations().stream()
                        .filter(r -> r.job() == attempt.jobIid())
                        .map(JobRelation::dependsOn)
                        .toList()
        );
        var runnerId = runner.id();
        var tokenTtlSeconds = jobTokenTtlSeconds(jobPlan.getSpec());
        return new JobPayload(
                state.getJobId(),
                attempt,
                pipeline,
                attemptPO,
                jobPlan,
                runnerId,
                tokenGenerator.forJobAttempt(runnerId, attemptPO, tokenTtlSeconds).token(),
                dependencies,
                runnerFetchCriteriaCache.criteria(runnerId),
                Instant.now()
        );
    }

    private VarsHeapImpl buildVars(JobPayload payload) {
        var jobPlan = payload.jobPlan();
        var vars = VarsHeapImpl.create();
        for (var jobVar : jobPlan.getVars()) {
            var value = resolveValue(cipher, jobPlan, jobVar);
            vars.direct(VarOrigin.UNDEFINED, jobVar.key(), value, jobVar.meta());
        }

        Vars.into(vars, payload.pipeline());
        Vars.into(vars, jobPlan, payload.jobId());

        CI_JOB_STARTED_AT.set(vars, payload.startedAt());
        CI_JOB_STARTED_AT_SLUG.setSlug(vars, payload.startedAt().toString());
        CI_JOB_STATUS.set(vars, JobAttemptStatus.RUNNING.getValue());
        CI_JOB_MANUAL.set(vars, jobPlan.getSpec().when().isManual());

        // Must be masked: `echo $CI_JOB_TOKEN` must never reach the log.
        vars.direct(CI_JOB_TOKEN.origin(), CI_JOB_TOKEN.name(), payload.token().reveal(),
                VarMeta.MASKED);

        LIBCI_JOB_RETRY_ATTEMPT.set(vars, payload.attempt().getAttempt());
        LIBCI_JOB_RETRY_MAX.set(vars, jobPlan.getAttrs().getRetryMax());
        LIBCI_BUILD_TIMEOUT.computeIntIfAbsent(vars, () -> CiOption.Defaults.BUILD_TIMEOUT);

        var stageResponse = pipelineApi.stageState(payload.stub().pipelineId(), payload.stub().stageIid());
        if (stageResponse.isFailed()) {
            log.warn(
                    "[JobReq] Stage state unavailable, omit stage-start variable: stub={} code={} message={}",
                    payload.stub(), stageResponse.getCode(), stageResponse.getMessage()
            );
        } else {
            var stageEntry = stageResponse.getData();
            if (stageEntry != null) {
                var stageStartedAt = stageEntry.getStartedAt();
                if (stageStartedAt != null) {
                    LIBCI_STAGE_STARTED_AT.set(vars, stageStartedAt);
                }
            }
        }

        for (var dependency : payload.dependencies()) {
            var reports = dependency.getDotenvReports();
            if (reports != null) {
                for (var report : reports) {
                    vars.importsDotenv(report.entries());
                }
            }
        }

        var runner = payload.runner();
        CI_RUNNER_ID.set(vars, payload.runnerId());
        CI_RUNNER_DESCRIPTION.set(vars, runner.description());
        CI_RUNNER_VERSION.set(vars, runner.version());
        CI_RUNNER_REVISION.set(vars, runner.revision());
        CI_RUNNER_EXECUTABLE_ARCH.set(vars, runner.architecture());
        var runnerTags = runner.tags();
        var tagsValue = runnerTags == null || runnerTags.isEmpty()
                ? ""
                : String.join(",", runnerTags);
        CI_RUNNER_TAGS.set(vars, tagsValue);

        return vars.seal();
    }

    @VisibleForTesting
    static String resolveValue(StoredValueCipher cipher, JobPlanPO jobPlan, JobVar jobVar) {
        return switch (jobVar) {
            case JobVar.Plain plain -> plain.value();
            case JobVar.Encrypted encrypted -> {
                try {
                    yield cipher.decryptUtf8(encrypted, encrypted.encrypted());
                } catch (CryptoException e) {
                    log.error("[JobReq] Failed to decrypt job variable jobPlanId={} key={}",
                            jobPlan.getId(), jobVar.key(), e);
                    throw new IllegalStateException("Failed to decrypt job variable, jobPlanId=" + jobPlan.getId(), e);
                }
            }
        };
    }

    /**
     * Second pass over the built heap: a key matching a configured pattern is masked even when its definition did
     * not say so. Only keys are logged, never values.
     */
    private List<Variable> buildVariables(JobPayload payload, VarsHeapImpl vars) {
        var entries = vars.entries();
        var variables = new ArrayList<Variable>(entries.size());
        var maskedByPattern = 0;
        for (var entry : entries) {
            var masked = entry.meta().masked();
            if (!masked && variableMasker.shouldMask(entry.name())) {
                masked = true;
                maskedByPattern++;
                log.trace("[JobReq] Variable masked by key pattern jobId={} key={}",
                        payload.jobId(), entry.name());
            }
            variables.add(Variable.of(entry, masked));
        }
        if (maskedByPattern > 0) {
            log.debug("[JobReq] Variables masked by key pattern jobId={} count={}",
                    payload.jobId(), maskedByPattern);
        }
        return variables;
    }

    private JobRequestVO toRequest(JobPayload payload, VarsHeapImpl vars) {
        var jobPlan = payload.jobPlan();
        var spec = jobPlan.getSpec();
        var timeoutSecs = resolveTimeoutSeconds(spec, LIBCI_BUILD_TIMEOUT.requireInt(vars));
        var builder = JobRequestVO.builder();

        builder.id(payload.jobId());
        builder.token(payload.token());
        builder.variables(buildVariables(payload, vars));

        builder.jobInfo(buildJobInfo(jobPlan, payload.attempt(), vars));
        builder.gitInfo(buildGitInfo(vars, payload.pipeline().getGitRepoId()));
        builder.dependencies(buildDependencies(payload.runnerId(), payload.dependencies()));

        var steps = buildSteps(spec, timeoutSecs);
        var artifacts = buildArtifacts(spec);
        var services = Lists.collect(spec.services(), Image::of);
        var secrets = buildSecrets(spec);
        var hooks = buildHooks(spec);
        builder.steps(steps);
        builder.image(Image.of(spec.image()));
        builder.services(services);
        builder.artifacts(artifacts);
        builder.cache(buildCache(spec));
        builder.secrets(secrets);
        builder.hooks(hooks);
        builder.runnerInfo(RunnerInfo.builder().timeout(timeoutSecs).build());

        builder.allowGitFetch(true);
        builder.credentials(List.of());
        builder.features(buildFeatures(payload.token().reveal()));

        var secretCount = secrets == null ? 0 : secrets.size();
        var hookCount = hooks == null ? 0 : hooks.size();
        log.debug(
                "[JobReq] Response built jobId={} pipeline={} stage={} steps={} artifacts={} services={} deps={} secrets={} hooks={}",
                payload.jobId(), payload.attempt().getPipelineId(), jobPlan.getStage(),
                steps.size(), artifacts.size(), services.size(), payload.dependencies().size(),
                secretCount, hookCount
        );
        return builder.build();
    }

    private static String tokenMaskPrefix(String token) {
        var dot = token.indexOf('.');
        return dot > 0 ? token.substring(0, dot) : token;
    }

    private GitlabFeatures buildFeatures(String jobToken) {
        return GitlabFeatures.builder()
                .traceSections(true)
                .tokenMaskPrefixes(List.of(tokenMaskPrefix(jobToken)))
                .failureReasons(List.of())
                .tracing(null)
                .build();
    }

    private JobInfo buildJobInfo(JobPlanPO job, JobAttemptPO attempt, VarsHeap<?> vars) {
        var scheduledAt = attempt.getScheduledAt();
        // Must never report a negative queue time.
        var timeInQueue = scheduledAt != null
                ? Math.max(0.0, Duration.between(scheduledAt, Instant.now()).toSeconds())
                : 0.0;
        return JobInfo.builder()
                .name(job.getName())
                .stage(job.getStage())
                .pipelineId(attempt.getPipelineId())
                .projectId(CI_PROJECT_ID.requireLong(vars))
                .projectName(CI_PROJECT_NAME.require(vars))
                .projectFullPath(CI_PROJECT_PATH.require(vars))
                .namespaceId(CI_PROJECT_NAMESPACE_ID.requireLong(vars))
                .rootNamespaceId(LIBCI_GIT_ROOT_NAMESPACE_ID.requireLong(vars))
                .organizationId(LIBCI_GIT_ORG_ID.requireLong(vars))
                .instanceName(LIBCI_GIT_INSTANCE_NAME.require(vars))
                .instanceId(LIBCI_GIT_INSTANCE_ID.require(vars))
                .userId(0L)
                .scopedUserId(null)
                .timeInQueueSeconds(timeInQueue)
                .projectJobsRunningOnInstanceRunnersCount("0")
                .queueSize(0L)
                .queueDepth(0L)
                .build();
    }

    private GitInfo buildGitInfo(VarsHeap<?> vars, Long repoId) {
        var ref = CI_COMMIT_REF_NAME.require(vars);
        var refType = GitRefs.isTagRef(ref)
                ? GitInfoRefType.TAG
                : GitInfoRefType.BRANCH;

        var repoUrl = CI_REPOSITORY_URL.require(vars);
        var cred = credentialResolver.resolve(repoId);
        if (cred != null) {
            var encodedUser = URLEncoder.encode(cred.username(), StandardCharsets.UTF_8);
            var encodedPwd = URLEncoder.encode(cred.password().reveal(), StandardCharsets.UTF_8);
            repoUrl = repoUrl.replaceFirst("://",
                    "://" + encodedUser + ":" + encodedPwd + "@"
            );
        }

        return GitInfo.builder()
                .repoUrl(repoUrl)
                .repoObjectFormat("sha1")
                .ref(ref)
                .sha(CI_COMMIT_SHA.require(vars))
                .beforeSha(CI_COMMIT_BEFORE_SHA.require(vars))
                .refType(refType)
                .refspecs(List.of("+" + ref + ":" + ref))
                .depth(LIBCI_GIT_DEPTH.isAbsent(vars) ? -1 : LIBCI_GIT_DEPTH.requireInt(vars))
                .isProtected(CI_COMMIT_REF_PROTECTED.requireBoolean(vars))
                .build();
    }

    private List<Step> buildSteps(JobSpec spec, int timeoutSecs) {
        var steps = new ArrayList<Step>();

        var combined = new ArrayList<String>();
        if (!spec.beforeScript().isEmpty()) {
            combined.addAll(spec.beforeScript());
        }
        if (!spec.script().isEmpty()) {
            combined.addAll(spec.script());
        }

        if (!combined.isEmpty()) {
            steps.add(Step.builder()
                    .name(StepName.SCRIPT)
                    .script(combined)
                    .timeout(timeoutSecs)
                    .when(When.ON_SUCCESS)
                    .allowFailure(Boolean.TRUE.equals(spec.allowFailure().value()))
                    .build()
            );
        }

        if (!spec.afterScript().isEmpty()) {
            steps.add(Step.builder()
                    .name(StepName.AFTER_SCRIPT)
                    .script(spec.afterScript())
                    .timeout(SCRIPT_TIMEOUT_DEFAULT_SECONDS)
                    .when(When.ALWAYS)
                    .allowFailure(true)
                    .build()
            );
        }
        return steps;
    }

    private List<Artifact> buildArtifacts(JobSpec spec) {
        var artifactsSpec = spec.artifacts();
        if (artifactsSpec == null) {
            return List.of();
        }

        var expireIn = artifactsSpec.expireIn();
        var expireInRaw = expireIn != null ? expireIn.getRaw() : null;
        var artifact = Artifact.builder()
                .name(artifactsSpec.name())
                .untracked(artifactsSpec.untracked())
                .paths(artifactsSpec.paths())
                .exclude(artifactsSpec.exclude())
                .when(When.of(artifactsSpec.when()))
                .artifactType("archive")
                .artifactFormat(ArtifactFormat.DEFAULT)
                .expireIn(expireInRaw)
                .build();

        return List.of(artifact);
    }

    private List<Cache> buildCache(JobSpec spec) {
        var cacheSpec = spec.cache();
        if (cacheSpec == null) {
            return List.of();
        }
        return List.of(
                Cache.of(cacheSpec)
        );
    }

    private List<Dependency> buildDependencies(long runnerId, List<JobArtifactProjection> dependencies) {
        var tokenTtlSeconds = artifactProps.dependencyTokenExpireSeconds();
        return Lists.collect(dependencies, dto -> {
            var token = tokenGenerator.forJobAttempt(runnerId, dto, tokenTtlSeconds);
            var artifactsFile = DependencyArtifactsFile.builder()
                    .filename(dto.getFileName())
                    .size(dto.getSize())
                    .build();
            return Dependency.builder()
                    .id(dto.getJobId())
                    .token(token.token())
                    .name(dto.getJobName())
                    .artifactsFile(artifactsFile)
                    .build();
        });
    }

    @Nullable
    private Map<String, Secret> buildSecrets(JobSpec spec) {
        var secrets = spec.secrets();
        if (secrets == null || secrets.isEmpty()) {
            return null;
        }
        return Maps.mapping(
                secrets.entrySet(),
                Map.Entry::getKey,
                e -> Secret.builder()
                        .file(Boolean.TRUE.equals(e.getValue().file()))
                        .build()
        );
    }

    @Nullable
    private List<Hook> buildHooks(JobSpec spec) {
        var hooks = spec.hooks();
        var preScript = hooks.preGetSourcesScript();
        if (preScript == null || preScript.isEmpty()) {
            return null;
        }
        return List.of(Hook.builder()
                .name(HookName.PRE_GET_SOURCES_SCRIPT)
                .script(preScript)
                .build()
        );
    }

    @lombok.Builder(
            builderClassName = "Builder"
    )
    private record JobPayload(
            Long jobId,
            JobAttemptStub stub,
            PipelinePO pipeline,
            JobAttemptPO attempt,
            JobPlanPO jobPlan,
            long runnerId,
            SecretString token,
            List<JobArtifactProjection> dependencies,
            RunnerFetchCriteria runner,
            Instant startedAt
    ) {
    }
}
