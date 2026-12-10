/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.access;

import org.febit.lang.IEnumNameValued;

import org.febit.libci.platform.common.domain.auth.ResourceType;

public interface Access extends IEnumNameValued {

    ResourceType resource();
}
