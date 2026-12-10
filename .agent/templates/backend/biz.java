/*
  Paradigm sample · Biz orchestration
  Related design: spec-libci-arch + reliability
  Placeholders: {{basePackage}}, {{appModule}}; Xxx names the aggregate.
  Constraints:
  - Biz takes outward contracts, prepares inputs, logs, and delegates to domain lifecycle/service.
  - No @Transactional here. Do not catch BusinessException as an internal failure; its status/code
    must reach the caller unchanged. Unexpected failures propagate to the global error handler.
*/
package {{basePackage}}.{{appModule}}.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.febit.lang.protocol.IResponse;
import org.springframework.stereotype.Service;

import {{basePackage}}.common.domain.stub.JobAttemptStub;
import {{basePackage}}.workflow.lifecycle.JobLifecycle;

@Slf4j
@Service
@RequiredArgsConstructor
public class XxxBiz {

    private final JobLifecycle jobLifecycle;

    public IResponse<Void> cancel(JobAttemptStub stub, String reason) {
        log.info("[Biz] Cancel requested stub={}", stub);
        var result = jobLifecycle.cancel(stub, reason);
        if (!result.isSuccess()) {
            return result.cleanData();
        }
        return IResponse.ok();
    }
}
