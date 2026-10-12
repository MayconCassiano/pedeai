package com.hamburgueria.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hamburgueria.domain.Store;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestStoreCleanupFilterTest {

    @AfterEach
    void clear() {
        RequestStoreHolder.clear();
    }

    @Test
    void clearsTheStoreWhenTheRequestSucceedsAndWhenItFails() throws Exception {
        RequestStoreCleanupFilter filter = new RequestStoreCleanupFilter();
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        Store first = new Store();
        first.setSlug("primeira");

        assertThatThrownBy(() -> filter.doFilter(request, response, (req, res) -> {
                    RequestStoreHolder.bind(first);
                    assertThat(RequestStoreHolder.current()).isSameAs(first);
                    throw new ServletException("falha");
                }))
                .isInstanceOf(ServletException.class);
        assertThat(RequestStoreHolder.current()).isNull();

        Store second = new Store();
        second.setSlug("segunda");
        filter.doFilter(request, response, (req, res) -> {
            assertThat(RequestStoreHolder.current()).isNull();
            RequestStoreHolder.bind(second);
            assertThat(RequestStoreHolder.current().getSlug()).isEqualTo("segunda");
        });
        assertThat(RequestStoreHolder.current()).isNull();
    }
}
