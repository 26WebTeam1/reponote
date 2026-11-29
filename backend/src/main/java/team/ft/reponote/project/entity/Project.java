package team.ft.reponote.project.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "projects")
public class Project {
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
