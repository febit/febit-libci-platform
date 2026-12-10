/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.job;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.core.variable.VarMeta;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.domain.job.JobVar;
import org.febit.libci.platform.jmodel.po.JobPlanPO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

class JobPlanVOTest {

    private static final CryptoKeyRef KEY_REF = new CryptoKeyRef("job-plan", "v1");

    @Test
    void neverExposesJobVariables() {
        var po = new JobPlanPO();
        po.setVars(List.of(JobVar.encrypted("TOKEN", KEY_REF, new CipherBlob("iv", "ct"), VarMeta.MASKED)));

        var json = JacksonUtils.toJsonString(JobPlanVO.of(po));

        assertThat(json)
                .doesNotContain("\"vars\"")
                .doesNotContain("TOKEN")
                .doesNotContain("encrypted");
    }

    @Test
    void mapsMatrixVarsToKeyValueMap() {
        var po = new JobPlanPO();
        po.setMatrixVars(List.of(JobVar.of("JAVA", "17"), JobVar.of("OS", "linux")));

        assertThat(JobPlanVO.of(po).getMatrixVars())
                .containsExactly(entry("JAVA", "17"), entry("OS", "linux"));
    }
}
