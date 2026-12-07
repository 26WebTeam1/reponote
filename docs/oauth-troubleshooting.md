# 배포 GitHub 로그인 진단

Vercel의 `/oauth2/authorization/github`와 `/login/oauth2/code/github`는 같은 Render
서비스로 전달해야 한다. GitHub OAuth App의 Client ID·Secret은 같은 앱의 한 쌍이어야 하며,
콜백 주소는 로그인 요청에서 전달한 `redirect_uri`와 맞아야 한다.

로그인 실패 시 화면 URL의 `reason`과 Render 로그의
`GitHub OAuth login failed: code=...`를 확인한다.

| 코드 | 점검할 항목 |
|---|---|
| authorization_request_not_found | 로그인 시작 시 발급된 세션 쿠키가 콜백에도 전달되는지, 같은 백엔드인지, 중간 재시작 또는 인스턴스 변경이 있었는지 |
| invalid_state_parameter | 같은 브라우저의 로그인 시작 요청과 콜백인지, 여러 로그인 창이나 이전 요청의 콜백이 섞이지 않았는지 |
| invalid_token_response | GitHub 인증 코드 교환 실패. ID·Secret 쌍, 토큰 요청의 콜백 주소, GitHub 연결을 점검 |
| invalid_client / incorrect_client_credentials | Render의 Client ID·Secret이 동일한 OAuth App의 현재 값인지 |
| bad_verification_code | 인증 코드를 재사용하거나 만료된 콜백을 새로고침했는지 |
| redirect_uri_mismatch | GitHub OAuth App의 콜백과 실제 로그인 요청의 redirect_uri 비교 |
| invalid_user_info_response | 토큰 발급 이후 GitHub 사용자 정보 조회 실패 여부 |
| access_denied | 사용자가 권한 허용을 취소했는지 |

서버 로그에는 허용된 오류 코드, 세션 존재 여부, 예외 클래스명만 기록한다.
원본 예외 메시지·스택트레이스·인증 코드·state·토큰·Secret·쿠키 값은 기록하지 않는다.
원인 진단용 변경이며, 실제 사용자 로그인의 성공을 보장하는 수정은 아니다.

Render가 origin을 배포한다면 이 코드를 origin에 반영하고 Render 배포가 완료된 후
사이트에서 로그인을 처음부터 다시 시도한다. fork만 갱신하면 백엔드 진단 로그가
추가되지 않는다.
