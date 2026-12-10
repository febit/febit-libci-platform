/*
  Paradigm sample · jOOQ DAO
  Related design: spec-libci-arch + database + jooq skill
  Placeholders: {{basePackage}}, {{appModule}}, {{idType}}; Xxx names the aggregate.
  Constraints:
  - Generated PO/Record/Table under jmodel are DDL projections; never edit them by hand.
  - Every read excludes soft-deleted rows. Writes set audit fields explicitly.
  - Keep conditions semantic here; Repository must not contain jOOQ DSL.
*/
package {{basePackage}}.{{appModule}}.repository.dao;

import org.febit.boot.auth.AuthSubject;
import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import {{basePackage}}.common.jooq.BaseReadWriteDao;
import {{basePackage}}.jmodel.po.XxxPO;
import {{basePackage}}.jmodel.record.XxxRecord;
import {{basePackage}}.jmodel.table.TXxx;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Repository
public class XxxDao extends BaseReadWriteDao<TXxx, XxxPO, {{idType}}, XxxRecord> {

    public XxxDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    @Override
    public XxxPO findById({{idType}} id) {
        return findBy(
                T.ID.eq(id),
                T.DELETED_AT.isNull()
        );
    }

    public List<XxxPO> listByIds(Collection<{{idType}}> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.ID.in(ids),
                T.DELETED_AT.isNull()
        );
    }

    public boolean existsByName(Long projectId, String name, @Nullable {{idType}} excludeId) {
        return existsBy(
                T.PROJECT_ID.eq(projectId),
                T.NAME.eq(name),
                T.DELETED_AT.isNull(),
                excludeId == null ? DSL.noCondition() : T.ID.ne(excludeId)
        );
    }

    public int updateBase(
            {{idType}} id,
            @Nullable String name,
            @Nullable String description,
            AuthSubject auth
    ) {
        var step = dsl().update(T)
                .set(T.UPDATED_AT, Instant.now())
                .set(T.UPDATED_BY, auth.identifier());
        if (name != null) {
            step.set(T.NAME, name);
        }
        if (description != null) {
            step.set(T.DESCRIPTION, description);
        }
        return step.where(
                T.ID.eq(id),
                T.DELETED_AT.isNull()
        ).execute();
    }

    public int deleteById({{idType}} id, AuthSubject auth) {
        return dsl().update(T)
                .set(T.DELETED_AT, Instant.now())
                .set(T.DELETED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }
}
