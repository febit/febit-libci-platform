/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model;

import org.febit.common.jooq.SearchForm;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;

import org.febit.libci.platform.console.model.account.AccountFilter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class SearchFormFilterCoverageTest {

    @Test
    void everySearchFormFilterHasDedicatedTest() {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AssignableTypeFilter(SearchForm.class));

        var filters = scanner.findCandidateComponents(SearchFormFilterFixture.class.getPackageName());
        assertThat(filters).extracting(candidate -> candidate.getBeanClassName())
                .contains(AccountFilter.class.getName());

        for (var candidate : filters) {
            var filterType = assertDoesNotThrow(() -> Class.forName(candidate.getBeanClassName()));
            var testName = filterType.getPackageName() + "." + filterType.getSimpleName() + "Test";
            assertDoesNotThrow(() -> Class.forName(testName),
                    "Missing dedicated test for " + filterType.getName());
        }
    }
}
