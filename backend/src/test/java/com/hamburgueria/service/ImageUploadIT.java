package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hamburgueria.domain.Product;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.security.JwtService;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ImageUploadIT {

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
    MockMvc mockMvc;

    @Autowired
    CatalogAdminService catalogAdminService;

    @Autowired
    JwtService jwtService;

    @Autowired
    UserRepository userRepository;

    @Value("${app.upload-dir}")
    String uploadDir;

    @Test
    void authenticatedUploadPersistsPathAndServesImageWithoutLogin() throws Exception {
        Product product = catalogAdminService.createProduct(
                catalogAdminService.categories().getFirst().getId(),
                "Burger foto",
                "desc",
                new BigDecimal("25.00"),
                1);
        MockMultipartFile file = new MockMultipartFile(
                "file", "burger.jpg", "image/jpeg", new byte[] {(byte) 0xFF, (byte) 0xD8, 1, 2, 3});

        String body = mockMvc.perform(multipart("/api/admin/products/" + product.getId() + "/image")
                        .file(file)
                        .header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imagePath").isNotEmpty())
                .andExpect(jsonPath("$.imageUrl").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String imagePath = body.replaceAll(".*\"imagePath\":\"([^\"]+)\".*", "$1");
        String imageUrl = body.replaceAll(".*\"imageUrl\":\"([^\"]+)\".*", "$1");
        assertThat(imagePath).endsWith(".jpg");
        assertThat(imageUrl).isEqualTo("/api/public/images/" + imagePath);
        assertThat(Files.exists(Path.of(uploadDir).resolve(imagePath))).isTrue();

        mockMvc.perform(get("/api/public/images/" + imagePath))
                .andExpect(status().isOk());

        String catalog = mockMvc.perform(get("/api/public/catalog"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(catalog).contains("\"imageUrl\":\"/api/public/images/" + imagePath + "\"");
    }

    @Test
    void rejectsInvalidFileAndUnauthenticatedUpload() throws Exception {
        Product product = catalogAdminService.createProduct(
                catalogAdminService.categories().getFirst().getId(),
                "Sem upload",
                "desc",
                new BigDecimal("10.00"),
                2);
        MockMultipartFile gif = new MockMultipartFile("file", "x.gif", "image/gif", new byte[] {1, 2, 3});
        mockMvc.perform(multipart("/api/admin/products/" + product.getId() + "/image").file(gif))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(multipart("/api/admin/products/" + product.getId() + "/image")
                        .file(gif)
                        .header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Tipo de imagem não permitido"));
        assertThat(catalogAdminService.getProduct(product.getId()).getImagePath()).isNull();
    }

    @Test
    void missingLocalImageReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/public/images/does-not-exist.png"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Imagem não encontrada"));
    }

    private String adminToken() {
        return jwtService.generate(userRepository.findByEmail("admin@hamburgueria.local").orElseThrow());
    }
}
