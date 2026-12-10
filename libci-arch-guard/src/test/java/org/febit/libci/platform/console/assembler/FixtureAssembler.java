/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.libci.platform.console.repository.FixtureRepo;

public class FixtureAssembler {

    private final FixtureRepo repo;

    public FixtureAssembler(FixtureRepo repo) {
        this.repo = repo;
    }
}
