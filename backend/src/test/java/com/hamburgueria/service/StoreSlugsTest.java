package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hamburgueria.web.ApiException;
import org.junit.jupiter.api.Test;

class StoreSlugsTest {

    @Test
    void acceptsLowercaseSlug() {
        assertThat(StoreSlugs.requireValid("joaoburger")).isEqualTo("joaoburger");
        assertThat(StoreSlugs.requireValid("joao-burger-2")).isEqualTo("joao-burger-2");
    }

    @Test
    void rejectsBlankUppercaseAndSpacedSlugs() {
        assertThatThrownBy(() -> StoreSlugs.requireValid(null))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(400);
        assertThatThrownBy(() -> StoreSlugs.requireValid("JoaoBurger"))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> StoreSlugs.requireValid("joao burger"))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> StoreSlugs.requireValid("-joao"))
                .isInstanceOf(ApiException.class);
    }
}
