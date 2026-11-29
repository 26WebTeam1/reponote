package team.ft.reponote.common;

public class ProjectNotFoundException extends RuntimeException {
    public ProjectNotFoundException(long id) {
        super("프로젝트를 찾을 수 없습니다. id=" + id);
    }
}
