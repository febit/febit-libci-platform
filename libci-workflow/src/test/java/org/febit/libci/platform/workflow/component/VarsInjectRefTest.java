/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.git.GitShas;
import org.febit.libci.platform.workflow.contract.model.LibciExtraPredefined;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_BRANCH;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_REF_NAME;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_SHA;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_SHORT_SHA;
import static org.febit.libci.engine.predefined.Predefined.CI_COMMIT_TAG;
import static org.junit.jupiter.api.Assertions.*;

class VarsInjectRefTest {

    private static final String SHA = "0123456789abcdef0123456789abcdef01234567";

    @Test
    void injectRef_branchRefSetsBranchOnly() {
        var vars = Vars.initial();

        Vars.injectRef(vars, "refs/heads/main");

        assertEquals("refs/heads/main", CI_COMMIT_REF_NAME.get(vars));
        assertEquals("main", CI_COMMIT_BRANCH.get(vars));
        assertNull(CI_COMMIT_TAG.get(vars));
    }

    @Test
    void injectRef_tagRefSetsTagOnly() {
        var vars = Vars.initial();

        Vars.injectRef(vars, "refs/tags/v1.2.3");

        assertEquals("refs/tags/v1.2.3", CI_COMMIT_REF_NAME.get(vars));
        assertEquals("v1.2.3", CI_COMMIT_TAG.get(vars));
        assertNull(CI_COMMIT_BRANCH.get(vars));
    }

    @Test
    void injectRef_commitIdSetsShaOnly() {
        var vars = Vars.initial();

        Vars.injectRef(vars, SHA);

        assertEquals(SHA, CI_COMMIT_SHA.get(vars));
        assertEquals(GitShas.shortSha(SHA, GitShas.CI_SHORT_LENGTH), CI_COMMIT_SHORT_SHA.get(vars));
        assertNull(CI_COMMIT_BRANCH.get(vars));
        assertNull(CI_COMMIT_TAG.get(vars));
    }

    @Test
    void injectRef_blankRefLeavesVarsEmpty() {
        var vars = Vars.initial();

        Vars.injectRef(vars, "   ");

        assertNull(CI_COMMIT_REF_NAME.get(vars));
        assertNull(CI_COMMIT_BRANCH.get(vars));
        assertNull(CI_COMMIT_SHA.get(vars));
    }

    @Test
    void injectRefKind_resolvedBranchSetsBranch() {
        var vars = Vars.initial();

        Vars.injectRefKind(vars, "refs/heads/main");

        assertEquals("refs/heads/main", CI_COMMIT_REF_NAME.get(vars));
        assertEquals("main", CI_COMMIT_BRANCH.get(vars));
        assertNull(CI_COMMIT_TAG.get(vars));
    }

    @Test
    void injectRefKind_resolvedTagBlanksPreviousBranch() {
        var vars = Vars.initial();
        Vars.injectRef(vars, "refs/heads/main");

        Vars.injectRefKind(vars, "refs/tags/v2");

        assertEquals("refs/tags/v2", CI_COMMIT_REF_NAME.get(vars));
        assertEquals("v2", CI_COMMIT_TAG.get(vars));
        assertThat(CI_COMMIT_BRANCH.get(vars)).isEmpty();
    }

    @Test
    void injectRefKind_commitIdBlanksBranch() {
        var vars = Vars.initial();
        Vars.injectRef(vars, "refs/heads/main");

        Vars.injectRefKind(vars, SHA);

        assertEquals(SHA, CI_COMMIT_REF_NAME.get(vars));
        assertThat(CI_COMMIT_BRANCH.get(vars)).isEmpty();
    }

    @Test
    void injectCommitSha_setsAbbreviatedSha() {
        var vars = Vars.initial();

        Vars.injectCommitSha(vars, SHA);

        assertEquals(SHA, CI_COMMIT_SHA.get(vars));
        assertEquals(GitShas.shortSha(SHA, GitShas.CI_SHORT_LENGTH), CI_COMMIT_SHORT_SHA.get(vars));
    }

    @Test
    void injectCommitSha_ignoresBlankSha() {
        var vars = Vars.initial();

        Vars.injectCommitSha(vars, " ");

        assertNull(CI_COMMIT_SHA.get(vars));
        assertNull(CI_COMMIT_SHORT_SHA.get(vars));
    }

    @Test
    void injectNamespace_trimsValueAndIgnoresBlank() {
        var vars = Vars.initial();

        Vars.injectNamespace(vars, "  staging ");
        assertEquals("staging", LibciExtraPredefined.LIBCI_VAR_NAMESPACE.get(vars));

        Vars.injectNamespace(vars, "  ");
        assertEquals("staging", LibciExtraPredefined.LIBCI_VAR_NAMESPACE.get(vars));
    }
}
