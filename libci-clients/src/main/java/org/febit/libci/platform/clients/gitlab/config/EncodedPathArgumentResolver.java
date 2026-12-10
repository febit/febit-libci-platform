/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.config;

import org.apache.commons.io.FilenameUtils;
import org.springframework.core.MethodParameter;
import org.springframework.web.service.invoker.HttpRequestValues;
import org.springframework.web.service.invoker.HttpServiceArgumentResolver;

import org.jspecify.annotations.Nullable;

public class EncodedPathArgumentResolver implements HttpServiceArgumentResolver {

    private static String validateAndNormalize(String value) {
        // FilenameUtils.normalize returns null when ".." escapes the root, rejecting path traversal.
        var normalized = FilenameUtils.normalize(value, true);
        if (normalized == null) {
            throw new IllegalArgumentException("EncodedPath must not escape via '..': " + value);
        }
        // Reject absolute paths (UNIX root "/" or Windows drive "C:\"): normalize won't return null for them.
        if (FilenameUtils.getPrefixLength(normalized) != 0) {
            throw new IllegalArgumentException("EncodedPath must be relative (no drive/root prefix): " + value);
        }
        return normalized;
    }

    @Override
    public boolean resolve(
            @Nullable Object argument, MethodParameter parameter, HttpRequestValues.Builder requestValues
    ) {
        var annotation = parameter.getParameterAnnotation(EncodedPath.class);
        if (annotation == null) {
            return false;
        }
        if (argument == null || argument.toString().isBlank()) {
            throw new IllegalArgumentException("EncodedPath must not be blank");
        }
        requestValues.setUriVariable(annotation.value(), validateAndNormalize(argument.toString()));
        return true;
    }
}
