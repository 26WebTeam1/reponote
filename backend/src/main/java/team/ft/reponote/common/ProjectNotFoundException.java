package team.ft.reponote.common;

public class ProjectNotFoundException extends team.ft.reponote.common.error.Problem {
    public ProjectNotFoundException(long id) {
        super(org.springframework.http.HttpStatus.NOT_FOUND, "PROJECT_NOT_FOUND",
                "프로젝트를 찾을 수 없습니다. id=" + id, false);
    }
}
