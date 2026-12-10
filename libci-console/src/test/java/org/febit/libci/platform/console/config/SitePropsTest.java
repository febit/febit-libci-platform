/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.config;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.git.GitInstanceKind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SitePropsTest {

    @Test
    void derivesOAuthRedirectUrisFromUiOriginNotApiBase() {
        var props = new SiteProps(
                "http://api.internal:8082/", "https://ci.example.com//", "http://gateway:8064");

        assertEquals("https://ci.example.com/-/oauth/gitea/callback",
                props.oauthRedirectUri(GitInstanceKind.GITEA_CE));
        assertEquals("https://ci.example.com/-/oauth/gitlab/callback",
                props.oauthRedirectUri(GitInstanceKind.GITLAB_ULTIMATE));
    }

    @Test
    void hasNoOAuthRedirectUriForUnsupportedProviders() {
        var props = new SiteProps(
                "https://ci.example.com", "https://ci.example.com", "http://gateway:8064");

        assertNull(props.oauthRedirectUri(GitInstanceKind.GITHUB));
        assertNull(props.oauthRedirectUri(GitInstanceKind.OTHERS));
    }
}
