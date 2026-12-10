/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.media.Schema;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.console.model.account.MfaCodeForm;
import org.febit.libci.platform.console.model.account.MfaEnrollVO;
import org.febit.libci.platform.console.model.auth.AuthTokenVO;
import org.febit.libci.platform.console.model.auth.LoginForm;
import org.febit.libci.platform.console.model.auth.MfaLoginForm;
import org.febit.libci.platform.console.model.git.GitInstanceOauthInput;

import static org.assertj.core.api.Assertions.assertThat;

class SecretStringSchemaTest {

    @Test
    void secretStringIsStringSchema() {
        var schemas = ModelConverters.getInstance().readAll(LoginForm.class);
        var schema = (Schema<?>) schemas.get("LoginForm");
        var property = (Schema<?>) schema.getProperties().get("password");

        assertThat(property.getType()).isEqualTo("string");
        assertThat(property.getFormat()).isEqualTo("password");
        assertThat(property.getWriteOnly()).isTrue();
    }

    @Test
    void authTokenKeepsStringSchema() {
        var schemas = ModelConverters.getInstance().readAll(AuthTokenVO.class);
        var schema = (Schema<?>) schemas.get("AuthTokenVO");
        var property = (Schema<?>) schema.getProperties().get("token");

        assertThat(property.getType()).isEqualTo("string");
        assertThat(property.getFormat()).isEqualTo("password");
        assertThat(property.getWriteOnly()).isNotEqualTo(true);
    }

    @Test
    void descriptionPlusWriteOnlyKeepsFormat() {
        var schemas = ModelConverters.getInstance().readAll(GitInstanceOauthInput.class);
        var schema = (Schema<?>) schemas.get("GitInstanceOauthInput");
        var property = (Schema<?>) schema.getProperties().get("clientSecret");

        assertThat(property.getType()).isEqualTo("string");
        assertThat(property.getFormat()).isEqualTo("password");
        assertThat(property.getWriteOnly()).isTrue();
        assertThat(property.getDescription()).isNotBlank();
    }

    @Test
    void responseWithDescriptionKeepsFormat() {
        var schemas = ModelConverters.getInstance().readAll(MfaEnrollVO.class);
        var schema = (Schema<?>) schemas.get("MfaEnrollVO");
        var property = (Schema<?>) schema.getProperties().get("secret");

        assertThat(property.getType()).isEqualTo("string");
        assertThat(property.getFormat()).isEqualTo("password");
        assertThat(property.getWriteOnly()).isNotEqualTo(true);
        assertThat(property.getDescription()).isNotBlank();
    }

    @Test
    void mfaLoginFormSecretsAreWriteOnly() {
        var schemas = ModelConverters.getInstance().readAll(MfaLoginForm.class);
        var schema = (Schema<?>) schemas.get("MfaLoginForm");

        var token = (Schema<?>) schema.getProperties().get("mfaToken");
        assertThat(token.getType()).isEqualTo("string");
        assertThat(token.getFormat()).isEqualTo("password");
        assertThat(token.getWriteOnly()).isTrue();

        var code = (Schema<?>) schema.getProperties().get("code");
        assertThat(code.getType()).isEqualTo("string");
        assertThat(code.getFormat()).isEqualTo("password");
        assertThat(code.getWriteOnly()).isTrue();
    }

    @Test
    void mfaCodeFormSecretIsWriteOnly() {
        var schemas = ModelConverters.getInstance().readAll(MfaCodeForm.class);
        var schema = (Schema<?>) schemas.get("MfaCodeForm");
        var property = (Schema<?>) schema.getProperties().get("code");

        assertThat(property.getType()).isEqualTo("string");
        assertThat(property.getFormat()).isEqualTo("password");
        assertThat(property.getWriteOnly()).isTrue();
    }
}
