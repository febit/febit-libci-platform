/*
  Paradigm sample · Backend layers · Error definitions (*Errors enum)
  Related design: coding-java + spec-libci-arch
  Nature: real reference Java skeleton (Xxx is a placeholder entity)
  Constraints:
  - Use a module-owned enum such as XxxErrors; do not redeclare the existing ConsoleErrors type.
  - Throw with XxxErrors.X.exception("msg {0}", arg); placeholders use MessageFormat syntax.
  - Errors that need auditing (conflict/business rejection) pass Logger.INFO explicitly.
*/
package

{{basePackage}}.{{appModule}}.util;

import org.febit.boot.util.IErrors;
import org.febit.lang.Logger;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum XxxErrors implements IErrors {

    XXX_NOT_FOUND(404),
    XXX_ACCESS_DENIED(403),
    XXX_NAME_CONFLICT(409, Logger.INFO),
    XXX_INTERNAL(500),
    ;

    private final int status;
    private final Logger logger;

    XxxErrors(int status) {
        this(status, Logger.DEBUG);
    }
}
