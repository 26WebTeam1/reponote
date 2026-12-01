# RepoNote 로컬 빌드·실행 문제 및 해결 기록

- 작업일: 2026-12-01
- 환경: macOS, IntelliJ IDEA, Java 21, Gradle, MariaDB
- 범위: 로컬 백엔드 빌드 및 실행 환경 정비

## 1. Java 버전 설정 불일치

- **문제**
  - 프로젝트는 Java 21을 요구했으나 터미널의 기본 Java는 17, IntelliJ의 Gradle JVM은 18로 설정되어 있었다.
- **해결**
  - IntelliJ 프로젝트 SDK와 Gradle JVM을 설치된 `temurin-21`로 통일했다.
  - 터미널의 전역 Java 설정은 변경하지 않았다.
- **확인**
  - Gradle이 Java 21 툴체인을 사용해 빌드했다.
  - IntelliJ 실행 로그에서 Java 21로 Spring Boot가 시작되는 것을 확인했다.

## 2. Mac에서 Gradle Wrapper 실행 권한 없음

- **문제**
  - `./gradlew` 실행 시 `permission denied`가 발생했다.
- **해결**
  - `backend/gradlew`에 실행 권한을 부여했다.

```bash
chmod +x backend/gradlew
```

- **확인**
  - `backend` 디렉터리에서 `./gradlew test bootJar --console=plain` 실행이 성공했다.

## 3. IntelliJ 백엔드 실행 구성 미비

- **문제**
  - 프로젝트에서 사용할 백엔드 실행 구성이 준비되지 않았다.
- **해결**
  - `.run/RepoNote Backend.run.xml`을 추가했다.
  - `backend` Gradle 프로젝트의 `bootRun` 작업을 실행하도록 구성했다.
- **확인**
  - IntelliJ에서 `RepoNote Backend` 구성이 표시되었다.
  - 해당 구성의 실행 버튼으로 서버 정상 기동을 확인했다.

## 4. IntelliJ 캐시 오류

- **문제**
  - IntelliJ 캐시 디렉터리가 없어 동기화 및 파일 인식 과정에서 오류가 반복되었다.

```text
Parent dir[...] is not exist/was removed -- can't create .lock-file.
```

- **해결 및 확인**
  - 프로젝트 설정을 수정한 뒤 IntelliJ를 재시작했다.
  - 재시작 후 실행 구성 인식과 백엔드 실행을 확인했다.
  - 캐시 디렉터리가 사라진 원인까지 확인한 것은 아니다.

## 5. MariaDB 서버 미실행

- **문제**
  - 로컬 MariaDB는 설치되어 있었지만 실행 중이 아니었다.
  - 백엔드가 `localhost:3306`에 접속하지 못해 종료되었다.

```text
Socket fail to connect to localhost. Connection refused (connect failed)
```

- **해결**
  - Homebrew를 통해 MariaDB 서비스를 시작했다.

```bash
brew services start mariadb
```

## 6. 프로젝트 전용 DB·계정 미생성

- **문제**
  - 애플리케이션 설정에 지정된 DB와 접속 계정이 실제 MariaDB에 없었다.
- **해결**
  - `reponote_crud_test` 데이터베이스를 생성했다.
  - `reponote_test` 로컬 접속 계정을 생성했다.
  - 해당 계정에는 프로젝트 전용 DB에 대한 권한을 부여했다.
- **확인**
  - 애플리케이션이 DB에 연결하고 JPA를 통해 테이블을 생성했다.
  - 실제 API를 통해 데이터 등록·조회·삭제를 확인했다.

## 7. DB 환경설정 및 로딩 방식 부족

- **문제**
  - `backend/.env` 파일이 없었다.
  - 기존 `.env` 로딩 스크립트는 Windows용 `run.ps1`이었다.
  - IntelliJ나 Mac에서 직접 실행할 때 접속 정보를 읽는 설정이 필요했다.
- **해결**
  - `backend/.env`에 DB 주소, 사용자, 비밀번호, 포트를 설정했다.
  - `application.yml`에 설정 파일 import를 추가하여 프로젝트 루트 또는 `backend` 디렉터리에서 실행할 때 `.env`를 읽도록 했다.
  - `.env`는 Git에서 제외되는 것을 확인했다.
  - `docs/mariadb-setup.md`의 실행 안내를 갱신했다.

### 로컬 DB 접속 정보

| 항목 | 값 |
|---|---|
| 호스트 | `localhost` |
| 포트 | `3306` |
| DB 이름 | `reponote_crud_test` |
| 사용자 | `reponote_test` |
| JDBC URL | `jdbc:mariadb://localhost:3306/reponote_crud_test` |
| 비밀번호 | 로컬 `backend/.env`의 `DB_PASSWORD` 참조 |

비밀번호는 이 문서에 기록하지 않는다. 각 개발자는 자신의 DB에 맞는 `.env`를 별도로 준비해야 한다.

## 8. 빌드는 성공했지만 실행은 실패한 이유

- 컴파일과 JAR 생성은 실제 MariaDB 연결 없이도 가능했다.
- 자동 테스트는 `application-test.yml`에 정의된 메모리 H2 DB를 사용했다.
- 실제 실행은 MariaDB를 사용하므로 서버 실행, DB·계정 생성, 접속 정보 설정이 별도로 필요했다.
- 따라서 빌드·테스트 성공만으로 실제 실행 환경까지 준비되었다고 볼 수 없었다.

### 여러 오류가 표시된 이유

IntelliJ에 표시된 여러 실행 오류는 DB 연결 실패에서 연쇄적으로 발생했다.

```text
MariaDB 연결 실패
→ Hibernate/JPA 초기화 실패
→ Spring 애플리케이션 시작 실패
→ bootRun 비정상 종료
```

`Unable to determine Dialect without JDBC metadata` 역시 이번에는 DB에 연결하지 못한 결과였다.

## 9. 실제 검증 결과

| 검증 항목 | 결과 |
|---|---|
| Gradle `test bootJar` | 성공 |
| IntelliJ `RepoNote Backend` 실행 | Java 21로 정상 기동 |
| MariaDB 연결 | 성공 |
| 프로젝트 목록 조회 | HTTP 200 |
| 프로젝트 등록 | HTTP 201 |
| 등록한 프로젝트 단건 조회 | HTTP 200 |
| 검증용 프로젝트 삭제 | HTTP 204 |
| Swagger UI 응답 | HTTP 200 |

- 백엔드 주소: `http://localhost:18081`
- Swagger 주소: `http://localhost:18081/swagger-ui/index.html`
- 검증용으로 생성한 프로젝트는 확인 후 삭제했다.
- 이번 작업은 **로컬 MariaDB 준비 및 연결**이며, H2 또는 다른 DB의 기존 데이터를 이관한 작업은 아니다.

## 10. 이번 작업에서 완료하지 않은 항목

- 프론트엔드 의존성 설치 및 실행 검증
- 데모 화면과 백엔드 API 연동
- GitHub 로그인 및 사용자별 프로젝트 소유권 검사
- 수업 서버 DB 또는 배포용 원격 DB 연결

백엔드 실행 정상화와 위 기능들의 완성 여부는 별개이다.
