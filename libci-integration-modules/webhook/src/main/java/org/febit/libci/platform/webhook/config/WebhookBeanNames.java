/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.config;

import lombok.experimental.UtilityClass;

@UtilityClass
public class WebhookBeanNames {

    public static final String TRIGGER_EXCHANGE_BEAN_NAME = "webhookTriggerExchange";
    public static final String PIPELINE_TRIGGER_QUEUE_BEAN_NAME = "pipelineTriggerQueue";
    public static final String TRIGGER_DLX_EXCHANGE_BEAN_NAME = "webhookTriggerDlxExchange";
    public static final String PIPELINE_TRIGGER_DLQ_BEAN_NAME = "pipelineTriggerDlq";
    public static final String TRIGGER_PARKING_EXCHANGE_BEAN_NAME = "webhookTriggerParkingExchange";
    public static final String TRIGGER_PARKING_QUEUE_BEAN_NAME = "webhookTriggerParkingQueue";
    public static final String RETRY_DELAY_QUEUE_BEAN_NAME = "webhookRetryDelayQueue";
    public static final String LISTENER_CONTAINER_FACTORY_BEAN_NAME = "webhookListenerContainerFactory";
    public static final String TRIGGER_RABBIT_TEMPLATE_BEAN_NAME = "webhookTriggerRabbitTemplate";
}
