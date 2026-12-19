package com.devguard.api.monitor;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import com.devguard.api.common.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class MonitorConfigCipher {
    private final JsonMapper json;
    private final byte[] key;

    public MonitorConfigCipher(JsonMapper json, @Value("${MONITOR_CONFIG_ENCRYPTION_KEY:}") String encodedKey) {
        this.json = json;
        try {
            this.key = Base64.getDecoder().decode(encodedKey);
            if (this.key.length != 32) throw new IllegalArgumentException("Expected 32-byte key");
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("MONITOR_CONFIG_ENCRYPTION_KEY must be a base64-encoded 32-byte key.");
        }
    }

    public String encrypt(MonitorRequest request) {
        try {
            byte[] cleartext = json.writeValueAsBytes(request);
            if (cleartext.length > 65536)
                throw new BadRequestException("Monitor request configuration exceeds the 64 KiB limit.");
            byte[] nonce = new byte[12];
            new java.security.SecureRandom().nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            cipher.updateAAD("devguard-monitor-config-v1".getBytes(StandardCharsets.UTF_8));
            byte[] encrypted = cipher.doFinal(cleartext);
            byte[] combined = new byte[nonce.length + encrypted.length];
            System.arraycopy(nonce, 0, combined, 0, nonce.length);
            System.arraycopy(encrypted, 0, combined, nonce.length, encrypted.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (BadRequestException exception) {
            throw exception;
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Could not protect monitor configuration.");
        }
    }

    public MonitorRequest decrypt(String encrypted) {
        try {
            byte[] combined = Base64.getDecoder().decode(encrypted);
            if (combined.length < 29) throw new GeneralSecurityException("Invalid encrypted value");
            byte[] nonce = java.util.Arrays.copyOfRange(combined, 0, 12);
            byte[] ciphertext = java.util.Arrays.copyOfRange(combined, 12, combined.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            cipher.updateAAD("devguard-monitor-config-v1".getBytes(StandardCharsets.UTF_8));
            return json.readValue(cipher.doFinal(ciphertext), MonitorRequest.class);
        } catch (Exception exception) {
            throw new IllegalStateException("Stored monitor configuration could not be decrypted.");
        }
    }
}
