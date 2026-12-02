package com.lawagent.material;

import com.lawagent.auth.LawPrincipal;
import com.lawagent.casefile.CaseService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

@Service
public class MaterialService {

    private final CaseService caseService;
    private final MaterialRepository materialRepository;
    private final FileStorageService storageService;
    private final TextExtractor textExtractor;

    public MaterialService(CaseService caseService,
                           MaterialRepository materialRepository,
                           FileStorageService storageService,
                           TextExtractor textExtractor) {
        this.caseService = caseService;
        this.materialRepository = materialRepository;
        this.storageService = storageService;
        this.textExtractor = textExtractor;
    }

    public CaseMaterial upload(UUID caseId, LawPrincipal principal, MultipartFile file) {
        caseService.getOwned(caseId, principal);
        FileStorageService.StoredFile stored = storageService.storeMaterial(principal.userId(), caseId, file);
        String text = textExtractor.extract(stored.absolutePath(), stored.contentType(), stored.originalName());
        return materialRepository.create(caseId, stored.originalName(), stored.contentType(),
                stored.sizeBytes(), stored.relativePath(), text);
    }

    public List<CaseMaterial> list(UUID caseId, LawPrincipal principal) {
        caseService.getOwned(caseId, principal);
        return materialRepository.list(caseId);
    }

    public CaseMaterial saveTextNote(UUID caseId, LawPrincipal principal, String content) {
        caseService.getOwned(caseId, principal);
        FileStorageService.StoredText stored = storageService.storeText(
                principal.userId(), caseId, content);
        return materialRepository.create(caseId, stored.originalName(), stored.contentType(),
                stored.sizeBytes(), stored.relativePath(), content.trim());
    }

    public Download download(UUID caseId, UUID materialId, LawPrincipal principal) {
        caseService.getOwned(caseId, principal);
        MaterialRepository.StoredMaterial stored = materialRepository.findStored(materialId, caseId)
                .orElseThrow(() -> new com.lawagent.common.ApiException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "MATERIAL_NOT_FOUND", "材料不存在"));
        Path path = storageService.safeResolve(stored.storagePath());
        return new Download(stored.material(), path);
    }

    public record Download(CaseMaterial material, Path path) {
    }
}
