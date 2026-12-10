/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository;

import org.apache.commons.codec.digest.DigestUtils;
import org.febit.boot.util.Errors;
import org.febit.lang.jackson.JacksonUtils;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.runner.RunnerInfo;
import org.febit.libci.platform.jmodel.po.RunnerPO;
import org.febit.libci.platform.runner.coordinator.repository.dao.RunnerDao;

import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

@Repository
@lombok.RequiredArgsConstructor
public class RunnerRepo {

    private final AppAuth auth;
    private final RunnerDao dao;

    private static String fingerprintOf(RunnerInfo info) {
        var json = JacksonUtils.jsonify(info);
        return DigestUtils.sha256Hex(json.getBytes(StandardCharsets.UTF_8));
    }

    public RunnerPO require(Long id) {
        var po = dao.findById(id);
        Errors.NOT_FOUND.whenNull(po, "Runner not found: {0}", id);
        assert po != null;
        return po;
    }

    @Transactional(rollbackFor = Exception.class)
    public void patch(Long id, @Nullable RunnerInfo info) {
        var po = require(id);
        if (info == null) {
            return;
        }
        var fingerprint = fingerprintOf(info);
        if (Objects.equals(fingerprint, po.getInfoFingerprint())) {
            return;
        }
        dao.patch(id, info, fingerprint, auth);
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean bindSystemId(Long id, String systemId) {
        return dao.bindSystemId(id, systemId, auth);
    }

    public int countAll() {
        return dao.countAll();
    }

    public int countByEnabled(boolean enabled) {
        return dao.countByEnabled(enabled);
    }
}
