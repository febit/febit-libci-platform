/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.archguard;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.console.api.FixtureApi;
import org.febit.libci.platform.console.api.FixtureJsonMappedSseApi;
import org.febit.libci.platform.console.api.FixtureWrappedStreamApi;
import org.febit.libci.platform.console.assembler.FixtureAssembler;
import org.febit.libci.platform.console.model.fixture.FixtureForm;
import org.febit.libci.platform.console.model.git.GitWebhookVO;
import org.febit.libci.platform.console.repository.FixtureRepo;
import org.febit.libci.platform.console.service.FixtureInjection;
import org.febit.libci.platform.console.service.FixtureJpa;
import org.febit.libci.platform.console.service.FixtureService;
import org.febit.libci.platform.console.service.FixtureSetterInjection;
import org.febit.libci.platform.console.service.FixtureTx;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReverseSemanticsTest {

    private static final JavaClasses FIXTURES = new ClassFileImporter().importClasses(
            FixtureRepo.class,
            FixtureService.class,
            FixtureAssembler.class,
            FixtureForm.class,
            FixtureApi.class,
            FixtureJsonMappedSseApi.class,
            FixtureWrappedStreamApi.class,
            FixtureInjection.class,
            FixtureSetterInjection.class,
            FixtureTx.class,
            FixtureJpa.class,
            GitWebhookVO.class
    );

    @Test
    void repoDependingOnServiceIsRejected() {
        assertViolation(LayerDependencyRulesTest.repositories_must_not_call_orchestration, "FixtureRepo");
    }

    @Test
    void assemblerDependingOnRepoIsRejected() {
        assertViolation(LayerDependencyRulesTest.assemblers_must_not_depend_on_repos, "FixtureAssembler");
    }

    @Test
    void modelDependingOnRepoIsRejected() {
        assertViolation(LayerDependencyRulesTest.models_must_not_depend_on_repos, "FixtureForm");
    }

    @Test
    void nonKebabPathIsRejected() {
        assertViolation(ApiContractRulesTest.console_api_paths_must_be_kebab_case, "Bad_Path");
    }

    @Test
    void sseOnJsonMappedClassIsRejected() {
        assertViolation(ApiContractRulesTest.non_json_channels_must_not_be_json_mapped, "stream");
    }

    @Test
    void wrappedEventStreamIsRejected() {
        assertViolation(ApiContractRulesTest.non_json_channels_must_not_return_wrapped_responses, "events");
    }

    @Test
    void repoReturningProtocolVoIsRejected() {
        assertViolation(AggregateBoundaryRulesTest.repositories_must_not_return_protocol_vos, "GitWebhookVO");
    }

    @Test
    void resourceFieldInjectionIsRejected() {
        assertViolation(ConfigurationRulesTest.injection_must_be_constructor_only, "FixtureInjection");
    }

    @Test
    void setterInjectionIsRejected() {
        assertViolation(ConfigurationRulesTest.injection_must_be_constructor_only, "setService");
    }

    @Test
    void nonExceptionRollbackForIsRejected() {
        assertViolation(PersistenceRulesTest.transactional_must_specify_rollback_for, "FixtureTx");
    }

    @Test
    void jpaRuntimeCallIsRejected() {
        assertViolation(PersistenceRulesTest.platform_classes_must_not_call_raw_sql_apis, "FixtureJpa");
    }

    @Test
    void acceptsFixtureWhenRuleDoesNotFire() {
        var lenientRule = classes().should().haveSimpleNameNotContaining("___absent___")
                .allowEmptyShould(false);
        assertThrows(AssertionError.class, () -> assertViolation(lenientRule, "FixtureRepo"));
    }

    private static void assertViolation(ArchRule rule, String expected) {
        var error = assertThrows(AssertionError.class, () -> rule.check(FIXTURES));
        assertTrue(error.getMessage().contains(expected),
                "rule fired but not for " + expected + ": " + error.getMessage());
    }
}
