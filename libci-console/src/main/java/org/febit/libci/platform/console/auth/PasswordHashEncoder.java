/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

@Component
public class PasswordHashEncoder {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public String encode(SecretString plain) {
        return encoder.encode(plain.reveal());
    }

    public boolean matches(SecretString plain, @Nullable String hash) {
        return encoder.matches(plain.reveal(), hash);
    }
}
