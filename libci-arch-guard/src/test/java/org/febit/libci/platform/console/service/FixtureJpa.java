/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import jakarta.persistence.EntityManager;

public class FixtureJpa {

    private final EntityManager entityManager;

    public FixtureJpa(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public void load() {
        entityManager.find(Object.class, 1L);
    }
}
