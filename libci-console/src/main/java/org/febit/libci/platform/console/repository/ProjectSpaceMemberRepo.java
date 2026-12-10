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

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;
import org.febit.libci.platform.common.domain.audit.SysAuditEvent;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.common.util.Transactionals;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.model.audit.data.MemberAddedData;
import org.febit.libci.platform.console.model.audit.data.MemberRemovedData;
import org.febit.libci.platform.console.model.audit.data.MemberRoleChangedData;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMemberFilter;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMemberPatchForm;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMemberUpdateForm;
import org.febit.libci.platform.console.repository.dao.AccountDao;
import org.febit.libci.platform.console.repository.dao.ProjectSpaceDao;
import org.febit.libci.platform.console.repository.dao.ProjectSpaceMemberDao;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.jmodel.po.ProjectSpaceMemberPO;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.febit.lang.util.Defaults.nvl;

@Repository
@lombok.RequiredArgsConstructor
public class ProjectSpaceMemberRepo {

    private final AppAuth auth;

    private final ProjectSpaceDao dao;
    private final ProjectSpaceMemberDao memberDao;
    private final AccountDao accountDao;
    private final Audits audits;
    private final AuthingCache authingCache;

    private static ProjectSpaceMemberPO newMember(
            Long spaceId, Long accountId, ProjectSpaceRole role, String operator, Instant now
    ) {
        var po = new ProjectSpaceMemberPO();
        po.setSpaceId(spaceId);
        po.setAccountId(accountId);
        po.setRole(role.getValue());
        po.setCreatedAt(now);
        po.setCreatedBy(operator);
        po.setUpdatedAt(now);
        po.setUpdatedBy(operator);
        return po;
    }

    public List<ProjectSpaceMemberPO> list(Long spaceId) {
        return memberDao.listBySpace(spaceId);
    }

    public List<ProjectSpaceMemberPO> listByAccountIds(Long spaceId, Collection<Long> accountIds) {
        return memberDao.listBySpaceAndAccounts(spaceId, accountIds);
    }

    public List<ProjectSpaceMemberPO> listAdmins(Long spaceId) {
        return memberDao.listBySpaceAndRoles(spaceId, ProjectSpaceRole.ADMIN_ROLES);
    }

    public Page<ProjectSpaceMemberPO> search(Long spaceId, Pagination page, ProjectSpaceMemberFilter form) {
        form.setSpaceId(spaceId);
        return memberDao.page(page, form);
    }

    @Transactional(rollbackFor = Exception.class)
    public void add(Long spaceId, ProjectSpaceMemberPatchForm form) {
        var spaceName = requireSpaceName(spaceId);
        var accountIds = new LinkedHashSet<>(form.getAccountIds());
        var memberNames = accountDao.findDisplayNamesOrIds(accountIds);
        var existing = Maps.mapping(
                memberDao.lockAndListBySpaceAndAccounts(spaceId, accountIds),
                ProjectSpaceMemberPO::getAccountId
        );

        var plan = planMemberChanges(spaceId, spaceName, accountIds, memberNames, existing, form);

        assertOwnersRemain(spaceId, plan.ownersToRemove());
        plan.events().forEach(audits::publish);

        memberDao.insert(plan.toInsert());
        memberDao.updateRole(plan.toUpdate(), auth);
        form.getAccountIds().forEach(accountId -> evictAfterCommit(spaceId, accountId));
    }

    private SpaceMemberChangePlan planMemberChanges(
            Long spaceId,
            String spaceName,
            Collection<Long> accountIds,
            Map<Long, String> memberNames,
            Map<Long, ProjectSpaceMemberPO> existing,
            ProjectSpaceMemberPatchForm form
    ) {
        boolean exactly = nvl(form.getExactly(), Boolean.FALSE);
        var requested = form.getRole();
        var authBy = auth.identifier();
        var now = Instant.now();

        var toInsert = new ArrayList<ProjectSpaceMemberPO>();
        var toUpdate = new ArrayList<ProjectSpaceMemberPO>();
        var ownersToRemove = new ArrayList<Long>();
        var events = new ArrayList<SysAuditEvent.Builder>();

        for (var accountId : accountIds) {
            var exist = existing.get(accountId);
            var existingRole = exist == null ? null : ProjectSpaceRole.of(exist.getRole());
            var effective = exactly || existingRole == null
                    ? requested
                    : ProjectSpaceRole.higher(existingRole, requested);
            if (existingRole != null && effective == existingRole) {
                continue;
            }
            if (exactly && existingRole == ProjectSpaceRole.OWNER && effective != ProjectSpaceRole.OWNER) {
                ownersToRemove.add(accountId);
            }
            var memberName = memberNames.get(accountId);
            if (exist == null) {
                toInsert.add(newMember(spaceId, accountId, effective, authBy, now));
                events.add(MemberAddedData.builder()
                        .memberId(accountId)
                        .spaceName(spaceName)
                        .role(effective)
                        .toEvent(ObjectRef.of(accountId, memberName))
                );
            } else {
                exist.setRole(effective.getValue());
                toUpdate.add(exist);
                events.add(MemberRoleChangedData.builder()
                        .memberId(accountId)
                        .spaceName(spaceName)
                        .roleFrom(existingRole)
                        .roleTo(effective)
                        .toEvent(ObjectRef.of(accountId, memberName))
                );
            }
        }
        return new SpaceMemberChangePlan(toInsert, toUpdate, ownersToRemove, events);
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long spaceId, Long accountId, ProjectSpaceMemberUpdateForm form) {
        var spaceName = requireSpaceName(spaceId);
        var po = requireMemberLocked(spaceId, accountId);
        var existingRole = ProjectSpaceRole.of(po.getRole());
        var effective = Boolean.TRUE.equals(form.getExactly())
                ? form.getRole()
                : ProjectSpaceRole.higher(existingRole, form.getRole());
        if (existingRole == ProjectSpaceRole.OWNER && effective != ProjectSpaceRole.OWNER) {
            assertOwnersRemain(spaceId, List.of(accountId));
        }
        po.setRole(effective.getValue());
        memberDao.updateRole(List.of(po), auth);
        evictAfterCommit(spaceId, accountId);
        if (effective != existingRole) {
            var memberName = accountDao.findDisplayNameOrId(accountId);
            audits.publish(MemberRoleChangedData.builder()
                    .memberId(accountId)
                    .spaceName(spaceName)
                    .roleFrom(existingRole)
                    .roleTo(effective)
                    .toEvent(ObjectRef.of(accountId, memberName))
            );
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Long spaceId, Long accountId) {
        var spaceName = requireSpaceName(spaceId);
        requireMemberLocked(spaceId, accountId);
        assertOwnersRemain(spaceId, List.of(accountId));
        var memberName = accountDao.findDisplayNameOrId(accountId);
        audits.publish(MemberRemovedData.builder()
                .memberId(accountId)
                .spaceName(spaceName)
                .toEvent(ObjectRef.of(accountId, memberName))
        );
        memberDao.deleteBySpaceAndAccount(spaceId, accountId);
        evictAfterCommit(spaceId, accountId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void removeByIds(Long spaceId, Collection<Long> accountIds) {
        if (accountIds.isEmpty()) {
            return;
        }
        var existing = memberDao.lockAndListBySpaceAndAccounts(spaceId, accountIds);
        assertOwnersRemain(spaceId, accountIds);
        var spaceName = requireSpaceName(spaceId);
        var names = accountDao.findDisplayNamesOrIds(
                existing.stream().map(ProjectSpaceMemberPO::getAccountId).toList()
        );
        for (var member : existing) {
            var accountId = member.getAccountId();
            audits.publish(MemberRemovedData.builder()
                    .memberId(accountId)
                    .spaceName(spaceName)
                    .toEvent(ObjectRef.of(accountId, names.get(accountId)))
            );
        }
        memberDao.deleteBySpaceAndAccounts(spaceId, accountIds);
        accountIds.forEach(accountId -> evictAfterCommit(spaceId, accountId));
    }

    private void assertOwnersRemain(Long spaceId, Collection<Long> removedAccountIds) {
        if (removedAccountIds.isEmpty()) {
            return;
        }
        var otherOwners = memberDao.countBySpaceAndRolesExcept(
                spaceId,
                Set.of(ProjectSpaceRole.OWNER),
                removedAccountIds
        );
        ConsoleErrors.CONSOLE_MEMBER_LAST_OWNER.whenFalse(
                otherOwners > 0,
                "Can't remove the last owner of project-space: {0}", spaceId
        );
    }

    private String requireSpaceName(Long id) {
        var name = dao.findNameById(id);
        ConsoleErrors.CONSOLE_PROJECT_SPACE_NOT_FOUND.whenNull(name, "Project-space not found: {0}", id);
        assert name != null;
        return name;
    }

    public ProjectSpaceMemberPO requireMember(Long spaceId, Long accountId) {
        var po = memberDao.findBySpaceAndAccount(spaceId, accountId);
        ConsoleErrors.CONSOLE_MEMBER_NOT_FOUND.whenNull(
                po,
                "Member not found: space={0}, account={1}",
                spaceId, accountId
        );
        assert po != null;
        return po;
    }

    private ProjectSpaceMemberPO requireMemberLocked(Long spaceId, Long accountId) {
        var po = memberDao.lockAndListBySpaceAndAccounts(spaceId, List.of(accountId)).stream().findFirst().orElse(null);
        ConsoleErrors.CONSOLE_MEMBER_NOT_FOUND.whenNull(
                po,
                "Member not found: space={0}, account={1}",
                spaceId, accountId
        );
        assert po != null;
        return po;
    }

    private record SpaceMemberChangePlan(
            List<ProjectSpaceMemberPO> toInsert,
            List<ProjectSpaceMemberPO> toUpdate,
            List<Long> ownersToRemove,
            List<SysAuditEvent.Builder> events
    ) {
    }

    private void evictAfterCommit(Long spaceId, Long accountId) {
        Transactionals.afterCommit(() -> authingCache.evictSpaceRole(spaceId, accountId));
    }
}
