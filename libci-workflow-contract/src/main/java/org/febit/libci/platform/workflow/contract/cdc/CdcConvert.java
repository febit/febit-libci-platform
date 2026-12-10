/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.cdc;

import org.febit.libci.platform.common.domain.cdc.CdcChange;
import org.febit.libci.platform.workflow.contract.CdcConst;
import org.febit.libci.platform.workflow.contract.cdc.event.CdcEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.JobHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.PipelineStateChangedEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.RunnerHeartbeatLostEvent;
import org.febit.libci.platform.workflow.contract.cdc.event.StageStateChangedEvent;
import org.febit.libci.platform.workflow.contract.store.Keys;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

/**
 * {@code null} means undecodable: retry never helps, the caller must ack and drop.
 */
@Slf4j
@UtilityClass
public class CdcConvert {

    @Nullable
    public static CdcEvent toEvent(byte @Nullable[] bytes) {
        CdcChange change;
        try {
            change = CdcChange.parse(bytes);
        } catch (Exception e) {
            log.warn("[CDC] Undecodable message body, length={}", bytes == null ? 0 : bytes.length, e);
            return null;
        }
        return toEvent(change);
    }

    @Nullable
    public static CdcEvent toEvent(@Nullable CdcChange change) {
        if (change == null) {
            return null;
        }
        return switch (change.rule()) {
            case CdcConst.Rules.JOBS -> ofJob(change);
            case CdcConst.Rules.STAGES -> ofStage(change);
            case CdcConst.Rules.PIPELINES -> ofPipeline(change);
            case CdcConst.Rules.RUNNERS -> ofRunner(change);
            case null -> {
                log.debug("[CDC] Ignore envelope without rule key={}", change.fullKey());
                yield null;
            }
            default -> {
                log.debug(
                        "[CDC] Ignore envelope with unknown rule rule={} kind={} key={} revision={}",
                        change.rule(), change.kind(), change.fullKey(), change.revision()
                );
                yield null;
            }
        };
    }

    @Nullable
    public static PipelineStateChangedEvent ofPipeline(CdcChange change) {
        return CdcCodecs.PIPELINE.decode(change);
    }

    @Nullable
    public static StageStateChangedEvent ofStage(CdcChange change) {
        return CdcCodecs.STAGE.decode(change);
    }

    @Nullable
    public static CdcEvent ofJob(CdcChange change) {
        var event = CdcCodecs.JOB.decode(change);
        if (event != null) {
            return event;
        }
        if (!change.isDelete()) {
            return null;
        }
        var job = Keys.Schemas.JOB_HEARTBEAT.parse(change.key());
        return job != null ? JobHeartbeatLostEvent.of(job) : null;
    }

    @Nullable
    public static CdcEvent ofRunner(CdcChange change) {
        if (!change.isDelete()) {
            return null;
        }
        var runner = Keys.Schemas.RUNNER_HEARTBEAT.parse(change.key());
        if (runner != null) {
            return RunnerHeartbeatLostEvent.of(runner);
        }
        return null;
    }
}
