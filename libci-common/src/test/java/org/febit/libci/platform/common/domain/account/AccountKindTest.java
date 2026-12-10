/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.account;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.auth.SubjectKind;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

class AccountKindTest {

    @TableTest("""
            Scenario    | value | expectKind | expectSubjectKind
            user name  | USER | USER      | USER
            user lower | user | USER      | USER
            bot name    | BOT   | BOT        | BOT
            bot lower   | bot   | BOT        | BOT
            """)
    void resolvesByNameOrLowerCase(String value, AccountKind expectKind, SubjectKind expectSubjectKind) {
        var kind = AccountKind.of(value);

        assertThat(kind).as("of(%s)", value).isEqualTo(expectKind);
        assertThat(kind.subjectKind()).as("subjectKind of %s", kind).isEqualTo(expectSubjectKind);
    }

    @Test
    void rejectsUnknownValue() {
        assertThatThrownBy(() -> AccountKind.of("ghost"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ghost");
    }

    @Test
    void reportsValueAsEnumName() {
        assertEquals("USER", AccountKind.USER.getValue());
        assertEquals("BOT", AccountKind.BOT.getValue());
    }
}
