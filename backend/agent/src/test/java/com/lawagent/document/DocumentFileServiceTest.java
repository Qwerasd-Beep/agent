package com.lawagent.document;

import com.lawagent.config.LawAgentProperties;
import com.lawagent.material.FileStorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DocumentFileServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldGenerateValidDocxAndPdf() throws Exception {
        LawAgentProperties properties = new LawAgentProperties(
                tempDir,
                1024 * 1024,
                7,
                new LawAgentProperties.Knowledge(8, 0.25, false),
                new LawAgentProperties.BootstrapAdmin("admin", "password"),
                List.of("http://localhost")
        );
        FileStorageService storageService = new FileStorageService(properties);
        DocumentFileService service = new DocumentFileService(storageService);

        DocumentFileService.GeneratedPaths paths = service.generate(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "民事起诉状", "诉讼请求\n请求依法处理。\n\n事实与理由\n示例事实。");
        Path docx = storageService.safeResolve(paths.docxPath());
        Path pdf = storageService.safeResolve(paths.pdfPath());

        assertTrue(Files.exists(docx));
        assertTrue(Files.size(docx) > 0);
        assertEquals("PK", new String(Files.readAllBytes(docx), 0, 2));
        assertTrue(Files.exists(pdf));
        assertTrue(Files.size(pdf) > 0);
        assertEquals("%PDF", new String(Files.readAllBytes(pdf), 0, 4));
    }
}
