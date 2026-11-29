# MariaDB 환경변수 설정

DB 서버에 사용할 데이터베이스와 접근 계정을 준비한 뒤 세 값만 설정하면 됩니다. DB_URL은 `jdbc:mariadb://호스트:3306/데이터베이스` 형식입니다. 기존 본 프로젝트 DB와 다른 전용 DB를 사용하세요. Test2의 projects 테이블 구조는 본 프로젝트와 다릅니다.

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

IDE에서 직접 실행할 때는 Run Configuration의 Environment variables에 세 값을 넣으세요. Spring Boot가 .env를 자동으로 읽는 것은 아니므로 .env 사용 시 run.ps1로 실행하세요.

JPA의 ddl-auto=update는 접속한 DB 안에 테이블을 생성·갱신합니다. DB 자체와 계정·접근 권한까지 만들지는 않습니다. MariaDB JDBC 드라이버가 runtime 의존성으로 포함되어 있습니다.

## Git 제외 확인

`.env`, `.env.*`는 Git에서 제외하고 `.env.example`만 예외로 공유합니다. 예시 파일에는 실제 접속 정보·비밀번호를 넣지 마세요.

```powershell
git check-ignore -v backend/.env backend/.env.production frontend/.env.local
git ls-files -- '*env*'
```

실제 MariaDB 접속·저장·수정·삭제 결과는 접속 정보를 설정한 뒤 별도로 검증해야 합니다. H2 테스트 프로필 결과와 구분하세요.
