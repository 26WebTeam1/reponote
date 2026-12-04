package team.ft.reponote.project.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import team.ft.reponote.project.dto.AnalysisRequest;
import team.ft.reponote.project.dto.AnalysisResponse;
import team.ft.reponote.project.entity.Project;
import team.ft.reponote.project.entity.ProjectAnalysis;
import team.ft.reponote.project.repository.ProjectAnalysisRepository;
import team.ft.reponote.project.repository.ProjectRepository;

import java.util.ArrayList;
import java.util.List;

@Service
public class AnalysisService {
    private final ProjectAnalysisRepository analysisRepository;
    private final ProjectRepository projectRepository;

    public AnalysisService(
            ProjectAnalysisRepository analysisRepository,
            ProjectRepository projectRepository
    ) {
        this.analysisRepository = analysisRepository;
        this.projectRepository = projectRepository;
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

    @Transactional
    public AnalysisResponse createAnalysis(AnalysisRequest request) {
        Project project = projectRepository.findById(request.projectId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "프로젝트를 찾을 수 없습니다."
                ));

        ProjectAnalysis analysis = new ProjectAnalysis(
                project,
                request.resultJson(),
                ProjectAnalysis.AnalysisStatus.SUCCESS
        );

        ProjectAnalysis saved = analysisRepository.save(analysis);

        return AnalysisResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<AnalysisResponse> getAnalysesByProject(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "프로젝트를 찾을 수 없습니다."
            );
        }

        List<ProjectAnalysis> analyses =
                analysisRepository
                        .findByProject_IdOrderByCreatedAtDesc(projectId);

        List<AnalysisResponse> responses = new ArrayList<>();

        for (ProjectAnalysis analysis : analyses) {
            responses.add(AnalysisResponse.from(analysis));
        }

        return responses;
    }

    @Transactional
    public void deleteAnalysis(Long id) {
        ProjectAnalysis analysis = analysisRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "분석 결과를 찾을 수 없습니다."
                ));

        analysisRepository.delete(analysis);
    }
}
