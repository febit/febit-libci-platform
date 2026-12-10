/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model;

/**
 * Which stage produced a outcome: every rejection and drop carries it, so one log line tells where a delivery stopped.
 */
public enum GitEventStage {
    ADMIT, PARSE, BIND, TRANSLATE, FINISH
}
