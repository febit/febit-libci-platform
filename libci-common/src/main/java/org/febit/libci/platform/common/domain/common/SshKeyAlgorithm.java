/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.common;

import org.febit.lang.IEnumNameValued;

public enum SshKeyAlgorithm implements IEnumNameValued {
    RSA,
    ECDSA,
    ED25519,
    ED448,
    ;
}
