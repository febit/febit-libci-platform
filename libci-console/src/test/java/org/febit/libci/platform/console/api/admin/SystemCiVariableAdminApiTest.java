/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.console.assembler.CiVariableAssembler;
import org.febit.libci.platform.console.model.ci.CiVariableUpsertForm;
import org.febit.libci.platform.console.model.ci.CiVariableVO;
import org.febit.libci.platform.console.repository.CiVariableRepo;
import org.febit.libci.platform.console.service.CiVariableUnmaskService;
import org.febit.libci.platform.jmodel.po.CiVariablePO;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemCiVariableAdminApiTest {

    @Mock
    private CiVariableRepo common;
    @Mock
    private CiVariableRepo.SystemView systemView;
    @Mock
    private CiVariableAssembler assembler;
    @Mock
    private CiVariableUnmaskService unmask;

    private SystemCiVariableAdminApi api;

    private static CiVariablePO hiddenPo() {
        var po = new CiVariablePO();
        po.setId(1L);
        po.setKey("SECRET");
        po.setHidden(true);
        po.setRawValue("plaintext");
        return po;
    }

    @BeforeEach
    void setUp() {
        lenient().when(common.systemView()).thenReturn(systemView);
        lenient().when(assembler.vo(any(CiVariablePO.class)))
                .thenAnswer(inv -> CiVariableVO.ofMarked(inv.<CiVariablePO>getArgument(0)));
        api = new SystemCiVariableAdminApi(common, assembler, unmask);
    }

    @Test
    void updateEchoesThroughTheSealedValueGuard() {
        when(systemView.require(eq("SECRET"), eq("-"))).thenReturn(hiddenPo());

        var response = api.update("SECRET", "-", new CiVariableUpsertForm());

        assertNull(response.getData().getRawValue());
        verify(unmask).revealMasked(response.getData());
    }

    @Test
    void upsertEchoesThroughTheSealedValueGuard() {
        when(systemView.require(any(), any())).thenReturn(hiddenPo());

        var response = api.upsert(new CiVariableUpsertForm());

        assertNull(response.getData().getRawValue());
        verify(unmask).revealMasked(response.getData());
    }
}
