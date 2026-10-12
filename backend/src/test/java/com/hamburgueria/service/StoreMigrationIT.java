package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest
@ActiveProfiles("test")
class StoreMigrationIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("hamburgueria")
            .withUsername("hamburgueria")
            .withPassword("hamburgueria");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void migrationKeepsTheExistingStoreAndDoesNotDuplicateCatalog() {
        Map<String, Object> store = jdbcTemplate.queryForMap(
                "SELECT id, trade_name, slug, status, legacy FROM stores");
        assertThat(store.get("trade_name")).isEqualTo("Hamburgueria");
        assertThat(store.get("slug")).isEqualTo("hamburgueria");
        assertThat(store.get("status")).isEqualTo("ACTIVE");
        assertThat(store.get("legacy")).isEqualTo(true);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM stores", Integer.class)).isEqualTo(1);

        Long storeId = ((Number) store.get("id")).longValue();
        assertThat(jdbcTemplate.queryForObject("SELECT store_id FROM store_settings", Long.class)).isEqualTo(storeId);
        assertThat(jdbcTemplate.queryForObject("SELECT name FROM store_settings", String.class)).isEqualTo("Hamburgueria");
        assertThat(jdbcTemplate.queryForObject("SELECT whatsapp_e164 FROM store_settings", String.class))
                .isEqualTo("558199981042");
        assertThat(jdbcTemplate.queryForObject("SELECT address FROM store_settings", String.class))
                .contains("Rua da Loja");

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM categories", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM products", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM extras", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM store_settings", Integer.class)).isEqualTo(1);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT store_id FROM categories WHERE name = 'Burgers'", Long.class)).isEqualTo(storeId);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT store_id FROM products WHERE name = 'Classic Burger'", Long.class)).isEqualTo(storeId);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT price FROM products WHERE name = 'Classic Burger'", BigDecimal.class))
                .isEqualByComparingTo("29.90");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT store_id FROM extras WHERE name = 'Bacon'", Long.class)).isEqualTo(storeId);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT price FROM extras WHERE name = 'Bacon'", BigDecimal.class))
                .isEqualByComparingTo("5.00");
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM pg_constraint
                WHERE conname = 'uq_stores_slug'
                """,
                Integer.class)).isEqualTo(1);
    }
}
