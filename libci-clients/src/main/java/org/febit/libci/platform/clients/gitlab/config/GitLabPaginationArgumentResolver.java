/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.config;

import org.febit.lang.protocol.Pagination;
import org.springframework.core.MethodParameter;
import org.springframework.web.service.invoker.HttpRequestValues;
import org.springframework.web.service.invoker.HttpServiceArgumentResolver;

import org.jspecify.annotations.Nullable;

public class GitLabPaginationArgumentResolver implements HttpServiceArgumentResolver {

    public static final String ATTR_PAGINATION = "__LIBCI_GITLAB_PAGINATION";

    @Override
    public boolean resolve(
            @Nullable Object argument,
            MethodParameter parameter,
            HttpRequestValues.Builder requestValues
    ) {
        if (!(argument instanceof Pagination pagination)) {
            return false;
        }
        requestValues.addAttribute(ATTR_PAGINATION, pagination);

        requestValues.addRequestParameter("page", String.valueOf(pagination.getPage()));
        requestValues.addRequestParameter("per_page", String.valueOf(pagination.getSize()));
        var sorts = pagination.getSorts();
        if (!sorts.isEmpty()) {
            if (sorts.size() != 1) {
                throw new IllegalArgumentException("GitLab supports one sort field, got " + sorts.size());
            }
            var sort = sorts.getFirst();
            requestValues.addRequestParameter("order_by", sort.getProperty());
            requestValues.addRequestParameter("sort", sort.isAsc() ? "asc" : "desc");
        }
        return true;
    }
}
