/*
  Paradigm sample · Backend layers · Domain enums (Valued + @JsonValue)
  Related design: coding-java + spec-libci-arch + domain/enum-dictionary
  Nature: real reference Java skeleton (Xxx is a placeholder entity)
  Key points:
  - Implements Valued<T>, holding the business code value; serialization emits only the code
    (@JsonValue on the value field), not the enum name
  - Enum switch must not add default (exhaustive means all branches)
  - The frontend consumes it via @/components/meta/enums + EnumSelect; value is the
    frontend/backend protocol code, never use ordinal
*/
package

{{basePackage}}.common.domain.xxx;

import com.fasterxml.jackson.annotation.JsonValue;
import org.febit.lang.Valued;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum XxxStatus implements Valued<String> {

    WAITING("waiting"),
    RUNNING("running"),
    SUCCESS("success"),
    FAILED("failed"),
    ;

    @JsonValue
    private final String value;

    public boolean isTerminal() {
        return switch (this) {
            case WAITING, RUNNING -> false;
            case SUCCESS, FAILED -> true;
        };
    }
}
