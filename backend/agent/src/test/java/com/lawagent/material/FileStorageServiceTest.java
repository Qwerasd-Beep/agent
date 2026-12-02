package com.lawagent.material;

import com.lawagent.common.ApiException;
import com.lawagent.config.LawAgentProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldStoreAllowedMaterialUnderCaseDirectory() {
        FileStorageService service = new FileStorageService(properties());
        MockMultipartFile file = new MockMultipartFile(
                "file", "../../合同.pdf", "application/pdf", "pdf-data".getBytes());

        FileStorageService.StoredFile stored = service.storeMaterial(
                UUID.randomUUID(), UUID.randomUUID(), file);

        assertTrue(stored.absolutePath().startsWith(tempDir.toAbsolutePath().normalize()));
        assertTrue(Files.exists(stored.absolutePath()));
        assertFalse(stored.originalName().contains("/"));
        assertFalse(stored.originalName().contains("\\"));
    }

    @Test
    void shouldRejectPathTraversal() {
        FileStorageService service = new FileStorageService(properties());

        ApiException exception = assertThrows(ApiException.class,
                () -> service.safeResolve("../../outside.txt"));

        assertEquals("INVALID_FILE_PATH", exception.code());
    }

    @Test
    void shouldRejectUnsupportedFileType() {
        FileStorageService service = new FileStorageService(properties());
        MockMultipartFile file = new MockMultipartFile(
                "file", "malware.exe", "application/octet-stream", "bad".getBytes());

        ApiException exception = assertThrows(ApiException.class,
                () -> service.storeMaterial(UUID.randomUUID(), UUID.randomUUID(), file));

        assertEquals("UNSUPPORTED_FILE", exception.code());
    }

    private LawAgentProperties properties() {
        return new LawAgentProperties(
                tempDir,
                1024 * 1024,
                7,
                new LawAgentProperties.Knowledge(8, 0.25, false),
                new LawAgentProperties.BootstrapAdmin("admin", "password"),
                List.of("http://localhost")
        );
    }
}
