package team.ft.reponote.project.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "project_analyses")
public class ProjectAnalysis {
    public enum AnalysisStatus {
        SUCCESS,
        FAILED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Lob
    private String resultJson;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AnalysisStatus status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected ProjectAnalysis() {
    }

    public ProjectAnalysis(
            Project project,
            String resultJson,
            AnalysisStatus status
    ) {
        this.project = project;
        this.resultJson = resultJson;
        this.status = status;
    }

    @PrePersist
    void initializeCreatedAt() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Project getProject() {
        return project;
    }

    public String getResultJson() {
        return resultJson;
    }

    public AnalysisStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
