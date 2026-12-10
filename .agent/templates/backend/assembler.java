/*
  Paradigm sample · Reference assembly
  Related design: spec-libci-arch + coding-java
  Placeholders: {{basePackage}}, {{appModule}}, {{idType}}; Xxx names the aggregate.
  Constraints:
  - LiteAssembler owns batch id collection/query/backfill; do not hand-write that loop.
  - Assembler converts PO and fills references; auth-context fill remains a separate API step.
  - Assembler must not inject Repository.
*/
package {{basePackage}}.{{appModule}}.assembler;

import org.febit.lang.protocol.Page;
import org.febit.lang.util.Lists;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import {{basePackage}}.jmodel.po.XxxPO;
import {{basePackage}}.{{appModule}}.model.aware.XxxAware;
import {{basePackage}}.{{appModule}}.model.lite.XxxLiteVO;
import {{basePackage}}.{{appModule}}.model.XxxVO;
import {{basePackage}}.{{appModule}}.repository.dao.XxxDao;

import java.util.Collection;
import java.util.List;

@Service
public class XxxAssembler {

    private final LiteAssembler<XxxAware, {{idType}}, XxxPO, XxxLiteVO> delegate;

    public XxxAssembler(XxxDao dao) {
        this.delegate = LiteAssembler.<XxxAware, {{idType}}, XxxPO, XxxLiteVO>builder()
                .idExtractor(XxxAware::getOwnerId)
                .liteSetter(XxxAware::setOwner)
                .lister(dao::listByIds)
                .toLite(XxxLiteVO::of)
                .keyOf(XxxPO::getId)
                .build();
    }

    public void fill(@Nullable XxxAware aware) {
        delegate.fill(aware);
    }

    public void fillAll(@Nullable Collection<? extends XxxAware> collection) {
        delegate.fillAll(collection);
    }

    public XxxVO vo(XxxPO po) {
        var vo = XxxVO.of(po);
        fill(vo);
        return vo;
    }

    public List<XxxVO> vo(List<XxxPO> pos) {
        var vos = Lists.collect(pos, XxxVO::of);
        fillAll(vos);
        return vos;
    }

    public Page<XxxVO> vo(Page<XxxPO> page) {
        var result = page.map(XxxVO::of);
        fillAll(result.getRows());
        return result;
    }

    public XxxLiteVO liteVO(XxxPO po) {
        return XxxLiteVO.of(po);
    }

    public List<XxxLiteVO> liteVO(List<XxxPO> pos) {
        return Lists.collect(pos, XxxLiteVO::of);
    }
}
