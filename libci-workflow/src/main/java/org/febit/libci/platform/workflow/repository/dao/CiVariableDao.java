/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.jooq.Condition;
import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.ci.CiVariableKind;
import org.febit.libci.platform.common.domain.ci.CiVariableScope;
import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.jmodel.po.CiVariablePO;
import org.febit.libci.platform.jmodel.record.CiVariableRecord;
import org.febit.libci.platform.jmodel.table.TCiVariable;

import java.util.Arrays;
import java.util.List;

@Repository
public class CiVariableDao extends BaseQueryDao<TCiVariable, CiVariablePO, Long, CiVariableRecord> {

    public CiVariableDao(Configuration conf) {
        super(conf);
    }

    public List<CiVariablePO> listForJob(String namespace, Long projectId, Long repoId) {
        var scopes = Arrays.stream(CiVariableScope.values())
                .map(scope -> scopeCondition(scope, projectId, repoId))
                .toArray(Condition[]::new);
        return listBy(
                T.KIND.in(CiVariableKind.ENV, CiVariableKind.FILE),
                T.NAMESPACE.eq(namespace),
                T.DELETED_AT.isNull(),
                DSL.or(scopes)
        );
    }

    private Condition scopeCondition(CiVariableScope scope, Long projectId, Long repoId) {
        return switch (scope) {
            case SYSTEM -> T.SCOPE.eq(scope);
            case PROJECT -> DSL.and(T.SCOPE.eq(scope), T.PROJECT_ID.eq(projectId));
            case GIT_REPO -> DSL.and(T.SCOPE.eq(scope), T.GIT_REPO_ID.eq(repoId));
        };
    }

}
