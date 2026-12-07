package team.ft.reponote.project.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "ft2_project_notes")
public class ProjectNote {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 2000)
    private String content;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    protected ProjectNote() {}

    ProjectNote(Project project, String content) {
        this.project = project;
        this.content = content.trim();
    }

    public Long getId() { return id; }
    public String getContent() { return content; }
}
