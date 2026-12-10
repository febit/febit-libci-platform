/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.util;

import org.febit.boot.util.IErrors;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum IssuedCredentialErrors implements IErrors {

    ISSUED_CREDENTIAL_ROTATION_CONFLICT(409, Logger.INFO),
    ;

    private final int status;
    private final Logger logger;
}
