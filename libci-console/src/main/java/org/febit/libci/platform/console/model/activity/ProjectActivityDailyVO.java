/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.activity;

import java.time.LocalDate;

@lombok.Getter
@lombok.Setter
public class ProjectActivityDailyVO {

    private LocalDate date;
    private int count;

    public static ProjectActivityDailyVO of(LocalDate date, int count) {
        var vo = new ProjectActivityDailyVO();
        vo.setDate(date);
        vo.setCount(count);
        return vo;
    }
}
