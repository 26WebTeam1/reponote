# Project CRUD 설계와 코드 읽기

## 범위와 선택 이유

핵심 리소스는 Project 하나입니다. ProjectNote는 프로젝트별 학습·면접 준비 메모를 저장하는 종속 Entity입니다. 사용자 기능 없이도 자연스러운 1:N 관계를 만들고, 기존 RepoNote의 기록 목적과 연결하기 위해 선택했습니다. 메모는 등록·목록만 제공하며 Project의 전체 CRUD와 구분합니다.

이번 예제의 필드와 API는 기존 프론트와 호환되는 복사본이 아닙니다. 예를 들어 기존 Project ID는 UUID 문자열, 이 예제는 DB 자동 생성 Long입니다. 기존 DB의 projects 테이블을 재사용하지 않습니다.

## 시스템과 사용자 흐름

```mermaid
flowchart LR
    A[Swagger UI / 향후 React] --> B[ProjectController: HTTP / Validation]
    B --> C[ProjectService: 처리 순서 / Transaction]
    C --> D[ProjectRepository: JpaRepository]
    D --> E[(MariaDB)]
    E --> D --> C --> F[Response DTO] --> A
```

사용자가 프로젝트 등록 JSON 입력 → Controller가 @Valid 검증 → Service가 Project 생성 → Repository.save → JPA가 INSERT, DB가 PK 발급 → ProjectResponse 변환 → 201 및 Location 반환.

화면 계획: 프로젝트 목록·검색 화면은 GET `/api/projects`, 등록 폼은 POST, 상세·편집 화면은 GET/PUT `/api/projects/{id}`, 삭제 버튼은 DELETE, 상세 메모는 `/api/projects/{id}/notes`를 사용합니다. 이 폴더에는 해당 React 화면을 구현하지 않았습니다.

## ERD

```mermaid
erDiagram
    PROJECTS ||--o{ PROJECT_NOTES : contains
    PROJECTS {
        BIGINT id PK
        VARCHAR_100 name "NOT NULL"
        VARCHAR_2000 description "NOT NULL, 빈 문자열 허용"
        VARCHAR_300 repository_url "NOT NULL"
        DATETIME created_at "NOT NULL"
    }
    PROJECT_NOTES {
        BIGINT id PK
        BIGINT project_id FK "NOT NULL"
        VARCHAR_2000 content "NOT NULL"
    }
```

- Project.id, ProjectNote.id: `@Id`, `@GeneratedValue(IDENTITY)`.
- ProjectNote.project: `@ManyToOne(LAZY)`, `@JoinColumn(project_id)`로 FK 관리. 메모는 프로젝트 없이 생성할 수 없습니다.
- Project.notes: `@OneToMany(mappedBy="project")` 역방향 컬렉션. `cascade=ALL`, `orphanRemoval=true`로 프로젝트 삭제 시 메모도 정리합니다.
- Project.addNote는 양쪽 참조를 함께 설정합니다. Service가 flush해 메모의 자동 생성 ID를 응답에 담습니다.
- DB 자체의 ON DELETE CASCADE 설정과 JPA cascade는 다릅니다. 이 예제는 JPA를 통해 삭제합니다.
- Entity를 JSON으로 직접 반환하지 않고 DTO로 변환해 양방향 참조 순환과 내부 영속성 구조 노출을 피합니다.

## API 명세

| Method | Endpoint | Request | Response | 정상 / 주요 오류 |
|---|---|---|---|---|
| POST | /api/projects | ProjectRequest | ProjectResponse, Location 헤더 | 201 / 400 |
| GET | /api/projects | 선택 query `keyword` | ProjectResponse[] | 200, 결과 없음은 [] |
| GET | /api/projects/{id} | 숫자 ID | ProjectResponse | 200 / 400, 404 |
| PUT | /api/projects/{id} | ProjectRequest 전체 | ProjectResponse | 200 / 400, 404 |
| DELETE | /api/projects/{id} | 숫자 ID | 본문 없음 | 204 / 400, 404 |
| POST | /api/projects/{id}/notes | NoteRequest | NoteResponse | 201 / 400, 404 |
| GET | /api/projects/{id}/notes | 숫자 ID | NoteResponse[] | 200 / 400, 404 |

REST에서 프로젝트를 복수 명사 리소스로 표현했습니다. PUT은 일부 필드만 바꾸는 PATCH가 아니라 수정 가능한 필드 전체를 받습니다. 하위 메모 경로는 메모가 특정 프로젝트에 종속됨을 나타냅니다.

ProjectRequest: `name`(공백 불가, 최대 100), `description`(null 불가, 최대 2000, 빈 문자열 허용), `repositoryUrl`(최대 300, GitHub 저장소 URL 형식). URL 형식만 검사하며 GitHub API를 호출하지 않습니다. 중복 URL은 허용합니다.

ProjectResponse: `id`, `name`, `description`, `repositoryUrl`, `createdAt`.

NoteRequest: `content`(공백 불가, 최대 2000). NoteResponse: `id`, `content`.

```json
{
  "code": "VALIDATION_ERROR",
  "message": "입력값을 확인하세요.",
  "fieldErrors": {"name": "공백일 수 없습니다"}
}
```

잘못된 JSON·경로 값은 INVALID_REQUEST/400, 없는 프로젝트는 PROJECT_NOT_FOUND/404를 반환합니다. 검증 메시지 문구는 Validation의 기본 locale에 따라 달라질 수 있습니다. DB 장애 등 예상하지 못한 서버 오류는 기본 500 처리에 맡기며, 운영 단계의 공통 500 응답·로깅은 이후 보완합니다.

## 설명할 수 있어야 하는 코드

1. Controller: URL·HTTP 상태·입력 검증을 담당하며 SQL과 비즈니스 처리는 하지 않습니다. 생성은 201, 삭제는 204입니다.
2. Service: 생성·수정·삭제의 트랜잭션 경계입니다. readOnly 기본값 위에 변경 메서드만 @Transactional을 다시 지정합니다.
3. Repository: JpaRepository가 기본 CRUD를 제공합니다. `findByNameContainingIgnoreCaseOrderByIdDesc`는 이름 부분 검색·대소문자 무시·ID 역순을 뜻하는 Query Method입니다. 실제 대소문자 비교는 MariaDB collation의 영향도 받습니다.
4. 수정: `findById`로 읽은 Entity는 트랜잭션 안의 managed 상태입니다. update 메서드로 필드를 바꾸면 커밋 시 dirty checking으로 UPDATE가 수행돼 별도 save가 필요 없습니다.
5. 관계 조회: `open-in-view=false`이므로 지연 로딩은 Service 트랜잭션 안에서 처리한 뒤 DTO를 반환합니다.
6. 삭제: 존재 확인 후 Entity를 삭제합니다. 종속 메모도 cascade로 삭제되며 없는 ID는 404입니다.
7. 테스트: MockMvc의 실제 MVC 요청 → Service → JPA → H2 DB를 통합 검증합니다. 로그인 토큰·세션·CSRF를 넣지 않고 성공하는지 확인합니다.

읽기 순서: ProjectRequest → ProjectController → ProjectService → ProjectRepository → Project / ProjectNote → ApiExceptionHandler → ProjectApiIntegrationTest.

## 다음 주 확장 시 주의점

- User를 추가하고 Project에 소유자 FK를 연결한 뒤, 인증 사용자 기준 조회·수정·삭제 권한을 검사합니다. 인증만 추가하면 다른 사용자의 ID 접근을 막을 수 없습니다.
- GitHub 연동은 자동 등록 기능으로 분리해, 수동 CRUD와 외부 API 호출을 구분합니다.
- AI 분석·작업 큐는 CRUD 검증 이후에 연결합니다.
- 로그인·파일·배포는 최종 필수 요구사항이므로 이번 분리본에서 빠졌다는 이유로 최종 범위에서 제외하면 안 됩니다.
- [springdoc 공식 호환표](https://springdoc.org/v2/faq.html)에 맞춰 Spring Boot 3.5와 springdoc 2.8 계열을 사용했습니다.
