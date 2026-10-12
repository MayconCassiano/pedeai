package com.hamburgueria.service;

import com.hamburgueria.web.ApiException;
import jakarta.annotation.PostConstruct;
import java.net.URI;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class SupabaseRemoteImageStore implements RemoteImageStore {

    private static final Logger log = LoggerFactory.getLogger(SupabaseRemoteImageStore.class);

    private final String supabaseUrl;
    private final String serviceRoleKey;
    private final String bucket;
    private final RestClient restClient;

    public SupabaseRemoteImageStore(
            @Value("${SUPABASE_URL:${app.supabase.url:}}") String supabaseUrl,
            @Value("${SUPABASE_SERVICE_ROLE_KEY:${app.supabase.service-role-key:}}") String serviceRoleKey,
            @Value("${SUPABASE_STORAGE_BUCKET:${app.supabase.storage-bucket:product-images}}") String bucket,
            RestClient.Builder restClientBuilder) {
        this.supabaseUrl = firstNonBlank(
                trimTrailingSlash(supabaseUrl),
                trimTrailingSlash(System.getenv("SUPABASE_URL")),
                trimTrailingSlash(System.getenv("APP_SUPABASE_URL")));
        this.serviceRoleKey = firstNonBlank(
                trim(serviceRoleKey),
                trim(System.getenv("SUPABASE_SERVICE_ROLE_KEY")),
                trim(System.getenv("APP_SUPABASE_SERVICE_ROLE_KEY")));
        this.bucket = firstNonBlank(
                trim(bucket),
                trim(System.getenv("SUPABASE_STORAGE_BUCKET")),
                "product-images");
        this.restClient = restClientBuilder.build();
    }

    @PostConstruct
    void logConfiguration() {
        log.info(
                "Image storage remote config urlConfigured={} keyConfigured={} bucket={}",
                urlConfigured(),
                keyConfigured(),
                bucket);
    }

    @Override
    public boolean enabled() {
        return urlConfigured() && keyConfigured();
    }

    @Override
    public boolean urlConfigured() {
        return !supabaseUrl.isBlank();
    }

    @Override
    public boolean keyConfigured() {
        return !serviceRoleKey.isBlank();
    }

    @Override
    public String bucketName() {
        return bucket;
    }

    @Override
    public void upload(String objectPath, byte[] content, String contentType) {
        if (!enabled()) {
            log.warn(
                    "Supabase storage upload skipped because remote is not configured urlConfigured={} keyConfigured={} bucket={} objectPath={}",
                    urlConfigured(),
                    keyConfigured(),
                    bucket,
                    objectPath);
            throw new ApiException(500, "Armazenamento remoto não configurado");
        }
        String endpoint = supabaseUrl + "/storage/v1/object/" + bucket + "/" + objectPath;
        log.info(
                "Supabase storage upload starting objectPath={} bucket={} bytes={} contentType={}",
                objectPath,
                bucket,
                content.length,
                contentType);
        try {
            ResponseEntity<String> response = restClient.post()
                    .uri(URI.create(endpoint))
                    .header("Authorization", "Bearer " + serviceRoleKey)
                    .header("apikey", serviceRoleKey)
                    .header("x-upsert", "true")
                    .contentType(MediaType.parseMediaType(contentType))
                    .body(content)
                    .retrieve()
                    .toEntity(String.class);
            int status = response.getStatusCode().value();
            String body = response.getBody();
            if (!response.getStatusCode().is2xxSuccessful() || !uploadConfirmed(body, objectPath)) {
                log.warn(
                        "Supabase storage upload rejected objectPath={} status={} cause={}",
                        objectPath,
                        status,
                        safeCause(body));
                throw new ApiException(502, "Falha ao enviar imagem para o armazenamento");
            }
            log.info("Supabase storage upload succeeded objectPath={} status={}", objectPath, status);
        } catch (ApiException ex) {
            throw ex;
        } catch (RestClientResponseException ex) {
            log.warn(
                    "Supabase storage upload failed objectPath={} status={} cause={}",
                    objectPath,
                    ex.getStatusCode().value(),
                    safeCause(ex.getResponseBodyAsString()));
            throw new ApiException(502, "Falha ao enviar imagem para o armazenamento");
        } catch (RestClientException | IllegalArgumentException ex) {
            log.warn(
                    "Supabase storage upload failed objectPath={} cause={}",
                    objectPath,
                    ex.getClass().getSimpleName());
            throw new ApiException(502, "Falha ao enviar imagem para o armazenamento");
        }
    }

    @Override
    public void delete(String objectPath) {
        if (!enabled() || objectPath == null || objectPath.isBlank()) {
            return;
        }
        String endpoint = supabaseUrl + "/storage/v1/object/" + bucket + "/" + objectPath;
        try {
            restClient.delete()
                    .uri(URI.create(endpoint))
                    .header("Authorization", "Bearer " + serviceRoleKey)
                    .header("apikey", serviceRoleKey)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Supabase storage delete succeeded objectPath={}", objectPath);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404) {
                return;
            }
            log.warn(
                    "Supabase storage delete failed objectPath={} status={}",
                    objectPath,
                    ex.getStatusCode().value());
            throw new ApiException(502, "Falha ao remover imagem do armazenamento");
        } catch (RestClientException | IllegalArgumentException ex) {
            log.warn("Supabase storage delete failed objectPath={}", objectPath);
            throw new ApiException(502, "Falha ao remover imagem do armazenamento");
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
                log.warn("Supabase storage download empty objectPath={} status={}", objectPath, response.getStatusCode().value());
                return Optional.empty();
            }
            MediaType mediaType = response.getHeaders().getContentType();
            String type = mediaType != null ? mediaType.toString() : guessContentType(objectPath);
            log.info(
                    "Supabase storage download succeeded objectPath={} status={} bytes={}",
                    objectPath,
                    response.getStatusCode().value(),
                    body.length);
            return Optional.of(new RemoteObject(body, type));
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            log.warn(
                    "Supabase storage download failed objectPath={} status={} cause={}",
                    objectPath,
                    status,
                    safeCause(ex.getResponseBodyAsString()));
            if (status == 400 || status == 401 || status == 403 || status == 404) {
                return Optional.empty();
            }
            throw new ApiException(502, "Falha ao carregar imagem do armazenamento");
        } catch (RestClientException | IllegalArgumentException ex) {
            log.warn(
                    "Supabase storage download failed objectPath={} cause={}",
                    objectPath,
                    ex.getClass().getSimpleName());
            throw new ApiException(502, "Falha ao carregar imagem do armazenamento");
        }
    }

    static boolean uploadConfirmed(String body, String objectPath) {
        if (body == null || body.isBlank() || objectPath == null || objectPath.isBlank()) {
            return false;
        }
        return body.contains(objectPath);
    }

    static String safeCause(String body) {
        if (body == null || body.isBlank()) {
            return "empty";
        }
        String compact = body.replaceAll("\\s+", " ").trim();
        if (compact.regionMatches(true, 0, "eyJ", 0, 3) || compact.toLowerCase().contains("bearer ")) {
            return "redacted";
        }
        return compact.length() > 180 ? compact.substring(0, 180) : compact;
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

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return "";
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String trimTrailingSlash(String value) {
        String trimmed = trim(value);
        return trimmed.replaceAll("/+$", "");
    }
}
