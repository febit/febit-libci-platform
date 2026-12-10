/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import org.febit.boot.util.AuthErrors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.auth.BotTokenGenerator;
import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.AuthAttrs;
import org.febit.libci.platform.common.domain.auth.BotTokenVO;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialIssuance;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialSubjectType;
import org.febit.libci.platform.common.domain.operation.ObjectRef;
import org.febit.libci.platform.console.config.BotTokensProps;
import org.febit.libci.platform.console.model.audit.data.BotTokenIssuedData;
import org.febit.libci.platform.console.repository.AccountRepo;

import java.time.Instant;

@Component
@lombok.RequiredArgsConstructor
public class BotTokenGeneratorImpl implements BotTokenGenerator {

    private final BotTokensProps props;
    private final AuthTokenCodec tokenCodec;
    private final AccountRepo accountRepo;
    private final Audits audits;
    private final IssuedCredentialRegistry registry;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BotTokenVO forBot(Long botId) {
        var account = accountRepo.require(botId);
        if (AccountKind.BOT != account.getKind()) {
            throw AuthErrors.FORBIDDEN
                    .exception("Account {0} is not a bot account", botId);
        }
        if (!account.getStatus().canAuthenticate()) {
            throw AuthErrors.FORBIDDEN
                    .exception("Bot account {0} cannot authenticate in status {1}", botId, account.getStatus());
        }
        var expireAt = Instant.now().plusSeconds(props.expireSeconds());
        var displayName = account.getDisplayName();
        var name = displayName == null || displayName.isBlank()
                ? account.getUsername()
                : displayName;
        var credentialId = registry.nextId();
        var authed = AppAuthImpl.ofBot(account.getId(),
                b -> b.displayName(name)
                        .attrs(AuthAttrs.builder().credentialId(credentialId).build()));
        var token = tokenCodec.generate(authed, expireAt);
        registry.register(credentialId, IssuedCredentialIssuance.builder()
                .subjectType(IssuedCredentialSubjectType.ACCOUNT)
                .subjectId(String.valueOf(account.getId()))
                .scopeType(IssuedCredentialScope.ACCOUNT)
                .scopeId(String.valueOf(account.getId()))
                .name(name)
                .expiresAt(expireAt)
                .signingKeyId(tokenCodec.signingKeyIdOf(token))
                .build());
        audits.publishAfterCommit(BotTokenIssuedData.builder()
                .username(account.getUsername())
                .toEvent(ObjectRef.of(account))
        );
        return BotTokenVO.builder()
                .id(account.getId())
                .token(token)
                .tokenExpiresAt(expireAt)
                .build();
    }
}
