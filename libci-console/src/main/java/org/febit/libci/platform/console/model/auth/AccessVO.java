/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.auth;

import org.febit.libci.platform.common.domain.access.Access;
import org.febit.libci.platform.common.domain.auth.ResourceType;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Access code split into module and value; the same value may exist in several modules")
@lombok.Getter
@lombok.Setter
public class AccessVO {

    private ResourceType module;
    private String value;

    public static AccessVO of(Access access) {
        var vo = new AccessVO();
        vo.setModule(access.resource());
        vo.setValue(access.getValue());
        return vo;
    }
}
