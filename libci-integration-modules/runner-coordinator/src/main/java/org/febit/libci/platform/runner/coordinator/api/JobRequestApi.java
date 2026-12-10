/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.api;

import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestForm;
import org.febit.libci.platform.runner.coordinator.model.job.JobRequestVO;
import org.febit.libci.platform.runner.coordinator.service.JobService;
import org.febit.libci.platform.runner.coordinator.service.RunnerAuthing;
import org.febit.libci.platform.runner.coordinator.util.IGitlabV4Api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Jobs")
@JsonApiMapping({
        IGitlabV4Api.API_PREFIX + "jobs/request"
})
@lombok.RequiredArgsConstructor
public class JobRequestApi implements IGitlabV4Api {

    private final JobService jobService;
    private final RunnerAuthing runnerAuthing;

    @Operation(description = "Requests job.")
    @PostMapping
    @ApiResponse(responseCode = "201", description = "Job assigned")
    @ApiResponse(responseCode = "204", description = "No job available")
    @Permissions.Runner
    public IResponse<JobRequestVO> request(
            @RequestBody @Valid JobRequestForm form
    ) {
        var job = jobService.request(runnerAuthing.verify(), form);
        return job != null
                ? created(job)
                : ok204();
    }
}
