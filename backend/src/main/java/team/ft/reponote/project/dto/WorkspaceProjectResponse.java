package team.ft.reponote.project.dto;

import java.util.Map;

public record WorkspaceProjectResponse(
    String id, String title, String owner, String description, String repositoryUrl,
    String type, boolean full, boolean complete, Map<String, Object> job,
    String color, String art) {}
