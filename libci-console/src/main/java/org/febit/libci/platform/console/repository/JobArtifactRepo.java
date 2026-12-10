/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.console.repository.dao.JobArtifactDao;
import org.febit.libci.platform.jmodel.po.JobArtifactPO;

import java.util.List;
import java.util.UUID;

@Repository
@lombok.RequiredArgsConstructor
public class JobArtifactRepo {

    private final JobArtifactDao dao;

    public JobArtifactPO require(UUID id) {
        var po = dao.findById(id);
        Errors.NOT_FOUND.whenNull(po, "Job-artifact not found: {0}", id);
        assert po != null;
        return po;
    }

    public List<JobArtifactPO> listByJobIdAndAttempt(Long jobId, int attempt) {
        return dao.listByJobIdAndAttempt(jobId, attempt);
    }
}
