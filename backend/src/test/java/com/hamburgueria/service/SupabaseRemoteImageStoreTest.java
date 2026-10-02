package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.hamburgueria.web.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class SupabaseRemoteImageStoreTest {

    @Test
    void disabledWithoutCredentials() {
        SupabaseRemoteImageStore store = new SupabaseRemoteImageStore("", "", "product-images", RestClient.builder());
        assertThat(store.enabled()).isFalse();
    }

    @Test
    void buildsPublicUrl() {
        SupabaseRemoteImageStore store = new SupabaseRemoteImageStore(
                "https://abc.supabase.co/",
                "role-key",
                "product-images",
                RestClient.builder());
        assertThat(store.enabled()).isTrue();
        assertThat(store.publicUrl("products/foto.jpg"))
                .isEqualTo("https://abc.supabase.co/storage/v1/object/public/product-images/products/foto.jpg");
    }

    @Test
    void uploadsBinaryWithServiceRoleHeaders() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SupabaseRemoteImageStore store = new SupabaseRemoteImageStore(
                "https://abc.supabase.co",
                "role-key",
                "product-images",
                builder);
        server.expect(requestTo("https://abc.supabase.co/storage/v1/object/product-images/products/foto.jpg"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer role-key"))
                .andExpect(header("apikey", "role-key"))
                .andExpect(header("x-upsert", "true"))
                .andRespond(withSuccess("{\"Key\":\"product-images/products/foto.jpg\"}", MediaType.APPLICATION_JSON));
        store.upload("products/foto.jpg", new byte[] {1, 2, 3}, "image/jpeg");
        server.verify();
    }

    @Test
    void rejectsSuccessfulHttpWithoutObjectConfirmation() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SupabaseRemoteImageStore store = new SupabaseRemoteImageStore(
                "https://abc.supabase.co",
                "role-key",
                "product-images",
                builder);
        server.expect(requestTo("https://abc.supabase.co/storage/v1/object/product-images/products/foto.jpg"))
                .andRespond(withSuccess(" ", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> store.upload("products/foto.jpg", new byte[] {1}, "image/jpeg"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Falha ao enviar imagem para o armazenamento");
        server.verify();
    }

    @Test
    void confirmsUploadResponseAndRedactsSecrets() {
        assertThat(SupabaseRemoteImageStore.uploadConfirmed("{\"Key\":\"product-images/products/foto.jpg\"}", "products/foto.jpg"))
                .isTrue();
        assertThat(SupabaseRemoteImageStore.uploadConfirmed("{\"Key\":\"other\"}", "products/foto.jpg")).isFalse();
        assertThat(SupabaseRemoteImageStore.uploadConfirmed("   ", "products/foto.jpg")).isFalse();
        assertThat(SupabaseRemoteImageStore.safeCause("Bearer super-secret")).isEqualTo("redacted");
        assertThat(SupabaseRemoteImageStore.safeCause("{\"code\":\"NoSuchKey\"}")).contains("NoSuchKey");
    }

    @Test
    void mapsStorageErrorsWithoutExposingKey() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SupabaseRemoteImageStore store = new SupabaseRemoteImageStore(
                "https://abc.supabase.co",
                "role-key",
                "product-images",
                builder);
        server.expect(requestTo("https://abc.supabase.co/storage/v1/object/product-images/products/foto.jpg"))
                .andRespond(withServerError());
        assertThatThrownBy(() -> store.upload("products/foto.jpg", new byte[] {1}, "image/jpeg"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Falha ao enviar imagem para o armazenamento")
                .satisfies(ex -> assertThat(ex.getMessage()).doesNotContain("role-key"));
        server.verify();
    }

    @Test
    void downloadsObjectWithServiceRole() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SupabaseRemoteImageStore store = new SupabaseRemoteImageStore(
                "https://abc.supabase.co",
                "role-key",
                "product-images",
                builder);
        server.expect(requestTo("https://abc.supabase.co/storage/v1/object/product-images/products/foto.jpg"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer role-key"))
                .andRespond(withSuccess().contentType(MediaType.IMAGE_JPEG).body(new byte[] {9, 8, 7}));
        var downloaded = store.download("products/foto.jpg");
        assertThat(downloaded).isPresent();
        assertThat(downloaded.get().bytes()).containsExactly(9, 8, 7);
        server.verify();
    }

    @Test
    void treatsMissingObjectAsEmpty() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SupabaseRemoteImageStore store = new SupabaseRemoteImageStore(
                "https://abc.supabase.co",
                "role-key",
                "product-images",
                builder);
        server.expect(requestTo("https://abc.supabase.co/storage/v1/object/product-images/products/foto.jpg"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).body("{\"code\":\"NoSuchKey\"}"));
        assertThat(store.download("products/foto.jpg")).isEmpty();
        server.verify();
    }
}
