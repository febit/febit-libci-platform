/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.auth;

import org.febit.boot.permission.PermissionItem;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.AccountAuthCache;
import org.febit.libci.platform.common.auth.AccountAuthContext;
import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.auth.PermissionCodes;
import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.account.AccountStatus;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.SubjectKind;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PermissionVerifierImplTest {

    private static final String PERMISSION_BASIC =
            Permissions.MODULE + ':' + Permissions.ANY + ':' + Permissions.BASIC;

    private static PermissionItem perm(String code) {
        return new PermissionItem(code, "libci", "any", code);
    }

    private static AccountAuthContext contextWith(String... granted) {
        return new AccountAuthContext(AccountStatus.ACTIVE, Set.of(granted));
    }

    private static AccountAuthCache cacheWith(AccountAuthContext context) {
        var cache = mock(AccountAuthCache.class);
        when(cache.load(anyLong())).thenReturn(context);
        return cache;
    }

    private static AppAuth accountOf(long sid, SubjectKind kind) {
        return AppAuthImpl.builder().sid(sid).kind(kind).identifier(kind.name().toLowerCase() + sid).build();
    }

    private static AppAuth userOf(long sid) {
        return accountOf(sid, SubjectKind.USER);
    }

    @Test
    void anonymousIsAlwaysDenied() {
        var cache = cacheWith(contextWith(PermissionCodes.RUNNER));
        var verifier = new PermissionVerifierImpl(cache);

        assertFalse(verifier.isAllow(Auths.ANONYMOUS, List.of(perm(PermissionCodes.RUNNER))));
        verify(cache, never()).load(anyLong());
    }

    /**
     * Anonymous is the sentinel sid, never a username: a renamed identifier must not re-open the check.
     */
    @Test
    void anonymousIsDecidedBySidNotIdentifier() {
        var cache = cacheWith(contextWith("libci:any:something"));
        var verifier = new PermissionVerifierImpl(cache);
        var renamed = AppAuthImpl.builder()
                .sid(Auths.ANONYMOUS.sid()).kind(SubjectKind.USER).identifier("ghost").build();
        var lookalike = AppAuthImpl.builder()
                .sid(1001L).kind(SubjectKind.USER).identifier(Auths.ANONYMOUS.identifier()).build();

        assertFalse(verifier.isAllow(renamed, List.of(perm("libci:any:something"))));
        assertTrue(verifier.isAllow(lookalike, List.of(perm("libci:any:something"))));
    }

    @Test
    void adminPassesTheAdminAndMaintenanceCombo() {
        var verifier = new PermissionVerifierImpl(cacheWith(contextWith(PermissionCodes.ADMIN)));

        assertTrue(verifier.isAllow(userOf(1L),
                List.of(perm(PermissionCodes.ADMIN), perm(PermissionCodes.MAINTENANCE))));
    }

    @Test
    void emptyAllowListIsDenied() {
        var verifier = new PermissionVerifierImpl(cacheWith(contextWith(PermissionCodes.ADMIN)));

        assertFalse(verifier.isAllow(userOf(1L), List.of()));
    }

    /**
     * The annotation draws a channel boundary; a grant must not be able to re-open it.
     */
    @Test
    void adminCannotReachWorkloadOnlyEndpoints() {
        var verifier = new PermissionVerifierImpl(cacheWith(contextWith(PermissionCodes.ADMIN)));

        assertFalse(verifier.isAllow(userOf(1L), List.of(perm(PermissionCodes.RUNNER))));
        assertFalse(verifier.isAllow(userOf(1L), List.of(perm(PermissionCodes.INTERNAL))));
        assertFalse(verifier.isAllow(userOf(1L), List.of(perm(PermissionCodes.GIT_WEBHOOK))));
        assertFalse(verifier.isAllow(
                accountOf(2L, SubjectKind.BOT), List.of(perm(PermissionCodes.RUNNER_JOB))));
    }

    /**
     * Machine subjects hold their code implicitly and must never consult the account cache.
     */
    @Test
    void machineKindsHoldNoAccountGrants() {
        var cache = cacheWith(contextWith(PermissionCodes.ADMIN));
        var verifier = new PermissionVerifierImpl(cache);

        assertFalse(verifier.isAdmin(AppAuthImpl.ofRunner(1L)));
        assertFalse(verifier.isAdmin(AppAuthImpl.ofRunnerJob(1L, b -> {
        })));
        assertFalse(verifier.check(AppAuthImpl.ofInternal(1L), List.of(PermissionCodes.ADMIN)));
        verify(cache, never()).load(anyLong());
    }

    /**
     * Machine sids share the numeric range with account ids; an admin grant must not leak across kinds.
     */
    @Test
    void machineKindCannotInheritGrantsOfSameNumericAccountId() {
        var verifier = new PermissionVerifierImpl(cacheWith(contextWith(PermissionCodes.ADMIN)));
        var admin = perm(PermissionCodes.ADMIN);

        assertTrue(verifier.isAllow(userOf(201L), List.of(admin)));
        assertFalse(verifier.isAllow(AppAuthImpl.ofRunner(201L), List.of(admin)));
        assertFalse(verifier.isAllow(AppAuthImpl.ofGitWebhook(9101L, 201L, 1, 1L), List.of(admin)));
        assertTrue(verifier.isAllow(AppAuthImpl.ofRunner(201L), List.of(perm(PermissionCodes.RUNNER))));
    }

    @Test
    void basicAllowsUserButNotMachineKinds() {
        var verifier = new PermissionVerifierImpl(cacheWith(contextWith()));

        assertTrue(verifier.isAllow(userOf(1L), List.of(perm(PERMISSION_BASIC))));
        assertFalse(verifier.isAllow(AppAuthImpl.ofRunner(1L), List.of(perm(PERMISSION_BASIC))));
    }

    @Test
    void runnerKindRequiresRunnerPermission() {
        var verifier = new PermissionVerifierImpl(cacheWith(contextWith()));
        var runner = AppAuthImpl.ofRunner(1L);

        assertTrue(verifier.isAllow(runner, List.of(perm(PermissionCodes.RUNNER))));
        assertFalse(verifier.isAllow(runner, List.of(perm(PermissionCodes.INTERNAL))));
    }

    /**
     * The runner job token holds its own code: the annotation alone keeps it off the runner endpoints.
     */
    @Test
    void runnerJobKindHoldsOnlyItsOwnCode() {
        var verifier = new PermissionVerifierImpl(cacheWith(contextWith()));
        var job = AppAuthImpl.ofRunnerJob(1L, b -> {
        });

        assertTrue(verifier.isAllow(job, List.of(perm(PermissionCodes.RUNNER_JOB))));
        assertFalse(verifier.isAllow(job, List.of(perm(PermissionCodes.RUNNER))));
        assertFalse(verifier.isAllow(job, List.of(perm(PermissionCodes.INTERNAL))));
        assertFalse(verifier.isAllow(job, List.of(perm(PermissionCodes.ADMIN))));
    }

    @Test
    void runnerKindCannotReachTheRunnerJobEndpoints() {
        var verifier = new PermissionVerifierImpl(cacheWith(contextWith()));

        assertFalse(verifier.isAllow(
                AppAuthImpl.ofRunner(1L), List.of(perm(PermissionCodes.RUNNER_JOB))));
    }

    @Test
    void internalKindRequiresInternalPermission() {
        var verifier = new PermissionVerifierImpl(cacheWith(contextWith()));
        var internal = AppAuthImpl.ofInternal(1L);

        assertTrue(verifier.isAllow(internal, List.of(perm(PermissionCodes.INTERNAL))));
        assertFalse(verifier.isAllow(internal, List.of(perm(PermissionCodes.RUNNER))));
    }

    @Test
    void repoKindRequiresRepoPermission() {
        var verifier = new PermissionVerifierImpl(cacheWith(contextWith()));
        var repo = AppAuthImpl.ofGitWebhook(9101L, 1L, 1, 1L);

        assertTrue(verifier.isAllow(repo, List.of(perm(PermissionCodes.GIT_WEBHOOK))));
        assertFalse(verifier.isAllow(repo, List.of(perm(PermissionCodes.RUNNER))));
    }

    @Test
    void userDelegatesToPermissionCheck() {
        var code = "libci:any:something";

        assertTrue(new PermissionVerifierImpl(cacheWith(contextWith(code)))
                .isAllow(userOf(1L), List.of(perm(code))));
        assertFalse(new PermissionVerifierImpl(cacheWith(contextWith()))
                .isAllow(userOf(1L), List.of(perm(code))));
    }

    @Test
    void blockedAndDeactivatedAccountsAreDeniedEvenWithGrants() {
        var code = "libci:any:something";
        var request = List.of(perm(code));

        for (var status : List.of(AccountStatus.BLOCKED, AccountStatus.DEACTIVATED)) {
            var context = new AccountAuthContext(status, Set.of(code, PermissionCodes.ADMIN));
            var verifier = new PermissionVerifierImpl(cacheWith(context));

            assertFalse(verifier.isAllow(userOf(1L), request));
            assertFalse(verifier.check(userOf(1L), List.of(code)));
        }
    }

    @Test
    void userAndBotCannotPassMachineScopedEndpointEvenWhenGranted() {
        var verifier = new PermissionVerifierImpl(cacheWith(contextWith(
                PermissionCodes.INTERNAL, PermissionCodes.RUNNER, PermissionCodes.RUNNER_JOB,
                PermissionCodes.GIT_WEBHOOK
        )));

        assertFalse(verifier.isAllow(userOf(1L), List.of(perm(PermissionCodes.INTERNAL))));
        assertFalse(verifier.isAllow(accountOf(2L, SubjectKind.BOT), List.of(perm(PermissionCodes.RUNNER))));
        assertFalse(verifier.isAllow(userOf(1L), List.of(perm(PermissionCodes.RUNNER_JOB))));
        assertFalse(verifier.isAllow(userOf(1L), List.of(perm(PermissionCodes.GIT_WEBHOOK))));
    }
}
