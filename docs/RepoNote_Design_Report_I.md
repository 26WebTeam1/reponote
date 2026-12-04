# RepoNote 1차 설계보고서
Team Project Design Report I — System Design & Initial Implementation


## 프로젝트 개요와 요구사항

RepoNote 1차 설계보고서

Team Project Design Report I
System Design & Initial Implementation

김원진 22100159 · 기수영 22100063
14주차 | 2026년 11월 30일

### 1 프로젝트 목적과 선정 근거

RepoNote는 공개 GitHub 프로젝트의 코드와 구조를 정리하여 프로젝트 복습과 기술 면접 준비를 돕는 서비스이다. 대상은 자신의 프로젝트를 설명하고 구현 근거를 정리하려는 대학생 및 취업 준비생이다. 분석 설명은 실제 코드와 대조할 수 있도록 제공하고, 커밋만으로 전체 기여도를 단정하지 않는다.

프로젝트 관리와 학습 기록을 하나의 흐름으로 연결하면 저장소를 다시 열어 구현 내용을 복습하고 면접 답변을 정리할 수 있다. 프로젝트와 메모를 중심으로 CRUD와 JPA 관계를 설계하고, 분석 결과를 확인하는 화면과 연결하는 것을 개발 방향으로 정했다.

### MVP와 확장 범위

MVP의 목표 흐름은 로그인 → 프로젝트 등록·검색 → 프로젝트 내용 확인 → 메모 작성이다. 현재 Backend는 프로젝트 전체 CRUD·이름 검색·프로젝트 메모 등록과 조회를 구현했다. React에는 계정 설정, 저장소 선택, 프로젝트 목록·상세, 코드 설명과 면접 메모 화면이 있으며, 화면 데이터는 프론트엔드 자체 데이터와 localStorage를 사용한다. REST API 연동은 다음 개발 단계이다.

확장 기능은 코드와 설명을 연결한 프로젝트 구조·기능 탐색, 프로젝트별 면접 예상 질문과 답변 팁으로 계획한다. 현재 화면에는 준비된 코드·설명·질문 데이터를 표시하며 실제 AI 요청은 아직 연결하지 않았다. 로그인·파일 업로드 및 다운로드·통합 배포는 14~15주차 필수 개발 범위이다. 초기 범위에서는 실시간 공동 편집과 정교한 분석 버전 충돌 처리를 제외한다.

| 기능명 | 사용자 동작 | Backend 처리와 현재 상태 | 담당자 |
| --- | --- | --- | --- |
| 회원·로그인 | 가입·로그인 | 회원 저장·세션 인증·소유권 검사 계획 | 기수영 |
| 프로젝트 관리 | 등록·조회·수정·삭제·검색 | JPA CRUD·Query Method 구현 | 기수영 |
| 프로젝트 메모 | 메모 등록·목록 열기 | ProjectNote 저장·FK 연결 구현 | 기수영 |
| AI 분석·결과 관리 | 분석 요청·결과 확인 | 자료 수집·AI 요청·결과 저장 계획 | 김원진 |
| 분석 메모·면접 준비 | 메모 편집·질문·팁 확인 | 분석별 메모·질문 생성 계획 | 김원진 |
| 파일 관리 | 파일 업로드·다운로드 | 파일 저장·메타데이터·응답 계획 | 김원진 |

각 담당자는 자신의 Backend 기능과 관련 React 화면의 연동까지 수행한다. 기능별 완료 상태는 현재 코드와 실행 결과를 기준으로 구분했다.


## 시스템 구성과 사용자 흐름

### 2 시스템 구성과 사용자 흐름

최종 구조는 React → Spring Boot REST API → MariaDB이다. 현재 React 화면과 JPA Backend는 분리 검증 상태이며 연결 화살표는 연동 계획을 뜻한다. Backend는 Java 21, Spring Boot 3.5.7, Spring Data JPA, Validation, springdoc 2.8.15를 사용한다. Frontend는 React 19.2와 Vite 6.4.1을 사용한다.

```mermaid
flowchart LR
  R[React Mock 화면] -. 연동 예정 .-> B[Spring Boot REST API]
  B --> S[Service와 JPA Repository]
  S --> D[(MariaDB 최종 DB)]
  T[Swagger 또는 MockMvc] --> B
  S --> H[(H2 검증 DB)]
```

### 프로젝트 등록 흐름

```mermaid
flowchart LR
  A[화면 입력 폼 또는 Swagger] --> B[POST API와 입력 검증]
  B --> C[Service 트랜잭션]
  C --> D[DB INSERT와 PK 생성]
  D --> E[201과 Response DTO 표시]
```

등록 폼 또는 Swagger JSON 입력 → POST /api/projects → Controller의 @Valid 검증 → Service 트랜잭션에서 Project 생성 → Repository.save → JPA INSERT 및 DB PK 생성 → ProjectResponse 변환 → 201 Created와 Location 반환. 입력 오류는 400을 반환하고, 없는 프로젝트 ID는 404로 응답한다.

| 화면 또는 동작 | 연결할 API | 현재 상태 |
| --- | --- | --- |
| 목록·이름 검색 | GET /api/projects?keyword=… | API 구현 / UI는 Mock |
| 등록·상세·편집·삭제 | POST /api/projects, GET·PUT·DELETE /api/projects/{id} | API 구현 / 연동 예정 |
| 프로젝트 상세 메모 | GET·POST /api/projects/{id}/notes | API 구현 / 연동 예정 |
| 분석 결과·질문·파일 | 별도 API 설계 예정 | 현재 JPA Backend에 없음 |

### React 초기 화면 실행 결과

![React 화면](report-assets/frontend-home.png)
![React 화면](report-assets/frontend-detail.png)

그림 1 프로젝트 라이브러리와 프로젝트 상세 화면. 계정 설정 → 저장소 선택 → 프로젝트 등록 → 상세 화면 이동을 실제 브라우저에서 확인했다. 상세 화면은 선택한 저장소의 기능과 코드 설명을 표시한다. 화면에 제시된 저장소의 기술 설명은 RepoNote Backend의 구현 범위와 구분한다.

projectApi는 현재 프론트엔드 자체 데이터를 비동기로 반환하고 등록 목록과 메모는 localStorage에 저장한다. API 연동 시 문자열 화면 ID와 Backend Long ID를 맞추고 DTO와 인증 요청 방식을 통일할 예정이다. 현재 완료된 서버 기능은 프로젝트 CRUD·검색·메모 API이다.


## 데이터베이스 설계

### 3 데이터베이스 설계와 JPA 대응

초기 저장 단위는 프로젝트 정보(Project)와 프로젝트별 학습 메모(ProjectNote)이다. 한 프로젝트에 0개 이상의 메모를 연결하며, 메모는 반드시 하나의 프로젝트에 속한다. 서로 다른 프로젝트의 기록을 분리하고 필수 JPA 관계를 명확하게 검증하기 위해 두 Entity로 설계했다.

```mermaid
erDiagram
  PROJECTS ||--o{ PROJECT_NOTES : contains
  PROJECTS {
    BIGINT id PK
    VARCHAR_100 name
    VARCHAR_2000 description
    VARCHAR_300 repository_url
    DATETIME created_at
  }
  PROJECT_NOTES {
    BIGINT id PK
    BIGINT project_id FK
    VARCHAR_2000 content
  }
```

| Entity와 테이블 | 필드와 제약 | JPA 대응 |
| --- | --- | --- |
| Project / projects | id BIGINT PK, 자동 생성 | @Id, @GeneratedValue(IDENTITY) |
| Project / projects | name VARCHAR(100) NOT NULL | @Column(nullable=false, length=100) |
| Project / projects | description VARCHAR(2000) NOT NULL | length=2000, 빈 문자열 허용 |
| Project / projects | repository_url VARCHAR(300) NOT NULL | repositoryUrl, length=300 |
| Project / projects | created_at DATETIME NOT NULL | createdAt, @PrePersist, 수정 불가 |
| ProjectNote / project_notes | id BIGINT PK, content VARCHAR(2000) | IDENTITY, content NOT NULL |
| ProjectNote / project_notes | project_id BIGINT FK NOT NULL | @ManyToOne(LAZY), @JoinColumn |

### 관계의 주인과 생명주기

ProjectNote.project가 FK를 관리하는 관계의 주인이다. Project.notes는 mappedBy="project"인 역방향 컬렉션이며 cascade=ALL, orphanRemoval=true, @OrderBy("id ASC")를 지정했다. addNote에서 부모 참조와 컬렉션을 함께 구성한다. 프로젝트 삭제 시 JPA cascade로 종속 메모도 삭제한다. DB의 ON DELETE CASCADE를 설정한 것과는 구분한다.

프로젝트 수정은 트랜잭션에서 조회한 managed Entity의 필드만 변경하고 dirty checking으로 반영한다. 메모 등록 후에는 flush로 생성 ID를 확보한다. open-in-view=false이므로 지연 로딩은 Service 트랜잭션 안에서 끝내고 DTO를 반환해 순환 참조와 영속성 구조 노출을 방지한다.

### 후속 스키마 확장

14주차에는 회원 Entity와 프로젝트 소유자 FK를 추가하고 인증 사용자 기준 접근 권한을 검사할 계획이다. 분석 결과와 파일 메타데이터는 별도 Entity로 설계한다. MariaDB 연결은 DB_URL·DB_USERNAME·DB_PASSWORD 환경변수와 MariaDB JDBC 드라이버를 사용하도록 구성했다. DB 접속과 실데이터 검증은 후속 작업이다.


## REST API와 DTO 설계

### 4 REST API 설계

프로젝트를 복수 명사 리소스로 표현하고, 특정 프로젝트에 종속되는 메모는 하위 경로로 구분한다. PUT은 수정 가능한 필드 전체를 받아 교체하는 계약이다. 이름 검색은 조회 조건이므로 별도 동사 경로 대신 keyword 쿼리 매개변수를 사용한다.

| Method와 Endpoint | Request | Response | 상태 코드 |
| --- | --- | --- | --- |
| POST /api/projects | ProjectRequest | ProjectResponse + Location | 201 / 400 |
| GET /api/projects | keyword 선택 | ProjectResponse[] | 200 |
| GET /api/projects/{id} | Long id | ProjectResponse | 200 / 400 / 404 |
| PUT /api/projects/{id} | Long id + ProjectRequest | ProjectResponse | 200 / 400 / 404 |
| DELETE /api/projects/{id} | Long id | 본문 없음 | 204 / 400 / 404 |
| POST /api/projects/{id}/notes | Long id + NoteRequest | NoteResponse | 201 / 400 / 404 |
| GET /api/projects/{id}/notes | Long id | NoteResponse[] | 200 / 400 / 404 |

### 요청 및 응답 DTO

| DTO | 필드와 입력 규칙 |
| --- | --- |
| ProjectRequest | name: 공백 불가·최대 100자. description: null 불가·최대 2000자·빈 문자열 허용. repositoryUrl: 공백 불가·최대 300자·https://github.com/owner/repository 형식. |
| ProjectResponse | id, name, description, repositoryUrl, createdAt |
| NoteRequest | content: 공백 불가·최대 2000자 |
| NoteResponse | id, content |
| ApiError | code, message, fieldErrors |

URL은 정규식으로 형식만 검사하며 GitHub 저장소의 실제 존재 여부는 확인하지 않는다. 중복 URL은 허용한다. 문자열 앞뒤 공백은 Entity에서 정리한다. Entity를 응답으로 직접 노출하지 않아 DB 구조와 API 표현을 분리한다.

### 예시와 오류 처리

등록 요청 예시
{"name":"RepoNote","description":"프로젝트 복습",
"repositoryUrl":"https://github.com/example/reponote"}

응답 예시
{"id":1,"name":"RepoNote","description":"프로젝트 복습",
"repositoryUrl":"https://github.com/example/reponote",
"createdAt":"2026-11-30T17:40:50.5364097"}
생성된 ID와 생성 시각은 서버가 결정한다.

ApiExceptionHandler(@RestControllerAdvice)는 검증 실패를 VALIDATION_ERROR/400과 필드별 오류로, 잘못된 JSON·경로 타입을 INVALID_REQUEST/400으로, 없는 프로젝트를 PROJECT_NOT_FOUND/404로 통일한다. 예: {"code":"VALIDATION_ERROR","message":"입력값을 확인하세요.","fieldErrors":{"name":"공백일 수 없습니다"}}. 검증 메시지 문구는 locale에 따라 달라질 수 있다. DB 장애 등 예상 밖의 500 오류는 운영 단계에서 공통 응답과 로깅을 보완한다.


## 초기 구현과 검증

### 5 초기 구현과 실제 테스트 결과

Controller는 HTTP 경로·상태·입력 검증, Service는 처리 순서·트랜잭션·DTO 변환, Repository는 JPA 영속화를 담당한다. ProjectRepository는 JpaRepository<Project, Long>을 상속하며 findByNameContainingIgnoreCaseOrderByIdDesc로 이름 부분 검색과 ID 역순 정렬을 수행한다. 실제 MariaDB의 대소문자 비교는 collation 영향도 확인해야 한다.

2026-11-30 Java 21에서 gradlew.bat test bootJar --rerun-tasks --console=plain 실행: BUILD SUCCESSFUL, 통합 테스트 3개·실패 0·오류 0. MockMvc → Service → JPA → H2(MariaDB 호환 모드)를 검증했다. 별도 실행 서버 127.0.0.1:18082에서 HTTP 14건을 점검했으며 모두 예상 코드와 일치했다.

| 검증 시나리오 | 예상 결과 | 실제 결과와 근거 |
| --- | --- | --- |
| 등록·조회·이름 검색 | 201 / 200 | HTTP 일치, 등록 ID·검색 응답 확인 |
| 수정·다시 조회 | 200, 변경값 유지 | 재조회 name=Report Updated 확인 |
| 메모 등록·목록·FK | 201 / 200, FK 연결 | HTTP 일치, 통합 테스트 SQL 행 수 1 |
| 삭제·종속 메모 제거 | 204, 메모 0건 | HTTP 204, 통합 테스트 SQL 0건 |
| 삭제 후 조회·없는 ID | 404 | PROJECT_NOT_FOUND 확인 |
| 빈 이름·URL·JSON·ID 오류 | 400, 저장 안 됨 | 통합 테스트 및 HTTP 오류 확인 |
| OpenAPI·Swagger UI | 200, CRUD 경로 노출 | HTTP 200, 브라우저 등록 201 확인 |
| React 빌드·주요 화면 | 빌드 성공·화면 표시 | npm run build 성공, 화면 2개 캡처 |

![그림 2 Swagger Try it out으로 POST 실행 후 201과 생성 ID·Location 확인. H2 임시 DB에서 수행했다.](report-assets/swagger-post-201.png)

검증 한계: backend/.env와 DB 환경변수가 설정되어 있지 않아 실제 MariaDB 저장·수정·삭제는 확인하지 않았다. Swagger 브라우저 직접 실행 증거는 POST이며 나머지 CRUD는 통합 테스트와 HTTP 점검 결과이다. React–Backend 통합, 로그인·파일·AI 기능, Vercel·Backend 배포도 이번 결과에 포함하지 않는다.


## 협업과 AI 활용 및 개발 계획

### 6 협업과 AI 활용 및 개발 계획

| 팀원 | 확정된 담당 범위 | 기여 증빙 상태 |
| --- | --- | --- |
| 김원진 / 22100159 | AI 분석·결과 관리·파일 처리 및 관련 화면 연동 | 담당 확정 / 실제 PR·변경 내역 보완 |
| 기수영 / 22100063 | 기본 로그인·회원·프로젝트 JPA CRUD·검색 및 관련 화면 연동 | 담당 확정 / 실제 PR·변경 내역 보완 |

Organization 26WebTeam1 소유의 Public 저장소 https://github.com/26WebTeam1/reponote 를 확인했다. frontend/·backend/·docs/ 구성이며 로컬에서 확인되는 브랜치는 main과 origin/main이다. 연결된 GitHub PR 검색 결과는 0건이므로 팀원별 PR·상호 리뷰·develop 병합 완료를 주장하지 않는다. 계획은 각자 Fork → feature/* 개발 → Organization develop으로 PR → 상대 리뷰 → Merge → 검증 후 main 반영이다.

주요 PR URL 및 실제 리뷰: [김원진 PR URL / 기수영 PR URL / 리뷰어 / 지적 내용 / 수정 커밋 / Merge 기록 입력]. 리뷰 시 요청 DTO 검증, 트랜잭션·관계 삭제, 인증·소유권, API 계약과 파일 접근을 확인한다. 이는 예정된 검토 항목이며 수행 결과를 뜻하지 않는다.

### AI 활용과 직접 수정 기록

이번 검증 및 문서화에는 Codex를 사용해 현재 코드 구조 분석, 통합 테스트 실행, HTTP 요청·응답 점검, React·Swagger 화면 확인과 보고서 작성을 진행했다. AI가 정리한 결과는 실제 Entity·DTO·API와 실행 결과를 대조하여 확인했다. 개발 과정에서 사용한 AI 도구와 팀원별 직접 수정 파일은 별도 작업 기록으로 정리할 예정이며, 확인되지 않은 개인 구현 이력은 기재하지 않았다.

### 현재 설계 결정과 후속 보완

프로젝트를 핵심 리소스로 두고 메모를 1:N 관계로 분리했다. Controller·Service·Repository의 역할을 나누고 DTO와 공통 오류 응답으로 API 계약을 정의했다. 프론트엔드 화면과 Backend를 각각 검증한 뒤 연동하는 순서로 진행한다. 인증·소유권, 실제 DB 접속, 파일 처리와 분석 API를 추가하면서 ERD와 요청·응답 계약을 갱신할 예정이다.

| 시기 | 개발 목표와 검증 기준 | 예상 문제와 대응 |
| --- | --- | --- |
| 14주차 전반 | MariaDB 실측, User·기본 로그인·소유권, React CRUD 연동 | DB 스키마 불일치 → 전용 DB 사용. 인증 후 타인 ID 접근 차단 검증. |
| 14주차 후반 | 파일 업로드·다운로드, 분석 결과 모델과 AI 연결 | 파일 유형·크기·경로 검증. AI 실패·시간 초과·응답 구조 검사. |
| 15주차 전반 | 확장 2개 완성, 파일 응답과 React 통합 테스트 | 화면·API DTO와 ID 일치 확인. 메모 저장과 파일 응답 검증. |
| 15주차 후반 | Vercel frontend 루트·main 배포, Backend 배포, 발표 준비 | CORS·쿠키·HTTPS·환경변수 점검. 실제 URL·배포 로그 확보. |

공동 작업은 PR 상호 리뷰, 통합 검증, 보고서와 발표 자료 정리이다. 이후 검증은 MariaDB 저장·수정·삭제, 인증과 타인 프로젝트 접근 차단, 파일 업로드·다운로드, React 요청과 DB 반영, Frontend·Backend 배포 순서로 진행한다.
