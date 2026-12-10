/*
  Paradigm sample · Service orchestration
  Related design: spec-libci-arch + spec-libci-arch-scaffold
  Placeholders: {{basePackage}}, {{appModule}}, {{idType}}; Xxx names the aggregate.
  Constraints:
  - Console Service methods currently accept Form objects directly; Biz handles action-oriented orchestration.
  - @Transactional is only for multi-step writes across Repos; single-Repo writes keep
    their transaction in Repository. Biz never declares the transaction.
*/
package {{basePackage}}.{{appModule}}.service;

import {{basePackage}}.jmodel.po.XxxPO;
import {{basePackage}}.{{appModule}}.model.XxxCreateForm;
import {{basePackage}}.{{appModule}}.model.XxxUpdateForm;
import {{basePackage}}.{{appModule}}.repository.XxxMemberRepo;
import {{basePackage}}.{{appModule}}.repository.XxxRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class XxxService {

    private final XxxRepo repo;
    private final XxxMemberRepo memberRepo;

    @Transactional(rollbackFor = Exception.class)
    public XxxPO create(XxxCreateForm form) {
        var po = repo.create(form);
        addOwner(po);
        return po;
    }

    public void update({{idType}} id, XxxUpdateForm form) {
        repo.update(id, form);
    }

    private void addOwner(XxxPO po) {
        memberRepo.addOwner(po.getProjectId(), po.getOwnerId());
    }
}
