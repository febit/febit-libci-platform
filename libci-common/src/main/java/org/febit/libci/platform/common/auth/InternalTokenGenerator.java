/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.auth;

import org.febit.libci.platform.common.domain.auth.InternalToken;

public interface InternalTokenGenerator {

    InternalToken forInternal();
}
