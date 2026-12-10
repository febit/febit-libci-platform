/*
  Paradigm sample · Single-aggregate Repository
  Related design: spec-libci-arch + spec-libci-arch-scaffold + domain/activities
  Placeholders: {{basePackage}}, {{appModule}}, {{idType}}; Xxx names the aggregate.
  Constraints:
  - Reads return PO/List<PO>/Page<PO>; VO assembly belongs to Assembler, never Repository.
  - No jOOQ DSL here. Writes use semantic DAO methods and publish inside their transaction.
  - Child-resource events use the PO's projectId, not the child entity id.
  - ObjectRef.of(id, label) requires no PO-specific overload in libci-common.
*/
package {{basePackage}}.{{appModule}}.repository;

import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.jspecify.annotations.Nullable;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import {{basePackage}}.common.activity.Activities;
import {{basePackage}}.common.domain.auth.AppAuth;
import {{basePackage}}.common.domain.operation.ObjectRef;
import {{basePackage}}.jmodel.po.XxxPO;
import {{basePackage}}.{{appModule}}.model.activity.data.XxxCreatedData;
import {{basePackage}}.{{appModule}}.model.activity.data.XxxUpdatedData;
import {{basePackage}}.{{appModule}}.model.XxxCreateForm;
import {{basePackage}}.{{appModule}}.model.XxxFilter;
import {{basePackage}}.{{appModule}}.model.XxxUpdateForm;
import {{basePackage}}.{{appModule}}.repository.dao.XxxDao;
import {{basePackage}}.{{appModule}}.util.XxxErrors;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class XxxRepo {

    private final XxxDao dao;
    private final AppAuth auth;
    private final Activities activities;

    public XxxPO require({{idType}} id) {
        return requireActive(id);
    }

    @Nullable
    public XxxPO findById({{idType}} id) {
        return dao.findById(id);
    }

    public List<XxxPO> list(XxxFilter filter) {
        return dao.listBy(filter);
    }

    public Page<XxxPO> search(Pagination page, XxxFilter filter) {
        return dao.page(page, filter);
    }

    @Transactional(rollbackFor = Exception.class)
    public XxxPO create(XxxCreateForm form) {
        XxxErrors.XXX_NAME_CONFLICT.whenFalse(
                !dao.existsByName(form.getProjectId(), form.getName(), null),
                "Xxx name conflict: {0}", form.getName()
        );
        var po = new XxxPO();
        po.setProjectId(form.getProjectId());
        po.setOwnerId(form.getOwnerId());
        po.setName(form.getName());
        po.setPath(form.getPath());
        po.setDescription(form.getDescription());
        po.created(auth);
        dao.insert(po);
        activities.publish(XxxCreatedData.builder()
                .name(po.getName())
                .toEvent(po.getProjectId(), ObjectRef.of(po.getId(), po.getName()))
        );
        return po;
    }

    @Transactional(rollbackFor = Exception.class)
    public void update({{idType}} id, XxxUpdateForm form) {
        var po = requireActive(id);
        XxxErrors.XXX_NAME_CONFLICT.whenFalse(
                !dao.existsByName(po.getProjectId(), form.getName(), id),
                "Xxx name conflict: {0}", form.getName()
        );
        XxxErrors.XXX_NOT_FOUND.whenFalse(
                dao.updateBase(id, form.getName(), form.getDescription(), auth) > 0,
                "Xxx not found: {0}", id
        );
        activities.publish(XxxUpdatedData.builder()
                .name(form.getName())
                .toEvent(po.getProjectId(), ObjectRef.of(po.getId(), po.getName()))
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteById({{idType}} id) {
        var po = requireActive(id);
        XxxErrors.XXX_NOT_FOUND.whenFalse(
                dao.deleteById(id, auth) > 0,
                "Xxx not found: {0}", id
        );
    }

    private XxxPO requireActive({{idType}} id) {
        var po = dao.findById(id);
        XxxErrors.XXX_NOT_FOUND.whenNull(po, "Xxx not found: {0}", id);
        assert po != null;
        return po;
    }
}
