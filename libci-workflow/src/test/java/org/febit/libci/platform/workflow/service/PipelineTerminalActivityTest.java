/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;
import org.febit.libci.platform.common.domain.activity.data.PipelineCanceledData;
import org.febit.libci.platform.common.domain.activity.data.PipelineFailedData;
import org.febit.libci.platform.common.domain.activity.data.PipelineSucceededData;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.workflow.repository.PipelinePlanRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PipelineTerminalActivityTest {

    private static final PipelineStub STUB = PipelineStub.of(11);
    private static final long PLAN_ID = 21L;
    private static final long PIPELINE_ID = 7L;
    private static final int PIPELINE_IID = 3;
    private static final long PROJECT_ID = 5L;
    private static final Instant CREATED_AT = Instant.parse("2026-01-02T03:00:00Z");
    private static final Instant COMPLETED_AT = Instant.parse("2026-01-02T03:05:00Z");

    @Mock
    private PipelineRepo pipelineRepo;
    @Mock
    private PipelinePlanRepo pipelinePlanRepo;
    @Mock
    private Activities activities;

    @InjectMocks
    private PipelineTerminalActivity activity;

    private static PipelinePO pipeline() {
        var po = new PipelinePO();
        po.setId(PIPELINE_ID);
        po.setIid(PIPELINE_IID);
        po.setProjectId(PROJECT_ID);
        po.setPlanId(PLAN_ID);
        po.setCreatedAt(CREATED_AT);
        po.setFailureReason("boom");
        return po;
    }

    private static PipelinePlanPO plan() {
        var po = new PipelinePlanPO();
        po.setId(PLAN_ID);
        po.setName("Deploy");
        po.setRef("refs/heads/main");
        return po;
    }

    private ProjectActivityEvent captured() {
        var captor = ArgumentCaptor.forClass(ProjectActivityEvent.Builder.class);
        verify(activities).publish(captor.capture());
        return captor.getValue().build();
    }

    @Test
    void successCarriesDurationAndObjectIdentity() {
        when(pipelineRepo.find(STUB)).thenReturn(pipeline());
        when(pipelinePlanRepo.find(PLAN_ID)).thenReturn(plan());

        activity.publish(STUB, PipelineStatus.SUCCESS, COMPLETED_AT);

        var event = captured();
        assertEquals(PROJECT_ID, event.projectId());
        assertEquals(PIPELINE_ID + "", event.objectId());
        assertEquals("#" + PIPELINE_IID, event.objectLabel());
        var data = assertInstanceOf(PipelineSucceededData.class, event.data());
        assertEquals("Deploy", data.pipelineName());
        assertEquals(PIPELINE_IID, data.pipelineIid());
        assertEquals("refs/heads/main", data.branch());
        assertEquals(COMPLETED_AT.toEpochMilli() - CREATED_AT.toEpochMilli(), data.du());
    }

    @Test
    void failureCarriesReason() {
        when(pipelineRepo.find(STUB)).thenReturn(pipeline());
        when(pipelinePlanRepo.find(PLAN_ID)).thenReturn(plan());

        activity.publish(STUB, PipelineStatus.FAILED, COMPLETED_AT);

        var data = assertInstanceOf(PipelineFailedData.class, captured().data());
        assertEquals("boom", data.reason());
        assertEquals("Deploy", data.pipelineName());
    }

    @Test
    void canceledRecordsCanceledActivity() {
        when(pipelineRepo.find(STUB)).thenReturn(pipeline());
        when(pipelinePlanRepo.find(PLAN_ID)).thenReturn(plan());

        activity.publish(STUB, PipelineStatus.CANCELED, COMPLETED_AT);

        assertInstanceOf(PipelineCanceledData.class, captured().data());
    }

    @Test
    void toleratesMissingPlan() {
        when(pipelineRepo.find(STUB)).thenReturn(pipeline());
        when(pipelinePlanRepo.find(PLAN_ID)).thenReturn(null);

        activity.publish(STUB, PipelineStatus.SUCCESS, COMPLETED_AT);

        var data = assertInstanceOf(PipelineSucceededData.class, captured().data());
        assertNull(data.pipelineName());
        assertNull(data.branch());
    }

    @Test
    void skipsWhenPipelineDisappeared() {
        when(pipelineRepo.find(STUB)).thenReturn(null);

        activity.publish(STUB, PipelineStatus.SUCCESS, COMPLETED_AT);

        verify(activities, never()).publish(any());
    }

    @Test
    void publishesWithKnownPipelineWithoutReloading() {
        when(pipelinePlanRepo.find(PLAN_ID)).thenReturn(plan());

        activity.publish(pipeline(), PipelineStatus.CANCELED, COMPLETED_AT);

        assertInstanceOf(PipelineCanceledData.class, captured().data());
        verify(pipelineRepo, never()).find(any());
    }

    @Test
    void successWithoutCompletionTimeMeasuresUpToNow() {
        when(pipelineRepo.find(STUB)).thenReturn(pipeline());
        when(pipelinePlanRepo.find(PLAN_ID)).thenReturn(plan());

        activity.publish(STUB, PipelineStatus.SUCCESS, null);

        var data = assertInstanceOf(PipelineSucceededData.class, captured().data());
        assertTrue(data.du() > 0);
    }

    @Test
    void ignoresNonTerminalStatus() {
        when(pipelineRepo.find(STUB)).thenReturn(pipeline());

        activity.publish(STUB, PipelineStatus.RUNNING, null);

        verify(activities, never()).publish(any());
    }
}
