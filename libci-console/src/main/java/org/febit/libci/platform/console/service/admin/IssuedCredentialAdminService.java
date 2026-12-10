/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service.admin;

import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.auth.RunnerTokenPrefix;
import org.febit.libci.platform.common.credential.IssuedCredentialUsageReader;
import org.febit.libci.platform.console.assembler.IssuedCredentialAssembler;
import org.febit.libci.platform.console.model.iam.IssuedCredentialAdminVO;
import org.febit.libci.platform.console.model.iam.IssuedCredentialFilter;
import org.febit.libci.platform.console.model.iam.IssuedCredentialTokenForm;
import org.febit.libci.platform.console.repository.IssuedCredentialRepo;
import org.febit.libci.platform.jmodel.po.IssuedCredentialPO;

import org.jspecify.annotations.Nullable;

import java.util.Objects;

@Service
@lombok.RequiredArgsConstructor
public class IssuedCredentialAdminService {

    private final IssuedCredentialRepo repo;
    private final IssuedCredentialAssembler issuedCredentialAssembler;
    private final ObjectProvider<IssuedCredentialUsageReader> usageReader;
    private final AuthTokenCodec tokenCodec;

    public Page<IssuedCredentialAdminVO> search(Pagination page, IssuedCredentialFilter form) {
        var rows = repo.search(page, form);
        var ids = rows.getRows().stream()
                .map(IssuedCredentialPO::getId)
                .filter(Objects::nonNull)
                .toList();
        var usage = usageReader.getIfAvailable(() -> IssuedCredentialUsageReader.NOOP)
                .read(ids);
        return issuedCredentialAssembler.adminVO(rows, usage);
    }

    public @Nullable IssuedCredentialAdminVO findByToken(IssuedCredentialTokenForm form) {
        var parsed = tokenCodec.parse(form.getToken().stripPrefix(RunnerTokenPrefix.PREFIX));
        var credentialId = parsed.attrs().credentialId();
        if (credentialId == null) {
            return null;
        }
        var po = repo.findById(credentialId);
        return po == null ? null : issuedCredentialAssembler.adminVO(po);
    }
}
