/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class SysPropsInfoProviderTest {

    @Test
    void exposesSystemPropertiesAsRestrictedCategory() {
        var categories = new SysPropsInfoProvider().categories().toList();
        assertThat(categories).hasSize(1);
        SystemInfoCategoryVO cat = categories.get(0);
        assertEquals("sysProps", cat.key());
        assertEquals("System Properties", cat.title());
        assertEquals(SystemInfoSensitivity.RESTRICTED, cat.sensitivity());
        assertThat(cat.items()).isNotEmpty();
        assertThat(cat.items()).allMatch(i -> !i.sensitive() || i.value() == null);
    }
}
