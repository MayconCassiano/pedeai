package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hamburgueria.web.ApiException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

class ImageStorageServiceTest {

    @TempDir
    Path tempDir;

    private RemoteImageStore remote;
    private ImageStorageService service;

    @BeforeEach
    void setUp() throws Exception {
        remote = mock(RemoteImageStore.class);
        when(remote.enabled()).thenReturn(false);
        service = new ImageStorageService(tempDir.toString(), remote);
    }

    @Test
    void rejectsEmptyFile() {
        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", new byte[0]);
        assertThatThrownBy(() -> service.store(file))
                .isInstanceOf(ApiException.class)
                .hasMessage("Arquivo obrigatório");
    }

    @Test
    void rejectsDisallowedType() {
        MockMultipartFile file = new MockMultipartFile("file", "a.gif", "image/gif", new byte[] {1, 2, 3});
        assertThatThrownBy(() -> service.store(file))
                .isInstanceOf(ApiException.class)
                .hasMessage("Tipo de imagem não permitido");
    }

    @Test
    void rejectsOversizedFile() {
        MockMultipartFile file = mock(MockMultipartFile.class);
        when(file.isEmpty()).thenReturn(false);
        when(file.getSize()).thenReturn(ImageStorageService.MAX_BYTES + 1);
        when(file.getContentType()).thenReturn("image/jpeg");
        assertThatThrownBy(() -> service.store(file))
                .isInstanceOf(ApiException.class)
                .hasMessage("A imagem deve ter no máximo 8 MB");
        verify(remote, never()).upload(any(), any(), any());
    }

    @Test
    void storesLocallyWhenRemoteDisabled() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "burger.jpg", "image/jpeg", new byte[] {1, 2, 3});
        String stored = service.store(file);
        assertThat(stored).endsWith(".jpg");
        assertThat(stored).doesNotContain("/");
        assertThat(Files.exists(tempDir.resolve(stored))).isTrue();
        assertThat(service.toPublicUrl(stored)).isEqualTo("/api/public/images/" + stored);
        verify(remote, never()).upload(any(), any(), any());
    }

    @Test
    void uploadsToRemoteWhenEnabled() {
        when(remote.enabled()).thenReturn(true);
        when(remote.publicUrl("products/any.jpg"))
                .thenReturn("https://example.supabase.co/storage/v1/object/public/product-images/products/any.jpg");
        MockMultipartFile file = new MockMultipartFile("file", "burger.png", "image/png", new byte[] {9, 8, 7});
        String stored = service.store(file);
        assertThat(stored).startsWith("products/");
        assertThat(stored).endsWith(".png");
        verify(remote).upload(eq(stored), eq(new byte[] {9, 8, 7}), eq("image/png"));
    }

    @Test
    void remoteFailureDoesNotWriteLocalFile() {
        when(remote.enabled()).thenReturn(true);
        doThrow(new ApiException(502, "Falha ao enviar imagem para o armazenamento"))
                .when(remote)
                .upload(any(), any(), any());
        MockMultipartFile file = new MockMultipartFile("file", "burger.jpg", "image/jpeg", new byte[] {1, 2, 3});
        assertThatThrownBy(() -> service.store(file))
                .isInstanceOf(ApiException.class)
                .hasMessage("Falha ao enviar imagem para o armazenamento");
        assertThat(tempDir.toFile().list()).isEmpty();
    }

    @Test
    void publicUrlKeepsAbsoluteHttpAndBuildsSupabaseUrl() {
        when(remote.enabled()).thenReturn(true);
        when(remote.publicUrl("products/abc.webp"))
                .thenReturn("https://proj.supabase.co/storage/v1/object/public/product-images/products/abc.webp");
        assertThat(service.toPublicUrl(null)).isNull();
        assertThat(service.toPublicUrl("https://cdn.example/foto.jpg")).isEqualTo("https://cdn.example/foto.jpg");
        assertThat(service.toPublicUrl("products/abc.webp"))
                .isEqualTo("https://proj.supabase.co/storage/v1/object/public/product-images/products/abc.webp");
        assertThat(service.toPublicUrl("legacy.jpg")).isEqualTo("/api/public/images/legacy.jpg");
    }

    @Test
    void loadPublicPrefersLocalFile() throws Exception {
        Files.write(tempDir.resolve("keep.png"), new byte[] {10, 11, 12});
        var image = service.loadPublic("keep.png");
        assertThat(image.bytes()).containsExactly(10, 11, 12);
        assertThat(image.contentType()).isEqualTo("image/png");
        verify(remote, never()).download(any());
    }

    @Test
    void loadPublicFallsBackToRemoteProductsPath() {
        when(remote.enabled()).thenReturn(true);
        when(remote.download("products/remote.jpg"))
                .thenReturn(java.util.Optional.of(new RemoteImageStore.RemoteObject(new byte[] {7, 7}, "image/jpeg")));
        var image = service.loadPublic("remote.jpg");
        assertThat(image.bytes()).containsExactly(7, 7);
        verify(remote).download("products/remote.jpg");
    }

    @Test
    void loadPublicReturnsNotFoundWhenLocalAndRemoteMiss() {
        when(remote.enabled()).thenReturn(true);
        when(remote.download(any())).thenReturn(java.util.Optional.empty());
        assertThatThrownBy(() -> service.loadPublic("missing.jpg"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Imagem não encontrada");
    }

    @Test
    void loadPublicRejectsPathTraversal() {
        assertThatThrownBy(() -> service.loadPublic("../secret.jpg"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Imagem não encontrada");
    }

    @Test
    void rejectsSilentLocalFallbackWhenDatabaseIsSupabase() throws Exception {
        ImageStorageService production = new ImageStorageService(
                tempDir.toString(),
                "jdbc:postgresql://aws-0-sa-east-1.pooler.supabase.co:6543/postgres",
                "auto",
                remote);
        MockMultipartFile file = new MockMultipartFile("file", "burger.jpg", "image/jpeg", new byte[] {1, 2, 3});
        assertThatThrownBy(() -> production.store(file))
                .isInstanceOf(ApiException.class)
                .hasMessage(ImageStorageService.REMOTE_NOT_CONFIGURED);
        verify(remote, never()).upload(any(), any(), any());
        assertThat(tempDir.toFile().list()).isEmpty();
    }

    @Test
    void catalogUrlUsesSupabaseForNewPathAndProxyForLegacy() {
        when(remote.enabled()).thenReturn(true);
        when(remote.publicUrl("products/abc.webp"))
                .thenReturn("https://proj.supabase.co/storage/v1/object/public/product-images/products/abc.webp");
        assertThat(service.toPublicUrl("products/abc.webp"))
                .isEqualTo("https://proj.supabase.co/storage/v1/object/public/product-images/products/abc.webp");
        assertThat(service.toPublicUrl("legacy-uuid.png")).isEqualTo("/api/public/images/legacy-uuid.png");
    }

    @Test
    void storeForStoreKeepsUploadsInsideThatStoreAndLeavesLegacyFilesAlone() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "../outra.jpg", "image/jpeg", new byte[] {1, 2, 3});
        String legacy = service.store(new MockMultipartFile("file", "velha.jpg", "image/jpeg", new byte[] {4, 5}));
        String stored = service.storeForStore(42, file);

        assertThat(stored).startsWith("stores/42/products/").endsWith(".jpg");
        assertThat(stored).doesNotContain("outra").doesNotContain("..");
        assertThat(Files.readAllBytes(tempDir.resolve(stored))).containsExactly(1, 2, 3);
        assertThat(service.toPublicUrl(stored)).isEqualTo("/api/public/images/" + stored);
        assertThat(service.loadStoreProduct(42, stored.substring("stores/42/products/".length())).bytes())
                .containsExactly(1, 2, 3);
        assertThat(service.loadPublic(legacy).bytes()).containsExactly(4, 5);
        assertThat(service.deleteIfOwned(7, stored)).isFalse();
        assertThat(service.deleteIfOwned(42, legacy)).isFalse();
        assertThat(service.deleteIfOwned(42, "products/abc.jpg")).isFalse();
        assertThat(Files.exists(tempDir.resolve(stored))).isTrue();
        assertThat(Files.exists(tempDir.resolve(legacy))).isTrue();
        assertThat(service.deleteIfOwned(42, stored)).isTrue();
        assertThat(Files.exists(tempDir.resolve(stored))).isFalse();
        assertThat(Files.exists(tempDir.resolve(legacy))).isTrue();
    }
}
