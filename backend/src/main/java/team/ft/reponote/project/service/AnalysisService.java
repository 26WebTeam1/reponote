package team.ft.reponote.project.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import team.ft.reponote.project.dto.AnalysisResponse;
import team.ft.reponote.project.entity.ProjectAnalysis;
import team.ft.reponote.project.repository.ProjectAnalysisRepository;

@Service
public class AnalysisService {
    private final ProjectAnalysisRepository analysisRepository;

    public AnalysisService(
            ProjectAnalysisRepository analysisRepository
    ) {
        this.analysisRepository = analysisRepository;
    }

    @Transactional(readOnly = true)
    public AnalysisResponse getAnalysis(Long id) {
        ProjectAnalysis analysis = analysisRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "분석 결과를 찾을 수 없습니다."
                ));

        return AnalysisResponse.from(analysis);
    }
}
