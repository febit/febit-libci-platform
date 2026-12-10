/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.workflow.client.WfHoldoutApi;
import org.febit.libci.platform.workflow.contract.model.PipelinePage;
import org.febit.libci.platform.workflow.contract.model.PipelineStateVO;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.febit.libci.platform.test.mock.GenericMocks.mockResponse;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HoldoutPipelineServiceTest {

    @Mock
    private WfHoldoutApi holdoutApi;
    @Mock
    private Audits audits;

    @InjectMocks
    private HoldoutPipelineService service;

    private static PipelineStateVO state(long pipelineId) {
        return PipelineStateVO.builder()
                .pipelineId(pipelineId)
                .status(PipelineStatus.RUNNING)
                .stageCount(2)
                .stageIid(1)
                .initiatedAt(Instant.parse("2026-01-01T00:00:00Z"))
                .revision(3L)
                .build();
    }

    private static IResponse<PipelinePage> response(PipelinePage page) {
        var response = mockResponse(PipelinePage.class);
        when(response.isFailed()).thenReturn(false);
        when(response.getData()).thenReturn(page);
        return response;
    }

    @Test
    void pageThrowsWhenTheRemoteCallFailed() {
        var failed = mockResponse(PipelinePage.class);
        when(failed.isFailed()).thenReturn(true);
        when(failed.getMessage()).thenReturn("boom");
        when(holdoutApi.page(null, 20)).thenReturn(failed);

        assertThatThrownBy(() -> service.page(null, 20)).isInstanceOf(BusinessException.class);
    }

    @Test
    void pageThrowsWhenTheEnvelopeCarriesNoData() {
        var empty = mockResponse(PipelinePage.class);
        when(empty.isFailed()).thenReturn(false);
        when(empty.getData()).thenReturn(null);
        when(holdoutApi.page("cursor", 20)).thenReturn(empty);

        assertThatThrownBy(() -> service.page("cursor", 20)).isInstanceOf(BusinessException.class);
    }

    @Test
    void pageReturnsTheRawRowsAndKeepsTheNextCursor() {
        var row = state(1L);
        var envelope = response(new PipelinePage(List.of(row), "next"));
        when(holdoutApi.page(null, 20)).thenReturn(envelope);

        var page = service.page(null, 20);

        assertThat(page.rows()).containsExactly(row);
        assertThat(page.nextAfter()).isEqualTo("next");
    }

    @Test
    void countFallsBackToZeroWhenTheEnvelopeCarriesNoData() {
        var empty = mockResponse(Long.class);
        when(empty.getData()).thenReturn(null);
        when(holdoutApi.count()).thenReturn(empty);

        assertThat(service.count()).isZero();
    }

    @Test
    void countReturnsTheRemoteTotal() {
        var ok = mockResponse(Long.class);
        when(ok.getData()).thenReturn(7L);
        when(holdoutApi.count()).thenReturn(ok);

        assertThat(service.count()).isEqualTo(7L);
    }
}
