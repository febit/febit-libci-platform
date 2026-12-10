/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.iam;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.febit.libci.platform.console.model.SearchFormFilterFixture.NOT_REVOKED;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertConditionsForFields;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertNotRevokedByDefault;
import static org.febit.libci.platform.console.model.SearchFormFilterFixture.assertSortWhitelist;

class IssuedCredentialFilterTest {

    @Test
    void q() {
        assertConditionsForFields(IssuedCredentialFilter.class, List.of("q"),
                "lower(\"name\") like ('%' || replace(replace(replace(lower(?), " +
                "'!', '!!'), '%', '!%'), '_', '!_') || '%') escape '!'",
                NOT_REVOKED);
    }

    @Test
    void subjectType() {
        assertConditionsForFields(IssuedCredentialFilter.class, List.of("subjectType"),
                NOT_REVOKED,
                "\"subject_type\" = ?");
    }

    @Test
    void subjectId() {
        assertConditionsForFields(IssuedCredentialFilter.class, List.of("subjectId"),
                NOT_REVOKED,
                "\"subject_id\" = ?");
    }

    @Test
    void rotationGroup() {
        assertConditionsForFields(IssuedCredentialFilter.class, List.of("rotationGroup"),
                NOT_REVOKED,
                "\"rotation_group\" = ?");
    }

    @Test
    void scopeType() {
        assertConditionsForFields(IssuedCredentialFilter.class, List.of("scopeType"),
                NOT_REVOKED,
                "\"scope_type\" = ?");
    }

    @Test
    void scopeId() {
        assertConditionsForFields(IssuedCredentialFilter.class, List.of("scopeId"),
                NOT_REVOKED,
                "\"scope_id\" = ?");
    }

    @Test
    void signingKeyId() {
        assertConditionsForFields(IssuedCredentialFilter.class, List.of("signingKeyId"),
                NOT_REVOKED,
                "\"signing_key_id\" = ?");
    }

    @Test
    void emptyValuesKeepDefaults() {
        assertNotRevokedByDefault(IssuedCredentialFilter.class);
    }

    @Test
    void sortWhitelist() {
        assertSortWhitelist(IssuedCredentialFilter.class);
    }
}
