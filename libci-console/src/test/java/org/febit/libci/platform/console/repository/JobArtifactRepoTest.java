/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.console.repository.dao.JobArtifactDao;
import org.febit.libci.platform.jmodel.po.JobArtifactPO;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobArtifactRepoTest {

    private static final UUID ARTIFACT_ID = UUID.fromString("00000000-0000-0000-0000-0000000001c1");

    @Mock
    private JobArtifactDao dao;

    @InjectMocks
    private JobArtifactRepo repo;

    private static JobArtifactPO artifact() {
        var po = new JobArtifactPO();
        po.setId(ARTIFACT_ID);
        po.setJobId(100L);
        po.setJobAttempt(2);
        po.setFileName("report.log");
        po.setSize(2048L);
        return po;
    }

    @Test
    void requireThrowsWhenTheArtifactIsMissing() {
        when(dao.findById(ARTIFACT_ID)).thenReturn(null);

        assertThatThrownBy(() -> repo.require(ARTIFACT_ID)).isInstanceOf(BusinessException.class);
    }

    @Test
    void requireReturnsTheStoredRow() {
        var po = artifact();
        when(dao.findById(ARTIFACT_ID)).thenReturn(po);

        assertThat(repo.require(ARTIFACT_ID)).isSameAs(po);
    }

    @Test
    void listByJobIdAndAttemptReturnsTheStoredRows() {
        when(dao.listByJobIdAndAttempt(100L, 2)).thenReturn(List.of(artifact()));

        assertThat(repo.listByJobIdAndAttempt(100L, 2))
                .extracting(JobArtifactPO::getId, JobArtifactPO::getJobAttempt, JobArtifactPO::getFileName)
                .containsExactly(tuple(ARTIFACT_ID, 2, "report.log"));
    }

    @Test
    void listByJobIdAndAttemptReturnsEmptyListWhenNothingMatches() {
        when(dao.listByJobIdAndAttempt(100L, 9)).thenReturn(List.of());

        assertThat(repo.listByJobIdAndAttempt(100L, 9)).isEmpty();
    }
}
