package team.ft.reponote.project.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.ft.reponote.common.ProjectNotFoundException;
import team.ft.reponote.project.dto.*;
import team.ft.reponote.project.entity.Project;
import team.ft.reponote.project.repository.ProjectRepository;

@Service
@Transactional(readOnly = true)
public class ProjectService {
    public java.util.Map<String, Object> findForAnalysis(String id) {
        return find(ProjectRepository.parseId(id)).toAnalysisData();
    }
    private final ProjectRepository projects;
    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entities;

    public ProjectService(ProjectRepository projects) {
        this.projects = projects;
    }

    public List<ProjectResponse> list(String keyword) {
        List<Project> found = keyword == null || keyword.isBlank()
                ? projects.findAllByOrderByIdDesc()
                : projects.findByNameContainingIgnoreCaseOrderByIdDesc(keyword.trim());
        return found.stream().map(ProjectResponse::from).toList();
    }

    public ProjectResponse get(long id) {
        return ProjectResponse.from(find(id));
    }

    @Transactional
    public ProjectResponse create(ProjectRequest input) {
        return create(input, null);
    }

    @Transactional
    public ProjectResponse create(ProjectRequest input, Long userId) {
        Project project = new Project(input.name(), input.description(), input.repositoryUrl());
        if (userId != null)
            project.assignOwner(entities.getReference(team.ft.reponote.user.entity.User.class, userId));
        return ProjectResponse.from(projects.save(project));
    }

    @Transactional
    public ProjectResponse update(long id, ProjectRequest input) {
        Project project = find(id);
        project.update(input.name(), input.description(), input.repositoryUrl());
        // The transaction flushes changes to this managed entity (dirty checking).
        return ProjectResponse.from(project);
    }

    @Transactional
    public void delete(long id) {
        // Entity deletion also removes its notes through CascadeType.ALL.
        projects.delete(find(id));
    }

    public List<NoteResponse> listNotes(long id) {
        return find(id).getNotes().stream().map(NoteResponse::from).toList();
    }

    @Transactional
    public NoteResponse addNote(long id, NoteRequest input) {
        Project project = find(id);
        var note = project.addNote(input.content());
        // Flush cascading inserts before mapping the generated note ID to the DTO.
        projects.flush();
        return NoteResponse.from(note);
    }

    private Project find(long id) {
        return projects.findById(id).orElseThrow(() -> new ProjectNotFoundException(id));
    }
}
