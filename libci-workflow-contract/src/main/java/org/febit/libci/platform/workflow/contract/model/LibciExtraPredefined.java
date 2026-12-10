/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import org.febit.libci.core.variable.IDefined;
import org.febit.libci.core.variable.VarDefinedPhase;

import lombok.experimental.Accessors;

import static org.febit.libci.core.variable.VarDefinedPhase.PREDEFINED_SYS;

@Accessors(fluent = true)
@lombok.RequiredArgsConstructor
public enum LibciExtraPredefined implements IDefined {

    LIBCI_BUILD_TIMEOUT(PREDEFINED_SYS),
    LIBCI_VAR_NAMESPACE(PREDEFINED_SYS),
    LIBCI_EVENT_ID(PREDEFINED_SYS),
    LIBCI_PROJECT_ID(PREDEFINED_SYS),

    LIBCI_GIT_REPO_ID(PREDEFINED_SYS),
    LIBCI_GIT_REPO_CMDB_UID(PREDEFINED_SYS),
    LIBCI_GIT_ROOT_NAMESPACE_ID(PREDEFINED_SYS),
    LIBCI_GIT_ORG_ID(PREDEFINED_SYS),
    LIBCI_GIT_ORG_NAME(PREDEFINED_SYS),
    LIBCI_GIT_INSTANCE_ID(PREDEFINED_SYS),
    LIBCI_GIT_INSTANCE_PRODUCT(PREDEFINED_SYS),
    LIBCI_GIT_INSTANCE_SLUG(PREDEFINED_SYS),
    LIBCI_GIT_INSTANCE_NAME(PREDEFINED_SYS),
    LIBCI_GIT_INSTANCE_WEB_BASE_URL(PREDEFINED_SYS),
    LIBCI_GIT_INSTANCE_API_BASE_URL(PREDEFINED_SYS),
    LIBCI_GIT_INSTANCE_REPO_BASE_URL_SSH(PREDEFINED_SYS),
    LIBCI_GIT_INSTANCE_REPO_BASE_URL_HTTP(PREDEFINED_SYS),
    LIBCI_GIT_INSTANCE_REPO_BASE_URL_HTTPS(PREDEFINED_SYS),
    LIBCI_GIT_INSTANCE_CMDB_UID(PREDEFINED_SYS),
    LIBCI_GIT_DEPTH(PREDEFINED_SYS),
    ;

    @lombok.Getter
    private final VarDefinedPhase phase;

}
