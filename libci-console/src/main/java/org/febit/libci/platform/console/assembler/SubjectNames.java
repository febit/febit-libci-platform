/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.util.Maps;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.auth.SubjectIds;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.console.repository.dao.AccountDao;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static org.febit.lang.util.Defaults.nvl;

@Service
@RequiredArgsConstructor
public class SubjectNames {

    private final AccountDao accountDao;

    @Nullable
    public String displayName(@Nullable String identity) {
        if (identity == null || identity.isBlank()) {
            return null;
        }
        return displayNames(List.of(identity)).get(identity);
    }

    public Map<String, String> displayNames(Collection<String> identities) {
        var distinct = identities.stream()
                .filter(Objects::nonNull)
                .filter(s -> !s.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (distinct.isEmpty()) {
            return Map.of();
        }
        var accountIds = distinct.stream()
                .map(SubjectIds::parse)
                .filter(Objects::nonNull)
                .filter(parsed -> isAccountScope(parsed.scope()))
                .map(parsed -> parseLong(parsed.code()))
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        var accountNameById = HashMap.<Long, String>newHashMap(accountIds.size());
        if (!accountIds.isEmpty()) {
            for (var account : accountDao.findByIds(accountIds)) {
                var name = account.getDisplayName();
                if (name != null) {
                    accountNameById.put(account.getId(), name);
                }
            }
        }
        return Maps.compute(distinct, identity -> resolve(identity, accountNameById));
    }

    private static String resolve(String identity, Map<Long, String> accountNameById) {
        var parsed = SubjectIds.parse(identity);
        if (parsed == null) {
            return identity;
        }
        if (isAccountScope(parsed.scope())) {
            var id = parseLong(parsed.code());
            if (id == null) {
                return parsed.code();
            }
            var name = accountNameById.get(id);
            return nvl(name, identity);
        }
        return switch (parsed.scope()) {
            case "git_webhook" -> parsed.code();
            case "internal" -> "Internal Service";
            case "runner", "runner_job" -> "Runner #" + parsed.code();
            default -> identity;
        };
    }

    private static boolean isAccountScope(String scope) {
        var kind = SubjectKind.find(scope);
        return kind != null && kind.isAccount();
    }

    @Nullable
    private static Long parseLong(String value) {
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
