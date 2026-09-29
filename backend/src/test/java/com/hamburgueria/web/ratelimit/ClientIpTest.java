package com.hamburgueria.web.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class ClientIpTest {

    @Test
    void ignoresForwardedHeaderWhenNotTrusted() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.8");
        request.addHeader("X-Forwarded-For", "203.0.113.10, 10.0.0.1");
        assertThat(ClientIp.resolve(request, false)).isEqualTo("10.0.0.8");
    }

    @Test
    void usesFirstForwardedIpWhenTrusted() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.8");
        request.addHeader("X-Forwarded-For", "203.0.113.10, 10.0.0.1");
        assertThat(ClientIp.resolve(request, true)).isEqualTo("203.0.113.10");
    }
}
