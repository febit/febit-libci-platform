/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategory;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoData;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;
import org.febit.libci.platform.common.systeminfo.SystemInfoProvider;
import org.febit.libci.platform.console.config.AvatarProps;
import org.febit.libci.platform.console.config.BotTokensProps;
import org.febit.libci.platform.console.config.JobTraceProps;
import org.febit.libci.platform.console.config.LocalStorageProps;
import org.febit.libci.platform.console.config.UserLoginProps;

import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.stream.Stream;

@Order(SystemInfoProvider.ORDER_BUSINESS)
@Component
@lombok.RequiredArgsConstructor
public class BusinessInfoProvider implements SystemInfoProvider {

    private final UserLoginProps userLoginProps;
    private final BotTokensProps botTokensProps;
    private final JobTraceProps jobTraceProps;
    private final AvatarProps avatarProps;
    private final LocalStorageProps localStorageProps;

    @Override
    public Stream<SystemInfoCategoryVO> categories() {
        return Stream.of(
                SystemInfoCategoryVO.of(TokenInfo.builder()
                        .loginTokenExpireSeconds(userLoginProps.tokenExpireSeconds())
                        .botTokenExpireSeconds(botTokensProps.expireSeconds())
                        .build()
                ),
                SystemInfoCategoryVO.of(LocalStorageInfo.builder()
                        .rootDir(localStorageProps.rootDir())
                        .build()
                ),
                SystemInfoCategoryVO.of(JobTraceInfo.builder()
                        .storeDir(jobTraceProps.storeDir())
                        .sliceInterval(Duration.ofMillis(jobTraceProps.sliceIntervalMillis()))
                        .build()
                ),
                SystemInfoCategoryVO.of(AvatarsInfo.builder()
                        .storeDir(avatarProps.storeDir())
                        .uploadMax(avatarProps.uploadMax())
                        .sourceMaxEdge(avatarProps.sourceMaxEdge())
                        .originalMaxEdge(avatarProps.originalMaxEdge())
                        .build()
                )
        );
    }

    @SystemInfoCategory(key = "business-tokens", title = "Tokens", sensitivity = SystemInfoSensitivity.INTERNAL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record TokenInfo(
            Integer loginTokenExpireSeconds,
            @Nullable Integer botTokenExpireSeconds,
            @Nullable Integer runnerTokenExpireSeconds,
            @Nullable Integer jobTokenExpireSeconds
    ) implements SystemInfoData {
    }

    @SystemInfoCategory(key = "business-job-trace", title = "Job Trace", sensitivity = SystemInfoSensitivity.INTERNAL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record JobTraceInfo(
            String storeDir,
            Duration sliceInterval
    ) implements SystemInfoData {
    }

    @SystemInfoCategory(key = "business-avatars", title = "Avatars", sensitivity = SystemInfoSensitivity.INTERNAL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record AvatarsInfo(
            String storeDir,
            DataSize uploadMax,
            int sourceMaxEdge,
            int originalMaxEdge
    ) implements SystemInfoData {
    }

    @SystemInfoCategory(key = "business-local-storage", title = "Local Storage", sensitivity = SystemInfoSensitivity.INTERNAL)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record LocalStorageInfo(
            String rootDir
    ) implements SystemInfoData {
    }
}
