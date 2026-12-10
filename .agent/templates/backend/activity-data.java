/*
  Paradigm sample · Project activity data
  Related design: domain/activities
  Placeholders: {{basePackage}}, {{appModule}}, {{createdActivityType}}, {{updatedActivityType}}; Xxx names the aggregate.
  Constraints:
  - Reuse an existing ProjectActivityType whose object/action/outcome/severity match the event.
  - Data contains display metadata only: never variable values, tokens, or passwords.
  - Copy each public record to its own file under model/activity/data.
*/
package {{basePackage}}.{{appModule}}.model.activity.data;

import lombok.extern.jackson.Jacksonized;

import {{basePackage}}.common.activity.ProjectActivityDataBuilder;
import {{basePackage}}.common.domain.activity.ProjectActivityData;
import {{basePackage}}.common.domain.activity.ProjectActivityType;

@Jacksonized
@lombok.Builder(builderClassName = "Builder")
public record XxxCreatedData(
        @lombok.NonNull String name
) implements ProjectActivityData {

    @Override
    public ProjectActivityType type() {
        return ProjectActivityType.{{createdActivityType}};
    }

    public static class Builder implements ProjectActivityDataBuilder {
    }
}

/*
  Copy to model/activity/data/XxxUpdatedData.java:

  package {{basePackage}}.{{appModule}}.model.activity.data;

  import lombok.extern.jackson.Jacksonized;
  import {{basePackage}}.common.activity.ProjectActivityDataBuilder;
  import {{basePackage}}.common.domain.activity.ProjectActivityData;
  import {{basePackage}}.common.domain.activity.ProjectActivityType;

  @Jacksonized
  @lombok.Builder(builderClassName = "Builder")
  public record XxxUpdatedData(
          @lombok.NonNull String name
  ) implements ProjectActivityData {

      @Override
      public ProjectActivityType type() {
          return ProjectActivityType.{{updatedActivityType}};
      }

      public static class Builder implements ProjectActivityDataBuilder {
      }
  }
*/
