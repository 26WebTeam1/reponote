# 현재 RepoNote와 13주차 과제의 차이

점검 대상: `C:/dev/WebProgramming/FT_team`의 실제 소스, Git 설정, README. `FT_Team2`도 Project Controller/Repository 및 의존성이 같은 구조임을 확인했습니다. FT_Team2는 조회 당시 독립 Git 저장소가 아니었습니다. 원본 소스는 수정하지 않았습니다.

## 판단

기능 범위는 13주차보다 앞서 있습니다. GitHub OAuth, 코드·커밋 수집, AI 분석 큐·워커, 분석 버전, 메모, 이미지, Markdown export까지 있습니다. 그러나 **과제에서 지정한 구현 방식은 아직 비어 있습니다.** 구현한 기능 수와 과제 충족은 별개입니다.

| 과제 기준 | 현재 코드에서 확인한 상태 | 필요한 작업 |
|---|---|---|
| 주제·목적·대상 사용자 | RepoNote: GitHub 코드와 기여 내역 기반 면접 준비 서비스 | 후보 2개 비교, 선정 근거, 대상 사용자와 제외 범위를 설계보고서에 명시 |
| MVP·확장 기능 2개 | 실제 구현 범위가 큼. 별도 MVP 정의 문서 미확인 | 이번 주는 Project 관리·기록으로 축소하고 AI 분석·내보내기를 확장 후보로 구분 |
| Controller / Service / Repository | 기능별 계층 구현됨 | 각 계층 역할을 팀원들이 설명할 수 있는지 점검 |
| 핵심 Entity 전체 CRUD | ProjectController는 GET 목록, POST 등록만 있음 | 단건 GET, PUT, DELETE 추가 필요. 다른 기능의 수정 API로 Project CRUD 조건을 대신할 수 없음 |
| MariaDB 연결 | 드라이버·설정·Flyway SQL 존재 | 실제 DB 연결·저장 결과는 별도 확인 필요 |
| JPA Entity 2개·관계 1개 | Spring JDBC, JdbcTemplate 기반. JPA 의존성·Entity 매핑 없음 | SQL 테이블과 FK만으로 JPA Entity 조건을 충족했다고 볼 수 없음 |
| JpaRepository·Query Method 검색 | ProjectRepository에서 직접 SQL 실행 | JpaRepository와 이름 기반 검색 메서드 추가 필요 |
| DTO / Validation | 등록 요청 record와 검증 존재, Project 응답은 Map 중심 | Project 응답 DTO와 수정 요청 검증 보완 |
| 공통 예외 처리 | ApiErrors / Problem 존재 | 새 CRUD의 400·404 시나리오 문서화 |
| Swagger | springdoc 의존성·Swagger 설정 미확인 | Swagger UI와 실제 CRUD 테스트 필요 |
| React 화면 2개 이상 | LiveApp, Workspace, Analysis 등 여러 화면 코드 존재 | 화면 실행·캡처와 직접 수정 내용 정리. 이번 점검에서 브라우저 실행은 하지 않음 |
| Vercel 배포 | vercel.json에 Render API rewrite 존재 | 설정만으로 배포·main 자동 배포 성공을 확인할 수 없음. 실제 Vercel URL과 배포 기록 확보 |
| GitHub Organization / Monorepo | FT_team은 frontend/backend 구성. origin은 Safina-Noah/26_ft_test, 로컬·추적 브랜치는 main만 확인 | 계정명만으로 Organization 여부 판단 불가. 공개 여부·2명 참여·develop/feature 전략 확인 필요. docs 폴더 미확인 |
| Fork / PR / 상호 Review / Merge | 로컬 코드만으로 확인 불가 | 팀원별 실제 PR URL, 상대 리뷰와 merge 기록 확보 |
| 1차 설계보고서 | 점검 범위에 별도 보고서·ERD·API 명세 문서 미확인 | 실제 기여·실측 결과로 4~6페이지 직접 작성 |
| Security / File | OAuth 인증, 이미지 업로드·조회, Markdown 다운로드 구현 코드 존재 | 14~15주차로 분리해 설명. 실제 동작 검증은 별도 필요 |

## 왜 로그인만 끄면 해결되지 않는가

현재 요청 경로는 다음과 같습니다.

`Security 인증 → CurrentUser.require(session) → GitHub 접근 가능 저장소 확인 → 프로젝트 저장 → 분석 작업 시작`

따라서 Security 설정에 permitAll만 추가해도 Controller의 세션 사용자 확인, Service의 GitHub 조회, DB의 user_id 관계는 남습니다. 사용자 ID를 임의의 값으로 고정하면 사용자·토큰·FK 의존성까지 해결되지 않습니다.

이번 분리본은 외부 연동을 거치지 않고 요청 DTO에서 Project를 직접 생성합니다. 사용자 Entity를 두지 않되, ProjectNote로 2개 Entity와 관계 조건을 충족합니다. 이는 테스트용 범위 조정이며 기존 서비스의 전체 기능과 API 계약을 유지하는 변경은 아닙니다.

인증이 있어도 세션/CSRF를 갖추면 API 테스트는 가능합니다. 이번에는 사용자의 요청과 주차 범위에 따라 인증 없는 예제를 선택했습니다. 최종 과제에서는 로그인·인증 요구사항을 다시 구현해야 합니다.

## 권장 제출 순서

1. 이 예제의 각 파일을 읽고 팀 서비스의 필드·규칙으로 직접 수정한다.
2. MariaDB에서 Swagger CRUD·검색·오류 응답과 DB 변경을 직접 확인한다.
3. 기존 React에서 주요 화면 2개를 Mock 데이터로 시연한다.
4. 팀원별 기능을 나눠 실제 feature 브랜치, Fork, PR, 상호 리뷰를 수행한다.
5. Organization 저장소에 통합 후 Vercel main 배포를 확인한다.
6. 실측 테스트 결과·화면·PR URL을 넣어 설계보고서를 직접 작성한다.

14주차에는 사용자와 Project 소유권, 기본 로그인, 업로드/다운로드, React 연동을 추가합니다. 15주차에는 AI 분석 등 확장 기능과 배포 검증을 진행합니다. 과제의 최종 사용자 목적을 다시 확인해, Project 관리만으로 면접 준비 서비스의 최종 MVP가 완성됐다고 기록하지 마세요.

## AI 활용 기록에 적을 내용

이번 작업에서 AI는 기존 코드와 요구사항 비교, Project CRUD 학습 예제, 테스트와 설계 설명 초안을 생성했습니다. 팀원은 Entity·연관관계·트랜잭션·Query Method·DTO 검증을 직접 설명하고 서비스에 맞게 수정해야 합니다. 이 문서를 팀원이 직접 작성한 보고서 본문이나 검증하지 않은 구현 결과로 제출하지 마세요. 담당자, 실제 수정 부분, PR·Review는 아직 미기입입니다.
