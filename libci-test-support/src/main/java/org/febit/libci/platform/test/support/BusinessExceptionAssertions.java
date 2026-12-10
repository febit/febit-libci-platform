/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.test.support;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.function.Executable;

import lombok.experimental.UtilityClass;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@UtilityClass
public class BusinessExceptionAssertions {

    public static BusinessException assertBusinessFailure(String expectedCode, Executable executable) {
        var ex = assertThrows(BusinessException.class, executable);
        assertEquals(expectedCode, ex.getCode());
        return ex;
    }
}
