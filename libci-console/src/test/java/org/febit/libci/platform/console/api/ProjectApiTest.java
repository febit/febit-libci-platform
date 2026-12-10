/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import org.febit.libci.platform.console.AppTestBase;
import org.febit.libci.platform.console.repository.ProjectRepo;
import org.febit.libci.platform.console.service.ProjectService;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProjectApiTest extends AppTestBase {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    ProjectRepo projectRepo;

    @MockitoBean
    ProjectService projectService;

    @Test
    void rejectsAnonymousRequestBeforeReachingRepository() throws Exception {
        mockMvc.perform(get("/api/v1/projects/1"))
                .andExpect(status().is4xxClientError());

        verifyNoInteractions(projectRepo, projectService);
    }
}
