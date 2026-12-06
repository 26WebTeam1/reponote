package team.ft.reponote.project.controller;

import java.net.URI;
import java.util.List;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import team.ft.reponote.project.dto.*;
import team.ft.reponote.project.service.ProjectService;

@RestController
@RequestMapping("/api/projects")
@Tag(name = "Project", description = "로그인 없이 테스트하는 프로젝트 CRUD")
public class ProjectController {
    private final ProjectService projects;

    public ProjectController(ProjectService projects) { this.projects = projects; }

    @GetMapping
    @Operation(summary = "프로젝트 목록 / 이름 검색")
    public List<ProjectResponse> list(@RequestParam(required = false) String keyword) {
        return projects.list(keyword);
    }

    @GetMapping("/{id}")
    @Operation(summary = "프로젝트 단건 조회")
    public ProjectResponse get(@PathVariable long id) { return projects.get(id); }

    @PostMapping
    @Operation(summary = "프로젝트 등록")
    @ApiResponse(responseCode = "201", description = "프로젝트 생성 완료")
    public ResponseEntity<ProjectResponse> create(@Valid @RequestBody ProjectRequest input,
            jakarta.servlet.http.HttpSession session) {
        Object owner = session.getAttribute("userId");
        ProjectResponse result = projects.create(input, owner instanceof Number n ? n.longValue() : null);
        return ResponseEntity.created(URI.create("/api/projects/" + result.id())).body(result);
    }

    @PutMapping("/{id}")
    @Operation(summary = "프로젝트 전체 수정")
    public ProjectResponse update(@PathVariable long id, @Valid @RequestBody ProjectRequest input) {
        return projects.update(id, input);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "프로젝트 삭제 (연결된 메모도 삭제)")
    @ApiResponse(responseCode = "204", description = "프로젝트 및 종속 메모 삭제 완료")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        projects.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/notes")
    @Operation(summary = "프로젝트 메모 목록")
    public List<NoteResponse> notes(@PathVariable long id) { return projects.listNotes(id); }

    @PostMapping("/{id}/notes")
    @Operation(summary = "프로젝트 메모 추가")
    @ApiResponse(responseCode = "201", description = "메모 생성 완료")
    public ResponseEntity<NoteResponse> addNote(@PathVariable long id, @Valid @RequestBody NoteRequest input) {
        return ResponseEntity.status(201).body(projects.addNote(id, input));
    }
}
