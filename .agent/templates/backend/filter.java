/*
  Paradigm sample · SearchForm filter
  Related design: validation + spec-libci-arch
  Placeholders: {{basePackage}}, {{appModule}}; Xxx names the aggregate.
  Constraints:
  - SearchForm static annotations are inherited; jooq annotations are imported explicitly.
  - @OrderMappingBy limits sorting to XxxOrderMapping fields.
  - accessBy is server-set and hidden; apply must append Sql.hasProjectAccess for child rows.
  - Text/keyword limits reuse the field's FieldLimits constant.
*/
package {{basePackage}}.{{appModule}}.model;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.annotation.Contains;
import org.febit.common.jooq.annotation.Equals;
import org.febit.common.jooq.annotation.GreaterThan;
import org.febit.common.jooq.annotation.In;
import org.febit.common.jooq.annotation.IsNotNull;
import org.febit.common.jooq.annotation.LessThan;
import org.febit.common.jooq.annotation.OrderMappingBy;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jspecify.annotations.Nullable;

import {{basePackage}}.common.domain.xxx.XxxStatus;
import {{basePackage}}.common.validation.FieldLimits;
import {{basePackage}}.jmodel.table.TXxx;
import {{basePackage}}.{{appModule}}.repository.dao.Sql;

import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;

@lombok.Getter
@lombok.Setter
@OrderMappingBy(XxxOrderMapping.class)
public class XxxFilter implements SearchForm {

    @Nullable
    @Hidden
    @IsNotNull(TXxx.Columns.DELETED_AT)
    private final Boolean isDeleted = Boolean.FALSE;

    @Nullable
    @Positive
    @Equals(TXxx.Columns.PROJECT_ID)
    private Long projectId;

    @Nullable
    @In(TXxx.Columns.STATUS)
    private List<XxxStatus> statuses;

    @Nullable
    @Size(max = FieldLimits.MAX_NAME_LENGTH)
    @Contains(TXxx.Columns.NAME)
    private String q;

    @Nullable
    @GreaterThan(TXxx.Columns.CREATED_AT)
    private Instant from;

    @Nullable
    @LessThan(TXxx.Columns.CREATED_AT)
    private Instant to;

    @Nullable
    @Hidden
    private Long accessBy;

    @Override
    public void apply(DSLContext dsl, Consumer<Condition> consumer) {
        if (accessBy == null) {
            return;
        }
        consumer.accept(Sql.hasProjectAccess(dsl, TXxx.XXX.PROJECT_ID, accessBy));
    }
}
