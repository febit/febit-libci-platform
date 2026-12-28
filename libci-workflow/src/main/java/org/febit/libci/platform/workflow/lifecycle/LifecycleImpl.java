/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.libci.platform.workflow.contract.state.JobStateSpec;
import org.febit.libci.platform.workflow.contract.state.PipelineStateSpec;
import org.febit.libci.platform.workflow.contract.state.StageStateSpec;

record LifecycleImpl<
        P extends PipelineStateSpec,
        S extends StageStateSpec,
        J extends JobStateSpec>(
        JobLifecycle<P, S, J> job,
        PipelineLifecycle<P, S, J> pipeline
) implements Lifecycle<P, S, J> {
}
