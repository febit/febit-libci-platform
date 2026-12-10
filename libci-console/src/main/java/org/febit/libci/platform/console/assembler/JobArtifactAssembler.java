/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.model.artifact.JobArtifactVO;
import org.febit.libci.platform.jmodel.po.JobArtifactPO;

import java.util.List;

@Service
public class JobArtifactAssembler {

    public JobArtifactVO vo(JobArtifactPO po) {
        return JobArtifactVO.of(po);
    }

    public List<JobArtifactVO> vo(List<JobArtifactPO> pos) {
        return Lists.collect(pos, JobArtifactVO::of);
    }
}
