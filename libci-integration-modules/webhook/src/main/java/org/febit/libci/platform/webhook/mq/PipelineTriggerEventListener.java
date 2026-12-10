/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.mq;

import org.febit.lang.jackson.JacksonUtils;
import org.febit.lang.protocol.IResponse;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.operation.Actors;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.web.ActorKeys;
import org.febit.libci.platform.webhook.config.WebhookBeanNames;
import org.febit.libci.platform.webhook.repository.dao.GitRepoDao;
import org.febit.libci.platform.workflow.client.WfPipelineApi;
import org.febit.libci.platform.workflow.contract.model.PipelineTriggerParams;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class PipelineTriggerEventListener {

    private final WfPipelineApi pipelineApi;
    private final GitRepoDao gitRepoDao;

    private static @Nullable PipelineTriggerParams parse(Message message) {
        try {
            return JacksonUtils.parse(
                    new String(message.getBody(), StandardCharsets.UTF_8), PipelineTriggerParams.class
            );
        } catch (Exception e) {
            log.error(
                    "[Webhook] Discard unparseable message id={}",
                    message.getMessageProperties().getMessageId(), e
            );
            return null; // ack & discard: unrecoverable, avoid poison message
        }
    }

    // Ack is final while redelivery is bounded: only failures bound to this message may be discarded.
    private static boolean isPermanentRejection(int status) {
        return switch (status) {
            case 400, 401, 403, 404, 413, 422 -> true;
            default -> false;
        };
    }

    @RabbitListener(
            queues = "#{@" + WebhookBeanNames.PIPELINE_TRIGGER_QUEUE_BEAN_NAME + ".getName()}",
            containerFactory = WebhookBeanNames.LISTENER_CONTAINER_FACTORY_BEAN_NAME
    )
    public void on(Message message) {
        var form = parse(message);
        if (form == null) {
            return;
        }
        var repoId = form.gitRepoId();
        if (repoId != null) {
            var repo = gitRepoDao.findById(repoId);
            if (repo == null || Boolean.TRUE.equals(repo.getArchived())) {
                log.info(
                        "[Webhook] Discard trigger for unavailable repo eventId={} repo={}",
                        form.traceId(), repoId
                );
                return;
            }
        }
        var actor = Actors.decode(message.getMessageProperties().getHeader(ActorKeys.HEADER_NAME));
        if (actor == null) {
            log.debug("[Webhook] trigger without actor eventId={}", form.traceId());
            trigger(form);
            return;
        }
        Actors.scope(actor, () -> trigger(form));
    }

    private void trigger(PipelineTriggerParams form) {
        IResponse<PipelineStub> response;
        try {
            response = pipelineApi.trigger(form);
        } catch (RuntimeException e) {
            log.warn(
                    "[Webhook] Trigger call failed eventId={} repo={} action={}",
                    form.traceId(), form.gitRepoId(), form.kind(), e
            );
            throw e;
        }
        if (!response.isFailed()) {
            return;
        }
        var code = response.getCode();
        var status = response.getStatus();
        if (isPermanentRejection(status)) {
            logTriggerFailure(response, form, "rejected, discard");
            return;
        }
        logTriggerFailure(response, form, "failed, requeue");
        throw new IllegalStateException(
                "webhook trigger failed: eventId=" + form.traceId()
                        + " repo=" + form.gitRepoId()
                        + " code=" + code + " status=" + status
        );
    }

    private static void logTriggerFailure(IResponse<?> response, PipelineTriggerParams form, String disposition) {
        log.warn(
                "[Webhook] Trigger {} eventId={} repo={} action={} status={} code={} message={}",
                disposition, form.traceId(), form.gitRepoId(), form.kind(),
                response.getStatus(), response.getCode(), response.getMessage()
        );
    }
}
