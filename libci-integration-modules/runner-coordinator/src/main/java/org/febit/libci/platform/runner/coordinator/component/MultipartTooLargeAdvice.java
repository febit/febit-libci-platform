/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.component;

import org.febit.lang.protocol.IResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import org.febit.libci.platform.runner.coordinator.util.RunnerErrors;

/**
 * Answers 413 for an oversized artifact upload: the runner distinguishes "too large" from "server failure" and
 * reports the right upload state.
 */
@RestControllerAdvice
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class MultipartTooLargeAdvice {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public IResponse<Void> onMultipartTooLarge(MaxUploadSizeExceededException e) {
        return RunnerErrors.RUNNER_UPLOAD_TOO_LARGE.response(
                "Upload exceeds the configured multipart limit: {0} bytes", e.getMaxUploadSize()
        );
    }
}
