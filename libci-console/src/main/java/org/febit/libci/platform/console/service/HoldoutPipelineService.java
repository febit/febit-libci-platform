/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.IResponse;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.audit.data.HoldoutPipelineDeletedData;
import org.febit.libci.platform.console.model.audit.data.HoldoutPipelineSyncedData;
import org.febit.libci.platform.workflow.client.WfHoldoutApi;
import org.febit.libci.platform.workflow.contract.model.PipelineStateVO;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class HoldoutPipelineService {

    private final WfHoldoutApi holdoutApi;
    private final Audits audits;

    public KeysetPage<PipelineStateVO, String> page(@Nullable String after, int size) {
        var response = holdoutApi.page(after, size);
        if (response.isFailed() || response.getData() == null) {
            throw Errors.SYSTEM.exception("Failed to load holdout pipelines: {0}", response.getMessage());
        }
        var source = response.getData();
        assert source != null;
        return new KeysetPage<>(source.rows(), source.nextAfter());
    }

    public long count() {
        var response = holdoutApi.count();
        var data = response.getData();
        if (response.isFailed() || data == null) {
            log.warn("[Holdout] Failed to count holdout pipelines, reporting 0 response={}", response);
            return 0L;
        }
        return data;
    }

    public IResponse<Void> sync(long pipelineId) {
        var result = holdoutApi.sync(pipelineId);
        if (!result.isFailed()) {
            audits.publish(HoldoutPipelineSyncedData.builder()
                    .pipelineId(pipelineId)
                    .toEvent(ObjectRef.of(pipelineId, null))
            );
        }
        return result;
    }

    public void delete(long pipelineId) {
        var response = holdoutApi.delete(pipelineId);
        if (response.isFailed()) {
            throw Errors.SYSTEM.exception("Failed to delete holdout pipeline: {0}", response.getMessage());
        }
        audits.publish(HoldoutPipelineDeletedData.builder()
                .pipelineId(pipelineId)
                .toEvent(ObjectRef.of(pipelineId, null))
        );
    }
}
