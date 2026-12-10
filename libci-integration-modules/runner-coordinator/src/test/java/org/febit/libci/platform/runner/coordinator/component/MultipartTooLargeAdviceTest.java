/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.component;

import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import org.febit.libci.platform.runner.coordinator.util.RunnerErrors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultipartTooLargeAdviceTest {

    @Test
    void answersPayloadTooLargeInsteadOfAServerFault() {
        var response = new MultipartTooLargeAdvice()
                .onMultipartTooLarge(new MaxUploadSizeExceededException(1024));

        assertTrue(response.isFailed());
        assertEquals(413, response.getStatus());
        assertEquals(RunnerErrors.RUNNER_UPLOAD_TOO_LARGE.name(), response.getCode());
    }

    /**
     * A plain {@code @ControllerAdvice} treats the returned envelope as a view name and never reaches the message
     * converter, so the runner would see a server fault instead of the 413 above.
     */
    @Test
    void writesThroughTheMessageConverter() {
        assertNotNull(MultipartTooLargeAdvice.class.getAnnotation(RestControllerAdvice.class));
    }
}
