/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.rabbit;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;

class RabbitNamingTest {

    @TableTest("""
            Scenario | base  | expectedBase | expectedExchange | expectedQueue | expectedRoutingKey
            order    | order | order        | order.ex         | order.q       | order
            pipeline | pl    | pl           | pl.ex            | pl.q          | pl
            """)
    void ofBase(String base, String expectedBase, String expectedExchange, String expectedQueue, String expectedRoutingKey) {
        var n = RabbitNaming.ofBase(base);
        assertThat(n.base()).as("base=%s", base).isEqualTo(expectedBase);
        assertThat(n.exchange()).as("base=%s", base).isEqualTo(expectedExchange);
        assertThat(n.queue()).as("base=%s", base).isEqualTo(expectedQueue);
        assertThat(n.routingKey()).as("base=%s", base).isEqualTo(expectedRoutingKey);
    }

    @TableTest("""
            Scenario  | initialBase | biz         | expectedBase      | expectedExchange     | expectedQueue
            dlx       | order       | dlx         | order.dlx         | order.dlx.ex         | order.dlx.q
            delayed   | order       | dlx-delayed | order.dlx-delayed | order.dlx-delayed.ex | order.dlx-delayed.q
            biz retry | order       | retry       | order.retry       | order.retry.ex       | order.retry.q
            """)
    void with(String initialBase, String biz, String expectedBase, String expectedExchange, String expectedQueue) {
        var n = RabbitNaming.ofBase(initialBase).with(biz);
        assertThat(n.base()).as("initialBase=%s biz=%s", initialBase, biz).isEqualTo(expectedBase);
        assertThat(n.exchange()).as("initialBase=%s biz=%s", initialBase, biz).isEqualTo(expectedExchange);
        assertThat(n.queue()).as("initialBase=%s biz=%s", initialBase, biz).isEqualTo(expectedQueue);
    }

    @Test
    void exposesConstants() {
        assertThat(RabbitNaming.DLX).as("DLX").isEqualTo(".dlx");
        assertThat(RabbitNaming.DELAYED).as("DELAYED").isEqualTo(".dlx-delayed");
        assertThat(RabbitNaming.EX).as("EX").isEqualTo(".ex");
        assertThat(RabbitNaming.Q).as("Q").isEqualTo(".q");
    }
}
