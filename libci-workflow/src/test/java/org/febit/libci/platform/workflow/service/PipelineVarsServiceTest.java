/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.engine.var.VarMeta;
import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.common.domain.git.GitInstanceBaseUrls;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.common.domain.git.GitRepoSourceAttrs;
import org.febit.libci.platform.common.domain.git.event.EventActor;
import org.febit.libci.platform.common.domain.git.event.EventContext;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.domain.git.event.MergeRequestEvent;
import org.febit.libci.platform.common.domain.git.event.PushEvent;
import org.febit.libci.platform.common.domain.git.event.Ref;
import org.febit.libci.platform.common.domain.git.event.Repository;
import org.febit.libci.platform.common.domain.pipeline.PipelineSource;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.jmodel.po.CiSettingsPO;
import org.febit.libci.platform.jmodel.po.GitInstancePO;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined;
import org.febit.libci.platform.workflow.contract.model.PipelineTriggerParams;
import org.febit.libci.platform.workflow.repository.CiSettingsRepo;
import org.febit.libci.platform.workflow.repository.CiVariableRepo;
import org.febit.libci.platform.workflow.repository.GitInstanceRepo;
import org.febit.libci.platform.workflow.repository.GitRepoRepo;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_REF_PROTECTED;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_SHA;
import static org.febit.libci.engine.predefined.Predefined.CI_CONFIG_PATH;
import static org.febit.libci.engine.predefined.Predefined.CI_DEFAULT_BRANCH;
import static org.febit.libci.engine.predefined.Predefined.CI_MERGE_REQUEST_DRAFT;
import static org.febit.libci.engine.predefined.Predefined.CI_MERGE_REQUEST_ID;
import static org.febit.libci.engine.predefined.Predefined.CI_MERGE_REQUEST_IID;
import static org.febit.libci.engine.predefined.Predefined.CI_MERGE_REQUEST_SOURCE_BRANCH_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_MERGE_REQUEST_SOURCE_BRANCH_SHA;
import static org.febit.libci.engine.predefined.Predefined.CI_MERGE_REQUEST_TARGET_BRANCH_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_MERGE_REQUEST_TARGET_BRANCH_SHA;
import static org.febit.libci.engine.predefined.Predefined.CI_MERGE_REQUEST_TITLE;
import static org.febit.libci.engine.predefined.Predefined.CI_PIPELINE_SOURCE;
import static org.febit.libci.engine.predefined.Predefined.RUNNERS_SHARED_ENABLED;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_BUILD_TIMEOUT;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_DEPTH;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PipelineVarsServiceTest {

    private static final Long REPO_ID = 9101L;
    private static final Long INSTANCE_ID = 22L;
    private static final Long PROJECT_ID = 77L;
    private static final String SHA = "0123456789abcdef0123456789abcdef01234567";
    private static final String TARGET_SHA = "89abcdef0123456789abcdef0123456789abcdef";

    @Mock
    private GitRepoRepo gitRepoRepo;
    @Mock
    private GitInstanceRepo gitInstanceRepo;
    @Mock
    private CiVariableRepo ciVariableRepo;
    @Mock
    private CiSettingsRepo ciSettingsRepo;

    @InjectMocks
    private PipelineVarsService service;

    private static GitRepoPO repo() {
        var po = new GitRepoPO();
        po.setId(REPO_ID);
        po.setInstanceId(INSTANCE_ID);
        po.setProjectId(PROJECT_ID);
        po.setName("demo");
        po.setPath("acme/demo");
        po.setDefaultBranch("main");
        po.setUrlHttps("https://git.example.com/acme/demo.git");
        var attrs = new GitRepoSourceAttrs();
        attrs.setRepoId(555L);
        attrs.setNamespaceId(9L);
        attrs.setHomeUrl("https://git.example.com/acme/demo");
        attrs.setNamespacePath("acme");
        attrs.setRootNamespacePath("acme");
        attrs.setOrgId(3L);
        attrs.setOrgPath("acmeorg");
        attrs.setRootNamespaceId(4L);
        po.setSourceAttrs(attrs);
        return po;
    }

    private static GitInstancePO instance() {
        var po = new GitInstancePO();
        po.setId(INSTANCE_ID);
        po.setBaseUrls(new GitInstanceBaseUrls(
                "https://git.example.com",
                "https://git.example.com",
                null,
                null,
                null
        ));
        po.setKind(GitInstanceKind.GITEA_CE);
        po.setSlug("gitea");
        po.setName("Gitea");
        return po;
    }

    private static CiSettingsPO setting(CiOption key, String value) {
        var po = new CiSettingsPO();
        po.setKey(key);
        po.setValue(value);
        return po;
    }

    @BeforeEach
    void setUp() {
        lenient().when(gitRepoRepo.require(REPO_ID)).thenReturn(repo());
        lenient().when(gitInstanceRepo.require(INSTANCE_ID)).thenReturn(instance());
        lenient().when(ciSettingsRepo.listByRepoId(REPO_ID)).thenReturn(List.of());
        lenient().when(ciVariableRepo.resolveForNamespace(anyString(), anyLong(), anyLong(), anyBoolean()))
                .thenReturn(List.of());
    }

    private static EventContext context(GitEventKind action) {
        return EventContext.builder()
                .traceId(UUID.fromString("11111111-2222-3333-4444-555555555555"))
                .version(EventContext.V1)
                .provider(GitInstanceKind.GITEA_CE)
                .repository(Repository.builder().id(REPO_ID).fullPath("acme/demo").build())
                .sender(EventActor.builder().login("alice").build())
                .action(action)
                .protectedContext(false)
                .build();
    }

    private static MergeRequestEvent mergeRequest(GitEventKind action) {
        return MergeRequestEvent.builder()
                .context(context(action))
                .id(900L)
                .iid(9L)
                .title("Add feature")
                .draft(true)
                .source(new Ref("refs/heads/feature/x", SHA))
                .target(new Ref("refs/heads/main", TARGET_SHA))
                .build();
    }

    private static PipelineTriggerParams.Builder form() {
        return PipelineTriggerParams.builder()
                .gitRepoId(REPO_ID)
                .ref("refs/heads/main")
                .commitSha(SHA)
                .source(PipelineSource.API);
    }

    @Test
    void assemble_setsTriggerContractVars() {
        var vars = service.assemble(form()
                .entry("ci/main.yaml")
                .traceId("evt-1")
                .protectedContext(true)
                .build());

        assertEquals("evt-1", LibciExtraPredefined.LIBCI_EVENT_ID.get(vars));
        assertEquals(REPO_ID.toString(), String.valueOf(LibciExtraPredefined.LIBCI_GIT_REPO_ID.get(vars)));
        assertEquals("ci/main.yaml", CI_CONFIG_PATH.get(vars));
        assertEquals("true", String.valueOf(CI_COMMIT_REF_PROTECTED.get(vars)));
        assertEquals(SHA, CI_COMMIT_SHA.get(vars));
    }

    @Test
    void assemble_sourceComesFromContract() {
        var vars = service.assemble(form()
                .source(PipelineSource.PUSH)
                .build());

        assertEquals(PipelineSource.PUSH.name(), CI_PIPELINE_SOURCE.get(vars));
    }

    @Test
    void assemble_namespaceFromFormReplacesCustomVariable() {
        var vars = service.assemble(form()
                .varNamespace("staging")
                .variables(Map.of(
                        LibciExtraPredefined.LIBCI_VAR_NAMESPACE.name(), "dev",
                        "MY_VAR", "value"
                ))
                .build());

        assertEquals("staging", LibciExtraPredefined.LIBCI_VAR_NAMESPACE.get(vars));
    }

    @Test
    void assemble_keepsCustomNamespaceVariableWhenFormHasNoNamespace() {
        var vars = service.assemble(form()
                .variables(Map.of(LibciExtraPredefined.LIBCI_VAR_NAMESPACE.name(), "dev"))
                .build());

        assertEquals("dev", LibciExtraPredefined.LIBCI_VAR_NAMESPACE.get(vars));
    }

    @Test
    void assemble_repoSettingsFillDefaultsWithoutOverridingForm() {
        when(ciSettingsRepo.listByRepoId(REPO_ID)).thenReturn(List.of(
                setting(CiOption.REPO_CONFIG_PATH, "ci/from-settings.yaml")));

        var vars = service.assemble(form().entry("ci/from-form.yaml").build());

        assertEquals("ci/from-form.yaml", CI_CONFIG_PATH.get(vars));
        assertEquals("main", CI_DEFAULT_BRANCH.get(vars));
        assertEquals("50", String.valueOf(LIBCI_GIT_DEPTH.get(vars)));
        assertEquals("3600", String.valueOf(LIBCI_BUILD_TIMEOUT.get(vars)));
        assertEquals("true", String.valueOf(RUNNERS_SHARED_ENABLED.get(vars)));
    }

    @Test
    void assemble_resolvesPersistedCiVarsForTheNamespace() {
        when(ciVariableRepo.resolveForNamespace("-", PROJECT_ID, REPO_ID, false))
                .thenReturn(List.of(new CiVariableRepo.Resolved("SECRET", SecretString.of("value"), VarMeta.NONE)));

        var vars = service.assemble(form().build());

        assertEquals("value", vars.get("SECRET"));
        verify(ciVariableRepo).resolveForNamespace("-", PROJECT_ID, REPO_ID, false);
    }

    @Test
    void assemble_injectsMergeRequestVars() {
        var vars = service.assemble(form()
                .kind(GitEventKind.MERGE_REQUEST_OPENED)
                .event(mergeRequest(GitEventKind.MERGE_REQUEST_OPENED))
                .build());

        assertEquals("Add feature", CI_MERGE_REQUEST_TITLE.get(vars));
        assertEquals("feature/x", CI_MERGE_REQUEST_SOURCE_BRANCH_NAME.get(vars));
        assertEquals("main", CI_MERGE_REQUEST_TARGET_BRANCH_NAME.get(vars));
        assertEquals("true", String.valueOf(CI_MERGE_REQUEST_DRAFT.get(vars)));
        assertEquals("900", String.valueOf(CI_MERGE_REQUEST_ID.get(vars)));
        assertEquals("9", String.valueOf(CI_MERGE_REQUEST_IID.get(vars)));
        assertEquals(SHA, CI_MERGE_REQUEST_SOURCE_BRANCH_SHA.get(vars));
        assertEquals(TARGET_SHA, CI_MERGE_REQUEST_TARGET_BRANCH_SHA.get(vars));
    }

    @Test
    void assemble_skipsMergeRequestVarsForBranchPipelines() {
        var vars = service.assemble(form()
                .kind(GitEventKind.PUSH)
                .event(PushEvent.builder()
                        .context(context(GitEventKind.PUSH))
                        .branch(new Ref("refs/heads/main", SHA))
                        .totalCommits(1)
                        .build())
                .build());

        assertNull(CI_MERGE_REQUEST_TITLE.get(vars));
        assertNull(CI_MERGE_REQUEST_IID.get(vars));
    }

    @Test
    void assemble_skipsMergeRequestVarsWhenEventIsMissing() {
        var vars = service.assemble(form()
                .kind(GitEventKind.MERGE_REQUEST_UPDATED)
                .build());

        assertNull(CI_MERGE_REQUEST_TITLE.get(vars));
        assertNull(CI_MERGE_REQUEST_SOURCE_BRANCH_NAME.get(vars));
    }
}
