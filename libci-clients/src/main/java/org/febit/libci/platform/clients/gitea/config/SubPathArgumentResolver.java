/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.config;

import org.apache.commons.io.FilenameUtils;
import org.springframework.core.MethodParameter;
import org.springframework.web.service.invoker.HttpRequestValues;
import org.springframework.web.service.invoker.HttpServiceArgumentResolver;
import org.springframework.web.util.UriUtils;

import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Collectors;

public class SubPathArgumentResolver implements HttpServiceArgumentResolver {

    private static String validateAndNormalize(String value) {
        // FilenameUtils.normalize returns null when ".." escapes the root, rejecting path traversal.
        var normalized = FilenameUtils.normalize(value, true);
        if (normalized == null) {
            throw new IllegalArgumentException("SubPath must not escape via '..': " + value);
        }
        // Reject absolute paths (UNIX root "/" or Windows drive "C:\"): normalize won't return null for them.
        if (FilenameUtils.getPrefixLength(normalized) != 0) {
            throw new IllegalArgumentException("SubPath must be relative (no drive/root prefix): " + value);
        }
        return normalized;
    }

    /**
     * Percent-encodes every segment while keeping {@code /} a separator: a literal {@code ?}, {@code #}, {@code %}
     * or space in the value would otherwise break out into the query string or produce an invalid URI.
     */
    private static String encode(String subPath) {
        return Arrays.stream(subPath.split("/", -1))
                .map(segment -> UriUtils.encodePathSegment(segment, StandardCharsets.UTF_8))
                .collect(Collectors.joining("/"));
    }

    private static String appendToPath(String template, String subPath) {
        var query = "";
        int q = template.indexOf('?');
        var pathPart = template;
        if (q >= 0) {
            pathPart = template.substring(0, q);
            query = template.substring(q);
        }
        var joined = pathPart.endsWith("/") ? pathPart + subPath : pathPart + "/" + subPath;
        return joined + query;
    }

    @Override
    public boolean resolve(
            @Nullable Object argument, MethodParameter parameter, HttpRequestValues.Builder requestValues
    ) {
        if (!parameter.hasParameterAnnotation(SubPath.class)) {
            return false;
        }
        if (argument == null || argument.toString().isBlank()) {
            throw new IllegalArgumentException("SubPath must not be blank");
        }
        var normalized = validateAndNormalize(argument.toString());
        var template = requestValues.getUriTemplate();
        if (template != null) {
            requestValues.setUriTemplate(appendToPath(template, encode(normalized)));
        }
        return true;
    }
}
