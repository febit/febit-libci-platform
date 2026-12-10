/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.JobAccess;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.JobArtifactAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.artifact.JobArtifactVO;
import org.febit.libci.platform.console.repository.JobArtifactRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

@Tag(name = "Job Artifacts")
@Validated
@JsonApiMapping("/api/v1/jobs/{jobId}/attempts")
@lombok.RequiredArgsConstructor
public class JobArtifactApi implements IBasicApi {

    private final JobArtifactRepo repo;
    private final JobArtifactAssembler assembler;
    private final ProjectAuthing authing;

    @Permissions.BasicUser
    @Operation(description = "Lists job artifact by attempt.")
    @GetMapping("/{attempt}/artifacts")
    public IResponse<List<JobArtifactVO>> listByAttempt(
            @EcmaSafeId @PathVariable("jobId") Long jobId,
            @PathVariable("attempt") int attempt
    ) {
        authing.jobs().ensure(JobAccess.VIEW, jobId);
        return ok(
                assembler.vo(repo.listByJobIdAndAttempt(jobId, attempt))
        );
    }
}
