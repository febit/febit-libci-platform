/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.springframework.transaction.annotation.Transactional;

public class FixtureTx {

    @Transactional(rollbackFor = RuntimeException.class)
    public void run() {
    }
}
