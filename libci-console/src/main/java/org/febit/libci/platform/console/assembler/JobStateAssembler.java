/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.workflow.contract.model.JobStateVO;

import java.util.List;

@Service
public class JobStateAssembler {

    public JobStateVO vo(JobAttemptPO po) {
        return JobStateVO.of(po);
    }

    public List<JobStateVO> vo(List<JobAttemptPO> pos) {
        return Lists.collect(pos, JobStateVO::of);
    }
}
