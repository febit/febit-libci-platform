/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import lombok.experimental.UtilityClass;

@UtilityClass
public class FieldLimits {

    public static final int MAX_NAME_LENGTH = 120;

    public static final int MAX_DESC_LENGTH = 240;

    public static final int MAX_SLUG_LENGTH = 120;

    public static final int MAX_NAMESPACE_LENGTH = 64;

    public static final int MAX_RUNNER_DESC_LENGTH = 1000;

    public static final int MAX_RUNNER_TAG_COUNT = 100;

    public static final int MAX_GIT_URL_LENGTH = 240;

    public static final int MAX_CMDB_UID_LENGTH = 64;

    public static final int MAX_GIT_INSTANCE_URL_LENGTH = 120;

    public static final int MAX_GIT_ADMIN_USERNAME_LENGTH = 128;

    public static final int MAX_OAUTH_CLIENT_ID_LENGTH = 128;

    public static final int MAX_CREDENTIAL_SECRET_LENGTH = 512;

    public static final int MAX_WEBHOOK_NAME_LENGTH = 64;

    public static final int MAX_ACCOUNT_NAME_LENGTH = 64;

    public static final int MAX_CI_VARIABLE_KEY_LENGTH = 255;

    public static final int MAX_CI_VARIABLE_VALUE_LENGTH = 8192;

    public static final int MAX_AUTH_TOKEN_LENGTH = 2048;

    public static final long MAX_ECMA_SAFE_LONG = 9_007_199_254_740_991L;

}
