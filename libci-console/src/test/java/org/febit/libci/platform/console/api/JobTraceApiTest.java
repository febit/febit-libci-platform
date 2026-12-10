/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.auth.PermissionAuthService;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.ResourceType;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.realtime.trace.JobTraceService;
import org.febit.libci.platform.console.realtime.trace.TracePage;

import static org.febit.libci.platform.test.support.IResponseAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class JobTraceApiTest {

    private static final long JOB_ID = 9L;

    private static final int ATTEMPT = 1;

    @Mock
    private AppAuth auth;
    @Mock
    private AuthingCache cache;
    @Mock
    private PermissionAuthService permissionAuthService;
    @Mock
    private JobTraceService traceService;

    private JobTraceApi api;

    @BeforeEach
    void setUp() {
        lenient().when(auth.kind()).thenReturn(SubjectKind.USER);
        lenient().when(auth.sid()).thenReturn(1L);
        lenient().when(permissionAuthService.isAdmin(any(AppAuth.class))).thenReturn(true);
        lenient().when(cache.resolveProjectId(ResourceType.JOB, JOB_ID)).thenReturn(7L);
        lenient().when(traceService.page(eq(JOB_ID), eq(ATTEMPT), any(), any(), anyInt()))
                .thenReturn(TracePage.empty(0, false));
        api = new JobTraceApi(traceService, new ProjectAuthing(auth, cache, permissionAuthService));
    }

    @TableTest("""
            Scenario  | limit | expectLimit
            negative  | -1    | 1
            zero      | 0     | 1
            in range  | 200   | 200
            oversized | 99999 | 1000
            """)
    void pageClampsTheLimitOnBothEnds(int limit, int expectLimit) {
        api.page(JOB_ID, ATTEMPT, null, null, limit);

        assertEquals(expectLimit, capturedLimit());
    }

    @Test
    void pageRejectsBeforeAndAfterTogether() {
        var response = api.page(JOB_ID, ATTEMPT, 10L, 20L, 100);

        assertThat(response).isFailed();
    }

    private int capturedLimit() {
        var captor = ArgumentCaptor.forClass(Integer.class);
        verify(traceService).page(eq(JOB_ID), eq(ATTEMPT), any(), any(), captor.capture());
        return captor.getValue();
    }
}
