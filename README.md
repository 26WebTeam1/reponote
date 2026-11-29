# RepoNote — 13주차 Project CRUD 학습용 분리본

기존 `FT_team`, `FT_Team2`는 수정하지 않습니다. 이 폴더는 기존 앱을 대체하는 완성본이 아니라, Project 기능을 직접 읽고 수정하며 검증하기 위한 독립 예제입니다.

- Java 21 / Spring Boot 3.5.7 / MariaDB / Spring Data JPA / Swagger UI
- Project 전체 CRUD, 이름 검색, ProjectNote 등록·조회
- 사용자, 로그인, GitHub API 호출, AI 분석, 파일 기능은 포함하지 않습니다.
- 로컬 주소 `127.0.0.1:18081` 사용. GitHub URL은 문자열로 저장하며 실제 저장소 접근 여부는 확인하지 않습니다.

## 실행

MariaDB에 **기존 reponote와 다른** `reponote_crud_test` 데이터베이스 및 접근 계정을 먼저 준비합니다. [DB 준비 SQL](backend/setup-db.sql)은 관리자 접속 후 직접 실행하고 예제 비밀번호를 변경하세요.

```powershell
cd C:\dev\WebProgramming\FT_Test2\backend
$env:DB_USERNAME = 'reponote_test'
$env:DB_PASSWORD = '직접 설정한 비밀번호'
.\gradlew.bat bootRun
```

- Swagger UI: http://localhost:18081/swagger-ui/index.html
- OpenAPI JSON: http://localhost:18081/v3/api-docs
- 기본 DB URL: `jdbc:mariadb://localhost:3306/reponote_crud_test`
- 다른 DB 주소가 필요하면 `$env:DB_URL`을 설정합니다. 기존 앱 DB를 지정하지 마세요.
- `ddl-auto: update`는 이 로컬 학습 DB의 테이블 생성·갱신을 위한 설정입니다.
- `.env` 자동 로드는 없습니다. 위와 같이 PowerShell 환경변수를 설정합니다.

## Swagger 실행 순서

1. POST `/api/projects`에서 아래 JSON 전송 → 201, 응답의 `id` 기록.
2. GET `/api/projects`, GET `/api/projects/{id}` → 200.
3. GET `/api/projects?keyword=Repo` → 이름에 Repo가 포함된 목록.
4. PUT `/api/projects/{id}`에서 name 등을 바꾼 **전체 JSON** 전송 → 200. GET으로 변경 확인.
5. POST `/api/projects/{id}/notes`에 `{"content":"CRUD 구현 원리 정리"}` 전송 → 201.
6. GET `/api/projects/{id}/notes` → 메모 및 생성 ID 확인.
7. DELETE `/api/projects/{id}` → 204. 다시 GET → 404.
8. 빈 name, 잘못된 URL을 POST → 400. 없는 ID의 PUT/DELETE → 404.

```json
{
  "name": "RepoNote",
  "description": "프로젝트 기록 및 면접 준비 서비스",
  "repositoryUrl": "https://github.com/example/reponote"
}
```

테이블 저장 결과는 MariaDB에서 `SELECT * FROM projects;`, `SELECT * FROM project_notes;`로 직접 확인하세요. 프로젝트 삭제 전후 메모 FK 데이터도 비교하세요.

## 자동 검증

```powershell
.\gradlew.bat test bootJar
```

테스트는 H2 MariaDB 호환 모드입니다. 성공하더라도 실제 MariaDB 테스트를 대신하지 않습니다. 실제 수행 결과와 미확인 항목은 [검증 기록](docs/verification.md)에 구분합니다.

## 읽을 문서

- [현재 프로젝트 과제 기준 점검](docs/current-project-review.md)
- [설계 및 코드 읽기 안내](docs/project-crud-guide.md)
- [검증 기록](docs/verification.md)

## 프론트 데모 실행

`frontend`는 기존 DemoApp을 직접 실행합니다. 샘플 프로젝트·분석 데이터를 사용하고 프로필·메모는 브라우저 localStorage에 저장합니다. 백엔드 실행이나 GitHub 로그인, 환경변수 설정이 필요하지 않습니다. 개발 프록시와 Vercel의 기존 백엔드 rewrite도 제거했습니다.

```powershell
cd C:\dev\WebProgramming\FT_Test2\frontend
npm.cmd ci
npm.cmd run dev
```

터미널에 표시되는 로컬 주소에서 프로필 입력 → 샘플 프로젝트 선택 → 목록·상세 화면을 확인할 수 있습니다. `VITE_DEMO` 값과 관계없이 데모를 실행합니다. 기존 LiveApp 소스는 남아 있지만 진입점에서 사용하지 않습니다. 다음 주 실제 연동 시에는 새 Project DTO에 맞춰 연결해야 합니다.
