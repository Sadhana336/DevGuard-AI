package com.devguard.api.monitor;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.List;
import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.X509TrustManager;

/** Reads the peer's presented leaf certificate only; callers must pass addresses already checked by the SSRF policy. */
final class CertificateExpiryReader {
    private CertificateExpiryReader() { }

    static Instant read(URI uri, InetAddress[] vettedAddresses, int timeoutMillis) throws Exception {
        int port = uri.getPort() == -1 ? 443 : uri.getPort();
        Exception last = null;
        for (InetAddress address : vettedAddresses) {
            try (var socket = new java.net.Socket()) {
                socket.connect(new InetSocketAddress(address, port), timeoutMillis);
                socket.setSoTimeout(timeoutMillis);
                var readOnlyTrustManager = new X509TrustManager() {
                    @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
                    @Override public void checkClientTrusted(X509Certificate[] chain, String authType) { }
                    @Override public void checkServerTrusted(X509Certificate[] chain, String authType) { }
                };
                SSLContext context = SSLContext.getInstance("TLS");
                context.init(null, new X509TrustManager[] {readOnlyTrustManager}, new SecureRandom());
                try (SSLSocket tls = (SSLSocket) context.getSocketFactory().createSocket(socket, uri.getHost(), port, true)) {
                    var parameters = tls.getSSLParameters();
                    if (!uri.getHost().matches("[0-9.]+") && uri.getHost().indexOf(':') < 0)
                        parameters.setServerNames(List.of(new SNIHostName(uri.getHost())));
                    tls.setSSLParameters(parameters);
                    tls.startHandshake();
                    var certificates = tls.getSession().getPeerCertificates();
                    if (certificates.length > 0 && certificates[0] instanceof X509Certificate leaf)
                        return expiryOf(leaf);
                }
            } catch (Exception exception) { last = exception; }
        }
        throw last == null ? new java.io.IOException("TLS certificate unavailable") : last;
    }

    static Instant expiryOf(X509Certificate certificate) {
        return certificate.getNotAfter().toInstant();
    }
}
