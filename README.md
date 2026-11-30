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

## URL

- GitHub: [26WebTeam1/reponote](https://github.com/26WebTeam1/reponote)
- Frontend 로컬: [http://127.0.0.1:5173](http://127.0.0.1:5173)
- Backend 로컬: [http://127.0.0.1:18081](http://127.0.0.1:18081)
- Swagger UI: [http://127.0.0.1:18081/swagger-ui/index.html](http://127.0.0.1:18081/swagger-ui/index.html)
- 배포 URL: 배포 후 추가 예정

## 담당 기능

| 팀원 | 담당 기능 |
| --- | --- |
| 김원진 (22100159) | AI 분석·결과 관리·파일 처리 및 관련 화면 연동 |
| 기수영 (22100063) | 기본 로그인·회원·프로젝트 JPA CRUD·검색 및 관련 화면 연동 |
