# FT_Test2 전용 DB 구조

FT_Test2는 `ft2_` 접두사가 있는 9개 테이블만 사용한다. 같은 DB의 기존
`users`, `projects`, 분석·이미지 테이블 및 수업 과제 테이블은 변경하지 않는다.
회원과 프로젝트 데이터도 복사하지 않는다. 최초 GitHub 로그인 시 새 회원이 등록된다.

## 생성 및 실행

1. `backend/.env.example`을 `backend/.env`로 복사하고 접속 정보를 설정한다.
2. DB 클라이언트에서 해당 DB를 선택한 후 `backend/schema-ft2.sql`을 한 번 실행한다.
   이름이 같은 테이블이 이미 있으면 실행하지 말고 기존 구조를 먼저 확인한다.
   MariaDB DDL은 자동 커밋되므로 중간 실패 시 생성된 테이블부터 확인한다.
3. `backend`에서 `./run.ps1`을 실행한다.

`ddl-auto: validate`를 사용한다. 서버는 테이블을 자동 생성하거나 기존 테이블을
변경하지 않으며, 엔티티와 스키마가 다르면 시작을 중단한다.
스키마를 수정할 때는 변경 SQL과 엔티티를 함께 관리한다.
FT_team의 Flyway 이력 테이블은 사용하지 않는다.

## 테이블 관계

```mermaid
erDiagram
    ft2_users ||--o{ ft2_projects : owns
    ft2_projects ||--o{ ft2_project_notes : has
    ft2_projects ||--o{ ft2_analysis_jobs : requests
    ft2_analysis_jobs ||--o{ ft2_analysis_sections : contains
    ft2_projects ||--o{ ft2_project_analyses : versions
    ft2_analysis_jobs ||--o| ft2_project_analyses : produces
    ft2_project_analyses ||--o{ ft2_feature_writings : has
    ft2_users ||--o{ ft2_images : uploads
    ft2_projects o|--o{ ft2_images : decorates
    ft2_images ||--o| ft2_image_contents : stores
```

| 테이블 | 역할 | 기본키 |
|---|---|---|
| ft2_users | GitHub 회원·프로필·암호화된 토큰 | BIGINT 자동 증가 |
| ft2_projects | 이름·설명·레포 URL·소유 회원 | BIGINT 자동 증가 |
| ft2_project_notes | 프로젝트 메모 | BIGINT 자동 증가 |
| ft2_analysis_jobs | 분석 대기·진행·재시도·오류 | UUID 문자열 |
| ft2_analysis_sections | 분석 항목별 상태·결과 | 작업 ID + 항목 키 |
| ft2_project_analyses | 분석 결과·버전·커밋 SHA | UUID 문자열 |
| ft2_feature_writings | 기능별 작성 내용·메모 | 분석 ID + 기능 ID |
| ft2_images | 이미지 소유자·형식·크기 | UUID 문자열 |
| ft2_image_contents | 실제 이미지 데이터 | 이미지 ID |

모든 `project_id`와 `active_project`는 DB에서 BIGINT다.
분석·이미지 API가 사용하는 문자열 숫자 ID는 `ProjectIdConverter`로 변환한다.
이 변환기는 UUID를 숫자로 바꾸는 용도가 아니다. 분석 작업·결과·이미지 자체 ID는
UUID를 유지하며, 프론트엔드의 기존 API 형식을 바꾸지 않는다.

## 무결성 및 삭제

- 프로젝트 삭제 시 메모·분석 작업·분석 결과·프로젝트 이미지를 DB 외래키의
  `ON DELETE CASCADE`로 삭제한다. 항목별 상태·작성 내용·이미지 파일도 연쇄 삭제된다.
- 프로젝트와 관계없는 프로필 이미지는 프로젝트 삭제 시 유지된다.
- 회원 삭제는 연결된 프로젝트나 이미지가 있으면 제한한다.
- `active_project`의 UNIQUE는 한 프로젝트의 활성 분석 작업을 하나로 제한한다.
  완료·최종 실패 시 NULL로 해제한다.
- GitHub ID는 회원별 UNIQUE다. 레포 중복 등록은 기존 가져오기 API의 사용자 잠금과
  URL 조회로 방지한다. 일반 CRUD의 URL 중복 정책은 이번 스키마 분리 범위에서 변경하지 않는다.
- 기존 CRUD 데모와 호환하기 위해 프로젝트 소유 회원은 NULL을 허용한다.
  레포 가져오기 API로 생성한 프로젝트에는 로그인 회원을 연결한다.

## 검증

`./gradlew.bat test`는 H2 테스트 DB에서 API 흐름과 관계를 검사한다.
실제 MariaDB 점검은 `FT2_MARIADB_TEST=true`와 `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`를
설정하고 `./gradlew.bat test --tests '*MariaDbSchemaIntegrationTest'`를 실행한다.
이 검사는 스키마 검증, 첫 로그인 저장, 레포 중복 등록 방지, 분석 상태·결과 조회,
이미지·메모 연결 및 프로젝트 삭제를 트랜잭션 안에서 검사하고 롤백한다.
GitHub·AI 호출은 모의 처리하며 실제 외부 AI 분석 실행을 검증하는 것은 아니다.

### 2026-12-07 적용·검증 결과

- FT_team의 환경변수가 가리키는 MariaDB에 `ft2_` 전용 테이블 9개 생성 완료.
- 생성 전후 `SHOW CREATE TABLE` 비교: 기존 20개 테이블 정의 모두 동일.
- JPA `validate`와 실제 MariaDB 통합 테스트 1개 통과. 첫 회원 저장·로그인 재시도,
  숫자형 프로젝트 생성, 레포 중복 등록 방지, 분석 작업 RUNNING/COMPLETED 상태와
  결과 조회, 연결 데이터 연쇄 삭제 및 프로필 이미지 유지 확인.
- 실제 DB 테스트 데이터는 트랜잭션 롤백. 새 테이블 9개 모두 데이터 0건 확인.
- H2/단위 테스트 10개 통과, `bootJar` 빌드 성공. 기본 전체 테스트에서는
  실제 MariaDB 검사 1개를 건너뛰며, 위 실DB 검사는 환경변수를 설정해 별도 실행함.
- 로컬 `backend/.env` 구성 완료 및 Git 제외 확인. 실제 자격증명은 기록하지 않음.
- GitHub OAuth 브라우저 로그인과 외부 AI 분석 호출은 이번 검증에 포함하지 않음.
