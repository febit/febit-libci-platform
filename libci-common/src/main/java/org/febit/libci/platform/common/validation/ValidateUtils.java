/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.validation;

import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.CharUtils;
import org.apache.commons.lang3.StringUtils;

import jakarta.validation.ConstraintValidatorContext;
import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.net.InetAddress;
import java.net.URI;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

@UtilityClass
public class ValidateUtils {

    public static final int SHA1_LENGTH = 40;

    public static final int SHA256_LENGTH = 64;

    private static final char IDEOGRAPHIC_SPACE = '\u3000';

    private static final char NO_BREAK_SPACE = '\u00A0';

    private static final String NAME_SYMBOLS = "[](){}<>@$%&*-_=+|:.~^#!,;?";

    private static final Pattern NAME_PATTERN = Pattern.compile(
            "^[A-Za-z0-9](?:[" + regexCharClass(NAME_SYMBOLS) + " A-Za-z0-9]*[A-Za-z0-9])?$");

    private static final Pattern SLUG_PATTERN = Pattern.compile("[a-z0-9-]+");

    private static final Pattern IP_LITERAL_PATTERN = Pattern.compile("[0-9a-fA-F:.]+");

    private static final Set<String> ALLOWED_URL_SCHEMES = Set.of("http", "https");
    private static final String LOCALHOST_HOST = "localhost";
    private static final Set<String> DENIED_URL_HOSTS = Set.of(
            "metadata.google.internal", "metadata.goog"
    );

    private static String regexCharClass(String symbols) {
        var escaped = new StringBuilder(symbols.length() * 2);
        for (var i = 0; i < symbols.length(); i++) {
            var c = symbols.charAt(i);
            if (c == '\\' || c == '[' || c == ']' || c == '^' || c == '-') {
                escaped.append('\\');
            }
            escaped.append(c);
        }
        return escaped.toString();
    }

    public static void reportViolation(ConstraintValidatorContext context, String violation) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(violation)
                .addConstraintViolation();
    }

    public static Optional<String> verifyEcmaSafeId(@Nullable Long value) {
        if (value == null || (value > 0 && value <= FieldLimits.MAX_ECMA_SAFE_LONG)) {
            return Optional.empty();
        }
        return Optional.of("ID must be greater than 0 and within ECMAScript safe integer range");
    }

    public static Optional<String> verifyLength(
            @Nullable String value,
            int min,
            int max,
            String fieldName
    ) {
        if (value == null) {
            return Optional.empty();
        }
        var length = value.length();
        if (length < min || length > max) {
            if (max == Integer.MAX_VALUE) {
                return Optional.of(fieldName + " length must be at least " + min);
            }
            if (min == max) {
                return Optional.of(fieldName + " length must be " + min);
            }
            return Optional.of("%s length must be between %s and %s".formatted(fieldName, min, max));
        }
        return Optional.empty();
    }

    public static boolean isAsciiHex(char c) {
        return HexFormat.isHexDigit(c);
    }

    public static boolean isAsciiHex(String value) {
        return value.chars().allMatch(HexFormat::isHexDigit);
    }

    public static boolean isSlugOrId(String value) {
        if (value.isEmpty()) {
            return false;
        }
        var c0 = value.charAt(0);
        var cl = value.charAt(value.length() - 1);
        if (c0 == '-' || cl == '-') {
            return false;
        }
        return value.chars().allMatch(
                c -> CharUtils.isAsciiAlphanumeric((char) c) || c == '-'
        );
    }

    public static boolean isSlug(String value) {
        return SLUG_PATTERN.matcher(value).matches()
                && value.charAt(0) != '-'
                && value.charAt(value.length() - 1) != '-'
                && !value.contains("--");
    }

    public static Optional<String> verifySlugOrId(@Nullable String value, int min, int max) {
        var lengthViolation = verifyLength(value, min, max, "Slug or id");
        if (lengthViolation.isPresent()) {
            return lengthViolation;
        }
        if (value == null) {
            return Optional.empty();
        }
        if (!isSlugOrId(value)) {
            return Optional.of("Invalid slug or id");
        }
        return Optional.empty();
    }

    public static Optional<String> verifySlug(@Nullable String value, int min, int max) {
        var lengthViolation = verifyLength(value, min, max, "Slug");
        if (lengthViolation.isPresent()) {
            return lengthViolation;
        }
        if (value == null) {
            return Optional.empty();
        }
        if (!isSlug(value)) {
            return Optional.of("Invalid slug");
        }
        return Optional.empty();
    }

    /**
     * Cheap URL guard for values later used as an outbound base URI: scheme whitelist, no userinfo/control characters,
     * and rejection of loopback/link-local/metadata IP literals plus known metadata hostnames. DNS names are not
     * resolved, so a hostname pointing at a blocked address is not detected here; private network hosts are allowed
     * because self-hosted git servers use them.
     */
    public static Optional<String> verifyHttpUrl(@Nullable String value) {
        return verifyHttpUrl(value, false);
    }

    /**
     * Same guard as {@link #verifyHttpUrl(String)}; {@code allowLoopback} only relaxes the localhost hostname and
     * loopback IP literals, never metadata or link-local targets.
     */
    public static Optional<String> verifyHttpUrl(@Nullable String value, boolean allowLoopback) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        for (int i = 0; i < value.length(); i++) {
            if (Character.isISOControl(value.charAt(i))) {
                return Optional.of("URL must not contain control characters");
            }
        }
        URI uri;
        try {
            uri = URI.create(value);
        } catch (IllegalArgumentException e) {
            return Optional.of("Invalid URL");
        }
        var scheme = uri.getScheme();
        if (scheme == null || !ALLOWED_URL_SCHEMES.contains(scheme.toLowerCase(Locale.ROOT))) {
            return Optional.of("URL scheme must be http or https");
        }
        if (uri.getUserInfo() != null) {
            return Optional.of("URL must not contain userinfo");
        }
        var host = uri.getHost();
        if (host == null || host.isBlank()) {
            return Optional.of("URL must have a host");
        }
        var normalizedHost = host.toLowerCase(Locale.ROOT);
        if (DENIED_URL_HOSTS.contains(normalizedHost)
                || (!allowLoopback && LOCALHOST_HOST.equals(normalizedHost))) {
            return Optional.of("URL host is not allowed");
        }
        var ipLiteral = host.startsWith("[") && host.endsWith("]")
                ? host.substring(1, host.length() - 1)
                : host;
        if (isDeniedIpLiteral(ipLiteral, allowLoopback)) {
            return Optional.of("URL host is not allowed");
        }
        return Optional.empty();
    }

    private static boolean isDeniedIpLiteral(String host, boolean allowLoopback) {
        if (!IP_LITERAL_PATTERN.matcher(host).matches()) {
            return false;
        }
        try {
            var address = InetAddress.getByName(host);
            return (!allowLoopback && address.isLoopbackAddress())
                    || address.isLinkLocalAddress()
                    || address.isAnyLocalAddress();
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isIllegalWhitespace(char c) {
        if (c == ' ') {
            return false;
        }
        return Character.isWhitespace(c) || c == IDEOGRAPHIC_SPACE || c == NO_BREAK_SPACE;
    }

    public static Optional<String> verifyName(@Nullable String value, int max) {
        if (value == null || value.isEmpty()) {
            return Optional.empty();
        }
        if (value.length() > max) {
            return Optional.of("Name length must be at most " + max);
        }
        for (var i = 0; i < value.length(); i++) {
            if (isIllegalWhitespace(value.charAt(i))) {
                return Optional.of("Name must not contain line breaks, tabs or full-width spaces");
            }
        }
        if (value.contains("  ")) {
            return Optional.of("Name must not contain consecutive spaces");
        }
        if (!NAME_PATTERN.matcher(value).matches()) {
            return Optional.of(
                    "Name must start and end with a letter or digit, and contain only letters, digits,"
                            + " the symbols " + NAME_SYMBOLS + " and single spaces");
        }
        return Optional.empty();
    }

    public static Optional<String> verifyHex(@Nullable String value) {
        if (value == null || value.isEmpty()) {
            return Optional.empty();
        }
        if (!isAsciiHex(value)) {
            return Optional.of("Invalid hex");
        }
        return Optional.empty();
    }

    public static Optional<String> verifyGitCommitSha(@Nullable String value, int... allowedLengths) {
        if (value == null || value.isEmpty()) {
            return Optional.empty();
        }
        if (!isAsciiHex(value)) {
            return Optional.of("Invalid git commit sha");
        }
        for (var len : allowedLengths) {
            if (value.length() == len) {
                return Optional.empty();
            }
        }
        if (allowedLengths.length == 1) {
            return Optional.of("Git commit sha length must be " + allowedLengths[0]);
        }
        return Optional.of("Git commit sha length must be one of "
                + StringUtils.join(ArrayUtils.toObject(allowedLengths), ", "));
    }

    private static boolean isAsciiNamespaceNamePart(char c) {
        return CharUtils.isAsciiAlphanumeric(c)
                || c == ' ' || c == '-' || c == '_' || c == '/' || c == '$' || c == '{' || c == '}';
    }

    public static boolean isNamespaceName(String value) {
        if (value.isEmpty()) {
            return false;
        }
        if (value.charAt(0) == ' ' || value.charAt(value.length() - 1) == ' ') {
            return false;
        }
        if (value.matches("^-+$")) {
            return false;
        }
        for (var c : value.toCharArray()) {
            if (!isAsciiNamespaceNamePart(c)) {
                return false;
            }
        }
        return true;
    }

    public static Optional<String> verifyNamespaceName(@Nullable String value, int min, int max) {
        if (value == null) {
            return Optional.empty();
        }
        var length = value.length();
        if (length < min || length > max) {
            return Optional.of("Namespace name length must be between %s and %s".formatted(min, max));
        }
        if (!isNamespaceName(value)) {
            if (value.charAt(0) == ' ' || value.charAt(value.length() - 1) == ' ') {
                return Optional.of("Namespace name must not start or end with a space");
            }
            if (value.matches("^-+$")) {
                return Optional.of("Namespace name must not consist only of hyphens");
            }
            return Optional.of("Namespace name may contain only letters, digits, spaces and the characters - _ / $ { }");
        }
        return Optional.empty();
    }

}
