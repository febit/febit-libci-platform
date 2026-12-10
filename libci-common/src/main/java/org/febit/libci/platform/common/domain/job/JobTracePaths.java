/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.job;

import lombok.experimental.UtilityClass;

import java.nio.file.Path;

/**
 * On-disk layout of a job trace, shared by the writer (runner-coordinator) and the reader (console): the two must
 * change together, so neither may build the path itself.
 */
@UtilityClass
public class JobTracePaths {

    public static Path of(Path storeDir, long pipelineId, long jobIid, int attempt) {
        return storeDir.resolve(String.valueOf(pipelineId)).resolve(jobIid + "-" + attempt + ".log");
    }
}
