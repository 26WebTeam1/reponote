package team.ft.reponote.project.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import team.ft.reponote.project.dto.AnalysisRequest;
import team.ft.reponote.project.dto.AnalysisResponse;
import team.ft.reponote.project.service.AnalysisService;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/analyses")
public class AnalysisController {
    private final AnalysisService analysisService;

    public AnalysisController(AnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    @GetMapping("/{id}")
    public AnalysisResponse getAnalysis(@PathVariable Long id) {
        return analysisService.getAnalysis(id);
    }

    @PostMapping
    public ResponseEntity<AnalysisResponse> createAnalysis(
            @Valid @RequestBody AnalysisRequest request
    ) {
        AnalysisResponse result = analysisService.createAnalysis(request);

        return ResponseEntity
                .created(URI.create("/api/analyses/" + result.id()))
                .body(result);
    }

    @GetMapping
    public List<AnalysisResponse> getAnalysesByProject(
            @RequestParam Long projectId
    ) {
        return analysisService.getAnalysesByProject(projectId);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAnalysis(@PathVariable Long id) {
        analysisService.deleteAnalysis(id);

        return ResponseEntity.noContent().build();
    }
}
