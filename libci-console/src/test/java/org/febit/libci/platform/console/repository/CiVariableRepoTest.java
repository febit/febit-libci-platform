/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.common.jooq.SearchForm;
import org.febit.lang.jackson.JacksonUtils;
import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.ResourceType;
import org.febit.libci.platform.common.domain.ci.CiVariableKind;
import org.febit.libci.platform.common.domain.ci.CiVariableScope;
import org.febit.libci.platform.common.domain.crypto.CipherBlob;
import org.febit.libci.platform.common.domain.crypto.CipherPayload;
import org.febit.libci.platform.common.domain.crypto.CryptoKeyRef;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.model.ci.CiVariableFilter;
import org.febit.libci.platform.console.model.ci.CiVariableUpsertForm;
import org.febit.libci.platform.console.model.ci.CiVariableVO;
import org.febit.libci.platform.console.repository.CiVariableRepo.VariableTarget;
import org.febit.libci.platform.console.repository.dao.CiVariableDao;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.console.util.CiVariableValuePolicy;
import org.febit.libci.platform.jmodel.po.CiVariablePO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CiVariableRepoTest {

    private static final Long REPO_ID = 9101L;
    private static final CryptoKeyRef KEY = new CryptoKeyRef("ci-variable", "v1");
    private static final CipherBlob BLOB = new CipherBlob("iv", "ct");
    private static final CipherPayload PAYLOAD = new CipherPayload(KEY, BLOB);

    @Mock
    private AppAuth auth;
    @Mock
    private CiVariableDao dao;
    @Mock
    private StoredValueCipher cipher;
    @Mock
    private AuthingCache cache;
    @Mock
    private Activities activities;
    @Mock
    private Audits audits;
    @Mock
    private ArchivedGuard guard;

    @InjectMocks
    private CiVariableRepo repo;

    private static CiVariablePO maskedPo() {
        var po = new CiVariablePO();
        po.setId(1L);
        po.setKey("TOKEN");
        po.setMasked(true);
        po.setEncryptedValue(PAYLOAD);
        return po;
    }

    private static CiVariableUpsertForm form(Boolean masked, String rawValue) {
        var form = new CiVariableUpsertForm();
        form.setKey("TOKEN");
        form.setIsMasked(masked);
        form.setRawValue(SecretString.ofNullable(rawValue));
        return form;
    }

    private static CiVariablePO hiddenPo() {
        var po = maskedPo();
        po.setHidden(true);
        return po;
    }

    @Test
    void normalizeNamespaceFoldsNullEmptyAndDashIntoTheDefault() {
        assertThat(CiVariableRepo.normalizeNamespace(null)).isEqualTo("-");
        assertThat(CiVariableRepo.normalizeNamespace("")).isEqualTo("-");
        assertThat(CiVariableRepo.normalizeNamespace("-")).isEqualTo("-");
        assertThat(CiVariableRepo.normalizeNamespace("prod")).isEqualTo("prod");
    }

    @Test
    void ofMarkedNeverEchoesAHiddenValueEvenAfterRevealMasked() {
        var vo = CiVariableVO.ofMarked(hiddenPo());
        CiVariableValuePolicy.revealMasked(cipher, vo);

        assertThat(vo.getRawValue()).isNull();
        verifyNoInteractions(cipher);
    }

    @Test
    void ofMarkedDropsTheValueOfAMaskedVariable() {
        var vo = CiVariableVO.ofMarked(maskedPo());

        assertThat(vo.getRawValue()).isNull();
        assertThat(vo.getIsMasked()).isTrue();
        assertThat(vo.getSealed()).isEqualTo(PAYLOAD);
        verifyNoInteractions(cipher);
    }

    @Test
    void revealMaskedDecryptsAMaskedVariableOnExplicitUnmask() throws CryptoException {
        when(cipher.decryptUtf8(eq(PAYLOAD), any())).thenReturn("s3cret");

        var vo = CiVariableVO.ofMarked(maskedPo());
        CiVariableValuePolicy.revealMasked(cipher, vo);

        assertThat(vo.getRawValue().reveal()).isEqualTo("s3cret");
        assertThat(vo.getIsMasked()).isTrue();
    }

    @Test
    void revealMaskedKeepsEveryFieldOfTheMarkedVo() throws CryptoException {
        var po = maskedPo();
        po.setKind(CiVariableKind.FILE);
        po.setProtected(true);
        po.setRaw(true);
        po.setDescription("keep me");
        when(cipher.decryptUtf8(eq(PAYLOAD), any())).thenReturn("s3cret");

        var vo = CiVariableVO.ofMarked(po);
        CiVariableValuePolicy.revealMasked(cipher, vo);

        assertThat(vo.getKind()).isEqualTo(CiVariableKind.FILE);
        assertThat(vo.getIsProtected()).isTrue();
        assertThat(vo.getIsRaw()).isTrue();
        assertThat(vo.getDescription()).isEqualTo("keep me");
        assertThat(vo.getRawValue().reveal()).isEqualTo("s3cret");
    }

    @Test
    void ofMarkedKeepsAPlainVariableReadable() {
        var po = new CiVariablePO();
        po.setKey("BRANCH");
        po.setMasked(false);
        po.setRawValue("main");

        var vo = CiVariableVO.ofMarked(po);
        CiVariableValuePolicy.revealMasked(cipher, vo);

        assertThat(vo.getRawValue().reveal()).isEqualTo("main");
        verifyNoInteractions(cipher);
    }

    @Test
    void sealedPayloadIsNeverSerialized() {
        var json = JacksonUtils.toJsonString(CiVariableVO.ofMarked(maskedPo()));

        assertThat(json)
                .doesNotContain("\"sealed\"", "\"encryptionKey\"", "\"encryptedValue\"", "\"iv\"", "\"ct\"");
    }

    @Test
    void applyMutableRejectsOverwritingASealedHiddenValue() {
        var po = hiddenPo();

        assertThatThrownBy(() -> CiVariableValuePolicy.applyMutable(cipher, po, form(true, "other"), false))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void applyMutableRejectsUnhidingAHiddenValue() {
        var po = hiddenPo();
        var form = form(false, null);
        form.setIsHidden(false);

        assertThatThrownBy(() -> CiVariableValuePolicy.applyMutable(cipher, po, form, false))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void applyMutableRejectsEmptyOrOversizedMaskedValues() {
        var po = maskedPo();

        assertThatThrownBy(() -> CiVariableValuePolicy.applyMutable(cipher, po, form(true, ""), false))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> CiVariableValuePolicy.applyMutable(cipher, po, form(true, "x".repeat(8193)), false))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void applyMutableEncryptsAMaskedValueAndClearsThePlaintext() throws CryptoException {
        when(cipher.encryptUtf8("s3cret", "ci-variable")).thenReturn(PAYLOAD);
        var po = new CiVariablePO();

        CiVariableValuePolicy.applyMutable(cipher, po, form(true, "s3cret"), false);

        assertThat(po.getRawValue()).isNull();
        assertThat(po.getEncryptedValue().blob()).isEqualTo(BLOB);
        assertThat(po.getEncryptedValue().keyRef()).isEqualTo(KEY);
        assertThat(po.getMasked()).isTrue();
    }

    @Test
    void applyMutableStoresPlaintextAndDropsCipherColumns() {
        var po = maskedPo();

        CiVariableValuePolicy.applyMutable(cipher, po, form(false, "plain"), false);

        assertThat(po.getRawValue()).isEqualTo("plain");
        assertThat(po.getEncryptedValue()).isNull();
        verifyNoInteractions(cipher);
    }

    @Test
    void applyMutableEncryptsAnExistingPlaintextWhenSwitchingToMasked() throws CryptoException {
        when(cipher.encryptUtf8("legacy", "ci-variable")).thenReturn(PAYLOAD);
        var po = new CiVariablePO();
        po.setRawValue("legacy");
        po.setMasked(false);

        CiVariableValuePolicy.applyMutable(cipher, po, form(true, null), false);

        assertThat(po.getRawValue()).isNull();
        assertThat(po.getEncryptedValue().blob()).isEqualTo(BLOB);
    }

    @Test
    void applyMutableDecryptsCiphertextWhenSwitchingBackToPlaintext() throws CryptoException {
        when(cipher.decryptUtf8(eq(PAYLOAD), any())).thenReturn("legacy");
        var po = maskedPo();

        CiVariableValuePolicy.applyMutable(cipher, po, form(false, null), false);

        assertThat(po.getRawValue()).isEqualTo("legacy");
        assertThat(po.getEncryptedValue()).isNull();
    }

    /**
     * An update that omits {@code masked} must not be read as "unmask": decrypting there would store the secret as
     * plaintext and drop the key reference for good.
     */
    @Test
    void applyMutableKeepsTheCiphertextWhenTheMaskedFlagIsOmitted() {
        var po = maskedPo();

        CiVariableValuePolicy.applyMutable(cipher, po, form(null, null), false);

        assertThat(po.getMasked()).isTrue();
        assertThat(po.getEncryptedValue().blob()).isEqualTo(BLOB);
        assertThat(po.getEncryptedValue().keyRef()).isEqualTo(KEY);
        assertThat(po.getRawValue()).isNull();
        verifyNoInteractions(cipher);
    }

    @Test
    void applyMutableKeepsFlagsAndDescriptionWhenOmitted() {
        var po = new CiVariablePO();
        po.setProtected(true);
        po.setRaw(true);
        po.setDescription("keep me");

        CiVariableValuePolicy.applyMutable(cipher, po, form(null, null), false);

        assertThat(po.getProtected()).isTrue();
        assertThat(po.getRaw()).isTrue();
        assertThat(po.getDescription()).isEqualTo("keep me");
    }

    @Test
    void applyMutableKeepsAHiddenVariableHiddenWhenTheFlagIsOmitted() {
        var po = hiddenPo();

        assertDoesNotThrow(() -> CiVariableValuePolicy.applyMutable(cipher, po, form(null, null), false));

        assertThat(po.getHidden()).isTrue();
    }

    @Test
    void applyMutableDefaultsTheKindToEnvOnlyOnCreate() {
        var created = new CiVariablePO();
        CiVariableValuePolicy.applyMutable(cipher, created, form(false, "v"), true);
        assertThat(created.getKind()).isEqualTo(CiVariableKind.ENV);

        var updated = new CiVariablePO();
        updated.setKind(CiVariableKind.FILE);
        CiVariableValuePolicy.applyMutable(cipher, updated, form(false, "v"), false);
        assertThat(updated.getKind()).isEqualTo(CiVariableKind.FILE);
    }

    @Test
    void upsertInsertsANewProjectVariableAndRecordsIt() {
        doAnswer(inv -> {
            inv.<CiVariablePO>getArgument(0).setId(1L);
            return 1;
        }).when(dao).insert(any(CiVariablePO.class));

        repo.upsert(null, VariableTarget.project(7L, "TOKEN", "-"), form(false, "v"));

        var captor = ArgumentCaptor.forClass(CiVariablePO.class);
        verify(dao).insert(captor.capture());
        var po = captor.getValue();
        assertThat(po.getKind()).isEqualTo(CiVariableKind.ENV);
        assertThat(po.getProjectId()).isEqualTo(7L);
        assertThat(po.getDescription()).isEmpty();
        verify(activities).publish(any());
        verifyNoInteractions(audits);
    }

    @Test
    void upsertOfASystemVariableIsRecordedOnTheSystemAudit() {
        doAnswer(inv -> {
            inv.<CiVariablePO>getArgument(0).setId(1L);
            return 1;
        }).when(dao).insert(any(CiVariablePO.class));

        repo.upsert(null, VariableTarget.system("TOKEN", "-"), form(false, "v"));

        verify(audits).publish(any());
        verifyNoInteractions(activities);
    }

    @Test
    void upsertOfAnExistingVariableUpdatesInPlace() {
        var existing = new CiVariablePO();
        existing.setId(1L);
        existing.setKey("TOKEN");

        repo.upsert(existing, VariableTarget.project(7L, "TOKEN", "-"), form(false, "v"));

        assertThat(existing.getRawValue()).isEqualTo("v");
        verify(dao).update(existing);
        verify(dao, never()).insert(any(CiVariablePO.class));
    }

    @Test
    void deleteRemovesTheRowAndRecordsTheOwningScopeOnly() {
        var projectVar = new CiVariablePO();
        projectVar.setId(1L);
        projectVar.setKey("TOKEN");
        projectVar.setScope(CiVariableScope.PROJECT);
        projectVar.setProjectId(7L);

        repo.delete(projectVar);

        verify(activities).publish(any());
        verify(dao).deleteById(eq(1L), any());
        verifyNoInteractions(audits);

        var systemVar = new CiVariablePO();
        systemVar.setId(2L);
        systemVar.setKey("SYS");
        systemVar.setScope(CiVariableScope.SYSTEM);

        repo.delete(systemVar);

        verify(audits).publish(any());
        verify(dao).deleteById(eq(2L), any());
    }

    @Test
    void systemViewRequiresWithTheNormalisedNamespace() {
        when(dao.findBySystem("TOKEN", "-")).thenReturn(maskedPo());

        assertThat(repo.systemView().require("TOKEN", null)).isNotNull();

        verify(dao).findBySystem("TOKEN", "-");
    }

    @Test
    void systemViewRequireThrowsWhenTheVariableIsMissing() {
        when(dao.findBySystem("TOKEN", "prod")).thenReturn(null);

        assertThatThrownBy(() -> repo.systemView().require("TOKEN", "prod"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void upsertSystemCreatesUnderTheNormalisedNamespace() {
        doAnswer(inv -> {
            inv.<CiVariablePO>getArgument(0).setId(1L);
            return 1;
        }).when(dao).insert(any(CiVariablePO.class));
        var form = form(false, "v");
        form.setNamespace(null);

        repo.upsertSystem(form);

        var captor = ArgumentCaptor.forClass(CiVariablePO.class);
        verify(dao).insert(captor.capture());
        var po = captor.getValue();
        assertThat(po.getScope()).isEqualTo(CiVariableScope.SYSTEM);
        assertThat(po.getNamespace()).isEqualTo("-");
        verify(audits).publish(any());
    }

    @Test
    void deleteSystemRemovesTheRequiredRow() {
        var po = new CiVariablePO();
        po.setId(1L);
        po.setKey("TOKEN");
        po.setScope(CiVariableScope.SYSTEM);
        when(dao.findBySystem("TOKEN", "prod")).thenReturn(po);

        repo.deleteSystem("TOKEN", "prod");

        verify(dao).deleteById(eq(1L), any());
        verify(audits).publish(any());
    }

    @Test
    void projectViewRequireThrowsWhenTheVariableIsMissing() {
        when(dao.findByProject(7L, "TOKEN", "-")).thenReturn(null);

        assertThatThrownBy(() -> repo.projectView().require(7L, "TOKEN", null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void upsertProjectCreatesUnderTheProject() {
        doAnswer(inv -> {
            inv.<CiVariablePO>getArgument(0).setId(1L);
            return 1;
        }).when(dao).insert(any(CiVariablePO.class));

        repo.upsertProject(7L, form(false, "v"));

        var captor = ArgumentCaptor.forClass(CiVariablePO.class);
        verify(dao).insert(captor.capture());
        var po = captor.getValue();
        assertThat(po.getScope()).isEqualTo(CiVariableScope.PROJECT);
        assertThat(po.getProjectId()).isEqualTo(7L);
        verify(activities).publish(any());
    }

    @Test
    void updateProjectWritesThroughTheRequiredRow() {
        var po = new CiVariablePO();
        po.setId(1L);
        po.setScope(CiVariableScope.PROJECT);
        po.setProjectId(7L);
        when(dao.findByProject(7L, "TOKEN", "-")).thenReturn(po);

        repo.updateProject(7L, "TOKEN", null, form(false, "v"));

        assertThat(po.getRawValue()).isEqualTo("v");
        verify(dao).update(po);
    }

    @Test
    void gitRepoViewRequireThrowsWhenTheVariableIsMissing() {
        when(dao.findByRepo(REPO_ID, "TOKEN", "-")).thenReturn(null);

        assertThatThrownBy(() -> repo.gitRepoView().require(REPO_ID, "TOKEN", null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void upsertRepoResolvesTheOwningProjectFirst() {
        when(cache.resolveProjectId(ResourceType.GIT_REPO, REPO_ID)).thenReturn(7L);
        doAnswer(inv -> {
            inv.<CiVariablePO>getArgument(0).setId(1L);
            return 1;
        }).when(dao).insert(any(CiVariablePO.class));

        repo.upsertRepo(REPO_ID, form(false, "v"));

        var captor = ArgumentCaptor.forClass(CiVariablePO.class);
        verify(dao).insert(captor.capture());
        var po = captor.getValue();
        assertThat(po.getScope()).isEqualTo(CiVariableScope.GIT_REPO);
        assertThat(po.getGitRepoId()).isEqualTo(REPO_ID);
        assertThat(po.getProjectId()).isEqualTo(7L);
        verify(activities).publish(any());
    }

    @Test
    void countByDelegatesToTheDao() {
        when(dao.countBy(any(CiVariableFilter.class))).thenReturn(3L);

        assertThat(repo.countBy(new CiVariableFilter())).isEqualTo(3L);
    }

    @Test
    void searchReturnsTheDaoRows() {
        var po = maskedPo();
        when(dao.page(any(Pagination.class), any(SearchForm.class)))
                .thenReturn(Page.of(1, 20, 1, List.of(po)));

        var page = repo.search(Pagination.of(1, 20), new CiVariableFilter());

        assertThat(page.getRows()).containsExactly(po);
    }

    @Test
    void listReturnsTheDaoRows() {
        var po = maskedPo();
        when(dao.listBy(any(SearchForm.class))).thenReturn(List.of(po));

        assertThat(repo.list(new CiVariableFilter())).containsExactly(po);
    }

    @Test
    void deleteProjectRemovesTheRequiredRow() {
        var po = new CiVariablePO();
        po.setId(1L);
        po.setKey("TOKEN");
        po.setScope(CiVariableScope.PROJECT);
        po.setProjectId(7L);
        when(dao.findByProject(7L, "TOKEN", "-")).thenReturn(po);

        repo.deleteProject(7L, "TOKEN", null);

        verify(dao).deleteById(eq(1L), any());
        verify(activities).publish(any());
    }

    @Test
    void updateRepoWritesThroughTheRequiredRow() {
        var po = new CiVariablePO();
        po.setId(1L);
        po.setKey("TOKEN");
        po.setScope(CiVariableScope.GIT_REPO);
        po.setProjectId(7L);
        po.setGitRepoId(REPO_ID);
        when(dao.findByRepo(REPO_ID, "TOKEN", "-")).thenReturn(po);

        repo.updateRepo(REPO_ID, "TOKEN", null, form(false, "v"));

        assertThat(po.getRawValue()).isEqualTo("v");
        verify(dao).update(po);
    }

    @Test
    void upsertRepoRejectsARepoWithoutAnOwningProject() {
        when(cache.resolveProjectId(ResourceType.GIT_REPO, REPO_ID)).thenReturn(null);

        assertThatThrownBy(() -> repo.upsertRepo(REPO_ID, form(false, "v")))
                .isInstanceOf(BusinessException.class);

        verify(dao, never()).insert(any(CiVariablePO.class));
    }
}
