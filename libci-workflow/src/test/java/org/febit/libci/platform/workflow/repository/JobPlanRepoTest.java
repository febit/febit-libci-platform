/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.core.VarsHeap;
import org.febit.libci.core.variable.VarDefinedPhase;
import org.febit.libci.core.variable.VarMeta;
import org.febit.libci.platform.boot.config.CipherProps;
import org.febit.libci.platform.boot.crypto.StaticStoredValueCipher;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.job.JobAttrs;
import org.febit.libci.platform.common.domain.job.JobVar;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.workflow.component.Vars;
import org.febit.libci.platform.workflow.repository.dao.JobPlanDao;
import org.febit.libci.runtime.plan.JobPlan;
import org.febit.libci.runtime.plan.JobRelation;
import org.febit.libci.runtime.plan.StagePlan;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.febit.libci.core.predefined.Predefined.CI_COMMIT_REF_PROTECTED;
import static org.febit.libci.core.predefined.Predefined.RUNNERS_SHARED_ENABLED;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobPlanRepoTest {

    private static final long PLAN_ID = 21L;
    private static final long PROJECT_ID = 5L;
    private static final Long REPO_ID = 9101L;
    private static final int JOB_IID = 3;

    private static final String DEV_KEY = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    private static final CryptoKeyRef KEY_REF = new CryptoKeyRef("job-plan", "v1");
    private static final CipherBlob TOKEN_BLOB = new CipherBlob("token-iv", "token-ct");
    private static final CipherBlob CERT_BLOB = new CipherBlob("cert-iv", "cert-ct");
    private static final CipherBlob EMPTY_BLOB = new CipherBlob("blank-iv", "blank-ct");

    @Mock
    private JobPlanDao dao;
    @Mock
    private StoredValueCipher cipher;

    @InjectMocks
    private JobPlanRepo repo;

    private static PipelinePlanPO pipeline() {
        var stage = mock(StagePlan.class);
        when(stage.name()).thenReturn("build");

        var po = new PipelinePlanPO();
        po.setId(PLAN_ID);
        po.setProjectId(PROJECT_ID);
        po.setGitRepoId(REPO_ID);
        po.setStages(List.of(stage));
        po.setRelations(List.of(
                new JobRelation(JOB_IID, 4, false, false),
                new JobRelation(1, JOB_IID, false, false),
                new JobRelation(8, 9, false, false)
        ));
        return po;
    }

    private static VarsHeap<?> jobVars(boolean protectedRef, @org.jspecify.annotations.Nullable Boolean sharedEnabled) {
        var vars = Vars.initial();
        CI_COMMIT_REF_PROTECTED.set(vars, protectedRef);
        if (sharedEnabled != null) {
            RUNNERS_SHARED_ENABLED.set(vars, sharedEnabled);
        }
        return vars;
    }

    private static JobPlan jobPlan(VarsHeap<?> vars) {
        var plan = mock(JobPlan.class, RETURNS_DEEP_STUBS);
        when(plan.stageIid()).thenReturn(1);
        when(plan.iid()).thenReturn(JOB_IID);
        when(plan.slug()).thenReturn("build-job");
        when(plan.name()).thenReturn("build");
        when(plan.matrixIid()).thenReturn(0);
        when(plan.matrixTotal()).thenReturn(1);
        when(plan.matrixVars()).thenReturn(Map.of("JAVA", "17"));
        when(plan.dependencies()).thenReturn(List.of());
        when(plan.vars()).thenAnswer(invocation -> vars);
        lenient().when(plan.spec().allowFailure().value()).thenReturn(true);
        lenient().when(plan.spec().allowFailure().exitCodes()).thenReturn(List.of(1, 2));
        lenient().when(plan.spec().retry().max()).thenReturn(2);
        lenient().when(plan.spec().retry().exitCodes()).thenReturn(List.of(3));
        return plan;
    }

    @Test
    void create_mapsPlanFieldsAndRelatedRelations() {
        var created = repo.create(pipeline(), List.of(jobPlan(jobVars(true, null))));

        assertEquals(1, created.size());
        var po = created.getFirst();
        assertEquals(PLAN_ID, po.getPipelinePlanId());
        assertEquals(PROJECT_ID, po.getProjectId());
        assertEquals(REPO_ID, po.getGitRepoId());
        assertEquals(JOB_IID, po.getIid());
        assertEquals("build-job", po.getSlug());
        assertEquals("build", po.getName());
        assertEquals("build", po.getStage());
        assertEquals(1, po.getStageIid());
        assertEquals(1, po.getMatrixTotal());
        assertEquals(List.of(JobVar.of("JAVA", "17")), po.getMatrixVars());
        assertThat(po.getRelations()).hasSize(2);
        verify(dao).insert(created);
    }

    @Test
    void create_carriesJobAttrsFromSpecAndVars() {
        var created = repo.create(pipeline(), List.of(jobPlan(jobVars(true, false))));

        JobAttrs attrs = created.getFirst().getAttrs();
        assertEquals(Boolean.TRUE, attrs.getRefProtected());
        assertEquals(Boolean.FALSE, attrs.getSharedEnabled());
        assertEquals(Boolean.TRUE, attrs.getAllowFailure());
        assertEquals(List.of(1, 2), attrs.getAllowExitCodes());
        assertEquals(2, attrs.getRetryMax());
        assertEquals(List.of(3), attrs.getRetryExitCodes());
    }

    @Test
    void create_encryptsSensitiveVarsAndStoresRowKey() throws CryptoException {
        when(cipher.encryptUtf8("t", "job-plan"))
                .thenReturn(new CipherPayload(KEY_REF, TOKEN_BLOB));
        when(cipher.encryptUtf8("pem", "job-plan"))
                .thenReturn(new CipherPayload(KEY_REF, CERT_BLOB));
        when(cipher.encryptUtf8("", "job-plan"))
                .thenReturn(new CipherPayload(KEY_REF, EMPTY_BLOB));

        var vars = jobVars(true, null);
        vars.direct(VarDefinedPhase.PERSISTED_PIPELINE, "TOKEN", "t", VarMeta.MASKED);
        vars.direct(VarDefinedPhase.PERSISTED_PIPELINE, "CERT", "pem", VarMeta.FILE);
        vars.direct(VarDefinedPhase.PERSISTED_PIPELINE, "BLANK", "", VarMeta.MASKED);
        vars.direct(VarDefinedPhase.PERSISTED_PIPELINE, "OPEN", "o");

        var po = repo.create(pipeline(), List.of(jobPlan(vars))).getFirst();

        assertThat(po.getVars()).contains(
                JobVar.encrypted("TOKEN", KEY_REF, TOKEN_BLOB, VarMeta.MASKED),
                JobVar.encrypted("CERT", KEY_REF, CERT_BLOB, VarMeta.FILE),
                JobVar.encrypted("BLANK", KEY_REF, EMPTY_BLOB, VarMeta.MASKED),
                JobVar.plain("OPEN", "o", VarMeta.NONE)
        );
        assertThat(po.getVars()).filteredOn(v -> v instanceof JobVar.Encrypted)
                .allSatisfy(v -> {
                    if (v instanceof JobVar.Encrypted encrypted) {
                        assertEquals(KEY_REF, encrypted.keyRef());
                    }
                });
    }

    @Test
    void create_keepsPlainVarsAndNoRowKeyWhenNothingSensitive() {
        var po = repo.create(pipeline(), List.of(jobPlan(jobVars(true, null)))).getFirst();

        assertThat(po.getVars()).isNotEmpty().allMatch(v -> v instanceof JobVar.Plain);
        assertThat(po.getVars()).noneMatch(v -> v instanceof JobVar.Encrypted);
    }

    @Test
    void encryptedVarDecryptsWithTheRowKey() throws CryptoException {
        var realCipher = new StaticStoredValueCipher(new CipherProps(Map.of(
                "job-plan", new CipherProps.CipherKey("v1", List.of(new CipherProps.KeyEntry("v1", SecretString.of(DEV_KEY), "AES_256_GCM")))
        )));
        var realRepo = new JobPlanRepo(dao, realCipher);

        var vars = jobVars(true, null);
        vars.direct(VarDefinedPhase.PERSISTED_PIPELINE, "TOKEN", "s3cr3t", VarMeta.MASKED);
        var po = realRepo.create(pipeline(), List.of(jobPlan(vars))).getFirst();

        var encrypted = po.getVars().stream()
                .filter(v -> "TOKEN".equals(v.key()))
                .findFirst()
                .orElseThrow();
        JobVar.Encrypted token = encrypted instanceof JobVar.Encrypted e ? e : fail("TOKEN should be encrypted");
        assertEquals(KEY_REF, token.keyRef());
        assertEquals("s3cr3t", realCipher.decryptUtf8(token, token.encrypted()));
    }

    @Test
    void create_failsWhenEncryptionFails() throws CryptoException {
        when(cipher.encryptUtf8("t", "job-plan")).thenThrow(new CryptoException("boom"));

        var vars = jobVars(true, null);
        vars.direct(VarDefinedPhase.PERSISTED_PIPELINE, "TOKEN", "t", VarMeta.MASKED);
        var plans = List.of(jobPlan(vars));

        assertThatThrownBy(() -> repo.create(pipeline(), plans))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to encrypt job variable");
    }

    @Test
    void create_defaultsSharedRunnersEnabledWhenVarAbsent() {
        var created = repo.create(pipeline(), List.of(jobPlan(jobVars(false, null))));

        JobAttrs attrs = created.getFirst().getAttrs();
        assertEquals(Boolean.FALSE, attrs.getRefProtected());
        assertEquals(Boolean.TRUE, attrs.getSharedEnabled());
    }

    @Test
    void create_toleratesPipelineWithoutRelations() {
        var pipeline = pipeline();
        pipeline.setRelations(null);

        var created = repo.create(pipeline, List.of(jobPlan(jobVars(false, null))));

        assertNull(created.getFirst().getRelations());
    }

    @Test
    void requireOptionsByJobId_reportsMissingJob() {
        when(dao.findOptionsByJobId(31L)).thenReturn(null);

        var ex = assertThrows(RuntimeException.class, () -> repo.requireOptionsByJobId(31L));

        assertThat(ex).hasMessageContaining("Job not found");
    }

    @Test
    void listLookupsDelegate() {
        var rows = List.of(new JobPlanPO());
        when(dao.listByIds(List.of(1L))).thenReturn(rows);
        when(dao.listByPipelinePlanId(PLAN_ID)).thenReturn(rows);

        assertEquals(rows, repo.listByIds(List.of(1L)));
        assertEquals(rows, repo.listByPipelinePlanId(PLAN_ID));
        verify(dao, never()).insert(anyList());
    }
}
