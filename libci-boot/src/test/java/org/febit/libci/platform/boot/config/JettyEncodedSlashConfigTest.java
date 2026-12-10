/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.eclipse.jetty.http.UriCompliance;
import org.eclipse.jetty.server.ConnectionFactory;
import org.eclipse.jetty.server.Connector;
import org.eclipse.jetty.server.HttpConfiguration;
import org.eclipse.jetty.server.HttpConnectionFactory;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JettyEncodedSlashConfigTest {

    @Test
    void overridesUriComplianceToJetty11OnHttpConnectionFactory() {
        var httpConfig = mock(HttpConfiguration.class);
        var httpFactory = mock(HttpConnectionFactory.class);
        when(httpFactory.getHttpConfiguration()).thenReturn(httpConfig);

        var connector = mock(ServerConnector.class);
        when(connector.getConnectionFactories()).thenReturn(List.of(httpFactory));

        var server = mock(Server.class);
        when(server.getConnectors()).thenReturn(new Connector[]{connector});

        new JettyEncodedSlashConfig().jettyServerCustomizer().customize(server);

        verify(httpFactory).getHttpConfiguration();
        verify(httpConfig).setUriCompliance(UriCompliance.JETTY_11);
    }

    @Test
    void ignoresNonHttpConnectionFactories() {
        var otherFactory = mock(ConnectionFactory.class);
        var connector = mock(ServerConnector.class);
        when(connector.getConnectionFactories()).thenReturn(List.of(otherFactory));

        var server = mock(Server.class);
        when(server.getConnectors()).thenReturn(new Connector[]{connector});

        new JettyEncodedSlashConfig().jettyServerCustomizer().customize(server);
        assertThat(otherFactory).isNotInstanceOf(HttpConnectionFactory.class);
    }
}
