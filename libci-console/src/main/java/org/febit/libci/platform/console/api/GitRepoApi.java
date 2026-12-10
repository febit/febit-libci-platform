/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.credential.IssuedCredentialRegistry;
import org.febit.libci.platform.common.domain.access.GitRepoAccess;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.iam.IssuedCredentialScope;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.GitRepoAssembler;
import org.febit.libci.platform.console.assembler.IssuedCredentialAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.credential.IssuedCredentialVO;
import org.febit.libci.platform.console.model.credential.PasswordCredentialVO;
import org.febit.libci.platform.console.model.credential.SshKeyCredentialVO;
import org.febit.libci.platform.console.model.git.GitRepoBasicForm;
import org.febit.libci.platform.console.model.git.GitRepoBasicVO;
import org.febit.libci.platform.console.model.git.GitRepoPasswordCredentialInput;
import org.febit.libci.platform.console.model.git.GitRepoSourceAttrsForm;
import org.febit.libci.platform.console.model.git.GitRepoSourceAttrsVO;
import org.febit.libci.platform.console.model.git.GitRepoSshKeyCredentialInput;
import org.febit.libci.platform.console.model.git.GitRepoUrlsForm;
import org.febit.libci.platform.console.model.git.GitRepoUrlsVO;
import org.febit.libci.platform.console.model.git.GitRepoVO;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.repository.IssuedCredentialRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "Git Repos")
@JsonApiMapping({
        "/api/v1/git-repos"
})
@lombok.RequiredArgsConstructor
public class GitRepoApi implements IBasicApi {

    private final AppAuth auth;
    private final ProjectAuthing authing;

    private final GitRepoRepo repo;
    private final GitRepoAssembler assembler;

    private final IssuedCredentialRegistry issuedCredentialRegistry;
    private final IssuedCredentialRepo issuedCredentials;
    private final IssuedCredentialAssembler issuedCredentialAssembler;

    @Permissions.BasicUser
    @Operation(description = "Returns git repo by id.")
    @GetMapping("/{repoId}")
    public IResponse<GitRepoVO> getById(
            @EcmaSafeId @PathVariable Long repoId
    ) {
        authing.gitRepos().ensure(GitRepoAccess.VIEW, repoId);
        return ok(assembler.vo(
                repo.require(repoId)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Soft-deletes the git repo and publishes the unlink activity; integrations are left for the explicit checklist steps.")
    @DeleteMapping("/{repoId}")
    public IResponse<Void> unlink(
            @EcmaSafeId @PathVariable Long repoId
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_INTEGRATION, repoId);
        repo.require(repoId);
        repo.unlink(repoId);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Revokes every active issued credential in the GIT_REPO scope; repeated calls are safe.")
    @PostMapping("/{repoId}/issued-credentials/revoke")
    public IResponse<Void> revokeCredentials(
            @EcmaSafeId @PathVariable Long repoId
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_INTEGRATION, repoId);
        repo.require(repoId);
        issuedCredentialRegistry.revokeByScope(IssuedCredentialScope.GIT_REPO, repoId.toString());
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Lists active issued credentials in the GIT_REPO scope.")
    @GetMapping("/{repoId}/issued-credentials/active")
    public IResponse<List<IssuedCredentialVO>> listActiveCredentials(
            @EcmaSafeId @PathVariable Long repoId
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_INTEGRATION, repoId);
        repo.require(repoId);
        return ok(issuedCredentialAssembler.vo(
                issuedCredentials.listActiveByScope(IssuedCredentialScope.GIT_REPO, repoId.toString())
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Marks an active git repo as archived; integrations must be torn down by explicit steps.")
    @PostMapping("/{repoId}/archive")
    public IResponse<Void> archive(
            @EcmaSafeId @PathVariable Long repoId
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_INTEGRATION, repoId);
        repo.require(repoId);
        repo.patchArchived(repoId, true);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Marks an archived git repo as unarchived; revoked credentials and subscriptions are not restored.")
    @PostMapping("/{repoId}/unarchive")
    public IResponse<Void> unarchive(
            @EcmaSafeId @PathVariable Long repoId
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_INTEGRATION, repoId);
        repo.require(repoId);
        repo.requireArchived(repoId);
        repo.patchArchived(repoId, false);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Updates git repo basic.")
    @PutMapping("/{repoId}/basic")
    public IResponse<GitRepoBasicVO> updateBasic(
            @EcmaSafeId @PathVariable Long repoId,
            @RequestBody @Valid GitRepoBasicForm form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_INTEGRATION, repoId);
        repo.updateBasic(repoId, form);
        return ok(
                assembler.basicVO(repo.require(repoId))
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Updates git repo source attrs.")
    @PutMapping("/{repoId}/source-attrs")
    public IResponse<GitRepoSourceAttrsVO> updateSourceAttrs(
            @EcmaSafeId @PathVariable Long repoId,
            @RequestBody @Valid GitRepoSourceAttrsForm form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_INTEGRATION, repoId);
        repo.updateSourceAttrs(repoId, form);
        return ok(
                assembler.sourceAttrsVO(repo.require(repoId))
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Updates git repo urls.")
    @PutMapping("/{repoId}/urls")
    public IResponse<GitRepoUrlsVO> updateUrls(
            @EcmaSafeId @PathVariable Long repoId,
            @RequestBody @Valid GitRepoUrlsForm form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_INTEGRATION, repoId);
        repo.updateClone(repoId, form);
        return ok(
                assembler.urlsVO(repo.require(repoId))
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Sets or replaces the SSH key credential.")
    @PutMapping("/{repoId}/credentials/ssh")
    public IResponse<SshKeyCredentialVO> setSshCredential(
            @EcmaSafeId @PathVariable Long repoId,
            @RequestBody @Valid GitRepoSshKeyCredentialInput input
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_INTEGRATION, repoId);
        repo.setSshCredential(repoId, input);
        return ok(
                assembler.sshCredentialVO(repo.require(repoId))
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Clears the SSH key credential.")
    @DeleteMapping("/{repoId}/credentials/ssh")
    public IResponse<Void> clearSshCredential(@EcmaSafeId @PathVariable Long repoId) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_INTEGRATION, repoId);
        repo.clearSshCredential(repoId);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Sets or replaces the password credential.")
    @PutMapping("/{repoId}/credentials/password")
    public IResponse<PasswordCredentialVO> setPasswordCredential(
            @EcmaSafeId @PathVariable Long repoId,
            @RequestBody @Valid GitRepoPasswordCredentialInput input
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_INTEGRATION, repoId);
        repo.setPasswordCredential(repoId, input);
        return ok(
                assembler.passwordCredentialVO(repo.require(repoId))
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Clears the password credential.")
    @DeleteMapping("/{repoId}/credentials/password")
    public IResponse<Void> clearPasswordCredential(@EcmaSafeId @PathVariable Long repoId) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_INTEGRATION, repoId);
        repo.clearPasswordCredential(repoId);
        return ok();
    }

}
