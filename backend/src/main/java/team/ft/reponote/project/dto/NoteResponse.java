package team.ft.reponote.project.dto;

import team.ft.reponote.project.entity.ProjectNote;

public record NoteResponse(Long id, String content) {
    public static NoteResponse from(ProjectNote note) {
        return new NoteResponse(note.getId(), note.getContent());
    }
}
