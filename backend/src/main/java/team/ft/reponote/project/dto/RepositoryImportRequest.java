package team.ft.reponote.project.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public record RepositoryImportRequest(
    @NotNull @Size(min = 1, max = 10) List<@NotNull @Valid Selection> repositories) {
  public record Selection(
      @NotBlank @Pattern(regexp = "[A-Za-z0-9_.-]+") String owner,
      @NotBlank @Pattern(regexp = "[A-Za-z0-9_.-]+") String name) {}
}
