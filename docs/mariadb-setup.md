# MariaDB 환경변수 설정

DB 서버에 사용할 데이터베이스와 접근 계정을 준비한 뒤 세 값만 설정하면 됩니다. DB_URL은 `jdbc:mariadb://호스트:3306/데이터베이스` 형식입니다. FT_Test2는 `ft2_` 접두사 테이블을 사용하므로 FT_team과 같은 DB를 사용해도 기존 테이블과 분리됩니다. 최초 실행 전 해당 DB에 `backend/schema-ft2.sql`을 적용하세요. [전용 테이블 구조](test2-database.md)를 참고하세요.

## 로컬 .env 사용

```powershell
cd C:\dev\WebProgramming\FT_Test2\backend
Copy-Item .env.example .env
```

backend/.env를 편집합니다.

```dotenv
DB_URL=jdbc:mariadb://localhost:3306/reponote_crud_test
DB_USERNAME=reponote_test
DB_PASSWORD=실제_비밀번호
```

```powershell
.\run.ps1
```

run.ps1은 .env를 읽고 Gradle bootRun을 실행합니다. 비밀번호를 출력하지 않습니다. `.env` 없이 운영체제 환경변수·배포 서비스의 Environment 설정으로 세 값을 제공해도 됩니다. 기본 로컬 포트는 18081이며 PORT로 변경할 수 있습니다.

Spring Boot 설정에서 프로젝트 루트 또는 backend 작업 디렉터리의 `backend/.env`를 읽도록 구성했습니다. IntelliJ에서는 `RepoNote Backend` 실행 구성을 사용하면 됩니다. 운영체제 환경변수로 지정한 값이 `.env`보다 우선합니다. `.env`는 `KEY=value` 형식으로 작성하고 값을 따옴표로 감싸지 마세요.

macOS/Linux에서는 `cd backend` 후 `./gradlew bootRun`으로 실행합니다. MariaDB 서버가 먼저 실행 중이어야 합니다.

JPA는 `ddl-auto: validate`로 전용 테이블 구조만 검증합니다. DB·계정·테이블을 자동 생성하거나 변경하지 않습니다. MariaDB JDBC 드라이버가 runtime 의존성으로 포함되어 있습니다.

## Git 제외 확인

`.env`, `.env.*`는 Git에서 제외하고 `.env.example`만 예외로 공유합니다. 예시 파일에는 실제 접속 정보·비밀번호를 넣지 마세요.

```powershell
git check-ignore -v backend/.env backend/.env.production frontend/.env.local
git ls-files -- '*env*'
```

실제 MariaDB 접속·저장·수정·삭제 결과는 접속 정보를 설정한 뒤 별도로 검증해야 합니다. H2 테스트 프로필 결과와 구분하세요.
