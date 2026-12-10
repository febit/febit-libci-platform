/*
  Paradigm sample · Web / API entry layer
  Related design: spec-libci-arch + spec-libci-arch-scaffold
  Placeholders: {{basePackage}}, {{appModule}}, {{idType}}; Xxx names the aggregate.
  Constraints:
  - Single-aggregate CRUD/read calls Repository; cross-aggregate commands call Service.
  - Repository returns PO; Assembler.vo(...) owns conversion and reference filling.
  - Call resource ensure first; set accessBy before list/search; never inject DAO.
*/
package {{basePackage}}.{{appModule}}.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import {{basePackage}}.common.auth.Permissions;
import {{basePackage}}.common.domain.access.XxxAccess;
import {{basePackage}}.common.domain.auth.AppAuth;
import {{basePackage}}.common.web.JsonApiMapping;
import {{basePackage}}.{{appModule}}.assembler.XxxAssembler;
import {{basePackage}}.{{appModule}}.assembler.XxxMembershipAssembler;
import {{basePackage}}.{{appModule}}.auth.XxxAuthing;
import {{basePackage}}.{{appModule}}.model.XxxCreateForm;
import {{basePackage}}.{{appModule}}.model.XxxFilter;
import {{basePackage}}.{{appModule}}.model.lite.XxxLiteVO;
import {{basePackage}}.{{appModule}}.model.XxxUpdateForm;
import {{basePackage}}.{{appModule}}.model.XxxVO;
import {{basePackage}}.{{appModule}}.repository.XxxRepo;
import {{basePackage}}.{{appModule}}.service.XxxService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

@Tag(name = "Xxx")
@JsonApiMapping("/api/v1/xxx")
@Validated
@RequiredArgsConstructor
public class XxxApi implements IBasicApi {

    private final AppAuth auth;
    private final XxxRepo repo;
    private final XxxService service;
    private final XxxAuthing authing;
    private final XxxAssembler assembler;
    private final XxxMembershipAssembler membershipAssembler;

    @Permissions.BasicUser
    @GetMapping("/{id}")
    public IResponse<XxxVO> getById(@PathVariable {{idType}} id) {
        authing.xxx().ensure(XxxAccess.VIEW, id);
        var vo = assembler.vo(repo.require(id));
        membershipAssembler.fill(vo);
        return ok(vo);
    }

    @Permissions.BasicUser
    @PostMapping
    public IResponse<XxxVO> create(@RequestBody @Valid XxxCreateForm form) {
        var po = service.create(form);
        var vo = assembler.vo(po);
        membershipAssembler.fill(vo);
        return ok(vo);
    }

    @Permissions.BasicUser
    @PutMapping("/{id}")
    public IResponse<XxxVO> update(
            @PathVariable {{idType}} id,
            @RequestBody @Valid XxxUpdateForm form
    ) {
        authing.xxx().ensure(XxxAccess.MANAGE, id);
        service.update(id, form);
        var vo = assembler.vo(repo.require(id));
        membershipAssembler.fill(vo);
        return ok(vo);
    }

    @Permissions.BasicUser
    @DeleteMapping("/{id}")
    public IResponse<Void> delete(@PathVariable {{idType}} id) {
        authing.xxx().ensure(XxxAccess.DELETE, id);
        repo.deleteById(id);
        return ok();
    }

    @Permissions.BasicUser
    @PostMapping("/list")
    public IResponse<List<XxxLiteVO>> list(@RequestBody @Valid XxxFilter filter) {
        filter.setAccessBy(auth.sid());
        var vos = assembler.liteVO(repo.list(filter));
        membershipAssembler.fillAll(vos);
        return ok(vos);
    }

    @Permissions.BasicUser
    @PostMapping("/search")
    public IResponse<Page<XxxVO>> search(
            Pagination page,
            @RequestBody @Valid XxxFilter filter
    ) {
        filter.setAccessBy(auth.sid());
        var result = assembler.vo(repo.search(page, filter));
        membershipAssembler.fillAll(result.getRows());
        return ok(result);
    }
}
