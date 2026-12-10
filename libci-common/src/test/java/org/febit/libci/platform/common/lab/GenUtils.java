/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.lab;

import lombok.experimental.UtilityClass;

import java.security.Key;
import java.security.KeyPair;
import java.util.Base64;

@UtilityClass
public class GenUtils {

    static void println(String msg) {
        System.out.println(msg);
    }

    static String encode(Key key) {
        return Base64.getEncoder().encodeToString(key.getEncoded());
    }

    static void print(KeyPair pair, String algorithm) {
        println("Private Key: " + algorithm);
        println(encode(pair.getPrivate()));

        println("------------------------------");
        println("Public Key: " + algorithm);
        println(encode(pair.getPublic()));
        println("------------------------------");
    }

}
