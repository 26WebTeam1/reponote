package team.ft.reponote.project.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ft2_projects")
public class Project {
    @Column(name = "repo_name", length = 300)
    private String repoName;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private team.ft.reponote.user.entity.User user;

    public void assignOwner(team.ft.reponote.user.entity.User user) { this.user = user; }

    public java.util.Map<String, Object> toAnalysisData() {
        if (user == null) throw team.ft.reponote.common.error.Problem.missing();
        var uri = java.net.URI.create(repositoryUrl);
        if (!"github.com".equalsIgnoreCase(uri.getHost()))
            throw team.ft.reponote.common.error.Problem.invalid("GitHub 저장소 URL이 필요합니다.");
        String[] parts = uri.getPath().replaceAll("^/+|/+$", "").split("/");
        if (parts.length != 2)
            throw team.ft.reponote.common.error.Problem.invalid("GitHub 저장소 URL이 필요합니다.");
        return java.util.Map.of("id", id.toString(), "user_id", user.getId(),
            "owner_login", parts[0], "repo_name", parts[1].replaceFirst("\\.git$", ""),
            "branch_name", "HEAD");
    }
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(nullable = false, length = 300)
    private String repositoryUrl;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<ProjectNote> notes = new ArrayList<>();

    protected Project() {}

    public Project(String name, String description, String repositoryUrl) {
        update(name, description, repositoryUrl);
    }

    @PrePersist
    void initializeCreatedAt() {
        createdAt = LocalDateTime.now();
    }

    public void update(String name, String description, String repositoryUrl) {
        this.name = name.trim();
        this.description = description.trim();
        this.repositoryUrl = repositoryUrl.trim();
        this.repoName = this.repositoryUrl.replaceAll("/+$", "").replaceFirst("^.*/", "").replaceFirst("\\.git$", "");
    }

    public ProjectNote addNote(String content) {
        ProjectNote note = new ProjectNote(this, content);
        notes.add(note);
        return note;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getRepositoryUrl() { return repositoryUrl; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public List<ProjectNote> getNotes() { return List.copyOf(notes); }
}
