# 검증 기록

2026-11-29 (Asia/Seoul), Java 21에서 `backend/gradlew.bat test bootJar --console=plain` 실행.

## 실제 확인한 결과

- BUILD SUCCESSFUL.
- ProjectApiIntegrationTest: 3개 테스트, 실패 0, 오류 0, 생략 0.
- H2의 MariaDB 호환 모드에서 실제 MVC → Service → JPA → DB 사용.
- 인증·쿠키·CSRF 토큰 없이 POST 201, 목록·단건 GET 200, PUT 200, DELETE 204.
- 이름 부분 검색 결과 확인.
- 수정 후 별도 GET에서 변경값 확인: JPA dirty checking 검증.
- ProjectNote 저장 시 생성 ID 및 FK 연결 확인.
- Project 삭제 후 project_notes의 종속 행 수가 0인지 SQL로 확인.
- 삭제한 ID 조회 및 없는 ID 수정·삭제·메모 등록은 404.
- 빈 이름·잘못된 URL·빈 메모·잘못된 JSON·숫자가 아닌 ID는 400.
- `/v3/api-docs`의 CRUD 경로 및 `/swagger-ui/index.html` 정적 응답 200 확인.
- 실행 JAR: `backend/build/libs/reponote-project-crud-0.1.0.jar`.
- 원본 FT_team의 작업 전후 `git status --short`는 비어 있음.

## 아직 확인하지 않은 결과

추가 로컬 HTTP 점검: 2026-11-29, 127.0.0.1:18081에 실제 Spring Boot 서버를 H2 테스트 프로필로 실행했습니다. 등록 201, 목록·검색·단건·수정·수정 후 조회 200, 메모 등록 201·목록 200, 잘못된 입력 400, OpenAPI·Swagger UI 200, 삭제 204, 삭제 후 조회 404 등 13개 요청이 모두 성공했습니다. 생성한 테스트 데이터는 삭제했습니다. 실제 MariaDB 검증은 접속 정보 설정 후 진행해야 합니다.

- 실제 MariaDB 연결 및 저장·수정·삭제: 이 작업에서는 DB 계정을 설정하거나 DB를 생성하지 않았습니다.
- 브라우저에서 Swagger Try it out을 직접 눌러 수행하는 실제 MariaDB 시연.
- 프론트엔드 실행·이 새 API와의 연동.
- GitHub Organization 공개 여부, 팀원 초대, Fork, PR, Review, Merge.
- Vercel 실제 배포 URL 및 main 자동 배포.

위 항목은 과제의 완료 증거로 별도 확보해야 합니다. H2 테스트 통과를 실제 MariaDB/Swagger 수동 테스트 완료라고 기재하지 않습니다.

## 팀원이 직접 채울 MariaDB 테스트 표

| 시나리오 | 예상 결과 | 실제 HTTP·DB 결과 | 담당자 / 증거 |
|---|---|---|---|
| 프로젝트 등록 | 201, projects 행 생성 | 미확인 | |
| 단건·목록·검색 | 200, 등록 데이터와 일치 | 미확인 | |
| 프로젝트 수정 | 200, DB 필드 변경 | 미확인 | |
| 메모 등록 | 201, project_id FK 저장 | 미확인 | |
| 프로젝트 삭제 | 204, 프로젝트·종속 메모 삭제 | 미확인 | |
| 없는 ID 조회 | 404, PROJECT_NOT_FOUND | 미확인 | |
| 빈 이름 / 잘못된 URL | 400, 필드 오류, 저장 안 됨 | 미확인 | |
