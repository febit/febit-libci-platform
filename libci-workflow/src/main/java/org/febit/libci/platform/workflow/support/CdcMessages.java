/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.support;

import org.springframework.amqp.core.Message;

import org.febit.libci.platform.workflow.contract.cdc.CdcConvert;
import org.febit.libci.platform.workflow.contract.cdc.event.CdcEvent;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

@Slf4j
@UtilityClass
public class CdcMessages {

    /**
     * {@code null} means undecodable: retry never helps, the caller must ack and drop.
     */
    @Nullable
    public static CdcEvent decode(Message message) {
        var event = CdcConvert.toEvent(message.getBody());
        if (event == null) {
            log.warn(
                    "[CDC] Undecodable message dropped routingKey={} bodyLength={}",
                    message.getMessageProperties().getReceivedRoutingKey(), message.getBody().length
            );
        }
        return event;
    }
}
