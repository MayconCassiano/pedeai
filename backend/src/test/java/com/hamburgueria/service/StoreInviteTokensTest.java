package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StoreInviteTokensTest {

    @Test
    void generatesUniqueUrlSafeTokensAndStoresOnlySha256() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            String token = StoreInviteTokens.generate();
            tokens.add(token);
            assertThat(token).doesNotContain("=").doesNotContain("+").doesNotContain("/");
            assertThat(token.length()).isGreaterThanOrEqualTo(40);
            String hash = StoreInviteTokens.hash(token);
            assertThat(hash).matches("[0-9a-f]{64}");
            assertThat(hash).isNotEqualTo(token);
            assertThat(StoreInviteTokens.hash(token)).isEqualTo(hash);
        }
        assertThat(tokens).hasSize(200);
    }
}