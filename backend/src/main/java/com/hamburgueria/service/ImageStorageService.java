package com.hamburgueria.service;

import com.hamburgueria.web.ApiException;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ImageStorageService {

    private static final Logger log = LoggerFactory.getLogger(ImageStorageService.class);
    private static final Set<String> ALLOWED = Set.of("image/jpeg", "image/png", "image/webp");
    public static final long MAX_BYTES = 8L * 1024 * 1024;
    static final String REMOTE_PREFIX = "products/";
    static final String REMOTE_NOT_CONFIGURED =
            "Armazenamento remoto não configurado. Defina SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY e SUPABASE_STORAGE_BUCKET.";

    private final Path uploadDir;
    private final RemoteImageStore remoteImageStore;
    private final String datasourceUrl;
    private final String storageProvider;

    ImageStorageService(String uploadDir, RemoteImageStore remoteImageStore) throws IOException {
        this(uploadDir, "jdbc:postgresql://localhost:5432/hamburgueria", "auto", remoteImageStore);
    }

    @Autowired
    public ImageStorageService(
            @Value("${app.upload-dir}") String uploadDir,
            @Value("${spring.datasource.url:}") String datasourceUrl,
            @Value("${app.storage.provider:auto}") String storageProvider,
            RemoteImageStore remoteImageStore) throws IOException {
        this.uploadDir = Path.of(uploadDir).toAbsolutePath();
        this.datasourceUrl = datasourceUrl == null ? "" : datasourceUrl;
        this.storageProvider = storageProvider == null || storageProvider.isBlank() ? "auto" : storageProvider.trim();
        this.remoteImageStore = remoteImageStore;
        Files.createDirectories(this.uploadDir);
    }

    @PostConstruct
    void logProvider() {
        log.info(
                "Image storage provider={} remoteEnabled={} urlConfigured={} keyConfigured={} bucket={} localFallbackAllowed={}",
                selectedProvider(),
                remoteImageStore.enabled(),
                remoteImageStore.urlConfigured(),
                remoteImageStore.keyConfigured(),
                remoteImageStore.bucketName(),
                allowsLocalFallback());
    }

    public String store(MultipartFile file) {
        ValidatedImage validated = validate(file);
        if (remoteImageStore.enabled()) {
            String objectPath = REMOTE_PREFIX + validated.filename();
            remoteImageStore.upload(objectPath, validated.bytes(), validated.contentType());
            log.info("Product image stored provider=supabase objectPath={}", objectPath);
            return objectPath;
        }
        if (!allowsLocalFallback()) {
            log.warn(
                    "Product image storage rejected provider=unavailable urlConfigured={} keyConfigured={} bucket={}",
                    remoteImageStore.urlConfigured(),
                    remoteImageStore.keyConfigured(),
                    remoteImageStore.bucketName());
            throw new ApiException(500, REMOTE_NOT_CONFIGURED);
        }
        try {
            Files.write(uploadDir.resolve(validated.filename()), validated.bytes());
        } catch (IOException e) {
            throw new ApiException(500, "Falha ao salvar imagem");
        }
        log.info("Product image stored provider=local objectPath={}", validated.filename());
        return validated.filename();
    }

    public String storeForStore(long storeId, MultipartFile file) {
        if (storeId <= 0) {
            throw new ApiException(400, "Loja inválida");
        }
        ValidatedImage validated = validate(file);
        String objectPath = storeObjectPath(storeId, validated.filename());
        if (remoteImageStore.enabled()) {
            remoteImageStore.upload(objectPath, validated.bytes(), validated.contentType());
            log.info("Product image stored provider=supabase objectPath={}", objectPath);
            return objectPath;
        }
        if (!allowsLocalFallback()) {
            throw new ApiException(500, REMOTE_NOT_CONFIGURED);
        }
        try {
            Path target = localStorePath(objectPath);
            Files.createDirectories(target.getParent());
            Files.write(target, validated.bytes());
        } catch (IOException e) {
            throw new ApiException(500, "Falha ao salvar imagem");
        }
        log.info("Product image stored provider=local objectPath={}", objectPath);
        return objectPath;
    }

    public boolean deleteIfOwned(long storeId, String imagePath) {
        if (!isOwnedByStore(storeId, imagePath)) {
            return false;
        }
        if (remoteImageStore.enabled()) {
            try {
                remoteImageStore.delete(imagePath);
                log.info("Product image deleted provider=supabase objectPath={}", imagePath);
                return true;
            } catch (RuntimeException ex) {
                log.warn("Product image delete failed provider=supabase objectPath={}", imagePath);
                return false;
            }
        }
        try {
            return Files.deleteIfExists(localStorePath(imagePath));
        } catch (IOException e) {
            log.warn("Product image delete failed provider=local objectPath={}", imagePath);
            return false;
        }
    }

    public String toPublicUrl(String imagePath) {
        if (imagePath == null || imagePath.isBlank()) {
            return null;
        }
        String value = imagePath.trim();
        if (value.startsWith("http://") || value.startsWith("https://")) {
            return value;
        }
        if (remoteImageStore.enabled() && isRemoteObject(value)) {
            return remoteImageStore.publicUrl(value);
        }
        if (value.startsWith("stores/")) {
            return "/api/public/images/" + value;
        }
        String filename = value.contains("/") ? value.substring(value.lastIndexOf('/') + 1) : value;
        return "/api/public/images/" + filename;
    }

    public Path resolve(String filename) {
        Path path = safeLocalPath(filename);
        if (path == null || !Files.exists(path)) {
            throw new ApiException(404, "Imagem não encontrada");
        }
        return path;
    }

    public PublicImage loadPublic(String filename) {
        String safe = sanitizeFilename(filename);
        Path local = safeLocalPath(safe);
        if (local != null && Files.exists(local)) {
            try {
                log.info("Product image served provider=local objectPath={}", safe);
                return new PublicImage(Files.readAllBytes(local), contentTypeFor(safe));
            } catch (IOException e) {
                throw new ApiException(404, "Imagem não encontrada");
            }
        }
        if (remoteImageStore.enabled()) {
            for (String candidate : remoteCandidates(safe)) {
                var downloaded = remoteImageStore.download(candidate);
                if (downloaded.isPresent()) {
                    RemoteImageStore.RemoteObject object = downloaded.get();
                    String type = object.contentType() == null || object.contentType().isBlank()
                            ? contentTypeFor(safe)
                            : object.contentType();
                    log.info("Product image served provider=supabase objectPath={}", candidate);
                    return new PublicImage(object.bytes(), type);
                }
            }
        }
        log.warn(
                "Product image missing filename={} remoteEnabled={} urlConfigured={} keyConfigured={}",
                safe,
                remoteImageStore.enabled(),
                remoteImageStore.urlConfigured(),
                remoteImageStore.keyConfigured());
        throw new ApiException(404, "Imagem não encontrada");
    }

    public PublicImage loadStoreProduct(long storeId, String filename) {
        String objectPath = storeObjectPath(storeId, filename);
        Path local = localStorePath(objectPath);
        if (Files.exists(local)) {
            try {
                log.info("Product image served provider=local objectPath={}", objectPath);
                return new PublicImage(Files.readAllBytes(local), contentTypeFor(filename));
            } catch (IOException e) {
                throw new ApiException(404, "Imagem não encontrada");
            }
        }
        if (remoteImageStore.enabled()) {
            var downloaded = remoteImageStore.download(objectPath);
            if (downloaded.isPresent()) {
                RemoteImageStore.RemoteObject object = downloaded.get();
                String type = object.contentType() == null || object.contentType().isBlank()
                        ? contentTypeFor(filename)
                        : object.contentType();
                log.info("Product image served provider=supabase objectPath={}", objectPath);
                return new PublicImage(object.bytes(), type);
            }
        }
        throw new ApiException(404, "Imagem não encontrada");
    }

    static String storeObjectPath(long storeId, String filename) {
        if (storeId <= 0) {
            throw new ApiException(404, "Imagem não encontrada");
        }
        return "stores/" + storeId + "/products/" + sanitizeFilename(filename);
    }

    static boolean isOwnedByStore(long storeId, String imagePath) {
        if (storeId <= 0 || imagePath == null || imagePath.isBlank()) {
            return false;
        }
        String prefix = "stores/" + storeId + "/products/";
        if (!imagePath.startsWith(prefix)) {
            return false;
        }
        String filename = imagePath.substring(prefix.length());
        return imagePath.equals(storeObjectPath(storeId, filename));
    }

    boolean allowsLocalFallback() {
        if ("local".equalsIgnoreCase(storageProvider)) {
            return true;
        }
        if ("supabase".equalsIgnoreCase(storageProvider)) {
            return false;
        }
        return !hostedOnSupabasePostgres(datasourceUrl);
    }

    String selectedProvider() {
        if (remoteImageStore.enabled()) {
            return "supabase";
        }
        return allowsLocalFallback() ? "local" : "unavailable";
    }

    static boolean hostedOnSupabasePostgres(String datasourceUrl) {
        return datasourceUrl != null && datasourceUrl.toLowerCase().contains("supabase.co");
    }

    private Path localStorePath(String objectPath) {
        if (!objectPath.startsWith("stores/") || objectPath.contains("..") || objectPath.contains("\\")) {
            throw new ApiException(404, "Imagem não encontrada");
        }
        Path path = uploadDir.resolve(objectPath).normalize();
        if (!path.startsWith(uploadDir)) {
            throw new ApiException(404, "Imagem não encontrada");
        }
        return path;
    }

    private Path safeLocalPath(String filename) {
        String safe = sanitizeFilename(filename);
        Path path = uploadDir.resolve(safe).normalize();
        if (!path.startsWith(uploadDir)) {
            return null;
        }
        return path;
    }

    static String sanitizeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            throw new ApiException(404, "Imagem não encontrada");
        }
        String value = filename.trim();
        if (value.contains("..") || value.contains("/") || value.contains("\\") || value.contains("\0")) {
            throw new ApiException(404, "Imagem não encontrada");
        }
        return value;
    }

    private static String[] remoteCandidates(String filename) {
        return new String[] {REMOTE_PREFIX + filename, filename};
    }

    static String contentTypeFor(String filename) {
        String lower = filename.toLowerCase();
        if (lower.endsWith(".png")) {
            return "image/png";
        }
        if (lower.endsWith(".webp")) {
            return "image/webp";
        }
        return "image/jpeg";
    }

    public record PublicImage(byte[] bytes, String contentType) {}

    private ValidatedImage validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(400, "Arquivo obrigatório");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ApiException(400, "A imagem deve ter no máximo 8 MB");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED.contains(contentType)) {
            throw new ApiException(400, "Tipo de imagem não permitido");
        }
        String ext = switch (contentType) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            default -> ".webp";
        };
        try {
            byte[] bytes = file.getBytes();
            if (bytes.length == 0) {
                throw new ApiException(400, "Arquivo obrigatório");
            }
            if (bytes.length > MAX_BYTES) {
                throw new ApiException(400, "A imagem deve ter no máximo 8 MB");
            }
            return new ValidatedImage(UUID.randomUUID() + ext, contentType, bytes);
        } catch (ApiException e) {
            throw e;
        } catch (IOException e) {
            throw new ApiException(500, "Falha ao salvar imagem");
        }
    }

    static boolean isRemoteObject(String imagePath) {
        return imagePath.startsWith(REMOTE_PREFIX) || imagePath.contains("/");
    }

    private record ValidatedImage(String filename, String contentType, byte[] bytes) {}
}
