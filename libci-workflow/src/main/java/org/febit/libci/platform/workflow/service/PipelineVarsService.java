/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.service;

import org.apache.commons.lang3.StringUtils;
import org.febit.lang.util.Maps;
import org.springframework.stereotype.Service;

import org.febit.libci.engine.var.VarOrigin;
import org.febit.libci.engine.var.VarsHeap;
import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.common.domain.ci.ProtectedRef;
import org.febit.libci.platform.common.domain.git.event.MergeRequestEvent;
import org.febit.libci.platform.common.git.GitRefs;
import org.febit.libci.platform.jmodel.po.CiSettingsPO;
import org.febit.libci.platform.workflow.component.Vars;
import org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined;
import org.febit.libci.platform.workflow.contract.model.PipelineTriggerParams;
import org.febit.libci.platform.workflow.repository.CiSettingsRepo;
import org.febit.libci.platform.workflow.repository.CiVariableRepo;
import org.febit.libci.platform.workflow.repository.GitInstanceRepo;
import org.febit.libci.platform.workflow.repository.GitRepoRepo;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import static org.febit.lang.util.Defaults.nvl;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_REF_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_REF_PROTECTED;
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
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_EVENT_ID;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_DEPTH;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_GIT_REPO_ID;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_PROJECT_ID;
import static org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined.LIBCI_VAR_NAMESPACE;

@Service
@lombok.RequiredArgsConstructor
public class PipelineVarsService {

    private static final String DEFAULT_VAR_NAMESPACE = "-";

    private final GitRepoRepo gitRepoRepo;
    private final GitInstanceRepo gitInstanceRepo;

    private final CiVariableRepo ciVariableRepo;
    private final CiSettingsRepo ciSettingsRepo;

    private static void injectMergeRequestVars(VarsHeap<?> vars, PipelineTriggerParams form) {
        var kind = form.kind();
        if (kind == null || !kind.isMergeRequest()) {
            return;
        }
        var event = form.event();
        if (!(event instanceof MergeRequestEvent mr)) {
            return;
        }
        CI_MERGE_REQUEST_TITLE.set(vars, mr.title());
        CI_MERGE_REQUEST_SOURCE_BRANCH_NAME.set(vars, GitRefs.shortName(mr.source().ref()));
        CI_MERGE_REQUEST_TARGET_BRANCH_NAME.set(vars, GitRefs.shortName(mr.target().ref()));
        CI_MERGE_REQUEST_DRAFT.set(vars, mr.draft());
        CI_MERGE_REQUEST_ID.set(vars, mr.id());
        CI_MERGE_REQUEST_IID.set(vars, mr.iid());
        CI_MERGE_REQUEST_SOURCE_BRANCH_SHA.set(vars, mr.source().sha());
        CI_MERGE_REQUEST_TARGET_BRANCH_SHA.set(vars, mr.target().sha());
    }

    private static boolean isProtectedRef(String ref, Collection<ProtectedRef> rules) {
        return rules.stream().anyMatch(r -> r.matches(ref));
    }

    private static Collection<ProtectedRef> decryptedRefs(Map<CiOption, Object> decoded) {
        return CiOption.REPO_PROTECTED_REFS.<Collection<ProtectedRef>>convert(
                decoded.get(CiOption.REPO_PROTECTED_REFS));
    }

    public VarsHeap<?> assemble(PipelineTriggerParams form) {
        var vars = Vars.initial();
        var custom = new LinkedHashMap<String, String>(nvl(form.variables(), Map::of));

        if (StringUtils.isNotBlank(form.varNamespace())) {
            custom.remove(LibciExtraPredefined.LIBCI_VAR_NAMESPACE.name());
        }
        vars.withOrigin(VarOrigin.CUSTOM)
                .directMulti(custom);

        LIBCI_GIT_REPO_ID.set(vars, form.gitRepoId());
        CI_CONFIG_PATH.set(vars, form.entry());

        LIBCI_EVENT_ID.set(vars, form.traceId());
        CI_PIPELINE_SOURCE.set(vars, form.source());
        CI_COMMIT_REF_PROTECTED.set(vars, form.protectedContext());

        Vars.injectRef(vars, form.ref());
        Vars.injectCommitSha(vars, form.commitSha());
        Vars.injectNamespace(vars, form.varNamespace());

        injectGitRepo(vars);
        injectMergeRequestVars(vars, form);
        return vars;
    }

    public void injectGitRepo(VarsHeap<?> vars) {
        var repoId = LIBCI_GIT_REPO_ID.requireLong(vars);

        var repo = gitRepoRepo.require(repoId);
        Vars.into(vars, repo);

        var gitInstance = gitInstanceRepo.require(repo.getInstanceId());
        Vars.into(vars, gitInstance);

        settings(vars, repoId);
        ciVars(vars, repoId);
    }

    private void ciVars(VarsHeap<?> vars, Long repoId) {
        var projectId = LIBCI_PROJECT_ID.requireLong(vars);
        var namespace = LIBCI_VAR_NAMESPACE.computeIfAbsent(vars, () -> DEFAULT_VAR_NAMESPACE);
        var allowProtected = !CI_COMMIT_REF_PROTECTED.isAbsent(vars)
                && CI_COMMIT_REF_PROTECTED.requireBoolean(vars);

        for (var item : ciVariableRepo.resolveForNamespace(namespace, projectId, repoId, allowProtected)) {
            vars.direct(VarOrigin.PERSISTED_PIPELINE, item.key(), item.rawValue().reveal(), item.meta());
        }
    }

    private void settings(VarsHeap<?> vars, Long repoId) {
        var decoded = Maps.mapping(
                ciSettingsRepo.listByRepoId(repoId),
                CiSettingsPO::getKey,
                CiSettingsPO::getValue
        );

        Function<CiOption, Supplier<String>> supplier = k ->
                () -> k.convert(decoded.get(k)).toString();

        RUNNERS_SHARED_ENABLED.computeIfAbsent(vars,
                supplier.apply(CiOption.RUNNERS_SHARED_ENABLED)
        );
        CI_CONFIG_PATH.computeIfAbsent(vars,
                supplier.apply(CiOption.REPO_CONFIG_PATH)
        );
        LIBCI_GIT_DEPTH.computeIfAbsent(vars,
                supplier.apply(CiOption.REPO_GIT_DEPTH)
        );
        LIBCI_BUILD_TIMEOUT.computeIfAbsent(vars,
                supplier.apply(CiOption.WORKFLOW_BUILD_TIMEOUT)
        );

        var defaultBranch = CI_DEFAULT_BRANCH.computeIfAbsent(vars,
                supplier.apply(CiOption.REPO_DEFAULT_BRANCH)
        );
        var ref = CI_COMMIT_REF_NAME.computeIfAbsent(vars, () -> defaultBranch);

        CI_COMMIT_REF_PROTECTED.computeBooleanIfAbsent(vars, () -> isProtectedRef(ref, decryptedRefs(decoded)));
    }
}
