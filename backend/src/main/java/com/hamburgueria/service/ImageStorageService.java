package com.hamburgueria.service;

import com.hamburgueria.web.ApiException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ImageStorageService {

    private static final Set<String> ALLOWED = Set.of("image/jpeg", "image/png", "image/webp");
    public static final long MAX_BYTES = 8L * 1024 * 1024;
    static final String REMOTE_PREFIX = "products/";

    private final Path uploadDir;
    private final RemoteImageStore remoteImageStore;

    public ImageStorageService(
            @Value("${app.upload-dir}") String uploadDir,
            RemoteImageStore remoteImageStore) throws IOException {
        this.uploadDir = Path.of(uploadDir).toAbsolutePath();
        this.remoteImageStore = remoteImageStore;
        Files.createDirectories(this.uploadDir);
    }

    public String store(MultipartFile file) {
        ValidatedImage validated = validate(file);
        if (remoteImageStore.enabled()) {
            String objectPath = REMOTE_PREFIX + validated.filename();
            remoteImageStore.upload(objectPath, validated.bytes(), validated.contentType());
            return objectPath;
        }
        try {
            Files.write(uploadDir.resolve(validated.filename()), validated.bytes());
        } catch (IOException e) {
            throw new ApiException(500, "Falha ao salvar imagem");
        }
        return validated.filename();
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
        String filename = value.contains("/") ? value.substring(value.lastIndexOf('/') + 1) : value;
        return "/api/public/images/" + filename;
    }

    public Path resolve(String filename) {
        Path path = uploadDir.resolve(filename).normalize();
        if (!path.startsWith(uploadDir) || !Files.exists(path)) {
            throw new ApiException(404, "Imagem não encontrada");
        }
        return path;
    }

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
