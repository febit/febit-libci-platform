/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.ProjectAccess;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.ProjectActivityAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.activity.ProjectActivityDailyVO;
import org.febit.libci.platform.console.model.activity.ProjectActivityFilter;
import org.febit.libci.platform.console.model.activity.ProjectActivityVO;
import org.febit.libci.platform.console.repository.ProjectActivityRepo;
import org.febit.libci.platform.console.util.PageUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;
import java.util.UUID;

@Tag(name = "Project Activities")
@JsonApiMapping("/api/v1/projects/{projectId}/activities")
@lombok.RequiredArgsConstructor
public class ProjectActivityApi implements IBasicApi {

    private final ProjectActivityRepo repo;
    private final ProjectActivityAssembler assembler;
    private final ProjectAuthing authing;

    @Permissions.BasicUser
    @Operation(description = "Searches project activity.")
    @PostMapping("/search")
    public IResponse<KeysetPage<ProjectActivityVO, UUID>> search(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestParam(defaultValue = "50") int size,
            @RequestBody @Valid ProjectActivityFilter form
    ) {
        authing.project().ensure(ProjectAccess.VIEW, projectId);
        form.setProjectId(projectId);
        return ok(
                assembler.vo(repo.search(PageUtils.clampSize(size), form))
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Returns project activity daily counts.")
    @GetMapping("/daily-counts")
    public IResponse<List<ProjectActivityDailyVO>> dailyCounts(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestParam(defaultValue = "90") int days
    ) {
        authing.project().ensure(ProjectAccess.VIEW, projectId);
        return ok(
                assembler.vo(repo.dailyCounts(projectId, PageUtils.clampActivityDays(days)))
        );
    }
}
