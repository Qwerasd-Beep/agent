package com.lawagent.material;

import com.lawagent.common.ApiException;
import com.lawagent.config.LawAgentProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

@Service
public class FileStorageService {

    private final LawAgentProperties properties;

    public FileStorageService(LawAgentProperties properties) {
        this.properties = properties;
    }

    public StoredFile storeMaterial(UUID userId, UUID caseId, MultipartFile file) {
        validate(file);
        String originalName = sanitize(file.getOriginalFilename());
        String extension = extension(originalName);
        Path relative = Path.of(userId.toString(), caseId.toString(), "materials",
                UUID.randomUUID() + extension);
        Path absolute = safeResolve(relative.toString());
        try {
            Files.createDirectories(absolute.getParent());
            try (var input = file.getInputStream()) {
                Files.copy(input, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
            return new StoredFile(originalName, file.getContentType(), file.getSize(),
                    relative.toString(), absolute);
        } catch (IOException exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "FILE_STORE_FAILED", "材料保存失败");
        }
    }

    public Path safeResolve(String relativePath) {
        Path root = properties.storageRoot().toAbsolutePath().normalize();
        Path resolved = root.resolve(relativePath).normalize();
        if (!resolved.startsWith(root)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_FILE_PATH", "文件路径不合法");
        }
        return resolved;
    }

    public StoredText storeText(UUID userId, UUID caseId, String content) {
        String safeContent = content == null ? "" : content;
        if (safeContent.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_NOTE", "笔记内容不能为空");
        }
        if (safeContent.length() > 50_000) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "NOTE_TOO_LARGE", "笔记内容不能超过 50000 字");
        }
        Path relative = Path.of(userId.toString(), caseId.toString(), "materials",
                UUID.randomUUID() + ".txt");
        Path absolute = safeResolve(relative.toString());
        try {
            Files.createDirectories(absolute.getParent());
            Files.writeString(absolute, safeContent, StandardCharsets.UTF_8);
            return new StoredText("案件助手笔记.txt", "text/plain;charset=UTF-8",
                    safeContent.getBytes(StandardCharsets.UTF_8).length, relative.toString());
        } catch (IOException exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "FILE_STORE_FAILED", "案件笔记保存失败");
        }
    }

    public void delete(String relativePath) {
        try {
            Files.deleteIfExists(safeResolve(relativePath));
        } catch (IOException ignored) {
            // Cleanup is retried by the purge worker without blocking the user-facing delete.
        }
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "请选择要上传的材料");
        }
        if (file.getSize() > properties.maxUploadBytes()) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", "材料文件过大");
        }
        String name = sanitize(file.getOriginalFilename()).toLowerCase(Locale.ROOT);
        if (!(name.endsWith(".pdf") || name.endsWith(".docx"))) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_FILE",
                    "第一版仅支持 PDF 和 DOCX 材料");
        }
    }

    private String sanitize(String fileName) {
        String value = fileName == null ? "material" : Path.of(fileName).getFileName().toString();
        String safe = value.replaceAll("[^\\p{L}\\p{N}._-]", "_");
        return safe.isBlank() ? "material" : safe;
    }

    private String extension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot >= 0 ? fileName.substring(dot).toLowerCase(Locale.ROOT) : "";
    }

    public record StoredFile(
            String originalName,
            String contentType,
            long sizeBytes,
            String relativePath,
            Path absolutePath
    ) {
    }

    public record StoredText(
            String originalName,
            String contentType,
            long sizeBytes,
            String relativePath
    ) {
    }
}
