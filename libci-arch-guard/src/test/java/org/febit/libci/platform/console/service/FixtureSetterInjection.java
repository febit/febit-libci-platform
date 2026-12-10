/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.springframework.beans.factory.annotation.Autowired;

public class FixtureSetterInjection {

    private FixtureService service;

    @Autowired
    public void setService(FixtureService service) {
        this.service = service;
    }
}
