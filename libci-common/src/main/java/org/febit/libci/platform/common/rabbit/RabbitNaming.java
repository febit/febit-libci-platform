/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.rabbit;

public record RabbitNaming(
        String base,
        String exchange,
        String queue,
        String routingKey
) {
    public static final String DLX = ".dlx";
    public static final String DELAYED = ".dlx-delayed";

    public static final String EX = ".ex";
    public static final String Q = ".q";

    public static RabbitNaming ofBase(String base) {
        return new RabbitNaming(
                base,
                base + EX,
                base + Q,
                base
        );
    }

    public RabbitNaming withDlx() {
        return ofBase(base + DLX);
    }

    public RabbitNaming withDelayed() {
        return ofBase(base + DELAYED);
    }

    public RabbitNaming with(String biz) {
        return ofBase(base + "." + biz);
    }
}
