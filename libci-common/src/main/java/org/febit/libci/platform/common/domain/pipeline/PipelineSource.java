/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.pipeline;

import com.fasterxml.jackson.annotation.JsonValue;
import org.febit.lang.Valued;
import org.febit.lang.util.Maps;

import java.util.Map;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum PipelineSource implements Valued<String> {
    API("api", "For pipelines triggered by the pipelines API."),
    CHAT("chat", "For pipelines created by using a GitLab ChatOps command."),
    EXTERNAL("external", "When you use CI services other than GitLab."),
    EXTERNAL_PULL_REQUEST_EVENT("external_pull_request_event", "When an external pull request on GitHub is created or updated."),
    MERGE_REQUEST_EVENT("merge_request_event", """
            For pipelines created when a merge request is created or updated.\
             Required to enable merge request pipelines, merged results pipelines, and merge trains."""),
    ONDEMAND_DAST_SCAN("ondemand_dast_scan", "For DAST on-demand scan pipelines."),
    ONDEMAND_DAST_VALIDATION("ondemand_dast_validation", "For DAST on-demand validation pipelines"),
    PARENT_PIPELINE("parent_pipeline", "For child pipelines triggered by a parent pipeline."
            + " Use this pipeline source in the child pipeline configuration so that it can be triggered by the parent pipeline."),
    PIPELINE("pipeline", "For multi-project pipelines."),
    PUSH("push", "For pipelines triggered by a Git push event, including for branches and tags."),
    SCHEDULE("schedule", "For scheduled pipelines."),
    SECURITY_ORCHESTRATION_POLICY("security_orchestration_policy", "For scheduled scan pipeline policies pipelines."),
    TRIGGER("trigger", "For pipelines created by using a trigger token."),
    WEB("web", "For pipelines created by selecting New pipeline in the GitLab UI, from the project’s Build > Pipelines section."),
    WEBIDE("webide", "For pipelines created by using the Web IDE."),
    ;

    private static final Map<String, PipelineSource> MAPPING = Maps.mappingMultiKeys(
            values(),
            PipelineSource::name,
            PipelineSource::getValue
    );

    @JsonValue
    private final String value;
    private final String description;

    public static PipelineSource of(String value) {
        var result = MAPPING.get(value);
        if (result == null) {
            throw new IllegalArgumentException("Unknown pipeline source: " + value);
        }
        return result;
    }
}
