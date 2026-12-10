/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.febit.lang.util.Maps;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.domain.access.ProjectRole;
import org.febit.libci.platform.common.domain.activity.ProjectActivityEvent;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.common.util.Transactionals;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.model.activity.data.MemberAddedData;
import org.febit.libci.platform.console.model.activity.data.MemberRemovedData;
import org.febit.libci.platform.console.model.activity.data.MemberRoleChangedData;
import org.febit.libci.platform.console.model.project.ProjectMemberFilter;
import org.febit.libci.platform.console.model.project.ProjectMemberPatchForm;
import org.febit.libci.platform.console.model.project.ProjectMemberUpdateForm;
import org.febit.libci.platform.console.repository.dao.AccountDao;
import org.febit.libci.platform.console.repository.dao.ProjectDao;
import org.febit.libci.platform.console.repository.dao.ProjectMemberDao;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.jmodel.po.ProjectMemberPO;
import org.febit.libci.platform.jmodel.po.ProjectPO;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.febit.lang.util.Defaults.nvl;

@Repository
@lombok.RequiredArgsConstructor
public class ProjectMemberRepo {

    private final AppAuth auth;
    private final ProjectMemberDao memberDao;
    private final ProjectDao projectDao;
    private final Activities activities;
    private final AccountDao accountDao;
    private final AuthingCache authingCache;
    private final ArchivedGuard guard;

    private static List<ProjectRole> sortedRoles(Set<ProjectRole> roles) {
        return roles.stream()
                .distinct()
                .sorted()
                .toList();
    }

    private static ProjectMemberPO newMember(
            Long projectId, Long accountId, Set<ProjectRole> roles, String operator, Instant now
    ) {
        var po = new ProjectMemberPO();
        po.setProjectId(projectId);
        po.setAccountId(accountId);
        po.setRoles(sortedRoles(roles));
        po.setCreatedAt(now);
        po.setCreatedBy(operator);
        po.setUpdatedAt(now);
        po.setUpdatedBy(operator);
        return po;
    }

    public List<ProjectMemberPO> list(Long projectId) {
        return memberDao.listByProject(projectId);
    }

    public Page<ProjectMemberPO> search(Long projectId, Pagination page, ProjectMemberFilter form) {
        form.setProjectId(projectId);
        return memberDao.page(page, form);
    }

    public List<ProjectMemberPO> listByAccountIds(Long projectId, Collection<Long> accountIds) {
        return memberDao.listByProjectAndAccounts(projectId, accountIds);
    }

    @Transactional(rollbackFor = Exception.class)
    public void setMembers(Long projectId, ProjectMemberPatchForm form) {
        requireProject(projectId);
        guard.requireProjectActive(projectId);

        // Dedup: a duplicate account id would violate the unique key on batch insert.
        var accountIds = new LinkedHashSet<>(form.getAccountIds());
        var memberNames = accountDao.findDisplayNamesOrIds(accountIds);
        var existing = Maps.mapping(
                memberDao.lockAndListByProjectAndAccounts(projectId, accountIds),
                ProjectMemberPO::getAccountId
        );

        var plan = planMemberChanges(projectId, accountIds, memberNames, existing, form);

        // Last-owner protection: validate before write, so a rejected batch writes no row and publishes no activity.
        assertOwnersRemain(projectId, plan.ownersToRemove());
        plan.events().forEach(activities::publish);

        memberDao.insert(plan.toInsert());
        memberDao.updateRoles(plan.toUpdate(), auth);
        form.getAccountIds().forEach(accountId -> evictAfterCommit(projectId, accountId));
    }

    @Transactional(rollbackFor = Exception.class)
    public void initOwners(Long projectId, Collection<Long> accountIds) {
        if (accountIds.isEmpty()) {
            return;
        }
        var form = new ProjectMemberPatchForm();
        form.setAccountIds(Set.copyOf(accountIds));
        form.setRoles(Set.of(ProjectRole.OWNER));
        form.setExactly(false);
        setMembers(projectId, form);
    }

    private MemberChangePlan planMemberChanges(
            Long projectId,
            Collection<Long> accountIds,
            Map<Long, String> memberNames,
            Map<Long, ProjectMemberPO> existing,
            ProjectMemberPatchForm form
    ) {
        boolean exactly = nvl(form.getExactly(), Boolean.FALSE);
        var requested = form.getRoles();
        var authBy = auth.identifier();
        var now = Instant.now();

        var toInsert = new ArrayList<ProjectMemberPO>();
        var toUpdate = new ArrayList<ProjectMemberPO>();
        var ownersToRemove = new ArrayList<Long>();
        var events = new ArrayList<ProjectActivityEvent.Builder>();

        for (var accountId : accountIds) {
            var exist = existing.get(accountId);
            var existingRoles = exist == null ? Set.<ProjectRole>of() : Set.copyOf(exist.getRoles());
            var next = computeNextRoles(existingRoles, requested, exactly);
            if (next.equals(existingRoles)) {
                continue;
            }
            if (exactly && !requested.contains(ProjectRole.OWNER)
                    && existingRoles.contains(ProjectRole.OWNER)) {
                ownersToRemove.add(accountId);
            }
            var memberName = memberNames.get(accountId);
            if (exist == null) {
                toInsert.add(newMember(projectId, accountId, next, authBy, now));
                events.add(MemberAddedData.builder()
                        .memberId(accountId)
                        .role(sortedRoles(next))
                        .toEvent(projectId, ObjectRef.of(accountId, memberName))
                );
            } else {
                exist.setRoles(sortedRoles(next));
                toUpdate.add(exist);
                events.add(MemberRoleChangedData.builder()
                        .memberId(accountId)
                        .roleFrom(sortedRoles(existingRoles))
                        .roleTo(sortedRoles(next))
                        .toEvent(projectId, ObjectRef.of(accountId, memberName))
                );
            }
        }
        return new MemberChangePlan(toInsert, toUpdate, ownersToRemove, events);
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long projectId, Long accountId, ProjectMemberUpdateForm form) {
        guard.requireProjectActive(projectId);
        // Row-locked, so concurrent role edits serialize.
        var exist = memberDao.lockAndFind(projectId, accountId);
        ConsoleErrors.CONSOLE_MEMBER_NOT_FOUND.whenNull(
                exist,
                "Member not found: project={0}, account={1}", projectId, accountId
        );
        var existingRoles = Set.copyOf(exist.getRoles());
        var requested = form.getRoles();
        boolean exactly = nvl(form.getExactly(), Boolean.FALSE);
        if (exactly
                && existingRoles.contains(ProjectRole.OWNER)
                && !requested.contains(ProjectRole.OWNER)) {
            assertOwnersRemain(projectId, List.of(accountId));
        }
        var next = computeNextRoles(existingRoles, requested, exactly);
        if (!next.equals(existingRoles)) {
            exist.setRoles(sortedRoles(next));
            memberDao.updateRoles(List.of(exist), auth);
            var memberName = accountDao.findDisplayNameOrId(accountId);
            activities.publish(MemberRoleChangedData.builder()
                    .memberId(accountId)
                    .roleFrom(sortedRoles(existingRoles))
                    .roleTo(sortedRoles(next))
                    .toEvent(projectId, ObjectRef.of(accountId, memberName))
            );
        }
        evictAfterCommit(projectId, accountId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Long projectId, Long accountId) {
        guard.requireProjectActive(projectId);
        requireMember(projectId, accountId);
        memberDao.lockAndListByProjectAndAccounts(projectId, List.of(accountId));
        assertOwnersRemain(projectId, List.of(accountId));
        var memberName = accountDao.findDisplayNameOrId(accountId);
        activities.publish(MemberRemovedData.builder()
                .memberId(accountId)
                .toEvent(projectId, ObjectRef.of(accountId, memberName))
        );
        memberDao.deleteByProjectAndAccount(projectId, accountId);
        evictAfterCommit(projectId, accountId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void removeByIds(Long projectId, Collection<Long> accountIds) {
        guard.requireProjectActive(projectId);
        if (accountIds.isEmpty()) {
            return;
        }
        // Lock the members to be removed in bulk: the last-owner check must serialize with concurrent patch/update/remove.
        var existingMembers = memberDao.lockAndListByProjectAndAccounts(projectId, accountIds);
        assertOwnersRemain(projectId, accountIds);
        var removedNames = accountDao.findDisplayNamesOrIds(
                existingMembers.stream().map(ProjectMemberPO::getAccountId).toList()
        );
        for (var member : existingMembers) {
            var accountId = member.getAccountId();
            activities.publish(MemberRemovedData.builder()
                    .memberId(accountId)
                    .toEvent(projectId, ObjectRef.of(accountId, removedNames.get(accountId)))
            );
        }
        memberDao.deleteByProjectAndAccounts(projectId, accountIds);
        accountIds.forEach(accountId -> evictAfterCommit(projectId, accountId));
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteByProject(Long projectId) {
        // The DELETE clears every member; the last-owner rule does not apply (project.md).
        var accountIds = memberDao.deleteByProjectReturningAccountIds(projectId);
        if (accountIds.isEmpty()) {
            return;
        }
        var memberNames = accountDao.findDisplayNamesOrIds(accountIds);
        for (var accountId : accountIds) {
            activities.publish(MemberRemovedData.builder()
                    .memberId(accountId)
                    .toEvent(projectId, ObjectRef.of(accountId, memberNames.get(accountId)))
            );
        }
        accountIds.forEach(accountId -> evictAfterCommit(projectId, accountId));
    }

    private void assertOwnersRemain(Long projectId, Collection<Long> removedAccountIds) {
        if (removedAccountIds.isEmpty()) {
            return;
        }
        var otherOwners = memberDao.countByProjectAndRolesExcept(
                projectId,
                List.of(ProjectRole.OWNER),
                removedAccountIds
        );
        ConsoleErrors.CONSOLE_MEMBER_LAST_OWNER.whenFalse(
                otherOwners > 0,
                "Can't remove the last owner of project: {0}", projectId
        );
    }

    private ProjectPO requireProject(Long id) {
        var po = projectDao.findById(id);
        ConsoleErrors.CONSOLE_PROJECT_NOT_FOUND.whenNull(po, "Project not found: {0}", id);
        assert po != null;
        return po;
    }

    public ProjectMemberPO requireMember(Long projectId, Long accountId) {
        var po = memberDao.findByProjectAndAccount(projectId, accountId);
        ConsoleErrors.CONSOLE_MEMBER_NOT_FOUND.whenNull(
                po,
                "Member not found: project={0}, account={1}",
                projectId, accountId
        );
        assert po != null;
        return po;
    }

    private Set<ProjectRole> computeNextRoles(
            Set<ProjectRole> existingRoles, Set<ProjectRole> requested, boolean exactly
    ) {
        if (exactly) {
            return EnumSet.copyOf(requested);
        }
        var next = EnumSet.noneOf(ProjectRole.class);
        next.addAll(existingRoles);
        next.addAll(requested);
        return next;
    }

    private record MemberChangePlan(
            List<ProjectMemberPO> toInsert,
            List<ProjectMemberPO> toUpdate,
            List<Long> ownersToRemove,
            List<ProjectActivityEvent.Builder> events
    ) {
    }

    private void evictAfterCommit(Long projectId, Long accountId) {
        Transactionals.afterCommit(() -> authingCache.evictProjectRole(projectId, accountId));
    }
}
