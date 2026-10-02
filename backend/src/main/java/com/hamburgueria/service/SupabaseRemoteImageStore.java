package com.hamburgueria.service;

import com.hamburgueria.web.ApiException;
import java.net.URI;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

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

    @Override
    public Optional<RemoteObject> download(String objectPath) {
        if (!enabled() || objectPath == null || objectPath.isBlank()) {
            return Optional.empty();
        }
        String endpoint = supabaseUrl + "/storage/v1/object/" + bucket + "/" + objectPath;
        try {
            ResponseEntity<byte[]> response = restClient.get()
                    .uri(URI.create(endpoint))
                    .header("Authorization", "Bearer " + serviceRoleKey)
                    .header("apikey", serviceRoleKey)
                    .retrieve()
                    .toEntity(byte[].class);
            byte[] body = response.getBody();
            if (body == null || body.length == 0) {
                return Optional.empty();
            }
            MediaType mediaType = response.getHeaders().getContentType();
            String contentType = mediaType != null ? mediaType.toString() : guessContentType(objectPath);
            return Optional.of(new RemoteObject(body, contentType));
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            if (status == 400 || status == 401 || status == 403 || status == 404) {
                return Optional.empty();
            }
            throw new ApiException(502, "Falha ao carregar imagem do armazenamento");
        } catch (RestClientException | IllegalArgumentException ex) {
            throw new ApiException(502, "Falha ao carregar imagem do armazenamento");
        }
    }

    private static String guessContentType(String objectPath) {
        String lower = objectPath.toLowerCase();
        if (lower.endsWith(".png")) {
            return MediaType.IMAGE_PNG_VALUE;
        }
        if (lower.endsWith(".webp")) {
            return "image/webp";
        }
        return MediaType.IMAGE_JPEG_VALUE;
    }

    private static String trimTrailingSlash(String value) {
        if (value == null) {
            return "";
        }
        return value.trim().replaceAll("/+$", "");
    }
}
