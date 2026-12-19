package com.devguard.api.testutil;

import java.security.SecureRandom;
import java.util.Base64;

public final class TestConfigSecrets {
    private static final String MONITOR_KEY = generateKey();

    private TestConfigSecrets() { }

    public static String monitorEncryptionKey() { return MONITOR_KEY; }

    private static String generateKey() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }
}
