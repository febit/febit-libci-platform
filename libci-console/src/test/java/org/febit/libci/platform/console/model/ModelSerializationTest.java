/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model;

import org.febit.lang.jackson.JacksonUtils;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.account.AccountStatus;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.gitea.model.GiteaBotVO;
import org.febit.libci.platform.console.gitea.model.GiteaOAuthTokenVO;
import org.febit.libci.platform.console.gitlab.model.GitLabOAuthTokenVO;
import org.febit.libci.platform.console.model.account.AccountCreateForm;
import org.febit.libci.platform.console.model.account.MfaCodeForm;
import org.febit.libci.platform.console.model.account.MfaEnrollVO;
import org.febit.libci.platform.console.model.auth.AuthTokenVO;
import org.febit.libci.platform.console.model.auth.LoginForm;
import org.febit.libci.platform.console.model.auth.LoginVO;
import org.febit.libci.platform.console.model.auth.MfaLoginForm;
import org.febit.libci.platform.console.model.auth.PasswordChangeForm;
import org.febit.libci.platform.console.model.auth.PasswordResetForm;
import org.febit.libci.platform.console.model.auth.PermissionAuthorizeForm;
import org.febit.libci.platform.console.model.avatar.AvatarForm;
import org.febit.libci.platform.console.model.git.GitRepoVO;
import org.febit.libci.platform.console.model.iam.IssuedCredentialTokenForm;
import org.febit.libci.platform.console.model.ref.GitRefVO;

import java.time.Instant;

import static org.febit.common.test.jsonpath.JsonPathAssert.assertJsonPath;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ModelSerializationTest {

    @Test
    void login() {
        var form = JacksonUtils.parse("""
                {
                    "username": "alice",
                    "password": "secret"
                }""", LoginForm.class);
        assertEquals("secret", form.getPassword().reveal());
        assertJsonPath(JacksonUtils.toNamedMap(form))
                .isEqualTo("$.username", "alice")
                .isEqualTo("$.password", "secret");
    }

    @Test
    void loginMissingField() {
        var form = JacksonUtils.parse("""
                {
                    "username": "alice"
                }""", LoginForm.class);
        assertJsonPath(JacksonUtils.toNamedMap(form))
                .isNotNull("$.username")
                .isNull("$.password");
    }

    @Test
    void authToken() {
        var vo = AuthTokenVO.builder()
                .token(SecretString.of("tok"))
                .expireAt(Instant.EPOCH)
                .build();

        assertJsonPath(JacksonUtils.toNamedMap(vo))
                .isEqualTo("$.token", "tok");
    }

    @Test
    void secretModelsKeepStringWire() {
        var change = new PasswordChangeForm();
        change.setOldPassword(SecretString.of("old"));
        change.setNewPassword(SecretString.of("new"));
        assertJsonPath(JacksonUtils.toNamedMap(change))
                .isEqualTo("$.oldPassword", "old")
                .isEqualTo("$.newPassword", "new");

        var reset = new PasswordResetForm();
        reset.setPassword(SecretString.of("reset"));
        assertJsonPath(JacksonUtils.toNamedMap(reset))
                .isEqualTo("$.password", "reset");

        var tokenForm = new IssuedCredentialTokenForm();
        tokenForm.setToken(SecretString.of("tok"));
        assertJsonPath(JacksonUtils.toNamedMap(tokenForm))
                .isEqualTo("$.token", "tok");

        var login = LoginVO.builder()
                .token(SecretString.of("tok"))
                .mfaToken(SecretString.of("challenge"))
                .build();
        assertJsonPath(JacksonUtils.toNamedMap(login))
                .isEqualTo("$.token", "tok")
                .isEqualTo("$.mfaToken", "challenge");

        var enroll = new MfaEnrollVO(SecretString.of("BASE32SECRET"), "otpauth://totp/x");
        assertJsonPath(JacksonUtils.toNamedMap(enroll))
                .isEqualTo("$.secret", "BASE32SECRET")
                .isEqualTo("$.otpauthUri", "otpauth://totp/x");
    }

    @Test
    void mfaFormsKeepStringWire() {
        var login = JacksonUtils.parse("""
                {
                    "mfaToken": "challenge",
                    "code": "123456"
                }""", MfaLoginForm.class);
        assertEquals("challenge", login.getMfaToken().reveal());
        assertEquals("123456", login.getCode().reveal());
        assertJsonPath(JacksonUtils.toNamedMap(login))
                .isEqualTo("$.mfaToken", "challenge")
                .isEqualTo("$.code", "123456");

        var codeForm = JacksonUtils.parse("""
                {
                    "code": "654321"
                }""", MfaCodeForm.class);
        assertEquals("654321", codeForm.getCode().reveal());
        assertJsonPath(JacksonUtils.toNamedMap(codeForm))
                .isEqualTo("$.code", "654321");
    }

    @Test
    void accountCreate() {
        var form = JacksonUtils.parse("""
                {
                    "username": "b",
                    "displayName": "B",
                    "status": "ACTIVE",
                    "kind": "USER",
                    "password": "p"
                }""", AccountCreateForm.class);
        assertJsonPath(JacksonUtils.toNamedMap(form))
                .isEqualTo("$.kind", AccountKind.USER.name())
                .isEqualTo("$.status", AccountStatus.ACTIVE.name())
                .isEqualTo("$.password", "p");
    }

    @Test
    void permissionAuthorize() {
        var form = JacksonUtils.parse("""
                {
                    "permissions": ["a.perm", "b.perm"]
                }""", PermissionAuthorizeForm.class);
        assertJsonPath(JacksonUtils.toNamedMap(form))
                .asList("$.permissions").containsExactlyInAnyOrder("a.perm", "b.perm");
    }

    @Test
    void avatarForm() {
        var form = JacksonUtils.parse("""
                {
                    "crop": {
                        "x": 1,
                        "y": 2,
                        "w": 10,
                        "h": 10
                    }
                }""", AvatarForm.class);
        assertJsonPath(JacksonUtils.toNamedMap(form))
                .isEqualTo("$.crop.x", 1)
                .isEqualTo("$.crop.y", 2)
                .isEqualTo("$.crop.w", 10)
                .isEqualTo("$.crop.h", 10);
    }

    @Test
    void awareAliasesStayOutOfWire() {
        var repo = new GitRepoVO();
        repo.setId(1L);
        assertJsonPath(JacksonUtils.toNamedMap(repo))
                .isEqualTo("$.id", 1L)
                .isNull("$.gitRepoId");

        var ref = new GitRefVO();
        ref.setRepoId(2L);
        assertJsonPath(JacksonUtils.toNamedMap(ref))
                .isEqualTo("$.repoId", 2L)
                .isNull("$.gitRepoId");
    }

    @Test
    void tokenVOsKeepStringWireWithoutRefreshToken() {
        var giteaToken = new GiteaOAuthTokenVO();
        giteaToken.setAccessToken(SecretString.of("gitea-token"));
        var gitlabToken = new GitLabOAuthTokenVO();
        gitlabToken.setAccessToken(SecretString.of("gitlab-token"));
        var bot = new GiteaBotVO();
        bot.setToken(SecretString.of("bot-token"));

        assertJsonPath(JacksonUtils.toNamedMap(giteaToken))
                .isEqualTo("$.accessToken", "gitea-token")
                .isNull("$.refreshToken")
                .isNull("$.refresh_token");
        assertJsonPath(JacksonUtils.toNamedMap(gitlabToken))
                .isEqualTo("$.accessToken", "gitlab-token")
                .isNull("$.refreshToken")
                .isNull("$.refresh_token");
        assertJsonPath(JacksonUtils.toNamedMap(bot))
                .isEqualTo("$.token", "bot-token")
                .isNull("$.refreshToken");
    }
}
