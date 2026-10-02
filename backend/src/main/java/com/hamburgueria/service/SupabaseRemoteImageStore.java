package com.hamburgueria.service;

import com.hamburgueria.web.ApiException;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class SupabaseRemoteImageStore implements RemoteImageStore {

    private final String supabaseUrl;
    private final String serviceRoleKey;
    private final String bucket;
    private final RestClient restClient;

    public SupabaseRemoteImageStore(
            @Value("${app.supabase.url:}") String supabaseUrl,
            @Value("${app.supabase.service-role-key:}") String serviceRoleKey,
            @Value("${app.supabase.storage-bucket:product-images}") String bucket,
            RestClient.Builder restClientBuilder) {
        this.supabaseUrl = trimTrailingSlash(supabaseUrl);
        this.serviceRoleKey = serviceRoleKey == null ? "" : serviceRoleKey.trim();
        this.bucket = bucket == null || bucket.isBlank() ? "product-images" : bucket.trim();
        this.restClient = restClientBuilder.build();
    }

    @Override
    public boolean enabled() {
        return !supabaseUrl.isBlank() && !serviceRoleKey.isBlank();
    }

    @Override
    public void upload(String objectPath, byte[] content, String contentType) {
        if (!enabled()) {
            throw new ApiException(500, "Armazenamento remoto não configurado");
        }
        String endpoint = supabaseUrl + "/storage/v1/object/" + bucket + "/" + objectPath;
        try {
            restClient.post()
                    .uri(URI.create(endpoint))
                    .header("Authorization", "Bearer " + serviceRoleKey)
                    .header("apikey", serviceRoleKey)
                    .contentType(MediaType.parseMediaType(contentType))
                    .body(content)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException | IllegalArgumentException ex) {
            throw new ApiException(502, "Falha ao enviar imagem para o armazenamento");
        }
    }

    @Override
    public String publicUrl(String objectPath) {
        return supabaseUrl + "/storage/v1/object/public/" + bucket + "/" + objectPath;
    }

    private static String trimTrailingSlash(String value) {
        if (value == null) {
            return "";
        }
        return value.trim().replaceAll("/+$", "");
    }
}
