/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.test.db;

import org.febit.common.jooq.IDao;
import org.febit.lang.jackson.JacksonCodec;
import org.febit.lang.jackson.JacksonCodecImpl;
import org.febit.lang.util.TypeParameters;
import org.jooq.Field;
import org.jooq.Table;
import org.jooq.TableRecord;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import org.febit.libci.platform.common.util.Millis;
import org.febit.libci.platform.common.util.Uuid7;

import lombok.experimental.UtilityClass;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@UtilityClass
public class SeedData {

    private static final JacksonCodec CODEC = JacksonCodecImpl.ofStandard(
            JsonMapper.builder(),
            builder -> builder.enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
    );

    public static <TB extends Table<R>, PO, R extends TableRecord<R>> PO insertOne(
            IDao<TB, PO, R> dao, String json) {
        var row = CODEC.parse(json, poType(dao));
        insert(dao, row);
        return row;
    }

    public static <TB extends Table<R>, PO, R extends TableRecord<R>> List<PO> insertAll(
            IDao<TB, PO, R> dao, String json) {
        List<PO> rows = CODEC.parseToList(json, poType(dao));
        rows.forEach(row -> insert(dao, row));
        return rows;
    }

    @SuppressWarnings("unchecked")
    public static <TB extends Table<R>, PO, R extends TableRecord<R>> void insert(IDao<TB, PO, R> dao, PO po) {
        var record = dao.conf().dsl().newRecord(dao.table(), po);
        var createdAtField = (Field<Instant>) record.field("created_at");
        var createdAt = createdAtField == null ? null : record.get(createdAtField);
        if (createdAt == null) {
            createdAt = Millis.now();
        }
        for (int i = 0; i < record.size(); i++) {
            var field = record.field(i);
            if (record.get(i) != null || field == null || field.getDataType().nullable()) {
                continue;
            }
            var name = field.getName();
            if ("created_at".equals(name) && field.getType() == Instant.class) {
                record.set((Field<Instant>) field, createdAt);
            } else if ("id".equals(name) && field.getType() == UUID.class) {
                record.set((Field<UUID>) field, Uuid7.next(createdAt));
            } else {
                record.touched(i, false);
            }
        }
        record.insert();
        record.into(po);
    }

    private static <TB extends Table<R>, PO, R extends TableRecord<R>> Class<PO> poType(IDao<TB, PO, R> dao) {
        Class<PO> type = TypeParameters.resolve(dao.getClass(), IDao.class, 1);
        if (type == null) {
            throw new IllegalArgumentException(
                    "Cannot resolve PO type from DAO " + dao.getClass().getName());
        }
        return type;
    }
}
