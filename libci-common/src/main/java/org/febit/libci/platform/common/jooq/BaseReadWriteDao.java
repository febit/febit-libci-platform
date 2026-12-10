/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.jooq;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.febit.common.jooq.BaseDao;
import org.febit.common.jooq.IEntity;
import org.febit.common.jooq.IInsertDao;
import org.febit.common.jooq.IQueryDao;
import org.febit.common.jooq.ITable;
import org.febit.common.jooq.IUpdateDao;
import org.febit.lang.util.TypeParameters;
import org.jooq.Configuration;
import org.jooq.UpdatableRecord;

import java.util.Objects;

@SuppressWarnings({
        "java:S119"
})
public abstract class BaseReadWriteDao<
        TB extends ITable<R, ID>, PO extends IEntity<ID>, ID, R extends UpdatableRecord<R>>
        extends BaseDao<TB, PO, R>
        implements IQueryDao<TB, PO, ID, R>,
        IInsertDao<TB, PO, ID, R>,
        IUpdateDao<TB, PO, ID, R> {

    private final Class<ID> pkType;

    @SuppressWarnings("unchecked")
    @SuppressFBWarnings({
            "NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE"
    })
    protected BaseReadWriteDao(Configuration conf) {
        super(conf);
        var typeOfPk = (Class<ID>) TypeParameters.resolve(getClass(), BaseReadWriteDao.class, 2);
        Objects.requireNonNull(typeOfPk);
        this.pkType = typeOfPk;
    }

    protected Class<ID> pkType() {
        return pkType;
    }
}
