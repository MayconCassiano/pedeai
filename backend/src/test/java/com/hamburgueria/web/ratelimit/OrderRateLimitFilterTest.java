package com.hamburgueria.web.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class OrderRateLimitFilterTest {

    @Test
    void limitsLegacyAndSlugOrderPostsOnly() {
        assertThat(OrderRateLimitFilter.isPublicOrderPost(post("/api/public/orders"))).isTrue();
        assertThat(OrderRateLimitFilter.isPublicOrderPost(post("/api/public/stores/joaoburger/orders"))).isTrue();
        assertThat(OrderRateLimitFilter.isPublicOrderPost(get("/api/public/stores/joaoburger/orders"))).isFalse();
        assertThat(OrderRateLimitFilter.isPublicOrderPost(post("/api/public/stores/joaoburger/orders/2026-10-11/0001")))
                .isFalse();
        assertThat(OrderRateLimitFilter.isPublicOrderPost(post("/api/public/order-preview"))).isFalse();
    }

    private static MockHttpServletRequest post(String uri) {
        return new MockHttpServletRequest("POST", uri);
    }

    private static MockHttpServletRequest get(String uri) {
        return new MockHttpServletRequest("GET", uri);
    }
}
