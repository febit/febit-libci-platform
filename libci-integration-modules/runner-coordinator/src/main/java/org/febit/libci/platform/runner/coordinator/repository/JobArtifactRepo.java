/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.domain.artifact.DotenvReport;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.util.Millis;
import org.febit.libci.platform.common.util.Uuid7;
import org.febit.libci.platform.jmodel.po.JobArtifactPO;
import org.febit.libci.platform.runner.coordinator.model.artifact.ArtifactMetadata;
import org.febit.libci.platform.runner.coordinator.repository.dao.JobArtifactDao;
import org.febit.libci.platform.runner.coordinator.repository.dao.JobAttemptDao;

import lombok.extern.slf4j.Slf4j;

import java.util.List;

@Slf4j
@Repository
@lombok.RequiredArgsConstructor
public class JobArtifactRepo {

    private final JobArtifactDao dao;
    private final JobAttemptDao attemptDao;

    public JobArtifactPO require(JobAttemptStub attempt) {
        var po = dao.find(attempt);
        Errors.NOT_FOUND.whenNull(po, "Job-artifact not found by: {0}", attempt);
        assert po != null;
        return po;
    }

    @Transactional(rollbackFor = Exception.class)
    public JobArtifactPO create(
            JobAttemptStub attempt,
            ArtifactMetadata metadata,
            String storePath,
            List<DotenvReport> dotenvReports
    ) {
        var attemptPO = attemptDao.find(attempt);
        Errors.NOT_FOUND.whenNull(attemptPO, "Job-attempt not found by: {0}", attempt);
        assert attemptPO != null;

        var po = new JobArtifactPO();

        var now = Millis.now();
        po.setId(Uuid7.next(now));
        po.setCreatedAt(now);

        po.setJobAttemptId(attemptPO.getId());
        po.setJobAttempt(attemptPO.getAttempt());
        po.setPipelineId(attemptPO.getPipelineId());
        po.setJobId(attemptPO.getJobId());
        po.setSize(metadata.size());
        po.setFileName(metadata.filename());
        po.setFormat(metadata.format());
        po.setType(metadata.type());
        po.setExpireIn(metadata.expireIn());
        po.setChecksum(metadata.checksum());
        po.setStorePath(storePath);
        po.setDotenvReports(dotenvReports);
        dao.insert(po);
        log.info("[Repo] Job artifact record created: id={}, {}", po.getId(), attempt);
        return po;
    }

}
