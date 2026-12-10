/*
  Paradigm sample · Executable unit-test skeleton
  Related design: testing + testing skill
  Placeholders: {{basePackage}}, {{appModule}}, {{idFixture}}, {{ownerIdFixture}}; Xxx names the aggregate.
  Constraints:
  - Unit tests construct the subject directly and need no Spring container.
  - Use real PO fixtures and hand-written mock fields; assert behavior, not implementation trivia.
  - For integration tests extend AppTestBase and isolate {{clientModule}} with @MockitoBean.
*/
package {{basePackage}}.{{appModule}}.service;

import org.junit.jupiter.api.Test;

import {{basePackage}}.jmodel.po.XxxPO;
import {{basePackage}}.{{appModule}}.model.XxxCreateForm;
import {{basePackage}}.{{appModule}}.model.XxxUpdateForm;
import {{basePackage}}.{{appModule}}.repository.XxxMemberRepo;
import {{basePackage}}.{{appModule}}.repository.XxxRepo;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class XxxServiceTest {

    private final XxxRepo repo = mock(XxxRepo.class);
    private final XxxMemberRepo memberRepo = mock(XxxMemberRepo.class);
    private final XxxService service = new XxxService(repo, memberRepo);

    @Test
    void updateDelegatesSingleAggregateWrite() {
        var form = new XxxUpdateForm();
        form.setName("renamed");

        var id = {{idFixture}};

        service.update(id, form);

        verify(repo).update(id, form);
    }

    @Test
    void createAddsOwnerUsingTheResourceProjectId() {
        var form = new XxxCreateForm();
        form.setProjectId(7L);
        form.setOwnerId({{ownerIdFixture}});
        var po = new XxxPO();
        po.setId({{idFixture}});
        po.setProjectId(7L);
        po.setOwnerId({{ownerIdFixture}});
        when(repo.create(form)).thenReturn(po);

        assertSame(po, service.create(form));

        verify(memberRepo).addOwner(7L, {{ownerIdFixture}});
    }
}

/*
  Add integration coverage after materializing the template:

  class XxxApiIntegrationTest extends AppTestBase {
      @Autowired
      MockMvc mockMvc;

      // @MockitoBean
      // {{clientModule}} client;
  }
*/
