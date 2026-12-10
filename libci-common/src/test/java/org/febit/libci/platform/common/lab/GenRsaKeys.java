/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.lab;

import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;

public class GenRsaKeys {

    static void main(String[] args) throws NoSuchAlgorithmException {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pair = generator.generateKeyPair();
        GenUtils.print(pair, "RSA");
    }
}
