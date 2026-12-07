# RepoNote

## 프로젝트 소개

GitHub 프로젝트의 코드와 구조를 정리하고 메모를 남겨 프로젝트 복습과 기술 면접 준비를 돕는 서비스입니다. React 화면과 Spring Boot 기반 프로젝트 CRUD·이름 검색·메모 API를 구현했습니다. 현재 화면은 자체 데이터를 사용하며 Backend 연동은 진행 예정입니다.

## 실행 방법

Java 21, Node.js 및 MariaDB가 필요합니다.

**Frontend**

```powershell
cd frontend
npm install
npm run dev
```

**Backend**

MariaDB에 사용할 DB와 계정을 준비한 뒤 다음과 같이 실행합니다.

```powershell
cd backend
Copy-Item .env.example .env
```

`.env`의 `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`를 실제 접속 정보로 설정합니다.

```powershell
.\run.ps1
```

자세한 설정은 [MariaDB 환경변수 설정 안내](docs/mariadb-setup.md)를 참고하세요.

FT_Test2는 `ft2_` 전용 테이블을 사용합니다. 최초 실행 전
[전용 테이블 생성 SQL](backend/schema-ft2.sql)을 적용하세요.
[테이블 관계와 검증 방법](docs/test2-database.md)을 확인할 수 있습니다.
서버는 `ddl-auto: validate`로 구조를 검사하며 기존 FT_team 테이블을 변경하지 않습니다.

## URL

[https://reponote-forked.vercel.app/](https://reponote-forked.vercel.app/)

## 담당 기능

- 프론트엔드 데모 구현
- 백엔드 기본 API 구현
