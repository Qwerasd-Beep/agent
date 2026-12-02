package com.lawagent.casefile;

import com.lawagent.auth.LawPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/law/cases")
public class CaseController {

    private final CaseService caseService;

    public CaseController(CaseService caseService) {
        this.caseService = caseService;
    }

    @GetMapping
    public List<CaseService.CaseSummary> list(@AuthenticationPrincipal LawPrincipal principal) {
        return caseService.list(principal);
    }

    @GetMapping("/{caseId}")
    public LawCase get(@PathVariable UUID caseId, @AuthenticationPrincipal LawPrincipal principal) {
        return caseService.getOwned(caseId, principal);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LawCase create(@Valid @RequestBody CaseService.CreateCaseRequest request,
                          @AuthenticationPrincipal LawPrincipal principal) {
        return caseService.create(principal, request);
    }

    @PatchMapping("/{caseId}")
    public LawCase update(@PathVariable UUID caseId,
                          @Valid @RequestBody CaseService.UpdateCaseRequest request,
                          @AuthenticationPrincipal LawPrincipal principal) {
        return caseService.update(caseId, principal, request);
    }

    @DeleteMapping("/{caseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID caseId, @AuthenticationPrincipal LawPrincipal principal) {
        caseService.delete(caseId, principal);
    }
}
