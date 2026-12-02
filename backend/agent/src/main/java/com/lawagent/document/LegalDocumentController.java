package com.lawagent.document;

import com.lawagent.auth.LawPrincipal;
import jakarta.validation.Valid;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/law/cases/{caseId}/drafts")
public class LegalDocumentController {

    private final LegalDocumentService documentService;

    public LegalDocumentController(LegalDocumentService documentService) {
        this.documentService = documentService;
    }

    @GetMapping
    public List<LegalDocument> list(@PathVariable UUID caseId,
                                    @AuthenticationPrincipal LawPrincipal principal) {
        return documentService.list(caseId, principal);
    }

    @PostMapping
    public LegalDocument generate(@PathVariable UUID caseId,
                                  @Valid @RequestBody LegalDocumentService.GenerateRequest request,
                                  @AuthenticationPrincipal LawPrincipal principal) {
        return documentService.generate(caseId, principal, request);
    }

    @GetMapping("/{documentId}/download")
    public ResponseEntity<Resource> download(@PathVariable UUID caseId,
                                             @PathVariable UUID documentId,
                                             @RequestParam(defaultValue = "docx") String format,
                                             @AuthenticationPrincipal LawPrincipal principal) {
        LegalDocumentService.Download download = documentService.download(caseId, documentId, format, principal);
        String extension = "pdf".equalsIgnoreCase(format) ? ".pdf" : ".docx";
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(download.document().title() + extension, StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType(download.contentType()))
                .body(new FileSystemResource(download.path()));
    }
}
