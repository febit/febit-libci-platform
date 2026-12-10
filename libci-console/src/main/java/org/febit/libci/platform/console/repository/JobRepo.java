/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.job.JobAdminFilter;
import org.febit.libci.platform.console.model.job.JobFilter;
import org.febit.libci.platform.console.repository.dao.JobDao;
import org.febit.libci.platform.jmodel.po.JobPO;

import org.jspecify.annotations.Nullable;

import java.util.List;

@Repository
@lombok.RequiredArgsConstructor
public class JobRepo {

    private final JobDao dao;

    @Nullable
    public Long findProjectIdById(Long id) {
        return dao.findProjectIdById(id);
    }

    public JobPO require(Long id) {
        var po = dao.findById(id);
        Errors.NOT_FOUND.whenNull(po, "Job not found: {0}", id);
        assert po != null;
        return po;
    }

    public Page<JobPO> search(Pagination page, JobFilter form) {
        return dao.page(page, form);
    }

    public KeysetPage<JobPO, Long> search(int size, JobAdminFilter form) {
        return KeysetPage.of(dao.keyset(size, form), size, JobPO::getId);
    }

    public List<JobPO> list(JobFilter form) {
        return dao.listBy(form);
    }

    public long countBy(JobFilter form) {
        return dao.countBy(form);
    }
}
