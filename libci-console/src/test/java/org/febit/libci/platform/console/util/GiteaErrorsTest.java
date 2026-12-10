/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.util;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class GiteaErrorsTest {

    @TableTest("""
            Scenario          | upstreamStatus | expectError
            unauthorized      | 401            | GITEA_TOKEN_INVALID
            forbidden         | 403            | GITEA_FORBIDDEN
            not found         | 404            | GITEA_NOT_FOUND
            conflict          | 409            | GITEA_DELEGATE_FAILED
            server error      | 500            | GITEA_DELEGATE_FAILED
            """)
    void ofDelegate(int upstreamStatus, GiteaErrors expectError) {
        assertThat(GiteaErrors.ofDelegate(upstreamStatus))
                .as("upstreamStatus=%d", upstreamStatus)
                .isEqualTo(expectError);
    }

    @Test
    void delegateErrorsUseBusinessStatuses() {
        assertEquals(500, GiteaErrors.GITEA_REQUEST_FAILED.getStatus());
        assertEquals(400, GiteaErrors.GITEA_TOKEN_INVALID.getStatus());
        assertEquals(400, GiteaErrors.GITEA_DELEGATE_FAILED.getStatus());
    }

    @Test
    void failedFrom_ignoresSuccessfulResponse() {
        assertDoesNotThrow(() -> GiteaErrors.GITEA_REQUEST_FAILED.failedFrom(IResponse.ok(), "list repos"));
    }

    @Test
    void failedFrom_reportsActionAndUpstreamStatus() {
        var ex = assertThrows(RuntimeException.class, () -> GiteaErrors.GITEA_TOKEN_INVALID.failedFrom(
                IResponse.failed(401, "GITEA_401", "denied"),
                "list repos"
        ));

        assertThat(ex).hasMessageContaining("list repos")
                .hasMessageContaining("401");
    }
}
