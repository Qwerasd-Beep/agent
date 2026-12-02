package com.lawagent.material;

import com.lawagent.auth.LawPrincipal;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/law/cases/{caseId}/materials")
public class MaterialController {

    private final MaterialService materialService;

    public MaterialController(MaterialService materialService) {
        this.materialService = materialService;
    }

    @GetMapping
    public List<CaseMaterial> list(@PathVariable UUID caseId,
                                   @AuthenticationPrincipal LawPrincipal principal) {
        return materialService.list(caseId, principal);
    }

    @PostMapping
    public CaseMaterial upload(@PathVariable UUID caseId,
                               @RequestParam("file") MultipartFile file,
                               @AuthenticationPrincipal LawPrincipal principal) {
        return materialService.upload(caseId, principal, file);
    }

    @GetMapping("/{materialId}/download")
    public ResponseEntity<Resource> download(@PathVariable UUID caseId,
                                             @PathVariable UUID materialId,
                                             @AuthenticationPrincipal LawPrincipal principal) {
        MaterialService.Download download = materialService.download(caseId, materialId, principal);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(download.material().originalName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType(download.material().contentType()))
                .body(new FileSystemResource(download.path()));
    }
}
