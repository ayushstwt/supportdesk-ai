package com.ayushstwt.supportdesk.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The format and hashing of tenant keys: {@code sd_<8 character prefix>_<256 bit secret>}. */
public final class ApiKeys {

    private static final String PREFIX_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    // The prefix has no underscore, but the base64url secret may
    private static final Pattern FORMAT = Pattern.compile("sd_([A-Za-z0-9]{8})_[A-Za-z0-9_-]{43}");
    private static final SecureRandom RANDOM = new SecureRandom();

    private ApiKeys() {
    }

    public record Generated(String key, String prefix) {

        @Override
        public String toString() {
            return "Generated[prefix=" + prefix + "]";
        }
    }

    public static Generated generate() {
        StringBuilder prefix = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            prefix.append(PREFIX_ALPHABET.charAt(RANDOM.nextInt(PREFIX_ALPHABET.length())));
        }
        byte[] secret = new byte[32];
        RANDOM.nextBytes(secret);
        String key = "sd_" + prefix + "_" + Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
        return new Generated(key, prefix.toString());
    }

    /** The lookup prefix, or empty if the text does not have the form of a key. */
    public static Optional<String> prefixOf(String key) {
        Matcher matcher = FORMAT.matcher(key);
        return matcher.matches() ? Optional.of(matcher.group(1)) : Optional.empty();
    }

    // A fast hash is enough: the secret is random and too long to guess, unlike a password
    public static String hash(String key) {
        return HexFormat.of().formatHex(sha256(key));
    }

    public static boolean matchesHash(String key, String storedHash) {
        return MessageDigest.isEqual(hash(key).getBytes(StandardCharsets.US_ASCII),
                storedHash.getBytes(StandardCharsets.US_ASCII));
    }

    /** Compares two secrets in a time that depends on neither their content nor their length. */
    public static boolean sameSecret(String first, String second) {
        return MessageDigest.isEqual(sha256(first), sha256(second));
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
