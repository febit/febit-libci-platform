/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.engine.model.plan.JobPlan;
import org.febit.libci.engine.var.VarsHeap;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.common.domain.job.JobAttrs;
import org.febit.libci.platform.common.domain.job.JobVar;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.workflow.repository.dao.JobPlanDao;

import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_REF_PROTECTED;
import static org.febit.libci.engine.predefined.Predefined.RUNNERS_SHARED_ENABLED;

@Slf4j
@Repository
@lombok.RequiredArgsConstructor
public class JobPlanRepo {

    // Cipher key id for job variable encryption; must match a key configured under app.cipher.keys.
    private static final String CIPHER_KEY_ID = "job-plan";

    private final JobPlanDao dao;
    private final StoredValueCipher cipher;

    public List<JobPlanPO> listByIds(List<Long> ids) {
        return dao.listByIds(ids);
    }

    public JobAttrs requireOptionsByJobId(long jobId) {
        var options = dao.findOptionsByJobId(jobId);
        Errors.NOT_FOUND.whenNull(options, "Job not found: {0}", jobId);
        assert options != null;
        return options;
    }

    public List<JobPlanPO> listByPipelinePlanId(Long planId) {
        return dao.listByPipelinePlanId(planId);
    }

    @Transactional(rollbackFor = Exception.class)
    public List<JobPlanPO> create(PipelinePlanPO planPO, List<JobPlan> plans) {
        var pos = new ArrayList<JobPlanPO>(plans.size());
        for (var plan : plans) {
            pos.add(construct(planPO, plan));
        }
        dao.insert(pos);
        return pos;
    }

    private JobPlanPO construct(PipelinePlanPO planPO, JobPlan plan) {
        var stage = planPO.getStages().get(plan.stageIid() - 1);
        var iid = plan.iid();

        var po = new JobPlanPO();
        po.setPipelinePlanId(planPO.getId());
        po.setGitRepoId(planPO.getGitRepoId());
        po.setProjectId(planPO.getProjectId());

        po.setIid(iid);
        po.setSlug(plan.slug());
        po.setName(plan.name());
        po.setSpec(plan.spec());

        po.setStage(stage.name());
        po.setStageIid(plan.stageIid());

        po.setMatrixIid(plan.matrixIid());
        po.setMatrixTotal(plan.matrixTotal());
        po.setMatrixVars(plan.matrixVars().entrySet().stream()
                .<JobVar>map(entry -> JobVar.of(entry.getKey(), entry.getValue()))
                .toList()
        );

        po.setDependencies(plan.dependencies());

        if (planPO.getRelations() != null) {
            po.setRelations(planPO.getRelations().stream()
                    .filter(r -> r.job() == iid || r.dependsOn() == iid)
                    .toList()
            );
        }

        var vars = plan.vars();
        po.setVars(exportVars(vars));

        var attrs = new JobAttrs();
        attrs.setRefProtected(CI_COMMIT_REF_PROTECTED.requireBoolean(vars));
        attrs.setSharedEnabled(
                RUNNERS_SHARED_ENABLED.isAbsent(vars)
                        ? Boolean.TRUE
                        : RUNNERS_SHARED_ENABLED.requireBoolean(vars)
        );

        var allowFailure = plan.spec().allowFailure();
        attrs.setAllowFailure(allowFailure.value());
        attrs.setAllowExitCodes(allowFailure.exitCodes());
        var retry = plan.spec().retry();
        attrs.setRetryMax(retry.max());
        attrs.setRetryWhen(retry.when());
        attrs.setRetryExitCodes(retry.exitCodes());

        po.setAttrs(attrs);
        po.setCreatedAt(Instant.now());
        return po;
    }

    private List<JobVar> exportVars(VarsHeap<?> vars) {
        var exported = new ArrayList<JobVar>(vars.size());
        for (var entry : vars.entries()) {
            var jobVar = JobVar.of(entry);
            if (!jobVar.sensitive()) {
                exported.add(jobVar);
                continue;
            }
            var payload = encrypt(entry.expanded(), jobVar.key());
            exported.add(jobVar.withEncrypted(payload.keyRef(), payload.blob()));
        }
        return List.copyOf(exported);
    }

    private CipherPayload encrypt(String plaintext, String varName) {
        try {
            return cipher.encryptUtf8(plaintext, CIPHER_KEY_ID);
        } catch (CryptoException e) {
            log.error("[Repo] Failed to encrypt job variable name={}", varName, e);
            throw new IllegalStateException("Failed to encrypt job variable name=" + varName, e);
        }
    }

}
