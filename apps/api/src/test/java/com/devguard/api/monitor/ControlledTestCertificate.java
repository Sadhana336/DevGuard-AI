package com.devguard.api.monitor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.UUID;
import java.util.Base64;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;

final class ControlledTestCertificate implements AutoCloseable {
    private static final String ALIAS = "devguard-monitor-test";
    private final Path keyStorePath;
    private final KeyStore keyStore;
    private final char[] password;

    private ControlledTestCertificate(Path keyStorePath, KeyStore keyStore, char[] password) {
        this.keyStorePath = keyStorePath;
        this.keyStore = keyStore;
        this.password = password;
    }

    static ControlledTestCertificate create() throws Exception {
        Path directory = Path.of("build", "test-certificates");
        Files.createDirectories(directory);
        Path path = directory.resolve("monitor-" + UUID.randomUUID() + ".p12");
        byte[] passwordBytes = new byte[32];
        new SecureRandom().nextBytes(passwordBytes);
        char[] password = Base64.getUrlEncoder().withoutPadding().encodeToString(passwordBytes).toCharArray();
        String executable = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").toLowerCase().contains("win") ? "keytool.exe" : "keytool").toString();
        Process process = new ProcessBuilder(executable, "-genkeypair", "-alias", ALIAS, "-keyalg", "RSA",
                "-keysize", "2048", "-validity", "3650", "-dname", "CN=localhost",
                "-ext", "SAN=dns:localhost,ip:127.0.0.1", "-storetype", "PKCS12", "-keystore", path.toString(),
                "-storepass", new String(password), "-keypass", new String(password), "-noprompt")
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        if (!process.waitFor(20, java.util.concurrent.TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IllegalStateException("Controlled TLS test certificate generation timed out.");
        }
        if (process.exitValue() != 0) throw new IllegalStateException("Controlled TLS test certificate generation failed.");
        KeyStore store = KeyStore.getInstance("PKCS12");
        try (var input = Files.newInputStream(path)) { store.load(input, password); }
        java.util.Arrays.fill(passwordBytes, (byte) 0);
        return new ControlledTestCertificate(path, store, password);
    }

    X509Certificate certificate() throws Exception {
        return (X509Certificate) keyStore.getCertificate(ALIAS);
    }

    SSLContext serverContext() throws Exception {
        KeyManagerFactory keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keyManagers.init(keyStore, password);
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(keyManagers.getKeyManagers(), null, new SecureRandom());
        return context;
    }

    @Override
    public void close() throws Exception {
        Files.deleteIfExists(keyStorePath);
        java.util.Arrays.fill(password, '\0');
    }
}
