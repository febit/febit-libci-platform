/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.util;

import org.febit.boot.util.Errors;

import org.febit.libci.platform.common.crypto.CryptoException;
import org.febit.libci.platform.common.crypto.StoredValueCipher;
import org.febit.libci.platform.common.domain.ci.CiVariableKind;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.console.model.ci.CiVariableUpsertForm;
import org.febit.libci.platform.console.model.ci.CiVariableVO;
import org.febit.libci.platform.jmodel.po.CiVariablePO;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import static org.febit.lang.util.Defaults.nvl;

@Slf4j
@UtilityClass
public class CiVariableValuePolicy {

    private static final int MASKED_VALUE_MAX = FieldLimits.MAX_CI_VARIABLE_VALUE_LENGTH;
    private static final String CIPHER_KEY_ID = "ci-variable";
    private static final String DEFAULT_NAMESPACE = "-";

    public static String normalizeNamespace(@Nullable String namespace) {
        if (namespace == null || namespace.isEmpty() || DEFAULT_NAMESPACE.equals(namespace)) {
            return DEFAULT_NAMESPACE;
        }
        return namespace;
    }

    public static void rejectRevealOfHidden(CiVariableVO vo, boolean unmasked) {
        if (unmasked && Boolean.TRUE.equals(vo.getIsHidden())) {
            throw ConsoleErrors.CONSOLE_ACCESS_DENIED.exception(
                    "Hidden ci-variable rawValue is sealed and cannot be revealed");
        }
    }

    /** Reveals the plaintext of a marked VO in place. Hidden and non-masked variables stay as-is. */
    public static void revealMasked(StoredValueCipher cipher, CiVariableVO vo) {
        // Hidden variable: plaintext is never echoed, even on an explicit unmasked request.
        if (Boolean.TRUE.equals(vo.getIsHidden())
                || !Boolean.TRUE.equals(vo.getIsMasked())
                || vo.getSealed() == null) {
            return;
        }
        try {
            var sealed = vo.getSealed();
            vo.setRawValue(SecretString.ofNullable(cipher.decryptUtf8(sealed, sealed.blob())));
        } catch (CryptoException e) {
            log.error("[CiVariable] Failed to decrypt rawValue variableId={}", vo.getId(), e);
            throw new IllegalStateException(
                    "Failed to decrypt ci-variable rawValue variableId=" + vo.getId(), e
            );
        }
    }

    public static void applyMutable(
            StoredValueCipher cipher, CiVariablePO po, CiVariableUpsertForm form, boolean create
    ) {
        var wasHidden = Boolean.TRUE.equals(po.getHidden());
        // An omitted flag keeps the stored rawValue; it must not be defaulted to false, which would clear the flag and
        // rewrite masked ciphertext as plaintext.
        var nowHidden = create
                ? Boolean.TRUE.equals(form.getIsHidden())
                : nvl(form.getIsHidden(), wasHidden);
        // Hidden variable: plaintext cannot be rewritten, nor flipped back to visible.
        if (wasHidden) {
            Errors.BAD_REQUEST.whenFalse(
                    form.getRawValue() == null,
                    "Hidden ci-variable rawValue is sealed; it cannot be overwritten. Delete and recreate to change."
            );
            Errors.BAD_REQUEST.whenFalse(
                    nowHidden,
                    "Hidden ci-variable cannot be un-hidden. Delete and recreate to change visibility."
            );
        }
        var masked = create
                ? Boolean.TRUE.equals(form.getIsMasked())
                : nvl(form.getIsMasked(), Boolean.TRUE.equals(po.getMasked()));
        po.setMasked(masked);
        validateMaskedValue(masked, form.getRawValue() == null ? null : form.getRawValue().reveal());

        if (form.getRawValue() != null) {
            if (masked) {
                encryptInto(cipher, po, form.getRawValue().reveal());
            } else {
                po.setRawValue(form.getRawValue().reveal());
                po.setEncryptedValue(null);
            }
        } else if (masked) {
            if (po.getEncryptedValue() == null && po.getRawValue() != null) {
                validateMaskedValue(true, po.getRawValue());
                encryptInto(cipher, po, po.getRawValue());
            }
        } else if (po.getEncryptedValue() != null) {
            decryptInto(cipher, po);
        }

        if (create) {
            po.setKind(nvl(form.getKind(), CiVariableKind.ENV));
        }

        po.setProtected(create
                ? Boolean.TRUE.equals(form.getIsProtected())
                : nvl(form.getIsProtected(), Boolean.TRUE.equals(po.getProtected())));
        po.setRaw(create
                ? Boolean.TRUE.equals(form.getIsRaw())
                : nvl(form.getIsRaw(), Boolean.TRUE.equals(po.getRaw())));
        po.setHidden(nowHidden);
        po.setDescription(create
                ? nvl(form.getDescription(), "")
                : nvl(form.getDescription(), po.getDescription()));
    }

    private static void validateMaskedValue(boolean masked, @Nullable String rawValue) {
        if (!masked || rawValue == null) {
            return;
        }
        Errors.ILLEGAL_ARG.whenFalse(
                !rawValue.isEmpty() && rawValue.length() <= MASKED_VALUE_MAX,
                "masked variable rawValue must be non-empty and length <= %d",
                MASKED_VALUE_MAX
        );
    }

    private static void encryptInto(StoredValueCipher cipher, CiVariablePO po, String plaintext) {
        try {
            var payload = cipher.encryptUtf8(plaintext, CIPHER_KEY_ID);
            po.setRawValue(null);
            po.setEncryptedValue(payload);
        } catch (CryptoException e) {
            log.error("[CiVariable] Failed to encrypt rawValue variableId={}", po.getId(), e);
            throw new IllegalStateException(
                    "Failed to encrypt ci-variable rawValue variableId=" + po.getId(), e
            );
        }
    }

    private static void decryptInto(StoredValueCipher cipher, CiVariablePO po) {
        var payload = po.getEncryptedValue();
        try {
            po.setRawValue(cipher.decryptUtf8(payload, payload.blob()));
        } catch (CryptoException e) {
            log.error("[CiVariable] Failed to decrypt rawValue variableId={}", po.getId(), e);
            throw new IllegalStateException(
                    "Failed to decrypt ci-variable rawValue variableId=" + po.getId(), e
            );
        }
        po.setEncryptedValue(null);
    }
}
