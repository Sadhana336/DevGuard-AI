package com.devguard.api.monitor;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;

import com.devguard.api.common.BadRequestException;
import org.apache.hc.client5.http.SystemDefaultDnsResolver;
import org.springframework.stereotype.Component;

@Component
public final class PublicDestinationResolver {
    private final SystemDefaultDnsResolver delegate = SystemDefaultDnsResolver.INSTANCE;

    public URI validate(String input) {
        try {
            URI uri = URI.create(input.trim()).normalize();
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            String host = uri.getHost();
            if ((!scheme.equals("https") && !scheme.equals("http")) || host == null || host.isBlank()
                    || uri.getUserInfo() != null || uri.getFragment() != null || uri.getRawQuery() != null || host.endsWith(".")) {
                throw new BadRequestException("Monitor URL must be an absolute HTTP(S) URL without credentials or fragments.");
            }
            String normalizedHost = host.toLowerCase(Locale.ROOT);
            if (normalizedHost.equals("localhost") || normalizedHost.endsWith(".localhost")
                    || normalizedHost.endsWith(".local") || normalizedHost.equals("metadata.google.internal")
                    || normalizedHost.equals("metadata.goog")) {
                throw new BadRequestException("Monitor destination is not publicly routable.");
            }
            resolve(normalizedHost); // fail closed before saving; the connection manager repeats this at connect time.
            return uri;
        } catch (BadRequestException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BadRequestException("Monitor URL is invalid or does not resolve to a public address.");
        }
    }

    public InetAddress[] resolve(String host) throws UnknownHostException {
        InetAddress[] addresses = delegate.resolve(host);
        if (addresses.length == 0) throw new UnknownHostException("No destination addresses.");
        for (InetAddress address : addresses) {
            if (!isPublic(address)) throw new UnknownHostException("Destination address is not publicly routable.");
        }
        return addresses;
    }

    static boolean isPublic(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) return false;
        byte[] bytes = address.getAddress();
        if (address instanceof Inet4Address) {
            int a = bytes[0] & 255, b = bytes[1] & 255;
            if (a == 0 || a == 10 || a == 127 || a >= 224) return false;
            if (a == 100 && b >= 64 && b <= 127) return false;
            if (a == 169 && b == 254) return false;
            if (a == 168 && b == 63 && (bytes[2] & 255) == 129 && (bytes[3] & 255) == 16) return false;
            if (a == 172 && b >= 16 && b <= 31) return false;
            if (a == 192 && (b == 0 || b == 168)) return false;
            if (a == 192 && b == 88 && (bytes[2] & 255) == 99) return false;
            if (a == 198 && (b == 18 || b == 19 || b == 51)) return false;
            if (a == 203 && b == 0 && (bytes[2] & 255) == 113) return false;
            return true;
        }
        if (address instanceof Inet6Address) {
            int first = bytes[0] & 255;
            if ((first & 0xfe) == 0xfc) return false; // unique-local fc00::/7
            if (first == 0x00 && (bytes[1] & 255) == 0x64 && (bytes[2] & 255) == 0xff
                    && (bytes[3] & 255) == 0x9b) return false; // NAT64 translation prefixes
            if (first == 0x20 && (bytes[1] & 255) == 0x01) {
                int third = bytes[2] & 255, fourth = bytes[3] & 255;
                if (third == 0x0d && fourth == 0xb8) return false; // documentation 2001:db8::/32
                if (third == 0 && (fourth == 0 || fourth == 2 || (fourth >= 0x10 && fourth <= 0x1f))) return false;
            }
            if (first == 0x20 && (bytes[1] & 255) == 0x02) return false; // 6to4 transition address
            if (first == 0x20 && (bytes[1] & 255) == 0x01 && (bytes[2] & 255) == 0x00
                    && (bytes[3] & 255) == 0x00) return false; // Teredo transition address
            return true;
        }
        return false;
    }
}
