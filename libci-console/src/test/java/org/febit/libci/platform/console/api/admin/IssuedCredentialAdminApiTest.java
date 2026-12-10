/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class IssuedCredentialAdminApiTest {

    @Test
    void byScopeUsesTheScopeContract() throws Exception {
        var method = IssuedCredentialAdminApi.class.getDeclaredMethod(
                "byScope", IssuedCredentialScope.class, String.class);
        var mapping = method.getAnnotation(GetMapping.class);
        assertNotNull(mapping);
        assertArrayEquals(new String[]{"/by-scope"}, mapping.value());

        var parameters = method.getParameters();
        assertNotNull(parameters[0].getAnnotation(RequestParam.class));
        assertNotNull(parameters[1].getAnnotation(RequestParam.class));
        assertEquals("scopeType", parameters[0].getName());
        assertEquals("scopeId", parameters[1].getName());
        assertNotNull(method.getAnnotation(Permissions.Admin.class));
        assertNotNull(method.getAnnotation(Permissions.Maintenance.class));
    }

    @Test
    void noGetEndpointKeepsAnOwnerPath() {
        Arrays.stream(IssuedCredentialAdminApi.class.getDeclaredMethods())
                .map(method -> method.getAnnotation(GetMapping.class))
                .filter(mapping -> mapping != null)
                .flatMap(mapping -> Arrays.stream(mapping.value()))
                .forEach(path -> assertFalse(path.contains("owner"), path));
    }
}
