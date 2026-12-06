package team.ft.reponote.project.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import team.ft.reponote.project.entity.Project;

public interface ProjectRepository extends JpaRepository<Project, Long> {
    java.util.Optional<Project> findByUserIdAndRepositoryUrlIgnoreCase(long userId, String repositoryUrl);
    List<Project> findByUserIdOrderByIdDesc(long userId);
    @org.springframework.data.jpa.repository.Query("select p from Project p where p.id=:id and p.user.id=:userId")
    java.util.Optional<Project> owned(@org.springframework.data.repository.query.Param("userId") long userId,
        @org.springframework.data.repository.query.Param("id") long id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from Project p where p.id=:id and p.user.id=:userId")
    java.util.Optional<Project> locked(@org.springframework.data.repository.query.Param("userId") long userId,
        @org.springframework.data.repository.query.Param("id") long id);

    static long parseId(String id) {
        try { return Long.parseLong(id); }
        catch (NumberFormatException e) { throw team.ft.reponote.common.error.Problem.missing(); }
    }

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    default java.util.Map<String, Object> findOwned(long userId, String id) {
        return owned(userId, parseId(id)).orElseThrow(team.ft.reponote.common.error.Problem::missing).toAnalysisData();
    }

    @org.springframework.transaction.annotation.Transactional
    default java.util.Map<String, Object> lockOwned(long userId, String id) {
        return locked(userId, parseId(id)).orElseThrow(team.ft.reponote.common.error.Problem::missing).toAnalysisData();
    }
    List<Project> findByNameContainingIgnoreCaseOrderByIdDesc(String keyword);
    List<Project> findAllByOrderByIdDesc();
}
