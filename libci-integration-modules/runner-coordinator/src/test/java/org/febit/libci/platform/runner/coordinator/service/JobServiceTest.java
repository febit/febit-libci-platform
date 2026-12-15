/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import org.febit.lang.PeriodDuration;
import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.util.unit.DataSize;
import org.tabletest.junit.TableTest;

import org.febit.libci.engine.dotenv.DotenvEntry;
import org.febit.libci.engine.model.spec.ArtifactsSpec;
import org.febit.libci.engine.model.spec.DefaultSpec;
import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.auth.RunnerTokenGenerator;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.artifact.DotenvReport;
import org.febit.libci.platform.common.domain.auth.RunnerTokenVO;
import org.febit.libci.platform.common.domain.common.PasswordPlainCredential;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.JobAttrs;
import org.febit.libci.platform.common.domain.job.JobVar;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.po.RunnerPO;
import org.febit.libci.platform.runner.coordinator.component.VariableMasker;
import org.febit.libci.platform.runner.coordinator.component.WorkflowHeartbeat;
import org.febit.libci.platform.runner.coordinator.config.JobArtifactProps;
import org.febit.libci.platform.runner.coordinator.model.artifact.JobArtifactProjection;
import org.febit.libci.platform.runner.coordinator.model.fetch.RunnerFetchCriteria;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestForm;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO;
import org.febit.libci.platform.runner.coordinator.model.job.JobUpdateForm;
import org.febit.libci.platform.runner.coordinator.repository.JobAttemptRepo;
import org.febit.libci.platform.runner.coordinator.repository.JobPlanRepo;
import org.febit.libci.platform.runner.coordinator.repository.PipelineRepo;
import org.febit.libci.platform.runner.coordinator.repository.RunnerRepo;
import org.febit.libci.platform.runner.coordinator.service.dispatch.JobDispatcher;
import org.febit.libci.platform.runner.coordinator.util.JobTimeouts;
import org.febit.libci.platform.workflow.client.WfJobApi;
import org.febit.libci.platform.workflow.client.WfPipelineApi;
import org.febit.libci.platform.workflow.contract.model.JobReport;
import org.febit.libci.platform.workflow.contract.model.JobStateVO;
import org.febit.libci.platform.workflow.contract.model.StageStateVO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobServiceTest {

    @Mock
    RunnerFetchCriteriaCache runnerFetchCriteriaCache;
    @Mock
    JobDispatcher jobDispatcher;
    @Mock
    WfJobApi jobApi;
    @Mock
    WorkflowHeartbeat heartbeat;
    @Mock
    WfPipelineApi pipelineApi;
    @Mock
    RunnerRepo runnerRepo;
    @Mock
    RunnerService runnerService;
    @Mock
    StoredValueCipher cipher;

    @Mock
    GitRepoCredentialResolver credentialResolver;
    @Mock
    JobPlanRepo jobPlanRepo;
    @Mock
    JobAttemptRepo attemptRepo;
    @Mock
    PipelineRepo pipelineRepo;
    @Mock
    RunnerTokenGenerator tokenGenerator;
    @Mock
    TraceService traceService;
    @Mock
    VariableMasker variableMasker;


    @Spy
    JobArtifactProps artifactProps = new JobArtifactProps(
            "/tmp/artifact-test", 900, DataSize.ofMegabytes(1));

    @InjectMocks
    JobRequestComposer composer;

    @InjectMocks
    JobReportService reportService;

    JobService service;

    @BeforeEach
    void stubWorkflowApi() {
        lenient().when(jobApi.report(any())).thenReturn(IResponse.ok());
        service = new JobService(
                runnerService, heartbeat, runnerRepo, runnerFetchCriteriaCache, jobDispatcher, composer);
    }

    @Test
    void requestRoutesToDispatcherWithAssembledCriteria() {
        var po = new RunnerPO();
        po.setId(42L);
        po.setScope(RunnerScope.SYSTEM);
        when(runnerFetchCriteriaCache.criteria(42L)).thenReturn(RunnerFetchCriteria.from(po));
        when(jobDispatcher.fetch(any())).thenReturn(null);

        var result = service.request(RunnerStub.of(42L), mock(JobRequestForm.class));

        assertNull(result);
        verify(heartbeat).runner(42L);
        var order = inOrder(runnerFetchCriteriaCache);
        order.verify(runnerFetchCriteriaCache).evict(42L);
        order.verify(runnerFetchCriteriaCache).criteria(42L);
        var captor = ArgumentCaptor.forClass(RunnerFetchCriteria.class);
        verify(jobDispatcher).fetch(captor.capture());
        var criteria = captor.getValue();
        assertEquals(42L, criteria.id());
        assertEquals(RunnerScope.SYSTEM, criteria.scope());
        assertThat(criteria.refProtected()).as("no accessLevel means not_protected, matching every ref").isFalse();
    }

    @Nested
    class Timeout {

        private static JobSpec spec(PeriodDuration timeout) {
            return JobSpec.builder()
                    .name("build")
                    .image(DefaultSpec.Defaults.IMAGE)
                    .services(DefaultSpec.Defaults.SERVICES)
                    .tags(DefaultSpec.Defaults.TAGS)
                    .timeout(timeout)
                    .retry(DefaultSpec.Defaults.RETRY)
                    .idTokens(DefaultSpec.Defaults.ID_TOKENS)
                    .beforeScript(DefaultSpec.Defaults.BEFORE_SCRIPT)
                    .afterScript(DefaultSpec.Defaults.AFTER_SCRIPT)
                    .hooks(DefaultSpec.Defaults.HOOKS)
                    .interruptible(DefaultSpec.Defaults.INTERRUPTIBLE)
                    .build();
        }

        @TableTest("""
                Scenario          | specTimeout | fallback | expectSeconds
                never means default | never     |          | 3600
                never with cap      | never     | 600      | 600
                explicit            | 30 seconds|          | 30
                explicit wins cap   | 30 seconds| 600      | 30
                """)
        void resolvesTheScriptTimeout(String specTimeout, @Nullable Integer fallback, int expectSeconds) {
            var spec = spec(PeriodDuration.parse(specTimeout));

            assertThat(JobTimeouts.resolveTimeoutSeconds(spec, fallback))
                    .as("specTimeout=%s fallback=%s", specTimeout, fallback)
                    .isEqualTo(expectSeconds);
        }

        @Test
        void absentTimeoutUsesTheFallback() {
            var spec = mock(JobSpec.class);
            when(spec.timeout()).thenReturn(null);

            assertThat(JobTimeouts.resolveTimeoutSeconds(spec, 600)).isEqualTo(600);
        }

    }

    @Nested
    class ResolveValue {

        private static JobPlanPO plan() {
            var po = new JobPlanPO();
            po.setId(7L);
            return po;
        }

        private static CryptoKeyRef keyRef() {
            return new CryptoKeyRef("job-plan", "v1");
        }

        @Test
        void returnsThePlainValue() {
            var value = JobRequestComposer.resolveValue(cipher, plan(), JobVar.of("A", "plain"));

            assertEquals("plain", value);
            verifyNoInteractions(cipher);
        }

        @Test
        void decryptsAnEncryptedValue() throws Exception {
            var blob = new CipherBlob("iv-1", "ct-1");
            when(cipher.decryptUtf8(any(), any())).thenReturn("secret-value");

            var encrypted = JobVar.encrypted("A", keyRef(), blob, null);
            var value = JobRequestComposer.resolveValue(cipher, plan(), encrypted);

            assertEquals("secret-value", value);
            verify(cipher).decryptUtf8(encrypted, blob);
        }

        @Test
        void rejectsAnEncryptedValueWithoutKeyReference() {
            var blob = new CipherBlob("iv-1", "ct-1");

            assertThatThrownBy(() -> JobVar.encrypted("A", null, blob, null))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessageContaining("keyRef");
        }

        @Test
        void rejectsAnUndecryptableValue() throws Exception {
            var blob = new CipherBlob("iv-1", "ct-1");
            when(cipher.decryptUtf8(any(), any())).thenThrow(new CryptoException("bad key"));

            assertThatThrownBy(() -> JobRequestComposer.resolveValue(cipher, plan(),
                    JobVar.encrypted("A", keyRef(), blob, null)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Failed to decrypt job variable, jobPlanId=7");
        }
    }

    @Nested
    class Request {

        @Test
        void propagatesAFailedResponseBuild() {
                when(runnerFetchCriteriaCache.criteria(42L)).thenReturn(RunnerFetchCriteria.from(systemRunner()));
            var state = mock(JobStateVO.class);
            when(state.attemptStub()).thenReturn(new JobAttemptStub(11L, 1, 2, 1));
            when(jobDispatcher.fetch(any())).thenReturn(state);
            when(pipelineRepo.require(any())).thenThrow(new IllegalStateException("pipeline gone"));

            // The job is already claimed: the runner must not be told "no job", so the failure is rethrown.
            assertThatThrownBy(() -> service.request(RunnerStub.of(42L), mock(JobRequestForm.class)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("pipeline gone");
        }

        private static RunnerPO systemRunner() {
            var po = new RunnerPO();
            po.setId(42L);
            po.setScope(RunnerScope.SYSTEM);
            po.setTags(List.of());
            return po;
        }
    }

    @Nested
    class Assemble {

        private static final long RUNNER_ID = 42L;
        private static final long JOB_ID = 100L;
        private static final long JOB_PLAN_ID = 1000L;
        private static final long PIPELINE_ID = 10L;
        private static final Long GIT_REPO_ID = 9101L;
        private static final Instant STARTED_AT = Instant.parse("2026-01-01T00:00:00Z");

        private static JobSpec spec() {
            return spec(PeriodDuration.ofSeconds(30));
        }

        private static JobSpec spec(PeriodDuration timeout) {
            return JobSpec.builder()
                    .name("build")
                    .stage("build")
                    .image(DefaultSpec.Defaults.IMAGE)
                    .services(List.of())
                    .tags(List.of("t1"))
                    .timeout(timeout)
                    .retry(DefaultSpec.Defaults.RETRY)
                    .idTokens(DefaultSpec.Defaults.ID_TOKENS)
                    .beforeScript(List.of("echo before"))
                    .script(List.of("echo hi"))
                    .afterScript(List.of("echo after"))
                    .hooks(DefaultSpec.Defaults.HOOKS)
                    .interruptible(false)
                    .build();
        }

        private static List<JobVar> vars(String refName) {
            return List.of(
                    JobVar.of("CI_PROJECT_ID", "1"),
                    JobVar.of("CI_PROJECT_NAME", "proj"),
                    JobVar.of("CI_PROJECT_PATH", "group/proj"),
                    JobVar.of("CI_PROJECT_NAMESPACE_ID", "2"),
                    JobVar.of("LIBCI_GIT_ROOT_NAMESPACE_ID", "2"),
                    JobVar.of("LIBCI_GIT_ORG_ID", "3"),
                    JobVar.of("LIBCI_GIT_INSTANCE_NAME", "gitea"),
                    JobVar.of("LIBCI_GIT_INSTANCE_ID", "9101"),
                    JobVar.of("CI_REPOSITORY_URL", "https://git.example.com/group/proj.git"),
                    JobVar.of("CI_COMMIT_REF_NAME", refName),
                    JobVar.of("CI_COMMIT_SHA", "aaaaaaa"),
                    JobVar.of("CI_COMMIT_BEFORE_SHA", "bbbbbbb"),
                    JobVar.of("CI_COMMIT_REF_PROTECTED", "true")
            );
        }

        private static JobPlanPO jobPlan(String refName, JobSpec spec) {
            var attrs = new JobAttrs();
            attrs.setRetryMax(1);
            var po = new JobPlanPO();
            po.setId(JOB_PLAN_ID);
            po.setIid(2);
            po.setName("build");
            po.setSlug("build");
            po.setStage("build");
            po.setStageIid(1);
            po.setMatrixIid(0);
            po.setMatrixTotal(1);
            po.setMatrixVars(List.of());
            po.setRelations(List.of());
            po.setVars(vars(refName));
            po.setAttrs(attrs);
            po.setSpec(spec);
            return po;
        }

        private static JobAttemptPO attemptPO() {
            var po = new JobAttemptPO();
            po.setJobPlanId(JOB_PLAN_ID);
            po.setPipelineId(PIPELINE_ID);
            po.setStageIid(1);
            po.setJobId(JOB_ID);
            po.setScheduledAt(STARTED_AT.minusSeconds(5));
            return po;
        }

        private static PipelinePO pipeline() {
            var po = new PipelinePO();
            po.setId(PIPELINE_ID);
            po.setIid(3);
            po.setCreatedAt(STARTED_AT);
            po.setGitRepoId(GIT_REPO_ID);
            return po;
        }

        private static RunnerTokenVO token(String value) {
            return RunnerTokenVO.builder()
                    .id(RUNNER_ID)
                    .token(SecretString.of(value))
                    .tokenExpiresAt(STARTED_AT)
                    .build();
        }

        private static JobRequestVO.Variable variable(JobRequestVO vo, String key) {
            return vo.variables().stream()
                    .filter(v -> key.equals(v.key()))
                    .findFirst()
                    .orElseThrow();
        }

        private JobRequestVO assemble() {
            return assemble(spec(), "refs/heads/main", List.of("t1"));
        }

        private JobRequestVO assemble(String refName, List<String> runnerTags) {
            return assemble(spec(), refName, runnerTags);
        }

        private JobRequestVO assemble(JobSpec spec, String refName, List<String> runnerTags) {
            var state = new JobStateVO();
            state.setJobId(JOB_ID);
            state.setPipelineId(PIPELINE_ID);
            state.setStageIid(1);
            state.setIid(2);
            state.setAttempt(1);
            state.setStatus(JobAttemptStatus.SCHEDULED);
            state.setScheduledAt(STARTED_AT);

            var criteria = RunnerFetchCriteria.builder()
                    .id(RUNNER_ID).scope(RunnerScope.SYSTEM).projectId(null).gitRepoId(null)
                    .refProtected(false).runUntagged(true).timeoutMaxSec(null)
                    .tags(runnerTags).locked(false).enabled(true)
                    .description("runner-1").version("1.2.3").revision("rev-1").architecture("amd64")
                    .build();
            var stageEntry = new StageStateVO();
            stageEntry.setStartedAt(STARTED_AT);
            var dependency = new JobArtifactProjection();
            dependency.setJobId(90L);
            dependency.setJobName("prepare");
            dependency.setFileName("out.zip");
            dependency.setSize(10L);
            dependency.setDotenvReports(List.of(new DotenvReport(
                    ".env", List.of(new DotenvEntry("FROM_DEP", "1")))));

            when(runnerFetchCriteriaCache.criteria(RUNNER_ID)).thenReturn(criteria);
            when(jobDispatcher.fetch(any())).thenReturn(state);
            when(pipelineRepo.require(any())).thenReturn(pipeline());
            when(attemptRepo.require(any())).thenReturn(attemptPO());
            when(jobPlanRepo.require(JOB_PLAN_ID)).thenReturn(jobPlan(refName, spec));
            when(attemptRepo.listForDependencyArtifacts(any(Long.class), any(Integer.class), any()))
                    .thenReturn(List.of(dependency));
            when(tokenGenerator.forJobAttempt(ArgumentMatchers.eq(RUNNER_ID), any(), anyInt()))
                    .thenAnswer(invocation -> invocation.getArgument(1) instanceof JobAttemptPO
                            ? token("job-token")
                            : token("dep-token"));
            when(pipelineApi.stageState(PIPELINE_ID, 1)).thenReturn(IResponse.ok(stageEntry));
            when(credentialResolver.resolve(GIT_REPO_ID))
                    .thenReturn(new PasswordPlainCredential("user", SecretString.of("pwd")));

            return service.request(RunnerStub.of(42L), mock(JobRequestForm.class));
        }

        @Test
        void assemblesTheJobRequestFromTheClaimedState() {
            var vo = assemble();

            assertNotNull(vo);
            assertEquals(JOB_ID, vo.id());
            assertEquals(SecretString.of("job-token"), vo.token());
            assertThat(vo.token().toString())
                    .doesNotContain("job-token")
                    .contains("<redacted>");
            assertEquals("build", vo.jobInfo().name());
            assertEquals(1L, vo.jobInfo().projectId());
            assertEquals("gitea", vo.jobInfo().instanceName());
            assertEquals("9101", vo.jobInfo().instanceId());
            assertEquals("refs/heads/main", vo.gitInfo().ref());
            assertEquals("aaaaaaa", vo.gitInfo().sha());
            assertThat(vo.gitInfo().isProtected()).isTrue();
            // The JWT header is the stable prefix that lets the runner mask truncated tokens too.
            assertThat(vo.features().tokenMaskPrefixes()).containsExactly("job-token");
            // Nothing is masked by pattern unless the deployment configures one.
            assertFalse(variable(vo, "CI_COMMIT_REF_NAME").masked());
        }

        @Test
        void configuredKeyPatternMasksAVariableWithoutTheFlag() {
            when(variableMasker.shouldMask(ArgumentMatchers.anyString()))
                    .thenAnswer(invocation -> "CI_COMMIT_REF_NAME".equals(invocation.getArgument(0)));

            var vo = assemble();

            assertTrue(variable(vo, "CI_COMMIT_REF_NAME").masked());
        }

        @Test
        void credentialsAreEmbeddedIntoTheRepositoryUrl() {
            var vo = assemble();

            assertEquals("https://user:pwd@git.example.com/group/proj.git", vo.gitInfo().repoUrl());
            assertEquals("+refs/heads/main:refs/heads/main", vo.gitInfo().refspecs().getFirst());
        }

        @Test
        void stepsCarryScriptThenAfterScript() {
            var vo = assemble();

            assertThat(vo.steps()).hasSize(2);
            var script = vo.steps().getFirst();
            assertEquals(JobRequestVO.StepName.SCRIPT, script.name());
            assertThat(script.script()).containsExactly("echo before", "echo hi");
            assertEquals(30, script.timeout());
            var after = vo.steps().get(1);
            assertEquals(JobRequestVO.StepName.AFTER_SCRIPT, after.name());
            assertThat(after.script()).containsExactly("echo after");
        }

        @Test
        void runnerInfoSharesTheScriptStepTimeout() {
            var vo = assemble();

            assertEquals(30, vo.runnerInfo().timeout());
            assertEquals(vo.steps().getFirst().timeout(), vo.runnerInfo().timeout());
        }

        @Test
        void neverTimeoutFallsBackForBothFields() {
            var vo = assemble(spec(PeriodDuration.parse("never")), "refs/heads/main", List.of("t1"));

            assertEquals(3600, vo.runnerInfo().timeout());
            assertEquals(vo.steps().getFirst().timeout(), vo.runnerInfo().timeout());
        }

        @Test
        void oversizedTimeoutSaturatesForBothFields() {
            var vo = assemble(spec(PeriodDuration.ofSeconds((long) Integer.MAX_VALUE + 1)), "refs/heads/main", List.of("t1"));

            assertEquals(Integer.MAX_VALUE, vo.runnerInfo().timeout());
            assertEquals(vo.steps().getFirst().timeout(), vo.runnerInfo().timeout());
        }

        @Test
        void dependenciesCarryTheirOwnToken() {
            var vo = assemble();

            assertThat(vo.dependencies()).hasSize(1);
            var dependency = vo.dependencies().getFirst();
            assertEquals(90L, dependency.id());
            assertEquals(SecretString.of("dep-token"), dependency.token());
            assertEquals("prepare", dependency.name());
            assertEquals("out.zip", dependency.artifactsFile().filename());
            assertEquals(10L, dependency.artifactsFile().size());
        }

        @Test
        void dependenciesGetTheDownloadBudgetInsteadOfTheAttemptBudget() {
            var vo = assemble();
            assertThat(vo.dependencies()).isNotEmpty();

            var ttls = ArgumentCaptor.forClass(Integer.class);
            verify(tokenGenerator, times(2)).forJobAttempt(eq(RUNNER_ID), any(), ttls.capture());

            assertThat(ttls.getAllValues()).containsExactlyInAnyOrder(
                    JobTimeouts.jobTokenTtlSeconds(spec()),
                    artifactProps.dependencyTokenExpireSeconds()
            );
        }

        @Test
        void variablesCarryTheJobTokenAndStageStart() {
            var vo = assemble();

            assertThat(vo.variables())
                    .extracting(JobRequestVO.Variable::key)
                    .contains("CI_JOB_TOKEN", "CI_JOB_STARTED_AT", "LIBCI_STAGE_STARTED_AT");
        }

        private static JobSpec richSpec() {
            return JobSpec.builder()
                    .name("build")
                    .stage("build")
                    .image(DefaultSpec.Defaults.IMAGE)
                    .services(List.of())
                    .tags(List.of("t1"))
                    .timeout(PeriodDuration.ofSeconds(30))
                    .retry(DefaultSpec.Defaults.RETRY)
                    .idTokens(DefaultSpec.Defaults.ID_TOKENS)
                    .beforeScript(List.of("echo before"))
                    .script(List.of("echo hi"))
                    .afterScript(List.of("echo after"))
                    .hooks(JobSpec.Hooks.builder().preGetSourcesScript(List.of("echo pre")).build())
                    .interruptible(false)
                    .artifacts(ArtifactsSpec.builder()
                            .name("out")
                            .paths(List.of("out/"))
                            .exclude(List.of("out/tmp"))
                            .expireIn(PeriodDuration.ofSeconds(60))
                            .build())
                    .cache(JobSpec.Cache.builder().paths(List.of("cache/")).build())
                    .secrets(secrets())
                    .build();
        }

        private static JobSpec.Secrets secrets() {
            var secrets = new JobSpec.Secrets();
            secrets.put("TOKEN", JobSpec.Secret.builder().file(true).build());
            return secrets;
        }

        @Test
        void artifactsCacheSecretsAndHooksAreMappedFromTheSpec() {
            var vo = assemble(richSpec(), "refs/heads/main", List.of("t1"));

            assertThat(vo.artifacts()).hasSize(1);
            var artifact = vo.artifacts().getFirst();
            assertEquals("out", artifact.name());
            assertThat(artifact.paths()).containsExactly("out/");
            assertThat(artifact.exclude()).containsExactly("out/tmp");
            assertEquals("archive", artifact.artifactType());
            assertEquals("60", artifact.expireIn());

            assertThat(vo.cache()).hasSize(1);
            assertThat(vo.cache().getFirst().paths()).containsExactly("cache/");

            assertNotNull(vo.secrets());
            assertThat(vo.secrets()).containsKey("TOKEN");
            assertThat(vo.secrets().get("TOKEN").file()).isTrue();

            assertThat(vo.hooks()).hasSize(1);
            assertEquals(JobRequestVO.HookName.PRE_GET_SOURCES_SCRIPT, vo.hooks().getFirst().name());
        }

        @Test
        void tagRefSelectsTheTagRefType() {
            var vo = assemble("refs/tags/v1.0", List.of("t1"));

            assertEquals(JobRequestVO.GitInfoRefType.TAG, vo.gitInfo().refType());
        }

        @Test
        void emptyRunnerTagsRenderAsAnEmptyVariable() {
            var vo = assemble("refs/heads/main", List.of());

            var tags = vo.variables().stream()
                    .filter(v -> "CI_RUNNER_TAGS".equals(v.key()))
                    .findFirst()
                    .orElseThrow();
            assertEquals("", tags.value());
        }
    }

    @Nested
    class Update {

        private final RunnerStub RUNNER = RunnerStub.of(3L);
        private final JobAttemptStub ATTEMPT = new JobAttemptStub(11L, 1, 2, 1);

        private JobReport reportedJob() {
            var captor = ArgumentCaptor.forClass(JobReport.class);
            verify(jobApi).report(captor.capture());
            return captor.getValue();
        }

        @Test
        void updatesHeartbeatEvenWithoutReportedState() {
            reportService.update(RUNNER, ATTEMPT, JobUpdateForm.builder().build());

            verify(heartbeat).runner(RUNNER.id());
            verify(heartbeat).job(ATTEMPT);
            verify(jobApi, never()).report(any());
        }

        @Test
        void nonTerminalStatesDoNotCompleteJob() {
            reportService.update(RUNNER, ATTEMPT, JobUpdateForm.builder()
                    .state(JobUpdateForm.JobState.RUNNING)
                    .build());
            reportService.update(RUNNER, ATTEMPT, JobUpdateForm.builder()
                    .state(JobUpdateForm.JobState.PENDING)
                    .build());
            reportService.update(RUNNER, ATTEMPT, JobUpdateForm.builder()
                    .state(JobUpdateForm.JobState.CANCELING)
                    .build());

            verify(jobApi, never()).report(any());
        }

        @Test
        void nonTerminalStatesStillTouchState() {
            reportService.update(RUNNER, ATTEMPT, JobUpdateForm.builder()
                    .state(JobUpdateForm.JobState.RUNNING)
                    .build());

            verify(heartbeat).runner(RUNNER.id());
            verify(heartbeat).job(ATTEMPT);
        }

        @TableTest("""
                Scenario | state    | expectStatus
                success  | SUCCESS  | SUCCESS
                failed   | FAILED   | FAILED
                canceled | CANCELED | CANCELED
                """)
        void terminalStatesCompleteWithMappedStatus(JobUpdateForm.JobState state, JobAttemptStatus expectStatus) {
            assertEquals(
                    JobReportService.ReportOutcome.applied(),
                    reportService.update(RUNNER, ATTEMPT, JobUpdateForm.builder()
                            .state(state)
                            .build())
            );

            var report = reportedJob();
            assertEquals(ATTEMPT, report.stub());
            assertEquals(RUNNER, report.runner());
            assertThat(report.status()).as("state=%s", state).isEqualTo(expectStatus);
            assertNotNull(report.completedAt());
        }

        @Test
        void completionCarriesExitCodeReasonAndTraceOutput() throws Exception {
            when(traceService.stateOf(ATTEMPT)).thenReturn(new TraceService.StoredTrace(1024L, "sha256:abc"));
            reportService.update(RUNNER, ATTEMPT, JobUpdateForm.builder()
                    .state(JobUpdateForm.JobState.FAILED)
                    .exitCode(2)
                    .failureReason("script failed")
                    .output(JobUpdateForm.TraceOutput.builder()
                            .checksum("sha256:abc")
                            .bytesize(1024L)
                            .build())
                    .build());

            var report = reportedJob();
            assertEquals(2, report.exitCode());
            assertEquals("script failed", report.failureReason());
            assertEquals("sha256:abc", report.traceChecksum());
            assertEquals(1024L, report.traceSizeBytes());
        }

        @Test
        void aStoredTraceSizeMismatchAsksTheRunnerToResend() throws Exception {
            when(traceService.stateOf(ATTEMPT)).thenReturn(new TraceService.StoredTrace(100L, "crc32:00000000"));

            assertThatThrownBy(() -> reportService.update(RUNNER, ATTEMPT, JobUpdateForm.builder()
                    .state(JobUpdateForm.JobState.SUCCESS)
                    .output(JobUpdateForm.TraceOutput.builder().bytesize(1024L).build())
                    .build()))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Trace size mismatch");

            // 412 is the runner's cue to resend the whole log; the report must not be forwarded yet.
            verify(jobApi, never()).report(any());
        }

        @Test
        void missingTraceOutputFallsBackToEmpty() {
            reportService.update(RUNNER, ATTEMPT, JobUpdateForm.builder()
                    .state(JobUpdateForm.JobState.SUCCESS)
                    .build());

            var report = reportedJob();
            assertEquals(JobUpdateForm.EMPTY_TRACE_OUTPUT.checksum(), report.traceChecksum());
            assertEquals(JobUpdateForm.EMPTY_TRACE_OUTPUT.bytesize(), report.traceSizeBytes());
        }

        @Test
        void conflictingReportAsksApiToKeepRunnerRetrying() {
            when(jobApi.report(any())).thenReturn(IResponse.failed(409, "CAS_FAILED", "cas failed"));

            assertEquals(
                    new JobReportService.ReportOutcome.Retryable("CAS_FAILED", "cas failed"),
                    reportService.update(RUNNER, ATTEMPT, JobUpdateForm.builder()
                            .state(JobUpdateForm.JobState.SUCCESS)
                            .build())
            );

            verify(jobApi).report(any());
            verify(heartbeat).runner(RUNNER.id());
        }
    }
}
