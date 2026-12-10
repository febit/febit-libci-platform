/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.audit.SysAuditAdminVO;
import org.febit.libci.platform.jmodel.po.SysAuditPO;

import java.util.Objects;
import java.util.UUID;

@Service
public class SysAuditAssembler {

    private final SubjectNames subjectNames;

    public SysAuditAssembler(SubjectNames subjectNames) {
        this.subjectNames = subjectNames;
    }

    public KeysetPage<SysAuditAdminVO, UUID> adminVO(KeysetPage<SysAuditPO, UUID> page) {
        return vo(page);
    }

    public KeysetPage<SysAuditAdminVO, UUID> vo(KeysetPage<SysAuditPO, UUID> page) {
        var rows = page.rows();
        var refs = rows.stream()
                .map(SysAuditPO::getActorRef)
                .filter(Objects::nonNull)
                .filter(ref -> !ref.isBlank())
                .toList();
        var names = subjectNames.displayNames(refs);
        var vos = rows.stream()
                .map(po -> SysAuditAdminVO.of(po, names.get(po.getActorRef())))
                .toList();
        return new KeysetPage<>(vos, page.nextAfter());
    }
}
