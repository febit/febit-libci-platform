/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.cache;

import lombok.experimental.UtilityClass;

@UtilityClass
public class JetCacheNames {

    public static final String ACCOUNT_AUTH = "account:auth:";

    public static final String AUTHING_SPACE_ROLE = "authing:space-role:";
    public static final String AUTHING_PROJECT_ROLE = "authing:project-role:";
    public static final String AUTHING_PROJECT_ID = "authing:project-id:domain:";

    public static final String ISSUED_CREDENTIAL_ACTIVE = "cache:issued-credential:active:";

    public static final String GIT_INSTANCE_API_BASE_URL_BY_ID = "cache:git-instance:api-base-url:by-id";
    public static final String GIT_INSTANCE_WEB_BASE_URL_BY_ID = "cache:git-instance:web-base-url:by-id";

    public static final String JOB_ATTEMPT_TRAIT = "cache:job-attempt:trait:";

    public static final String RUNNER_FETCH_CRITERIA = "cache:runner-fetch:criteria:";
}
