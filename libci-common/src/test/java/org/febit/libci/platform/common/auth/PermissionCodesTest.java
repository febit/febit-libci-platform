/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.auth;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.auth.SubjectKind;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class PermissionCodesTest {

    @Test
    void machineSubjectsGetDistinctImplicitCodes() {
        var codes = Arrays.stream(SubjectKind.values())
                .filter(k -> k != SubjectKind.USER && k != SubjectKind.BOT && k != SubjectKind.EXTERNAL)
                .map(PermissionCodes::implicitOf)
                .toList();
        assertThat(codes).doesNotContainNull();
        // Security-relevant: a runner-job token must never be confused for a runner token.
        assertThat(codes).doesNotHaveDuplicates();
        // Every implicit code is a well-formed channel under the any-prefix.
        assertThat(codes).allSatisfy(c -> assertThat(c).startsWith(PermissionCodes.ANY_PREFIX));
    }

    @Test
    void accountSubjectsHaveNoImplicitCode() {
        assertThat(PermissionCodes.implicitOf(SubjectKind.USER)).isNull();
        assertThat(PermissionCodes.implicitOf(SubjectKind.BOT)).isNull();
    }

    @Test
    void workloadCodesAreExactlyTheMachineImplicitCodes() {
        var machineCodes = Arrays.stream(SubjectKind.values())
                .map(PermissionCodes::implicitOf)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        assertThat(PermissionCodes.WORKLOAD_CODES).isEqualTo(machineCodes);
    }

    @Test
    void accountVisibleFiltersWorkloadCodesAndSorts() {
        var codes = List.of(PermissionCodes.ADMIN, PermissionCodes.RUNNER, PermissionCodes.BASIC_USER);

        assertThat(PermissionCodes.accountVisible(codes))
                .containsExactly(PermissionCodes.ADMIN, PermissionCodes.BASIC_USER);
    }
}
