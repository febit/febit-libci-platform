/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.audit.data;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.audit.SysAuditType;

import static org.assertj.core.api.Assertions.assertThat;

class LoginFailedDataTest {

    @Test
    void typeIsAuthLoginFailed() {
        var data = LoginFailedData.builder()
                .username("alice")
                .reason(LoginFailedData.Reason.BAD_PASSWORD)
                .build();
        assertThat(data.type()).isEqualTo(SysAuditType.AUTH_LOGIN_FAILED);
    }

    @Test
    void builderCarriesUsernameAndReason() {
        var data = LoginFailedData.builder()
                .username("bob")
                .reason(LoginFailedData.Reason.NOT_FOUND)
                .build();
        assertThat(data.username()).isEqualTo("bob");
        assertThat(data.reason()).isEqualTo(LoginFailedData.Reason.NOT_FOUND);
    }
}
