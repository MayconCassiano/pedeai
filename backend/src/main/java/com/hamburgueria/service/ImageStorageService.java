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

    private final Path uploadDir;

    public ImageStorageService(@Value("${app.upload-dir}") String uploadDir) throws IOException {
        this.uploadDir = Path.of(uploadDir).toAbsolutePath();
        Files.createDirectories(this.uploadDir);
    }

    public String store(MultipartFile file) {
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
        String filename = UUID.randomUUID() + ext;
        try {
            file.transferTo(uploadDir.resolve(filename));
        } catch (IOException e) {
            throw new ApiException(500, "Falha ao salvar imagem");
        }
        return filename;
    }

    public Path resolve(String filename) {
        Path path = uploadDir.resolve(filename).normalize();
        if (!path.startsWith(uploadDir) || !Files.exists(path)) {
            throw new ApiException(404, "Imagem não encontrada");
        }
        return path;
    }
}
