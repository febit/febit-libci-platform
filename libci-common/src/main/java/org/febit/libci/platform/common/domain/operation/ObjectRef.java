/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.operation;

import org.febit.libci.platform.jmodel.po.AccountPO;
import org.febit.libci.platform.jmodel.po.CiVariablePO;
import org.febit.libci.platform.jmodel.po.GitInstancePO;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.po.ProjectPO;
import org.febit.libci.platform.jmodel.po.ProjectSpacePO;
import org.febit.libci.platform.jmodel.po.RunnerPO;

import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Label is a write-time snapshot, persisted as-is and never re-queried.
 */
public record ObjectRef(
        @Nullable String id,
        @Nullable String label
) {

    public static ObjectRef of(@Nullable String id, @Nullable String label) {
        return new ObjectRef(id, label);
    }

    public static ObjectRef of(@Nullable Number id, @Nullable String label) {
        return new ObjectRef(id == null ? null : id.toString(), label);
    }

    public static ObjectRef of(@Nullable UUID id, @Nullable String label) {
        return new ObjectRef(id == null ? null : id.toString(), label);
    }

    public static ObjectRef of(PipelinePO po) {
        return new ObjectRef(String.valueOf(po.getId()), "#" + po.getIid());
    }

    public static ObjectRef of(ProjectPO po) {
        return new ObjectRef(String.valueOf(po.getId()), po.getName());
    }

    public static ObjectRef of(CiVariablePO po) {
        return new ObjectRef(String.valueOf(po.getId()), po.getKey());
    }

    public static ObjectRef of(GitRepoPO po) {
        return new ObjectRef(po.getId().toString(), po.getName());
    }

    public static ObjectRef of(RunnerPO po) {
        return new ObjectRef(po.getId().toString(), po.getName());
    }

    public static ObjectRef of(AccountPO po) {
        return new ObjectRef(String.valueOf(po.getId()), po.getUsername());
    }

    public static ObjectRef of(GitInstancePO po) {
        return new ObjectRef(po.getId().toString(), po.getName());
    }

    public static ObjectRef of(ProjectSpacePO po) {
        return new ObjectRef(String.valueOf(po.getId()), po.getName());
    }
}
