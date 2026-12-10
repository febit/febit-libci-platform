/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import org.springframework.core.env.Environment;
import org.tabletest.junit.TableTest;

import jakarta.validation.ConstraintValidatorContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HttpUrlValidatorTest {

    private final ConstraintValidatorContext context = StubValidatorContext.create();

    private static HttpUrlValidator validatorWith(String... profiles) {
        var environment = mock(Environment.class);
        when(environment.getActiveProfiles()).thenReturn(profiles);
        return new HttpUrlValidator(environment);
    }

    @TableTest("""
            Scenario                     | input                            | expectValid
            absent is valid              |                                  | true
            internal gitea is valid      | http://gitea:3000                | true
            public https is valid        | https://gitlab.example.com       | true
            loopback ip rejected         | http://127.0.0.1:8080            | false
            link-local metadata rejected | http://169.254.169.254/latest    | false
            cloud metadata name rejected | http://metadata.google.internal  | false
            non-http scheme rejected     | file:///etc/passwd               | false
            userinfo rejected            | https://user:pass@example.com    | false
            control char rejected        | http://example.com/\\nX           | false
            malformed url rejected       | not-a-url                        | false
            """)
    void isValid(String input, boolean expectValid) {
        assertThat(validatorWith().isValid(input, context)).as("input=%s", input).isEqualTo(expectValid);
    }

    @TableTest("""
            Scenario                         | profiles   | input                           | expectValid
            localhost allowed in local dev   | local-dev  | http://localhost:3000           | true
            loopback ip allowed in local dev | local-dev  | http://127.0.0.1:8080            | true
            localhost allowed in quickstart  | quickstart | http://localhost:3000           | true
            metadata host still rejected     | local-dev  | http://metadata.google.internal | false
            link-local still rejected        | local-dev  | http://169.254.169.254/latest   | false
            """)
    void isValidInDevelopment(String profiles, String input, boolean expectValid) {
        var validator = validatorWith(profiles.split(","));
        assertThat(validator.isValid(input, context)).as("input=%s", input).isEqualTo(expectValid);
    }
}
