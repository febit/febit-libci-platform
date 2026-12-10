/*
  Paradigm sample · Sort whitelist
  Related design: spec-libci-arch + database
  Placeholders: {{basePackage}}, {{appModule}}, {{idType}}; Xxx names the aggregate.
  Only fields mapped with @CriterionMapping are sortable; frontend sort keys use these field names.
*/
package {{basePackage}}.{{appModule}}.model;

import org.febit.common.jooq.annotation.CriterionMapping;

import {{basePackage}}.jmodel.table.TXxx;

import java.time.Instant;

@lombok.Getter
public class XxxOrderMapping {

    @CriterionMapping(TXxx.Columns.ID)
    private {{idType}} id;
    @CriterionMapping(TXxx.Columns.NAME)
    private String name;
    @CriterionMapping(TXxx.Columns.CREATED_AT)
    private Instant createdAt;
    @CriterionMapping(TXxx.Columns.UPDATED_AT)
    private Instant updatedAt;
}
