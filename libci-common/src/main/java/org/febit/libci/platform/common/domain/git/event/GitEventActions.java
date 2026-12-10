/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git.event;

import lombok.experimental.UtilityClass;

@UtilityClass
class GitEventActions {

    static final String PUSH = "push";
    static final String TAG_CREATED = "tag_created";
    static final String TAG_REMOVED = "tag_removed";
    static final String MERGE_REQUEST_OPENED = "merge_request_opened";
    static final String MERGE_REQUEST_UPDATED = "merge_request_updated";
    static final String MERGE_REQUEST_MERGED = "merge_request_merged";
    static final String COMMAND = "command";
}
