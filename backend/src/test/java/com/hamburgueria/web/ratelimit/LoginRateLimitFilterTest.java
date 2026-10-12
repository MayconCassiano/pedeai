package com.hamburgueria.web.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class LoginRateLimitFilterTest {

    @Test
    void matchesLoginAndPublicInvitePostsOnly() {
        assertThat(LoginRateLimitFilter.isLoginPost(post("/api/auth/login"))).isTrue();
        assertThat(LoginRateLimitFilter.isInvitePost(post("/api/public/invites/validate"))).isTrue();
        assertThat(LoginRateLimitFilter.isInvitePost(post("/api/public/invites/accept"))).isTrue();
        assertThat(LoginRateLimitFilter.isInvitePost(post("/api/public/invites/other"))).isFalse();
        assertThat(LoginRateLimitFilter.isInvitePost(get("/api/public/invites/validate"))).isFalse();
        assertThat(LoginRateLimitFilter.isLoginPost(post("/api/public/invites/accept"))).isFalse();
    }

    private static MockHttpServletRequest post(String uri) {
        return new MockHttpServletRequest("POST", uri);
    }

    private static MockHttpServletRequest get(String uri) {
        return new MockHttpServletRequest("GET", uri);
    }
}