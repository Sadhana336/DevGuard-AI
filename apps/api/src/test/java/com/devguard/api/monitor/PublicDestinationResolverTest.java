package com.devguard.api.monitor;

import org.junit.jupiter.api.Test;

import com.devguard.api.common.BadRequestException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PublicDestinationResolverTest {
    private final PublicDestinationResolver resolver = new PublicDestinationResolver();

    @Test
    void rejectsLocalPrivateLinkLocalAndMetadataDestinations() {
        for (String url : new String[] {"http://localhost/", "http://127.0.0.1/", "http://10.0.0.1/",
                "http://169.254.169.254/latest/meta-data/", "http://168.63.129.16/", "http://[fd00::1]/",
                "http://[64:ff9b::a00:1]/", "http://metadata.google.internal/"}) {
            assertThatThrownBy(() -> resolver.validate(url)).isInstanceOf(BadRequestException.class);
        }
    }

    @Test
    void rejectsCredentialsFragmentsAndInlineQuerySecrets() {
        assertThatThrownBy(() -> resolver.validate("https://user:pass@example.com/path"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> resolver.validate("https://example.com/path#fragment"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> resolver.validate("https://example.com/?token=secret"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void acceptsPublicIpAndRejectsUnsupportedSchemes() {
        assertThat(resolver.validate("https://1.1.1.1/health").getHost()).isEqualTo("1.1.1.1");
        assertThatThrownBy(() -> resolver.validate("file:///etc/passwd"))
                .isInstanceOf(BadRequestException.class);
    }
}
