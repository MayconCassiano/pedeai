package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hamburgueria.domain.Product;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.security.JwtService;
import com.hamburgueria.web.ApiException;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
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
class ImageStorageFailureIT {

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

    @MockBean
    RemoteImageStore remoteImageStore;

    @BeforeEach
    void resetRemoteStore() {
        reset(remoteImageStore);
    }

    @Test
    void storageFailureLeavesPreviousImagePath() throws Exception {
        Product product = catalogAdminService.createProduct(
                catalogAdminService.categories().getFirst().getId(),
                "Mantem foto",
                "desc",
                new BigDecimal("18.00"),
                1);
        catalogAdminService.setImage(product.getId(), "legacy-keep.jpg");

        when(remoteImageStore.enabled()).thenReturn(true);
        doThrow(new ApiException(502, "Falha ao enviar imagem para o armazenamento"))
                .when(remoteImageStore)
                .upload(any(), any(), any());

        mockMvc.perform(multipart("/api/admin/products/" + product.getId() + "/image")
                        .file(new MockMultipartFile("file", "nova.jpg", "image/jpeg", new byte[] {4, 5, 6}))
                        .header(
                                "Authorization",
                                "Bearer "
                                        + jwtService.generate(
                                                userRepository.findByEmail("admin@hamburgueria.local").orElseThrow())))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("Falha ao enviar imagem para o armazenamento"));

        assertThat(catalogAdminService.getProduct(product.getId()).getImagePath()).isEqualTo("legacy-keep.jpg");
    }

    @Test
    void successfulRemoteUploadPersistsProductsPathOnlyAfterStore() throws Exception {
        Product product = catalogAdminService.createProduct(
                catalogAdminService.categories().getFirst().getId(),
                "Foto remota",
                "desc",
                new BigDecimal("22.00"),
                2);
        when(remoteImageStore.enabled()).thenReturn(true);
        when(remoteImageStore.publicUrl(any()))
                .thenAnswer(invocation ->
                        "https://proj.supabase.co/storage/v1/object/public/product-images/" + invocation.getArgument(0));

        mockMvc.perform(multipart("/api/admin/products/" + product.getId() + "/image")
                        .file(new MockMultipartFile("file", "nova.jpg", "image/jpeg", new byte[] {4, 5, 6}))
                        .header(
                                "Authorization",
                                "Bearer "
                                        + jwtService.generate(
                                                userRepository.findByEmail("admin@hamburgueria.local").orElseThrow())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imagePath").value(org.hamcrest.Matchers.startsWith("products/")))
                .andExpect(jsonPath("$.imageUrl")
                        .value(org.hamcrest.Matchers.startsWith(
                                "https://proj.supabase.co/storage/v1/object/public/product-images/products/")));

        String stored = catalogAdminService.getProduct(product.getId()).getImagePath();
        assertThat(stored).startsWith("products/").endsWith(".jpg");
        verify(remoteImageStore).upload(eq(stored), eq(new byte[] {4, 5, 6}), eq("image/jpeg"));
    }
}
