# 오공고 REST API 설계

- 상태: Accepted
- 결정일: 2026-08-27
- 최종 변경일: 2026-12-14
- 적용 범위: `ogonggo-api-user`, `ogonggo-api-admin`
- 예상 독자: 사용자·관리자 API를 개발하거나 연동하는 팀원
- 리뷰 상태: 팀 리뷰 필요

## 1. 먼저 알아야 할 결정

> 사용자 API와 관리자 API는 독립 애플리케이션이므로 같은 `/api/v1` 아래에서 각자의 리소스 계약을 제공하며, 관리자 경로에 `/admin`을 중복해서 넣지 않습니다.

```text
사용자 API base URL + /api/v1/jobs
관리자 API base URL + /api/v1/jobs
```

두 API는 호스트·포트·배포와 Security 설정으로 구분합니다. 단일 외부 도메인에서 경로 기반 라우팅이 필요해지면 Gateway가 외부 prefix를 처리하고 애플리케이션에는 전달하지 않습니다.

### 예외: 관리자 콘솔 API

관리자 콘솔 화면이 쓰는 API는 `/api/v1/admin` 아래에 둡니다: `/api/v1/admin/jobs`, `/api/v1/admin/content-reviews`.

- 결정일: 2026-09-14 / 리뷰 상태: 팀 리뷰 필요
- 배경: 콘솔 화면이 목 핸들러로 먼저 만들어졌고 그 경로가 `/api/v1/admin/**`입니다. 화면을 고치지 않고 붙이기로 했습니다.
- AI 서버의 `/api/v1/internal/**`과 인증 방식(내부 API 키, 관리자 토큰)이 달라 경로 접두사로 인가 규칙을 나눕니다.
- 콘솔 계약을 따라 `PATCH /api/v1/admin/jobs/{jobId}`가 노출·검수 상태와 내용을 부분 수정으로 함께 받고, 검수 판정은 `PATCH /api/v1/admin/content-reviews/{type}/{id}`로 둡니다. 4절의 명령별 엔드포인트 원칙과 다르며 같은 이유의 예외입니다.
- 영향 범위: 관리자 API의 콘솔 Controller와 인가 규칙. 사용자 API와 AI 서버 경로는 바뀌지 않습니다.

## 2. URI

- API 버전은 경로의 `/api/v1`로 표현합니다.
- 리소스는 복수 명사를 사용합니다: `/jobs`, `/bootcamps`.
- 여러 단어는 kebab-case를 사용합니다: `/job-bookmarks`.
- Path Variable은 의미가 드러나는 이름을 사용합니다: `/{jobId}`.
- 끝의 `/`는 사용하지 않습니다.
- 필터·정렬·페이지 조건은 Query Parameter로 전달합니다.
- 요청 본문이 필요한 복잡한 검색만 `POST /search`를 허용하며 실제 요구가 생길 때 정의합니다.
- `/health`는 배포 환경용 운영 엔드포인트이므로 버전 경로와 성공 응답 포맷을 적용하지 않습니다.
- 사람이 아닌 내부 클라이언트 전용 경로는 `/api/v1/internal` 아래에 둡니다: `/api/v1/internal/jobs`, `/api/v1/internal/bootcamps`.

## 3. HTTP 메서드와 상태

| 작업 | 메서드 | 성공 상태 |
| --- | --- | ---: |
| 목록·상세 조회 | GET | 200 |
| 리소스 생성 | POST | 201 |
| 전체 교체 | PUT | 200 |
| 일부 수정 | PATCH | 200 |
| 소프트 삭제 | DELETE | 200 |
| 로그인·토큰·상태 전이 명령 | POST 또는 PATCH | 200 |

응답 본문은 [API 성공 응답 기준](api-response.md)을 따릅니다. 생성은 이후 작업에 필요한 식별자를 가능한 한 `data.id`로 반환합니다. 수정·삭제처럼 반환할 데이터가 없으면 200과 `data: null`을 사용하며 204는 사용하지 않습니다.

PUT은 리소스 전체 교체가 실제로 필요할 때만 추가합니다. 일부 필드 변경에 PUT을 사용하지 않습니다.

## 4. 상태 전이와 명령

CRUD만으로 의도가 불분명한 도메인 명령은 동사형 하위 경로를 허용합니다.

```text
POST /api/v1/jobs/{jobId}/publish
POST /api/v1/jobs/{jobId}/hide
POST /api/v1/jobs/{jobId}/close
```

하나의 `PATCH /status`가 모든 상태 값을 받도록 만들지 않습니다. 허용되는 행위와 전이 규칙이 다르면 명령별 엔드포인트와 Business Service 메서드로 구분합니다.

인증의 `/api/v1/auth/letscareer`, `/api/v1/auth/token`, `/api/v1/auth/signout`도 리소스 CRUD가 아닌 명령 API 예외로 유지합니다.

## 5. 멱등성과 재요청

- GET, PUT, DELETE는 같은 요청을 반복해도 목표 상태가 같도록 설계합니다.
- PATCH와 상태 전이는 기능별 전이 규칙을 따르며 반복 요청의 결과를 테스트합니다.
- 일반 POST 생성은 멱등성을 보장하지 않습니다.
- 결제나 외부 전송처럼 중복 실행 피해가 큰 기능에만 멱등 키를 도입하며 현재 공통 기반에는 추가하지 않습니다.
- 데이터 중복을 막아야 하면 도메인 검증과 DB 제약을 함께 사용합니다.

### 채용공고 북마크

```text
GET    /api/v1/job-bookmarks
POST   /api/v1/job-bookmarks/{jobId}
DELETE /api/v1/job-bookmarks/{jobId}
```

등록은 게시 중인 공고만 허용하고 성공 시 201을 반환합니다. 같은 사용자가 활성 북마크를 다시 등록하면 409 `JOB_BOOKMARK_ALREADY_EXISTS`로 응답합니다. 해제는 소프트 삭제하며 같은 요청을 반복해도 200으로 응답합니다. 해제한 공고를 다시 등록하면 기존 행을 복구합니다.

### 이동 기록

```text
POST /api/v1/jobs/{jobId}/source-url-clicks
POST /api/v1/bootcamps/{bootcampId}/source-url-clicks
```

외부 링크를 눌렀다는 사실을 남기는 기록이며 경로 이름은 기록하는 필드(`sourceUrl`, `applicationUrl`)를 따릅니다. 새 행이 생기지 않는 호출이 있어 201이 아니라 200과 `data: null`로 응답합니다.

### 내 정보

```text
GET    /api/v1/users/me
PUT    /api/v1/users/me/profile
PUT    /api/v1/users/me/company-profile/basic-info
PUT    /api/v1/users/me/company-profile/manager-info
PUT    /api/v1/users/me/notification-email
PUT    /api/v1/users/me/nickname
PUT    /api/v1/users/me/profile-image
DELETE /api/v1/users/me/profile-image
PATCH  /api/v1/users/me/password
```

`/api/v1/users/me`는 로그인한 사용자 자신을 가리키는 리소스이며, `/users/me/jobs`, `/users/me/bootcamps`, `/users/me/profile`이 그 하위에 있습니다. 프로필은 사용자마다 하나뿐인 단일 리소스여서 목록이 아니므로 단수 명사를 사용합니다. 복수 명사 규칙은 여러 항목을 담는 컬렉션에 적용합니다.

조회는 `/users/me` 응답의 `profile`에 함께 담고 별도 GET을 두지 않습니다. 한 화면에서 역할과 프로필을 함께 쓰므로 호출을 나눌 이유가 없습니다. 수정만 따로 여는 이유는 `/users/me` 응답에 `role`이나 `status`처럼 사용자가 바꿀 수 없는 값이 함께 있어 그대로 PUT의 대상이 될 수 없기 때문입니다. 기업 회원의 기업 정보도 같은 이유로 조회는 `/users/me`의 `companyProfile`에 담고 수정만 `/users/me/company-profile` 아래에 엽니다. 마이페이지가 기본 정보(기관명·로고)와 담당자 정보(이름·연락처·수신 이메일)를 서로 다른 버튼으로 저장하므로 `basic-info`와 `manager-info` 두 단일 리소스로 나누고, 각 폼의 값을 PUT으로 함께 교체합니다(2026-09-30, 팀 리뷰 필요. 이전에는 `PUT /users/me/company-profile` 하나가 모든 값을 교체했습니다). 로고는 `POST /api/v1/images`로 올린 이미지의 `logoImageId`로 받으며, 로고를 바꾸지 않을 때도 `/users/me`의 `companyProfile.logoImageId`를 그대로 보내야 합니다. 빼면 로고를 지웁니다. 가입 때 받은 기업 정보(LC-3526)도 같은 두 경로로 고칩니다. `basic-info`는 `businessNumberType`·`businessNumber`·`companyType`·`employeeCountRange`·`industry`·`address`·`homepageUrl`을, `manager-info`는 `managerTitle`·`managerDuty`·`recommender`를 받으며 형식 검사는 가입과 같습니다. 이 값들은 교체가 아니라 빼거나 `null`이면 저장된 값을 그대로 둡니다. 이 값을 모르는 이전 화면이 같은 PUT을 부르므로 빼면 지우는 규칙을 따르면 저장된 가입 정보가 사라지기 때문입니다. 그래서 이 경로로는 이 값들을 비울 수 없습니다. `businessNumberType`을 보내면 번호도 함께 바꾸며 해외 기업(`OVERSEAS`)이면 번호를 비웁니다(2026-10-29, LC-3530, 팀 리뷰 필요. 3절의 PUT 전체 교체 원칙과 다른 예외입니다). 기업 회원이 아니면 403 `COMPANY_ROLE_REQUIRED`, 정지·탈퇴 계정이면 403 `USER_SUSPENDED`·`USER_WITHDRAWN`입니다. 로그인 이메일과 비밀번호는 이 경로로 바꾸지 않습니다.

일반 회원의 오늘의 공고 수신 이메일은 값 하나짜리 단일 리소스로 보고 `PUT /users/me/notification-email`로 교체합니다. 빼거나 `null`이면 비웁니다. 비밀번호 변경은 기존 비밀번호 확인이 따르는 명령이라 조회 대상이 아니므로 `PATCH /users/me/password`로 두고 200과 `data: null`로 응답합니다. 두 경로의 소유권과 오류 규칙은 [사용자 인증 문서](authentication.md#오늘의-공고-수신-이메일)를 따릅니다. 닉네임도 값 하나짜리 단일 리소스로 보고 `PUT /users/me/nickname`으로 교체합니다. 렛츠커리어와 맞추는 규칙은 [사용자 인증 문서](authentication.md#닉네임)를 따릅니다.

일반 회원의 프로필 이미지도 값 하나짜리 단일 리소스로 보고 `PUT /users/me/profile-image`가 `{ "imageId": "..." }`로 교체하며, `DELETE`는 지워 렛츠커리어 이미지로 되돌립니다(2026-09-30, 팀 리뷰 필요). 파일은 게시글 이미지와 같은 `POST /api/v1/images`로 먼저 올리고 받은 식별자로 연결합니다. 같은 식별자를 다시 보내거나 지운 뒤 다시 지워도 200입니다. 소유권과 이미지 정리는 [사용자 인증 문서](authentication.md#프로필-이미지)를 따릅니다. 식별자를 경로에 넣어 남의 정보를 조회하는 `/users/{userId}`는 필요가 생길 때 정의합니다. 응답 계약은 [사용자 인증 문서](authentication.md#역할을-토큰에-담지-않는-이유)를 따릅니다.

### 이미지 업로드

```text
POST /api/v1/images                          multipart로 파일을 서버에 올린다
POST /api/v1/images/presigned-urls           { usage, contentType, size }로 S3 직접 업로드 URL을 받는다
POST /api/v1/images/{imageId}/complete       S3에 올린 파일을 확인하고 쓸 수 있게 한다
```

- 결정일: 2026-10-12 / 리뷰 상태: 팀 리뷰 필요
- 후속 결정(2026-11-04, 팀 리뷰 필요): 푸시 이미지도 기존 사용자 API의 `usage=NOTIFICATION`으로 구분한다. 관리자 콘솔은 같은 오공고 액세스 토큰으로 이 API를 호출하고, 관리자 발송 API가 이미지 소유권과 연결 가능 상태를 검사한다. 별도 관리자 이미지 업로드 경로는 두지 않는다.
- presigned 방식은 파일이 서버를 거치지 않습니다. 발급 응답의 `uploadUrl`에 `uploadHeaders`(`Content-Type`, `Cache-Control`)를 그대로 넣어 5분 안에 PUT하고, 완료 API를 불러야 본문·프로필에 쓸 수 있습니다. 형식(`image/jpeg`·`image/png`·`image/webp`)과 크기(10 MiB 이하)는 발급할 때 검사하고, 크기·형식·캐시 헤더는 서명에 묶여 다르게 올리면 S3가 거절합니다.
- 완료는 서버가 S3 객체 크기와 앞 12바이트로 실제 형식을 다시 확인합니다. 아직 올리지 않았으면 409 `IMAGE_FILE_NOT_UPLOADED`, 알린 형식이 아니면 400 `IMAGE_FILE_TYPE_NOT_SUPPORTED`입니다. 이미 완료한 이미지를 다시 완료해도 200입니다. 완료하지 않은 이미지는 업로드 중으로 남아 정리 작업이 지웁니다.
- 완료 API를 따로 둔 이유: 글 저장 때 확인하면 호출은 줄지만 저장 요청이 S3 확인만큼 느려지고, 잘못 올린 파일을 글을 저장할 때에야 알게 됩니다.
- S3 키는 `ogonggo/{폴더}/{imageId}.{확장자}`입니다. 렛츠커리어와 같이 쓰는 버킷이라 `ogonggo/` 아래에 두고, 폴더는 `usage`(`ImageAssetUsage`)로 정합니다: `PROFILE` → `profile`(프로필 이미지·기업 로고), `RECRUITMENT_POST` → `side`, `CONCERN` → `concern`, `NOTIFICATION` → `notification`(푸시 이미지). 용도마다 받는 형식이 다르며 `RECRUITMENT_POST`·`CONCERN`·`NOTIFICATION`은 JPG·PNG만 받습니다. 관리자 콘솔의 푸시 이미지도 사용자 API의 `POST /api/v1/images?usage=NOTIFICATION`으로 올리고, 관리자 배치 생성에서 같은 계정 소유·미사용 이미지만 연결합니다. presigned 발급은 `usage`가 필수이고, multipart는 선택이라 보내지 않으면 `etc`에 둡니다. 모집글 복사로 만든 이미지는 원본과 같은 폴더에 둡니다. 고용24 기관 이미지(관리자 API)도 `ogonggo/work24/`에 둡니다. 이 변경 전에 올린 이미지는 `images/` 아래에 그대로 둡니다.
- multipart 방식은 화면이 모두 presigned로 옮겨 갈 때까지 유지하고 그 뒤 없앱니다(확인 필요: 제거 시점). multipart 한도는 `spring.servlet.multipart.max-file-size`를 10MB로 맞춥니다.

### 부트캠프 북마크

```text
GET    /api/v1/bootcamp-bookmarks
POST   /api/v1/bootcamp-bookmarks/{bootcampId}
DELETE /api/v1/bootcamp-bookmarks/{bootcampId}
```

채용공고 북마크와 같은 규칙을 따릅니다. 등록은 지금 공개된 부트캠프만 허용하고, 중복 등록은 409 `BOOTCAMP_BOOKMARK_ALREADY_EXISTS`로 응답합니다.

### 지원·신청 관리 단계

```text
GET  /api/v1/job-bookmarks?applicationStatus={단계}&recruitmentStatus={모집 상태}&keyword={검색어}&sort=RECENTLY_SAVED
PUT  /api/v1/job-bookmarks/{jobId}/application-status

GET  /api/v1/bootcamp-bookmarks?applicationStatus={단계}&recruitmentStatus={모집 상태}&keyword={검색어}&sort=RECENTLY_SAVED
PUT  /api/v1/bootcamp-bookmarks/{bootcampId}/application-status

GET  /api/v1/recruitment-post-bookmarks?recruitmentStatus={모집 상태}&recruitmentType={유형}&keyword={검색어}&sort=RECENTLY_SAVED
GET  /api/v1/users/me/recruitment-post-applications?applicationStatus={단계}&recruitmentStatus={모집 상태}&recruitmentType={유형}&keyword={검색어}
POST /api/v1/recruitment-post-bookmarks/{postId}/prepare
POST /api/v1/recruitment-post-bookmarks/{postId}/cancel-preparation
```

- 결정일: 2026-09-21 / 리뷰 상태: 팀 리뷰 필요
- 마이페이지 지원·신청 관리 화면은 탭마다 단계가 다릅니다.

| 탭 | 단계 | 저장 위치 |
| --- | --- | --- |
| 채용공고 | 스크랩(`SCRAPPED`), 지원 준비 중(`PREPARING`), 지원 완료(`APPLIED`), 면접(`INTERVIEWING`), 합격(`PASSED`), 불합격(`FAILED`) | 북마크 행의 `application_status` |
| 교육·부트캠프 | 스크랩(`SCRAPPED`), 신청 전(`PREPARING`), 신청 완료(`APPLIED`), 활동 중(`IN_PROGRESS`), 활동 완료(`COMPLETED`) | 북마크 행의 `application_status` |
| 사이드·스터디 | 스크랩, 지원 준비 중(`PREPARING`), 지원 완료(`COMPLETED`), 활동 중(`IN_PROGRESS`), 활동 완료(`ENDED`) | 스크랩은 북마크, 나머지는 지원 이력 |

- 채용공고·부트캠프는 단계를 북마크 행이 가지며, 등록하거나 해제 후 다시 등록하면 스크랩에서 시작합니다. 각 단계 목록은 북마크 목록에 `applicationStatus`를 주어 조회하고, 단계별 건수는 그 응답의 전체 건수를 씁니다. 한 단계만 모아 보는 필터도 같은 `applicationStatus`를 씁니다.
- 사이드·스터디는 외부 연락처를 열면 생기는 지원 이력(LC-3309)이 이미 지원 준비 중 이후 단계를 가지므로 새로 저장하지 않습니다. 스크랩 칸은 북마크 목록, 나머지 칸은 지원 이력 목록을 씁니다. 지원 이력 단계 변경은 기존 `PATCH /api/v1/users/me/recruitment-post-applications/{postId}`를 씁니다.
- 마감 상태는 채용공고·부트캠프·사이드·스터디 모두 `recruitmentStatus`로 모집 중(`RECRUITING`)·모집 마감(`CLOSED`)을 고릅니다. 사용자 공개 목록(`GET /api/v1/jobs`, `GET /api/v1/bootcamps`)도 같은 파라미터를 받습니다. 부트캠프는 `DRAFT`를 보내면 400 `BAD_REQUEST`입니다. 관리자 부트캠프 목록은 응답 필드 이름을 따라 계속 `status`를 씁니다. 공고 검색은 목록의 `keyword`를 그대로 씁니다.
- 북마크 목록 정렬은 `sort`로 고르며 지금은 최근 저장순(`RECENTLY_SAVED`)만 있고 기본값입니다. 등록·재등록하거나 단계를 옮긴 시각이 최근인 순서입니다. 다른 정렬은 필요할 때 값을 추가합니다.
- 채용공고·부트캠프 단계에는 선후 관계가 없어 어느 단계에서든 다른 어느 단계로든 옮길 수 있습니다. 그래서 이동마다 명령 경로를 두지 않고 `PUT .../application-status`가 `{ "applicationStatus": "INTERVIEWING" }`처럼 목표 단계를 받습니다. 4절의 명령별 경로 원칙은 전이 규칙이 행위마다 다를 때를 위한 것이라, 전이 규칙이 없는 이 경우에는 적용하지 않습니다.
  - 결정일: 2026-09-22 / 리뷰 상태: 팀 리뷰 필요. 이전(2026-09-21)에는 스크랩과 지원 준비 중(부트캠프는 신청 전) 사이만 옮길 수 있어 `POST .../prepare`, `POST .../cancel-preparation`을 두었습니다. 화면에서 모든 단계를 서로 옮길 수 있게 정해져 두 경로를 없애고 하나로 바꿨습니다. 영향 범위는 채용공고·부트캠프 북마크 단계 이동 API이며 사이드·스터디는 바뀌지 않습니다.
  - 이미 목표 칸에 있으면 아무것도 바꾸지 않고 200으로 응답합니다. `applicationStatus`가 없거나 정의되지 않은 값이면 400 `BAD_REQUEST`입니다.
  - 활성 북마크가 없으면 404 `JOB_BOOKMARK_NOT_FOUND`·`BOOTCAMP_BOOKMARK_NOT_FOUND`입니다.
- 사이드·스터디의 스크랩 ↔ 지원 준비 중은 계속 `POST .../prepare`, `POST .../cancel-preparation`으로 옮깁니다. 활성 북마크가 없으면 404 `RECRUITMENT_POST_BOOKMARK_NOT_FOUND`, 허용되지 않는 이동은 409 `INVALID_RECRUITMENT_APPLICATION_STATUS_TRANSITION`입니다.
- 사이드·스터디의 스크랩 → 지원 준비 중은 북마크를 해제하고 지원 준비 중 지원 이력을 만듭니다. 되돌리기는 지원 이력을 지우고 북마크가 없으면 다시 북마크합니다. 연락처를 열지 않고 만든 지원 이력은 옮긴 시각을 최초 접근 시각으로 기록합니다.
- 채용공고·부트캠프에서 이동한 북마크는 수정 일시가 갱신되어 해당 단계 목록의 맨 앞에 옵니다.
- 사이드·스터디에서 북마크한 모집글의 연락처를 열면 스크랩 칸과 지원 준비 중 칸에 함께 보입니다. 이때 한쪽을 정리할지는 **확인 필요**입니다.

### 추천 렛츠커리어 챌린지

```text
GET /api/v1/recommended-challenges
```

- 결정일: 2026-09-28 / 리뷰 상태: 팀 리뷰 필요
- 오공고 리소스가 아니라 렛츠커리어가 이 사용자에게 추천한 챌린지 모음이므로, `/challenges`가 아닌 `recommended-challenges`로 이름에 추천임을 드러냅니다. 오공고가 챌린지 목록·상세를 따로 열 계획은 없습니다.
- 응답 계약은 [API 성공 응답의 추천 렛츠커리어 챌린지](api-response.md#추천-렛츠커리어-챌린지)를 따릅니다.

### 채용공고별 렛츠커리어 콘텐츠 추천

```text
GET /api/v1/jobs/{jobId}/recommended-lets-career-contents
```

- 결정일: 2026-10-09 / 리뷰 상태: 팀 리뷰 필요
- 추천은 공고마다 다르므로 채용공고 하위에 둡니다. 오공고가 소유한 리소스가 아니라 렛츠커리어 콘텐츠 가운데 이 공고에 맞춰 고른 모음이라 `recommended-`로 추천임을 드러냅니다.
- 채용공고 조회와 같이 로그인 없이 엽니다(`GET /api/v1/jobs/**`).
- 공고 상세 응답에 싣지 않고 따로 둔 이유는 추천 계산이 실패해도 상세는 떠야 하고, 화면에서 따로 늦게 그려도 되기 때문입니다.
- 응답 계약은 [API 성공 응답의 채용공고별 렛츠커리어 콘텐츠 추천](api-response.md#채용공고별-렛츠커리어-콘텐츠-추천)을 따릅니다.

### 오늘의 공고

```text
GET /api/v1/jobs/today                        사용자 API, 로그인 선택
GET /api/v1/admin/jobs/today                  관리자 콘솔
PUT /api/v1/admin/jobs/today
```

- 결정일: 2026-09-30 / 리뷰 상태: 팀 리뷰 필요
- 운영자가 관리자 콘솔에서 직접 고른 채용공고 모음입니다. 항목이 채용공고이고 목록과 같은 카드로 보여 주므로 인기 공고(`/jobs/popular`)처럼 `/jobs` 아래에 둡니다.
- 날짜별로 두지 않고 목록 하나를 유지합니다. 운영자가 바꿀 때까지 같은 목록이 나오므로 경로와 요청에 날짜가 없습니다.
- 설정은 목록 전체를 한 번에 바꾸므로 PUT이며 `{ "jobs": [{ "jobId": 7, "recommendationTitle": "...", "recommendationDescription": "..." }] }`처럼 공고 식별자와 카드에 보여 줄 추천 문구를 함께 받습니다(2026-10-10 변경). 배열 순서가 노출 순서이고 개수 제한은 없습니다. 빈 배열은 오늘의 공고를 비웁니다. 같은 요청을 반복해도 결과가 같습니다.
- 한 건씩 넣고 빼는 경로(`POST`·`DELETE /jobs/today/{jobId}`)는 두지 않습니다. 순서까지 함께 정해야 해서 전체 교체 하나로 충분합니다.
- 응답 계약은 [API 성공 응답의 오늘의 공고](api-response.md#오늘의-공고)를 따릅니다.

### 관리자 콘솔 노출 일괄 변경

```text
PATCH /api/v1/admin/jobs/visibility
PATCH /api/v1/admin/bootcamps/visibility
PATCH /api/v1/admin/recruitment-posts/visibility
PATCH /api/v1/admin/concerns/visibility
```

- 결정일: 2026-10-01 / 리뷰 상태: 팀 리뷰 필요
- 운영자가 콘솔에서 검색한 뒤 여러 건을 골라 한 번에 노출·비노출로 바꿉니다. 단건 `PATCH /{jobId}`를 프런트가 반복 호출하기에는 건수가 많아 서버가 한 요청으로 받습니다.
- 본문은 `{ "ids": [7, 3], "visibility": "HIDDEN" }`입니다. `visibility`는 단건 수정과 같은 `VISIBLE`·`HIDDEN`이며, 고른 항목의 노출 상태 한 칸만 바꾸므로 PATCH입니다. 경로는 컬렉션의 `visibility` 속성을 가리키며 `/{jobId}`보다 먼저 매칭됩니다.
- 노출만 바꾸고 검수 상태·내용은 바꾸지 않습니다. 이미 요청한 노출인 항목은 건드리지 않고 성공으로 봅니다. 그래서 같은 요청을 반복해도 결과가 같고, 초안에 `HIDDEN`을 보내도 초안으로 남습니다. 같은 식별자가 여러 번 와도 거절하지 않고 한 번만 바꿉니다.
- 한 트랜잭션에서 모두 바꾸며, 하나라도 바꿀 수 없으면 아무것도 바꾸지 않습니다. 일부만 바뀌면 운영자가 어느 항목이 바뀌었는지 다시 찾아야 하기 때문입니다.
  - 없거나 삭제된 항목이 있으면 404 `JOB_NOT_FOUND`·`BOOTCAMP_NOT_FOUND`·`RECRUITMENT_POST_NOT_FOUND`·`CONCERN_NOT_FOUND`이며, 운영자가 골라낼 수 있게 `message` 끝에 그 식별자를 오름차순으로 담습니다: `일자리 공고를 찾을 수 없습니다. (id: 7, 999)`. 오류 응답의 세 필드 계약은 그대로 두었습니다([예외 처리 기준](error-handling.md#3-예외-분류와-응답)).
  - 승인 전 기업회원 콘텐츠를 `VISIBLE`로 바꾸려 하면 409 `REVIEW_NOT_APPROVED`입니다. 어느 항목 때문인지는 담지 않습니다.
- `ids`는 1건 이상 1000건 이하입니다. 콘솔 목록 한 페이지(최대 100건)를 여러 장 골라도 넉넉하고 한 트랜잭션의 잠금이 길어지지 않을 만큼으로 정했습니다. 비었거나 넘치거나 양수가 아닌 값이 있거나 `visibility`가 없으면 400 `BAD_REQUEST`입니다.
- 여러 요청이 같은 항목을 잠글 때 교착되지 않도록 식별자 순으로 잠급니다.
- 성공하면 200과 `data: null`로 응답합니다. 바뀐 항목은 목록을 다시 조회해 확인합니다.
- 사이드·스터디 모집글(결정일: 2026-10-02 / 리뷰 상태: 팀 리뷰 필요)은 공개(`PUBLISHED`)를 `VISIBLE`, 비공개(`HIDDEN`)를 `HIDDEN`으로 봅니다. 임시저장은 작성자만 보는 글이라 콘솔 목록에 없고, `ids`에 있으면 없는 모집글과 같이 404입니다. 운영자가 숨긴 모집글은 작성자의 내 모집글 관리에 비공개로 보이며, 작성자가 게시(`POST .../publish`)로 되돌릴 수 없어 400 `RECRUITMENT_POST_NOT_READY`입니다. 다시 내놓는 것은 운영자만 합니다. 숨긴 모집글을 작성자가 복사해 새로 게시하는 것을 막을지는 **확인 필요**입니다.
- 취준고민 고민글(결정일: 2026-10-08 / 리뷰 상태: 팀 리뷰 필요)은 게시 상태 대신 숨김 여부(`concerns.hidden`)를 두고, 숨기지 않은 글을 `VISIBLE`, 숨긴 글을 `HIDDEN`으로 봅니다. 숨긴 고민글은 사용자 API에서 없는 글과 같습니다([API 성공 응답의 취준고민](api-response.md#취준고민)).
- 검색 조건 전체를 받아 서버가 대상을 고르는 방식(`ids` 대신 필터)은 화면이 고른 항목만 바꾸는 요구와 달라 두지 않았습니다. 필요해지면 그때 정합니다.

### 서비스 개선 의견

```text
POST /api/v1/service-feedbacks                사용자 API, 로그인 선택
GET  /api/v1/admin/service-feedbacks          관리자 콘솔
```

- 결정일: 2026-09-28 / 리뷰 상태: 팀 리뷰 필요
- 사용자가 "이용 중 가장 만족스러운 점"(`satisfaction`)과 "아쉬운 점이나 개선됐으면 하는 점"(`improvement`)을 남깁니다. 제출할 때마다 새 행이 생기므로 201과 `data.id`로 응답합니다.
- 로그인 없이도 남길 수 있어 채용공고 조회처럼 토큰이 선택입니다. 토큰을 보내면 작성자(`user_id`)를 함께 기록하고, 토큰이 없거나 유효하지 않으면 작성자 없이 저장합니다.
- 한 사용자가 여러 번 남길 수 있어 유니크 제약을 두지 않고 409도 쓰지 않습니다.
- 수정·삭제 경로는 두지 않습니다. 운영자는 관리자 콘솔에서 목록을 읽기만 합니다.
- 응답 계약은 [API 성공 응답의 서비스 개선 의견](api-response.md#서비스-개선-의견)을 따릅니다.

### 기능 플래그

```text
GET   /api/v1/feature-flags                    사용자 API, 로그인 불필요
GET   /api/v1/admin/feature-flags              관리자 콘솔 목록
PATCH /api/v1/admin/feature-flags/{key}        관리자 콘솔 켜기·끄기
```

- 결정일: 2026-11-24 (LC-3660) / 리뷰 상태: 팀 리뷰 필요
- 화면이나 기능을 코드 배포 없이 켜고 끄는 스위치입니다. 플래그 하나가 `feature_flags`의 행 하나이고, 코드가 소문자 snake_case 문자열 `flag_key`로 찾습니다. 플래그가 늘어도 칼럼이나 API는 늘지 않습니다.
- 사용자 API의 조회는 `items: [{ key, enabled }]`를 key 순으로 모두 돌려줍니다. 화면을 그리기 전에 비로그인 방문자도 읽으므로 로그인을 요구하지 않고, 설명과 변경자는 내리지 않습니다. 목록에 없는 key는 클라이언트가 그 플래그의 기본 동작으로 처리합니다.
- 사용자 API는 목록을 인스턴스 메모리에 30초 둡니다. 서버가 여러 대라 바꾼 값이 모든 서버에 퍼지는 데 최대 30초 걸립니다. 읽기에 실패하면 캐시를 바꾸지 않고 다음 요청이 다시 읽습니다.
- 관리자 목록은 `items: [{ key, enabled, description, updatedAt, updatedBy }]`를 key 순으로 모두 줍니다. `updatedBy`는 켜짐 여부를 마지막으로 바꾼 관리자의 회원 id이고 바꾼 적이 없으면 `null`입니다.
- 켜고 끄기는 본문 `{ "enabled": true }` 하나만 받는 PATCH입니다. 관리자 id를 `updated_by`에 남기고 200과 `data: null`로 응답하며(3절), 바뀐 값은 목록을 다시 조회해 확인합니다. 같은 요청을 반복해도 결과가 같습니다. 이미 그 값이어도 바꾼 관리자는 요청한 관리자로 남습니다. `enabled`가 없거나 참·거짓이 아니면 400 `BAD_REQUEST`, 없는 key는 404 `FEATURE_FLAG_NOT_FOUND`입니다. 설명과 key는 바꿀 수 없습니다.
- 새 플래그를 등록하는 API는 두지 않습니다. 플래그는 코드가 그 key를 읽어야 효과가 있어서 새 플래그에는 어차피 클라이언트 배포가 따릅니다. 어드민에서 만들면 오타 난 key가 아무 효과 없이 남습니다. 새 플래그는 그 플래그를 쓰는 기능의 PR에 `insert` SQL로 넣습니다.
- 응답 계약은 [API 성공 응답의 기능 플래그](api-response.md#기능-플래그)를 따릅니다.

### 영업 리드

```text
GET    /api/v1/admin/sales-leads                                   목록(리드·고객사, 구분으로 거름)
GET    /api/v1/admin/sales-leads/filter-counts                     필터 칩 숫자(가입·진행 중 딜·회원 후보)
GET    /api/v1/admin/sales-leads/stage-counts                      단계 탭 숫자
GET    /api/v1/admin/sales-leads/{salesLeadId}                     세일즈 상세(타임라인 메모·광고 계약·같은 회사 포함)
POST   /api/v1/admin/sales-leads                                   추가
PUT    /api/v1/admin/sales-leads/{salesLeadId}                     수정(단계·구분 빼고)
DELETE /api/v1/admin/sales-leads/{salesLeadId}                     삭제
POST   /api/v1/admin/sales-leads/deletions                         여러 건 삭제
PATCH  /api/v1/admin/sales-leads/{salesLeadId}/stage               단계 변경(상태변경 메모를 남김)
PATCH  /api/v1/admin/sales-leads/{salesLeadId}/kind                구분 바꾸기(리드 ↔ 고객사, 기록 메모를 남김)
PATCH  /api/v1/admin/sales-leads/{salesLeadId}/custom-fields       사용자 속성 값 합치기(세일즈 보드 목록 표)
POST   /api/v1/admin/sales-leads/{salesLeadId}/timeline-notes      타임라인 메모 추가
PUT    /api/v1/admin/sales-leads/{salesLeadId}/timeline-notes/{noteId}  타임라인 메모 수정
DELETE /api/v1/admin/sales-leads/{salesLeadId}/timeline-notes/{noteId}  타임라인 메모 삭제
PUT    /api/v1/admin/sales-leads/{salesLeadId}/member-link         오공고 회원 연결
DELETE /api/v1/admin/sales-leads/{salesLeadId}/member-link         오공고 회원 연결 끊기
POST   /api/v1/admin/sales-leads/{salesLeadId}/member-candidate-dismissals  오공고 회원 후보 아님
POST   /api/v1/admin/sales-leads/csv-import                        CSV 업로드(multipart `file`, `duplicatePolicy`)
GET    /api/v1/admin/sales-leads/unlinked-company-members          리드에 없는 비즈니스 회원 목록
POST   /api/v1/admin/sales-leads/member-imports                    비즈니스 회원을 리드로 옮기기(여러 명)
```

- 결정일: 2026-11-30 (LC-3686), 리드·고객사 통합 2026-12-07 (LC-3705) / 리뷰 상태: 팀 리뷰 필요
- 운영자가 영업 대상과 거래 고객사의 담당자를 관리하는 관리자 콘솔 기능입니다. 한 행이 담당자 한 명이며 회사는 글자로만 둡니다. 리드와 고객사는 한 테이블(`sales_lead`)이고 구분(`kind`: `LEAD`·`CUSTOMER`)으로 나눕니다. 2026-12-07 전에는 고객사가 따로 테이블과 API 를 가졌고(LC-3685) 리드를 고객사로 보내면 같은 사람을 고객사에 한 번 더 저장했습니다. 단계를 한 벌로 합치고 칸반을 한 판으로 그리면서 둘을 나눌 이유가 없어져 합쳤습니다. 고객사 id 는 마이그레이션에서 바뀌었습니다(보낸 고객사는 그 리드 id, 나머지는 새 id).
- 목록은 조건 `kind`, `stageOptionId`, `categoryOptionId`, `keyword`, `managerUserId`, `memberStatus`, `joined`, `hasActiveDeal`을 받고, 필터 칩과 단계 탭은 같은 조건 위에서 셉니다. 필터 칩은 칩 자체의 조건(`memberStatus`·`joined`·`hasActiveDeal`)을, 단계 탭은 `stageOptionId`를 받지 않습니다. 가입 여부와 진행 중 딜은 저장하지 않는 계산 값이라 이 조건이 있으면 조건에 맞는 행을 메모리에서 먼저 고른 뒤 SQL로 쪽을 나눕니다. 수백 건 기준으로 충분하다고 보았습니다.
- 오공고 기업 회원과는 브릿지 테이블 `sales_lead_member_link`로만 잇습니다(2026-12-01 추가). 자동으로 잇지 않고 운영자가 후보를 확인해 연결합니다. 연결은 행마다 하나이며 `PUT .../member-link`가 `{ "userId": 7 }`로 연결하거나 다른 회원으로 바꿉니다. 행 하나에 연결이 하나뿐인 단일 리소스라 PUT이고, 반복해도 결과가 같습니다. `DELETE`는 연결이 없어도 200입니다. 후보 카드의 "아님"은 그 행의 후보에서 회원을 빼는 명령이라 `POST .../member-candidate-dismissals`가 200과 상세를 돌려줍니다(3절의 상태 전이 명령). 회원이 없거나 기업 회원이 아니면 회원 상세처럼 404 `USER_NOT_FOUND`입니다. 직접 검색은 새 경로 없이 기업 회원 목록 `GET /api/v1/admin/company-members?keyword=`를 씁니다. 리드·고객사 모두 같습니다.
- 후보는 저장하지 않고 조회할 때 탈퇴하지 않은 기업 회원 전체와 견줘 셉니다. 이메일(이메일 칸과 로그인·수신 이메일이 같음), 이름·회사(담당자 이름과 법인 표기를 뺀 회사명이 같음), 같은 회사 이메일 도메인(무료 메일 제외)이면 사람 후보, 사업자등록번호(숫자만)만 같으면 회사 후보입니다. 회사 테이블이 없어 회사 후보는 저장하지 않고, 운영자가 그중 담당자를 골라 사람 연결을 합니다. 기업 회원이 적어(2026-12 기준 25명) 메모리에서 견줍니다.
- 수정은 PUT으로 정보를 통째로 바꿉니다. 수정 폼이 모든 칸을 함께 저장하고 선택지 칸도 비울 수 있어야 해서 3절의 PUT 조건(전체 교체가 실제로 필요할 때)에 해당합니다. 담당 관리자(`managerUserId`)는 관리자 회원이어야 하며 아니면 400 `BAD_REQUEST`(`[managerUserId]`)입니다.
- 단계와 구분은 PUT에서 빼고 명령으로만 바꿉니다. 바뀔 때 오늘 날짜의 메모를 함께 남겨야 해서 필드 교체가 아니라 부수 효과가 있는 명령입니다.
  - 단계 변경 `PATCH .../stage`(`{ "stageOptionId": 3, "content": "..." }`)는 [세일즈 옵션](#세일즈-옵션)의 단계 id 를 받습니다. 없거나 지웠거나 다른 종류의 옵션이면 400 `SALES_OPTION_UNAVAILABLE`입니다. 단계 사이 전이 규칙은 없어 어느 단계로든 바꿀 수 있고, 같은 단계로 보내면 메모 없이 200입니다. 바뀌면 이전·이후 단계의 그때 이름을 글자로 담은 상태변경 메모를 남깁니다. 응답은 200과 상세입니다.
  - 구분 바꾸기 `PATCH .../kind`(`{ "kind": "CUSTOMER" }`)는 같은 행의 구분만 바꿉니다. 메모·회원 연결·단계는 그대로입니다. 리드에서 고객사로, 고객사에서 리드로 둘 다 됩니다. 같은 구분이면 아무것도 하지 않고, 바뀌면 오늘 날짜의 기록 메모(`고객사로 바꿈`·`리드로 되돌림`)를 남깁니다. 응답은 200과 상세입니다. 리드·고객사 양쪽이 규칙이 같아 4절의 명령을 둘로 나누지 않고 단계 변경과 같은 모양으로 두었습니다. 2026-12-05(LC-3704)에 둔 고객사로 보내기(새 고객사를 만들고 메모·연결을 옮김)를 대신합니다.
- 추가는 회사명이 필수이고 구분(`kind`)을 비우면 리드, 단계(`stageOptionId`)를 비우면 고정 첫 단계(`시작 전`)입니다. 수정은 CSV로 만든 회사만 있는 행을 고칠 수 있게 이름을 비울 수 있습니다. 추가는 같은 추가 연락처·이메일의 행이 있어도 막지 않습니다. 추가할 때의 단계는 상태변경 메모를 남기지 않습니다.
- 첫 연락 수단(2026-12-07 LC-3706 전 이름 출처)과 카테고리(같은 날 enum 에서 옮김)는 [세일즈 옵션](#세일즈-옵션) id(`sourceOptionId`, `categoryOptionId`)로 받고 비울 수 있습니다. 고를 수 없는 옵션이면 400 `SALES_OPTION_UNAVAILABLE`입니다. 이메일(`email`)과 전화(`phone`)는 각 칸에 둡니다. 2026-12-07 마이그레이션에서 연락 수단이 이메일·전화인 리드의 `contact`를 각 칸으로 옮겼습니다.
- 그 밖의 연락처는 추가 연락수단 `additionalContacts`(`[{ channelOptionId, value }]`, 20줄까지, 값 1~255자)로 받습니다(2026-12-07, LC-3706). 한 사람이 링크드인·카카오톡처럼 여러 수단을 가져 칸 하나(`contact`)와 연락 수단 하나(`contactChannelOptionId`)로는 담을 수 없어 줄 목록으로 바꿨고, 두 칸은 요청·응답에서 뺐습니다. 종류가 없거나 지웠거나 다른 종류의 옵션이면 400 `SALES_OPTION_UNAVAILABLE`입니다. PUT은 전체 교체지만 이 목록만은 보내지 않거나 `null`이면 그대로 둡니다. 백엔드를 먼저 배포하므로 이 목록을 모르는 예전 화면의 수정이 옮겨 둔 줄을 지우지 않게 하려는 것입니다. 빈 배열은 모두 지웁니다. 예전 필드(`contact`, `contactChannelOptionId`)를 보내도 모르는 필드라 400 없이 무시합니다.
- 사용자 속성 값(결정일: 2026-12-08, LC-3712 / 리뷰 상태: 팀 리뷰 필요). [세일즈 보드](#세일즈-보드) 목록 표에서 운영자가 만든 속성의 값은 행의 JSON 칸 `sales_lead.custom_fields`에 둡니다. 속성을 더하거나 지워도 스키마가 바뀌지 않게 하려는 것입니다. `PATCH .../custom-fields`(`{ "values": { "c_priority": "o_high", "c_budget": null } }`)는 보낸 키만 합치고 `null`은 그 키를 지우며 보내지 않은 키는 그대로 둡니다. 화면이 칸 하나씩 고치므로 전체 교체가 아니라 부분 수정이고, 같은 요청을 반복해도 결과가 같습니다. 응답은 200과 `{ salesLeadId, customFields }`(합친 뒤의 값 전부)입니다.
  - 값은 표 문서의 속성 정의에 맞아야 합니다. `TEXT`는 2000자 이하 글자, `URL`은 2048자 이하 글자, `NUMBER`는 유한한 수, `DATE`는 `YYYY-MM-DD`, `SELECT`는 그 속성 선택지 id 하나, `MULTI_SELECT`는 그 속성 선택지 id의 겹치지 않는 배열(50개 이하), `CHECKBOX`는 참·거짓입니다. 표 문서에 없는 속성이거나 타입이 맞지 않으면 아무것도 바꾸지 않고 400 `BAD_REQUEST`(`[values.c_priority]`)입니다. 없거나 지운 행은 404 `SALES_LEAD_NOT_FOUND`입니다.
  - `null`(지우기)은 표 문서에 없는 키도 받습니다. 속성을 지우거나 타입을 바꿔도 서버는 행에 남은 값을 지우지 않으므로, 남은 값을 화면이 지울 수 있게 하려는 것입니다.
- 타임라인 메모는 아래 [세일즈 타임라인 메모](#세일즈-타임라인-메모)를 따릅니다.
- CSV 업로드는 정해진 양식만 받습니다. 한 행이라도 잘못되면 아무것도 넣지 않고 400 `BAD_REQUEST`의 message에 `[file] 3행 단계: ...`처럼 모든 문제를 담습니다(앞 50건, 나머지는 건수만). 가져오기 내역과 되돌리기가 없어 일부만 들어가는 일을 막기 위해서입니다. 같은 사람(이메일이 같거나, 법인 표기를 뺀 회사명과 이름이 같음)인 행은 multipart 필드 `duplicatePolicy`(`SKIP` 기본, `OVERWRITE`, `CREATE`)대로 건너뛰거나 덮어쓰거나 새로 만들고, 파일 안에서 같은 사람인 뒤 행은 늘 건너뜁니다(2026-12-07, LC-3707). 다시 넣을 때 사람이 고르게 하려고 정책을 요청에 두었고, 기본값은 이전 동작에 가까운 건너뛰기입니다. 여러 건을 만들지만 하나를 가리킬 식별자가 없어 201이 아니라 200과 `{ createdCount, overwrittenCount, skippedCount, skippedRowNumbers }`로 응답합니다. 양식은 [API 성공 응답의 영업 리드](api-response.md#영업-리드)에 있습니다.
- 업로드 파일 크기는 관리자 API의 multipart 기본 한도(1MB)를 따르며 넘으면 400 `BAD_REQUEST`입니다. 2,000행을 넣기에 충분하다고 보았습니다.
- 리드에 없는 비즈니스 회원(결정일: 2026-12-07, LC-3707 / 리뷰 상태: 팀 리뷰 필요). 리드 탭이 지우지 않은 행과 연결되지 않은 탈퇴하지 않은 기업 회원을 보고 골라 리드로 옮깁니다.
  - 목록 `GET .../unlinked-company-members`는 `page`(1부터)·`size`(최대 100)·`keyword`를 받습니다. 리드 화면이 쓰고 응답에 세일즈 값(비슷한 리드)이 섞여 기업 회원 목록(`/api/v1/admin/company-members`)에 조건을 더하지 않고 `sales-leads` 아래에 두었습니다.
  - 여러 건 삭제 `POST .../deletions`(결정일: 2026-12-07, LC-3707)는 `{ "salesLeadIds": [3, 4] }`(1~500개, 양수)를 한 트랜잭션에서 한 건 삭제와 같은 소프트 삭제로 지우고 200과 `{ deletedCount, skippedCount }`를 돌려줍니다. DELETE 는 본문을 받지 않는 것이 관례라 여러 식별자를 받는 명령으로 POST 를 썼습니다. 없거나 이미 지운 식별자는 건너뛰고(한 건 삭제의 "이미 지운 행도 성공"과 같은 뜻), 같은 식별자는 한 번만 셉니다. 교착을 피하려고 식별자 순으로 잠급니다. 지운 행에 연결한 회원은 리드에 없는 회원으로 돌아갑니다.
  - 옮기기 `POST .../member-imports`는 `{ "userIds": [7, 8] }`(1~500개, 양수, 겹치면 한 번)를 한 트랜잭션에서 처리합니다. 회원과 연결되지 않은 행 중 같은 사람(CSV 가져오기와 같은 규칙)이 있으면 그 행에 잇고, 없으면 회원 값으로 리드를 만들어 잇습니다. 6절에서 보류한 일괄 생성 중 이 기능만 정했습니다. 노출 일괄 변경과 달리 없거나 탈퇴한 회원, 이미 연결된 회원, 기업명이 없는 회원은 거절하지 않고 건너뛰고 수를 돌려줍니다. 화면이 고른 회원 중 일부가 그 사이 연결돼도 나머지를 옮기게 하려는 것입니다. 여러 건을 만들지만 하나를 가리킬 식별자가 없어 201이 아니라 200입니다.

### 세일즈 타임라인 메모

```text
POST   /api/v1/admin/sales-leads/{salesLeadId}/timeline-notes            추가
PUT    /api/v1/admin/sales-leads/{salesLeadId}/timeline-notes/{noteId}   수정
DELETE /api/v1/admin/sales-leads/{salesLeadId}/timeline-notes/{noteId}   삭제
```

- 결정일: 2026-12-05 (LC-3704), 대상을 리드·고객사 행 하나로 2026-12-07 (LC-3705) / 리뷰 상태: 팀 리뷰 필요
- 리드·고객사의 세일즈 상세 모달이 쓰는 메모입니다. 테이블 하나(`sales_timeline_note`)에 `target_id`로 리드·고객사 행(`sales_lead.id`)을 가리킵니다. 고객사가 따로 있던 동안의 고객사 메모 경로와 대상 종류 칼럼은 2026-12-07에 없앴습니다. 리드의 컨택 기록(`sales_lead_activity`)과 다음 액션을 대신합니다. 메모가 행에 속하므로 리드 아래 컬렉션으로 둡니다.
- 구분은 기록(`RECORD`)·예정(`SCHEDULED`)·상태변경(`STAGE_CHANGE`)·딜 변경(`DEAL_CHANGE`, 2026-12-09 LC-3721)입니다. 상태변경 메모는 단계 변경 API만 만들고 추가 API로 보내면 400(`[type]`)입니다. 딜 변경 메모는 [세일즈 딜](#세일즈-딜) API만 만들고, 추가·수정·삭제 모두 400(`[type]`)입니다. 기록·예정은 내용이 필수(`[content]`), 예정은 날짜가 필수(`[date]`)이고 기록은 날짜를 비우면 오늘입니다. 채널은 메모 채널 옵션 id 목록(`channelOptionIds`)으로 여러 개를 고를 수 있고, 고를 수 없는 옵션이면 400 `SALES_OPTION_UNAVAILABLE`입니다. 작성자는 로그인한 관리자입니다.
- 수정은 폼이 날짜·채널·내용을 함께 저장해 PUT으로 통째로 바꿉니다. 구분은 바꿀 수 없어 다른 구분을 보내면 400(`[type]`)입니다. 상태변경 메모는 내용을 비울 수 있습니다.
- 메모에 그 리드의 지우지 않은 딜 하나를 `salesDealId`로 붙일 수 있습니다(2026-12-09, LC-3721). 없거나 지웠거나 다른 리드의 딜이면 400 `[salesDealId]`입니다. 붙일 때의 딜 이름을 `salesDealName`에 함께 남겨 딜을 지워도 어떤 딜이었는지 보입니다. 수정은 PUT이지만 `salesDealId`만 예외로, 보내지 않거나 지금 붙은 값과 같으면(지운 딜이어도) 그대로 두고 `null`이면 뗍니다. 딜을 모르는 예전 화면이 딜을 떼지 않고, 지운 딜이 붙은 메모의 다른 칸을 고칠 수 있게 하려는 것입니다.
- 삭제는 소프트 삭제이고 반복해도 200입니다. 상태변경 메모를 지워도 단계는 그대로입니다. 다른 행의 메모나 지운 메모를 고치려 하면 404 `SALES_TIMELINE_NOTE_NOT_FOUND`, 없거나 지운 행이면 404 `SALES_LEAD_NOT_FOUND`입니다.
- 마지막 컨택일은 삭제하지 않은 메모 중 가장 늦은 날짜입니다. 구분을 가리지 않아 앞으로의 예정 날짜일 수도 있습니다(2026-12-05 결정). 다음 예정은 오늘 이후(당일 포함) 가장 이른 예정 메모입니다. 둘 다 저장하지 않고 조회할 때 셉니다.

### 세일즈 보드

```text
GET    /api/v1/admin/sales-board/cards                                  칸반·목록 카드(필터·@ 검색 포함)
PATCH  /api/v1/admin/sales-board/cards/{salesLeadId}/stage              카드 옮기기
GET    /api/v1/admin/sales-board/calendar?from=&to=                     캘린더(예정·상태변경 메모, 광고 기간)
GET    /api/v1/admin/sales-board/table                                  목록 표 문서(사용자 속성 정의·뷰 설정)
PUT    /api/v1/admin/sales-board/table                                  목록 표 문서 통째로 저장
```

- 결정일: 2026-12-05 (LC-3684), 칸을 단계 옵션으로 2026-12-07 (LC-3705) / 리뷰 상태: 팀 리뷰 필요
- 리드와 고객사를 한 보드에 모아 보는 관리자 콘솔 화면입니다. 카드 하나가 리드·고객사 행 하나(담당자 한 명)이고(사용자 결정, 딜 단위 카드는 만들지 않음) 카드는 저장하지 않고 조회할 때 묶습니다. 칸은 지우지 않은 단계 옵션 전부이고 옵션 순서대로이며 고정 첫 단계(`시작 전`)가 맨 앞입니다. 카드는 구분과 상관없이 자기 단계 칸에 놓이고 `kind`로 리드·고객사를 가립니다.
- 세일즈 추가·상세·수정·삭제·타임라인 메모는 새 경로를 두지 않고 [영업 리드](#영업-리드)·[세일즈 타임라인 메모](#세일즈-타임라인-메모) API를 그대로 씁니다. 카드 검색(@ 사람 검색)도 카드 목록의 `keyword`(회사명·이름 부분 일치, 대소문자 무시)입니다.
- 필터는 `stageOptionId`, `kind`, `sourceOptionId`(첫 연락 수단 옵션 id), `categoryOptionId`(카테고리 옵션 id), `managerUserId`, `quarter`(`2026-Q4` 모양, 아니면 400 `[quarter]`), `keyword`입니다. 분기는 그 분기에 등록됐거나 그 분기 날짜의 메모가 있는 카드입니다. 행·메모·계약을 모두 읽어 메모리에서 거르며 쪽을 나누지 않습니다. 수백 건이라 충분하다고 보았습니다.
- 카드 옮기기는 단계 변경과 같이 상태변경 메모를 남기는 명령이라 `PATCH .../stage`(`{ "stageOptionId": 3, "content": "..." }`)이고 [영업 리드](#영업-리드)의 단계 변경과 같습니다. 같은 칸이면 메모 없이 200이고, 응답은 200과 옮긴 뒤의 카드입니다. 칸을 옮겨도 구분은 바뀌지 않습니다. 2026-12-05에는 리드를 첫 칸 밖으로 옮기면 고객사로 보냈는데, 고객사로 바꾸기는 상세의 버튼으로만 하기로 해(2026-12-07 사용자 결정) 없앴습니다. 없거나 지운 행은 404 `SALES_LEAD_NOT_FOUND`, 고를 수 없는 단계는 400 `SALES_OPTION_UNAVAILABLE`입니다.
- 캘린더는 `from`·`to`(당일 포함)가 필수이고 `to`가 `from`보다 앞이거나 62일을 넘으면 400 `[to]`입니다. 월 보기에 앞뒤 주를 붙여도 들어가는 길이입니다. 칸반과 같은 필터를 받습니다.
- 목록 표 문서(결정일: 2026-12-08, LC-3712 / 리뷰 상태: 팀 리뷰 필요). 목록 보기를 노션처럼 고치는 표의 팀 공용 문서 하나이며, 운영자가 만든 속성(컬럼) 정의와 뷰 설정(순서·숨김·정렬·필터·폭)을 둡니다. 운영자마다 다른 뷰나 여러 뷰는 없습니다. 문서가 하나뿐인 단일 리소스라 `PUT`으로 통째로 바꾸고 반복해도 결과가 같으며, 200과 저장한 문서를 돌려줍니다. 동시 편집은 마지막 저장이 이깁니다. 저장은 `sales_board_table`의 식별자 1인 한 행이고 처음 저장할 때 만들며, 행이 없으면 빈 문서입니다.
  - 속성은 50개까지이고 `id`(`c_`로 시작하는 42자 이하의 영문·숫자·`_`·`-`, 문서 안에서 겹치지 않음), `name`(앞뒤 공백을 빼고 1~50자, 지운 값으로 저장), `type`(`SalesBoardTablePropertyType`), `options`를 받습니다. 선택지는 속성마다 100개까지이고 `id`(`o_`로 시작하는 같은 모양)와 `name`(1~30자)이 그 속성 안에서 겹치지 않습니다. 선택지는 선택·다중 선택에서만 쓰지만 타입을 바꿨다 되돌려도 남도록 다른 타입이어도 저장합니다. id는 화면이 정합니다.
  - `view`는 화면만 해석하는 설정이라 서버는 JSON 객체인지와 직렬화한 크기(64KB 이하)만 봅니다. 화면이 뷰 모양을 바꿀 때마다 서버를 배포하지 않게 하려는 것입니다.
  - 규칙을 어기면 400 `BAD_REQUEST`이고 message가 `[properties[0].name]`처럼 칸을 알립니다. 속성을 지우거나 타입을 바꿔도 리드·고객사에 남은 값은 지우지 않습니다. 화면은 정의에 없거나 타입이 맞지 않는 값을 빈 값으로 봅니다.
- 상단 AI 입력줄(문장으로 메모·예정·단계 이동), 결제 방식·세금계산서·결과 리포트 발송 표시는 이번에 넣지 않았습니다(2026-12-05 사용자 결정, 다음 작업). 예정 메모에 완료 표시도 두지 않아, 오늘보다 앞 날짜의 예정은 기한 지남입니다. 응답 계약은 [API 성공 응답의 세일즈 보드](api-response.md#세일즈-보드)에 있습니다.

### 세일즈 딜

```text
GET    /api/v1/admin/sales-deals                              딜 전부(붙은 리드 요약 포함)
POST   /api/v1/admin/sales-deals                              만들기
PATCH  /api/v1/admin/sales-deals/{salesDealId}                고치기(보낸 칸만)
DELETE /api/v1/admin/sales-deals/{salesDealId}                지우기
POST   /api/v1/admin/sales-deals/deletions                    여러 건 지우기
PATCH  /api/v1/admin/sales-deals/{salesDealId}/custom-fields  사용자 속성 값 합치기(딜 표)
GET    /api/v1/admin/sales-deals/options                      딜 단계 선택지
PUT    /api/v1/admin/sales-deals/options                      딜 단계 선택지 통째로 저장
GET    /api/v1/admin/sales-deals/table                        딜 표 문서
PUT    /api/v1/admin/sales-deals/table                        딜 표 문서 통째로 저장
POST   /api/v1/admin/sales-deals/imports                      CSV 가져오기(옛 대시보드 딜)
PUT    /api/v1/admin/sales-deals/{salesDealId}/advertisement-contract   광고 계약 연결
DELETE /api/v1/admin/sales-deals/{salesDealId}/advertisement-contract   광고 계약 연결 해제
```

- 결정일: 2026-12-09 (LC-3721) / 리뷰 상태: 팀 리뷰 필요
- 딜은 리드·고객사 행 하나에 여럿 붙는 거래입니다. 금액·결제 완료·결제일·기간은 딜에 두지 않고 연결한 광고 계약이 가집니다(2026-12-14, LC-3740). 그 전에는 딜의 칸이었습니다. 옛 화면이 이 칸을 보내도 받지 않고 무시합니다. 목록은 수백 건이라 쪽을 나누지 않고 전부 주며 거르기·정렬·매출 집계는 화면이 합니다. 지운 리드·고객사에 붙은 딜은 빠집니다.
- 만들기는 `salesLeadId`·`name`이 필수이고 `stageId`를 빼면 딜 단계 선택지의 맨 앞 단계입니다. 201과 만든 딜을 돌려줍니다. 단계는 선택지의 id여야 하고(`[stageId]`), 담당자는 관리자 회원이어야 합니다(`[managerUserId]`). 사용자 속성은 딜 표 문서로 검사합니다(`[customFields.c_type]`). 칸이 맞고 리드가 없거나 지웠으면 404 `SALES_LEAD_NOT_FOUND`입니다.
- 고치기는 화면이 칸 하나씩 고치므로 `PATCH`이고 보낸 칸만 바꿉니다. `null`을 보낸 칸은 비우고, 리드·이름·단계는 비울 수 없습니다(400). 바꾼 뒤의 리드가 없거나 지웠으면 404 `SALES_LEAD_NOT_FOUND`입니다. 지운 리드에 붙은 딜을 다른 리드로 옮기지 않고 고치는 것도 같습니다. 200과 고친 딜을 돌려줍니다.
- 지우기는 소프트 삭제이고 이미 지운 딜이어도 200입니다. 여러 건 지우기는 [영업 리드](#영업-리드)와 같이 `{ "salesDealIds": [...] }` 500개까지이고 없거나 이미 지운 식별자는 건너뛰어 `skippedCount`로 셉니다.
- 사용자 속성 값 합치기는 [영업 리드](#영업-리드)의 `PATCH .../custom-fields`와 규칙이 같고 키는 딜 표 문서의 속성 id입니다.
- 딜 단계 선택지는 `{ "stages": [{ "id": "DONE", "name": "완료", "excludeFromUnpaid": false }] }` 목록 하나이고, 화면이 단계를 더하고 이름·순서를 고치고 빼는 것을 한 번에 저장하므로 [세일즈 옵션](#세일즈-옵션)처럼 옵션마다 경로를 두지 않고 `PUT`으로 통째로 바꿉니다. 순서가 보이는 순서이고 맨 앞이 새 딜의 기본 단계입니다. id는 화면이 정하는 1~40자 글자, 이름은 앞뒤 공백을 지운 1~30자이고 둘 다 겹치지 않으며 비울 수 없습니다(50개까지, `[stages[0].name]`). 지우지 않은 딜이 쓰는 단계를 빼면 400 `SALES_DEAL_STAGE_IN_USE`이고, 메시지는 고정이라 어느 단계인지는 화면이 딜 목록으로 셉니다. `excludeFromUnpaid`는 미결제 금액에서 뺄 단계(Drop·Fail)입니다. 저장은 `sales_deal_option`의 식별자 1인 한 행이고, 행이 없으면 옛 세일즈 대시보드의 8개로 읽습니다. 리드의 세일즈 단계 옵션과는 따로입니다.
- CSV 가져오기는 옛 세일즈 대시보드의 딜을 옮기는 것입니다. 파일은 화면이 읽어 `{ "rows": [...] }`(행마다 만들기 본문, 2,000행까지)로 보내므로 multipart가 아닌 JSON입니다. 여러 건을 만들지만 하나를 가리킬 식별자가 없어 200과 `{ createdCount, skippedCount, skippedLegacyIds }`를 돌려줍니다. 한 행이라도 틀리면 아무것도 만들지 않습니다. 단계·담당자·리드·사용자 속성 문제는 모두 행 순서대로 `[rows[3].stageId] ...` 한 줄씩 줄바꿈으로 잇고([예외 처리 기준](error-handling.md) 4절), 없거나 지운 리드도 404가 아니라 그 행의 문제입니다. `legacyId`가 지우지 않은 딜에 이미 있거나 앞 행과 겹치는 행은 건너뜁니다. 옛 데이터 이전이라 딜 변경 메모는 남기지 않습니다.
- 딜 표 문서는 [세일즈 보드](#세일즈-보드)의 목록 표 문서와 본문·응답·규칙이 같고 저장만 `sales_deal_table` 행으로 따로 둡니다.
- 광고 계약 연결(2026-12-11, LC-3730)은 딜 하나에 계약 하나를 가리키는 하위 리소스라 `PUT`으로 두고 `{ "advertisementContractId": 12 }`를 받아 200과 연결한 딜을 돌려줍니다. 같은 계약을 다시 보내면 바꾸지 않아 반복해도 결과가 같습니다. 해제는 `DELETE`이고 200 `data: null`이며 연결이 없어도 200입니다. 계약 하나는 지우지 않은 딜 하나에만 붙고, 지운 딜에 붙었던 계약은 다시 붙일 수 있습니다. 그래서 DB 유니크가 아니라 서버가 계약 행을 잠근 뒤 다른 딜의 연결을 다시 읽어 막습니다. 다른 딜에 붙은 계약은 409 `ADVERTISEMENT_CONTRACT_LINKED_TO_OTHER_DEAL`, 이미 다른 계약이 붙은 딜은 409 `SALES_DEAL_ADVERTISEMENT_CONTRACT_ALREADY_LINKED`(해제 뒤 연결), 없는 계약은 404 `ADVERTISEMENT_CONTRACT_NOT_FOUND`입니다. 딜 응답은 연결 계약의 요약 `advertisementContract`(`{ id, companyName, contractName, recruitmentTitle, status, paymentAmount, paid, paidDate, products }`, 없으면 `null`)를 싣습니다. 금액·결제와 `products`(`{ productName, startDate, endDate }`, 계약에 붙인 순서, 계약에서 뺀 상품 제외)는 딜에서 뺀 금액·기간을 대신해 매출과 캘린더·타임라인이 읽습니다(2026-12-14, LC-3740). 딜 목록은 계약과 상품을 한 번에 읽어 딜마다 다시 읽지 않습니다. 딜에서 계약을 새로 만들며 연결하는 것은 [광고 API 명세 A-18](../prd/2026-11-07-advertisement-api-spec.md#a-18-광고-계약-만들기)의 `salesDealId`입니다.
- 만들기·고치기(사용자 속성 포함)·지우기(여러 건 포함)·광고 계약 연결·해제는 그 딜의 리드 타임라인에 오늘 날짜의 딜 변경 메모(`DEAL_CHANGE`)를 남깁니다. 광고 계약은 `광고 계약: 없음 → #12 회사명 · 계약 이름`처럼 적습니다. 내용은 `딜 '<이름>' 만듦`·`지움`이거나 바뀐 칸을 한 줄씩(`단계: 시작 전 → 완료`) 적은 것이고, 바뀐 칸이 없으면 남기지 않습니다. 리드를 옮기면 옛 리드와 새 리드 둘 다에 남깁니다. 규칙은 core의 `SalesDealChangeNote`에 있습니다.

### 세일즈 옵션

```text
GET    /api/v1/admin/sales-options?kind=                 목록(kind 를 빼면 모든 종류)
POST   /api/v1/admin/sales-options                       추가
PATCH  /api/v1/admin/sales-options/{salesOptionId}       이름 수정
PUT    /api/v1/admin/sales-options/order                 한 종류의 순서 전체 바꾸기
DELETE /api/v1/admin/sales-options/{salesOptionId}       삭제
```

- 결정일: 2026-12-07 (LC-3705) / 리뷰 상태: 팀 리뷰 필요
- 세일즈의 단계·첫 연락 수단·메모 채널·추가 연락수단·카테고리를 운영자가 화면에서 고치는 선택지입니다. 다섯 종류(`SalesOptionKind`)가 구조가 같아 리소스 하나로 두고 종류는 `kind`로 가립니다. 화면의 설정 모달과 선택 칸이 모든 종류를 한 번에 읽어야 해서 목록의 `kind`는 선택입니다.
- 추가는 `{ "kind": "STAGE", "name": "계약 진행" }`이고 그 종류의 맨 뒤에 붙으며 201과 옵션 하나를 돌려줍니다. 이름 수정은 `{ "name": "..." }`만 받는 PATCH이고 200과 옵션 하나입니다. 이름은 앞뒤 공백을 지운 1~30자이며, 같은 종류의 지우지 않은 옵션과 같으면 409 `SALES_OPTION_NAME_DUPLICATED`입니다. 지운 옵션의 이름은 다시 쓸 수 있습니다.
- 순서 변경은 `{ "kind": "STAGE", "salesOptionIds": [1, 3, 2] }`로 그 종류의 지우지 않은 옵션 전부를 새 순서대로 받아 순서를 통째로 바꾸므로 PUT이고, 반복해도 결과가 같습니다. 하나라도 빠지거나 남거나 겹치면 400 `SALES_OPTION_ORDER_MISMATCH`입니다. 200과 그 종류의 새 목록을 돌려줍니다.
- 단계의 `시작 전`은 고정 첫 단계(`fixedFirst`)라 늘 맨 앞입니다. 다른 자리로 보내거나 지우려 하면 400 `SALES_OPTION_FIXED_FIRST`이고 이름은 고칠 수 있습니다. 고정 첫 단계는 시작 값 SQL로만 생기고 API로는 만들 수 없습니다.
- 삭제는 소프트 삭제이고 이미 지운 옵션이어도 200입니다. 그 옵션을 고른 리드·고객사 행이나 타임라인 메모, 추가 연락수단 줄이 하나라도 있으면 지우지 않고 409 `SALES_OPTION_IN_USE`입니다. 다른 옵션으로 옮겨 주지 않습니다. 쓰는 수는 오류 메시지가 아니라 목록의 `usageCount`로 봅니다([예외 처리 기준](error-handling.md) 3절은 메시지를 바꿀 수 있는 예외를 없는 리소스로 한정합니다). 없는 id 는 404 `SALES_OPTION_NOT_FOUND`이고, 이름 수정과 순서 변경은 지운 옵션도 404입니다.
- 응답 계약은 [API 성공 응답의 세일즈 옵션](api-response.md#세일즈-옵션)에 있습니다.

### 광고 문의

```text
POST  /api/v1/advertisement-inquiries                          사용자 API, 로그인 선택
GET   /api/v1/admin/advertisement-inquiries                    관리자 콘솔 목록
GET   /api/v1/admin/advertisement-inquiries/today-count        관리자 메뉴 숫자
PATCH /api/v1/admin/advertisement-inquiries/{inquiryId}/status 처리 상태 변경
PATCH /api/v1/admin/advertisement-inquiries/{inquiryId}/memo   메모 저장
```

- 결정일: 2026-10-27 (LC-3514) / 리뷰 상태: 팀 리뷰 필요
- 제출할 때마다 새 행이 생기므로 201과 `data.id`로 응답합니다. 한 기업이 여러 번 남길 수 있어 유니크 제약과 409를 두지 않습니다. 토큰은 서비스 개선 의견처럼 선택입니다.
- 처리 상태(`RECEIVED`·`CONTACTED`·`EXECUTED`·`REJECTED`)는 값 사이의 전이를 막지 않습니다. 영업이 잘못 바꾼 상태를 되돌려야 하기 때문입니다. 전이 규칙이 값마다 다르지 않으므로 4절의 명령별 엔드포인트로 나누지 않고, [관리자 회원 역할 변경](#관리자-회원-조회와-역할-변경)처럼 본문 `{ "status": "CONTACTED" }` 값 하나를 받는 PATCH로 둡니다. 같은 값을 보내면 바꾸지 않고 200입니다.
- 메모는 본문 `{ "memo": "..." }`로 통째로 바꿉니다. 2000자 이하이고 `null`이거나 공백만 있으면 지웁니다. 상태와 메모 변경 이력은 남기지 않습니다.
- 두 PATCH는 콘솔의 부분 수정처럼 바뀐 문의 전체를 `data`로 돌려줍니다. 없는 문의는 404 `ADVERTISEMENT_INQUIRY_NOT_FOUND`입니다. 상태와 메모를 동시에 바꿔도 서로 덮지 않도록 행을 잠가 읽습니다.
- 수정·삭제 경로는 두지 않습니다. 문의 내용은 남긴 그대로 둡니다.
- 응답 계약은 [API 성공 응답의 B2B 광고 문의](api-response.md#b2b-광고-문의)를 따릅니다.

### 콘텐츠 이벤트 수집

```text
POST /api/v1/events    사용자 API, 로그인 선택
```

- 결정일: 2026-11-19 (LC-3646) / 리뷰 상태: 팀 리뷰 필요
- 공고·부트캠프 상세의 조회·CTA 클릭·스크롤, 광고가 아닌 자리의 공고 카드 노출(`CARD_IMPRESSION`)과 광고 노출·클릭을 `{ visitorId, events: [...] }`로 1~20건 묶어 받습니다. 광고 성과 리포트가 셉니다. 저장은 `content_events`이고 경로는 FE와 먼저 맞춘 계약이라 테이블 이름과 다릅니다.
- 성공은 **본문 없는 202**입니다. 3절의 201·`SuccessResponse` 규칙의 예외입니다. 브라우저가 페이지를 떠날 때 `navigator.sendBeacon`으로 보내 응답을 읽지 않고, 저장할 수 없는 건을 버려 몇 행이 생겼는지 돌려줄 값도 없기 때문입니다.
- `Content-Type`은 `application/json`과 `text/plain`(같은 JSON)을 받습니다. `sendBeacon`이 다른 오리진에 preflight 없이 보낼 수 있는 타입이 `text/plain`이라서입니다. 이 요청 타입만 읽는 변환기(`ContentEventTextPlainConfiguration`)로 열어 다른 API는 `text/plain` JSON을 받지 않습니다.
- 걸린 건은 오류 없이 그 건만 버립니다: 종류에 필요한 대상·노출이 없음, 대상이 없거나 게시 중이 아님, 공고 카드 노출에 광고 노출이 붙었거나 대상이 취준고민·모집글임, 노출이 없거나 지워짐, 광고 공고 노출과 대상이 다름(`ContentEventValidator`). 요청 형식이 틀리거나 21건 이상이거나 알 수 없는 이벤트 종류(`type`)가 하나라도 있으면 묶음 전체가 400이고 같은 요청의 정상 이벤트도 저장하지 않습니다. 새 이벤트 종류를 보내는 웹은 이 API가 먼저 배포된 뒤에 나가야 합니다.
- 봇 User-Agent, User-Agent 없음, 방문자 분당 60회·IP 분당 600회 초과(`ContentEventRequestGuard`)는 아무것도 저장하지 않고 똑같이 202입니다. 카운터는 인스턴스 메모리라 여러 대면 대마다 따로 셉니다. IP는 `X-Forwarded-For` 첫 주소이며 운영 앞단이 이 헤더를 어떻게 채우는지는 **확인 필요**입니다.
- 시각은 서버가 받은 시각(KST)입니다. 같은 방문자의 1분 안 재조회도 모두 저장하고, 한 번으로 세는 것은 집계가 합니다.

### 회사명 검색

```text
GET /api/v1/company-names?keyword={검색어}       사용자 API, 로그인 없음
```

- 결정일: 2026-10-28 (LC-3514) / 리뷰 상태: 팀 리뷰 필요
- 광고 문의 폼의 회사명 칸이 오공고에 이미 있는 이름을 고르게 권하는 검색입니다. 회사 테이블이 없어 채용공고·부트캠프의 회사명과 기업 회원의 기관명을 합친 이름 모음을 컬렉션으로 보고 `company-names`로 둡니다. 필터는 2절대로 Query Parameter `keyword`입니다.
- 비회원이 쓰는 폼이라 토큰을 받지 않고 `@SecurityRequirement`도 붙이지 않습니다.
- 응답 계약은 [API 성공 응답의 회사명 검색](api-response.md#회사명-검색)을 따릅니다.

### 관리자 채용공고 검수 완료

```text
PUT    /api/v1/admin/jobs/{jobId}/inspection
DELETE /api/v1/admin/jobs/{jobId}/inspection
```

- 결정일: 2026-11-04 (LC-3567) / 리뷰 상태: 팀 리뷰 필요
- 어드민 `오늘 올라온 공고` 화면에서 운영자가 게시된 공고를 직접 훑어봤다고 남기는 값입니다. 기업회원 공고의 검수 상태(`reviewStatus`)와 다른 개념이라 경로와 칸 이름을 `inspection`으로 가릅니다([용어 사전](../../ogonggo-core/docs/domain/glossary.md#2-상태)).
- 공고마다 하나인 표시를 켜고 끄는 단일 리소스로 보고 PUT·DELETE로 둡니다. 4절의 명령 경로(`POST .../inspect`)로 두지 않은 이유는 버튼을 빠르게 두 번 눌러도, 마지막 동작 되돌리기를 반복해도 409 없이 같은 결과가 되어야 해서입니다(취준고민 좋아요 `likes/me`와 같은 이유).
- 표시는 본문 없이 보내며, 이미 검수 완료한 공고는 처음 확인한 시각(`inspectedAt`)과 관리자(`jobs.inspected_by_user_id`, 로그인한 관리자)를 지킵니다. 해제는 표시가 없어도 200입니다. 둘 다 200과 `data: null`로 응답하며 바뀐 값은 목록·상세의 `inspectedAt`으로 확인합니다.
- 등록 경로와 노출을 가리지 않고 받으며 노출·검수 상태는 바꾸지 않습니다. 숨긴 공고도 "봤고 내렸다"를 남길 수 있게 하려는 것입니다. 없거나 지워진 공고는 404 `JOB_NOT_FOUND`입니다.
- 운영자의 내용 수정(`PATCH /api/v1/admin/jobs/{jobId}`)은 검수 완료를 풀지 않습니다. "누가 언제 봤다"는 기록이기 때문입니다. AI 서버 교체가 본문이나 원문을 바꾸면 운영자가 본 내용이 아니므로 검수 완료를 지웁니다([AI 서버 채용공고](#ai-서버-채용공고)). 그 공고는 `inspected=false`로 다시 보입니다(2026-11-05, LC-3567).
- 검수 완료·해제는 공고 수정 일시(`jobs.updated_at`)를 바꾸지 않습니다. 수정 일시가 바뀌면 공고 분석 후보로 다시 읽혀 쓸데없이 본문 해시를 다시 세기 때문입니다.

### AI 서버 채용공고

```text
POST   /api/v1/internal/jobs
GET    /api/v1/internal/jobs?sourceUrl={원문 URL}
PUT    /api/v1/internal/jobs/{jobId}
PUT    /api/v1/internal/jobs/{jobId}/source-html
POST   /api/v1/internal/jobs/{jobId}/hide
POST   /api/v1/internal/jobs/{jobId}/close
DELETE /api/v1/internal/jobs/{jobId}
```

AI 서버가 내부 API 키로 호출합니다. 소유자가 없는 수집 공고만 다루며, 기업회원 공고는 없는 공고와 같이 404로 응답합니다.

- 등록은 201과 `data.jobId`를 반환합니다. 같은 원문 URL의 미삭제 공고가 있으면 409 `JOB_ALREADY_EXISTS`입니다.
- AI 서버는 등록 응답의 식별자를 저장해 교체·삭제에 씁니다. 식별자를 잃었으면 `GET ?sourceUrl=`로 되찾습니다. 원문 URL을 경로 변수로 쓰지 않는 이유는 URL 안의 `/`·`#`이 경로와 섞이기 때문입니다.
- 교체는 다시 수집·분류한 값으로 공고 전체를 바꾸므로 PUT이며 200과 `data: null`로 응답합니다. 같은 값을 반복해 보내도 결과가 같습니다. 태그는 등록할 때만 받고 교체하지 않습니다.
- 원문 변경(`PUT .../source-html`)은 수집 공고의 원문 HTML만 바꾸며 200과 `data: null`로 응답합니다. 원문을 저장하기 전에 보낸 공고를 채울 때 씁니다. 안전한 태그만 남겨 저장하고, 남는 글도 이미지도 없으면 저장된 원문을 그대로 둡니다.
- 운영자가 관리자 콘솔(`PATCH /api/v1/admin/jobs/{jobId}`)에서 제목·본문·공고 정보·원문을 하나라도 고친 공고는 `jobs.content_edited_at`·`content_edited_by_user_id`가 남고, 그 뒤 교체와 원문 변경은 공고 내용과 원문을 그대로 두고 200으로 응답합니다(결정일: 2026-11-05, LC-3567 / 리뷰 상태: 팀 리뷰 필요). 운영자 수정은 크롤링·AI 값을 바로잡는 마지막 방어선이고, 교체가 보내는 칸은 모두 운영자가 고칠 수 있는 칸이라 고친 칸만 골라 낼 수 없습니다. 409로 돌려주지 않는 이유는 AI 서버가 할 일이 없기 때문입니다. 마감·숨김·삭제는 이 보호와 무관하게 동작합니다.
- 이 보호는 자동으로 풀리지 않습니다. 서버는 원문 페이지가 바뀌었는지 알 수 없고, 고친 내용을 조용히 덮는 것보다 다시 수집이 반영되지 않는 쪽이 덜 위험하기 때문입니다. **확인 필요:** 운영자가 보호를 풀고 AI 값으로 되돌리는 경로는 아직 없습니다.
- 운영자가 검수 완료한 공고의 본문(제목과 본문 여덟 칸)이나 원문이 교체·원문 변경으로 바뀌면 검수 완료를 지웁니다. 운영자가 본 내용이 아니기 때문입니다. 값이 그대로면 검수 완료를 지킵니다.
- 삭제는 소프트 삭제이며 반복해도 200입니다. 직무별로 나뉘어 새 공고로 등록된 원래 공고를 지울 때 씁니다.
- 숨김은 게시 상태를 숨김으로 바꿔 사용자 화면에서 내립니다. AI 분석을 끝내 하지 못한 공고에 쓰며, 분석은 고용24 공고도 하므로 크롤링·고용24 공고를 다룹니다. 반복해도 200입니다.
- 마감은 모집 상태를 모집 마감으로 바꿉니다. 마감일이 없는 상시 채용 공고가 원래 사이트 목록에서 사라졌을 때 AI 서버가 부릅니다(결정일: 2026-10-28 / 리뷰 상태: 팀 리뷰 필요). 게시 상태는 그대로라 사용자 화면에 모집 마감으로 보입니다. 크롤링 공고만 다루고, 반복해도 처음 마감 일시를 지키며 200입니다. 다시 모집 중으로 되돌리는 API는 두지 않습니다.
- AI 서버 공고는 검수를 거치지 않고 등록하면 곧바로 게시합니다. 교체는 게시 상태를 바꾸지 않습니다. [API 성공 응답의 검수와 노출](api-response.md#검수와-노출) 참고.

### AI 서버 상시 채용 원문 확인

```text
GET  /api/v1/internal/jobs/source-check-targets?afterId={식별자}&size={개수}
POST /api/v1/internal/jobs/{jobId}/source-check-close
```

- 결정일: 2026-11-15 (LC-3621) / 리뷰 상태: 팀 리뷰 필요
- 상시 채용 공고는 마감일이 없어 원문이 내려가도 모집 중으로 남습니다. AI 서버가 매일 원문 URL을 열어 페이지가 없어졌거나 마감으로 바뀐 공고를 마감합니다. 목록 대조 마감(`POST .../{jobId}/close`)은 목록이 한 화면에 다 보이는 사이트의 크롤링 공고만 잡으므로 그 빈 곳을 채웁니다.
- AI 서버 채용공고 API와 달리 **등록 경로를 가리지 않습니다.** 고용24·기업회원 공고도 원문이 내려가면 마감해야 하기 때문입니다. 그래서 크롤링 공고만 받는 기존 마감과 경로를 나눴습니다.
- 대상 조회는 게시 중인 모집 중 상시 채용 공고 가운데 원문 URL이 있는 것을 `afterId`(기본 0) 다음부터 식별자 순으로 `size`건(기본 100, 1 이상 500 이하) 줍니다. 항목은 `jobId`, `source`, `sourceUrl`, `companyName`, `title`입니다. AI 서버는 받은 마지막 `jobId`로 다음 쪽을 읽고 빈 목록이면 끝냅니다.
- 마감은 모집 상태를 모집 마감으로 바꾸고 게시 상태는 그대로 둡니다. 반복해도 처음 마감 일시를 지키며 200과 `data: null`입니다. 없거나 지워진 공고는 404 `JOB_NOT_FOUND`입니다. 한 번 확인으로 바로 마감하며, 페이지를 열지 못했거나 판단이 서지 않으면 AI 서버가 부르지 않습니다. 다시 모집 중으로 되돌리는 API는 두지 않습니다.

### AI 서버 공고 분석

```text
GET /api/v1/internal/jobs/analysis-targets?size={개수}
PUT /api/v1/internal/jobs/{jobId}/analysis
```

- 결정일: 2026-10-08 / 리뷰 상태: 팀 리뷰 필요
- 채용공고 상세의 공고 분석([API 성공 응답의 채용공고 공고 분석](api-response.md#채용공고-공고-분석))을 AI 서버가 만듭니다. 서버에는 AI 클라이언트를 두지 않습니다. AI 서버에 분석 방법 편집·시험 화면과 비용 기록이 이미 있어서입니다.
- AI 서버 채용공고 API와 달리 **등록 경로를 가리지 않습니다.** 고용24·기업회원 공고도 같은 분석을 보여 줘야 하기 때문입니다. 인증은 같은 내부 API 키입니다.
- 대상 조회는 게시 중인 모집 중 공고 가운데 분석이 없거나 분석한 뒤 본문 해시가 바뀐 공고를 최근 것부터 `size`건(기본 50, 1 이상 500 이하) 줍니다. 운영자가 지금 본문에 대해 고친 분석([관리자 채용공고 공고 분석 수정](#관리자-채용공고-공고-분석-수정))은 해시가 지금 본문과 같으므로 대상에 나오지 않습니다. 항목은 AI 서버 등록 요청과 같은 칸 이름의 본문과 `jobId`, `source`, `contentHash`입니다.
  - 매번 모든 공고의 해시를 세지 않도록, 분석하거나 본문을 확인했을 때의 공고 수정 일시를 `job_analyses.job_updated_at`에 남기고 공고 수정 일시가 그와 다른 공고만 다시 비교합니다. 본문 아닌 칸만 바뀐 공고(AI 서버가 같은 내용으로 교체한 공고 등)는 확인한 것으로 남기고 대상에서 뺍니다. 그래서 이 GET은 확인 일시를 쓰는 부작용이 있습니다. 같은 요청을 반복해도 돌려주는 대상은 같습니다.
- 저장은 공고마다 하나인 분석을 통째로 바꾸므로 PUT이며 200과 `data: null`로 응답합니다. 같은 값을 다시 보내도 결과가 같습니다.
  - 요청의 `contentHash`가 지금 본문 해시와 다르면 409 `JOB_ANALYSIS_OUTDATED`입니다. 대상을 받은 뒤 본문이 바뀐 경우이며, 그 공고는 다음 대상 조회에 다시 나옵니다.
  - 운영자가 지금 본문에 대해 고친 분석이 있으면 409 `JOB_ANALYSIS_EDITED_BY_ADMIN`입니다(2026-11-04, LC-3567). 대상을 받은 뒤 운영자가 분석을 고친 경우이며, 그 공고는 본문이 바뀌기 전까지 대상에 다시 나오지 않습니다.
  - 없거나 지워진 공고는 404 `JOB_NOT_FOUND`입니다. 게시 상태는 보지 않습니다.
- AI 서버는 매일 고용24 수집(04:00)과 AI 서버 매일 수집 뒤에 이 두 API로 분석합니다. 실행 시각은 AI 서버 설정이 정합니다.

### 관리자 채용공고 공고 분석 수정

```text
PUT /api/v1/admin/jobs/{jobId}/analysis
```

- 결정일: 2026-11-04 (LC-3567) / 리뷰 상태: 팀 리뷰 필요
- 운영자가 어드민 `오늘 올라온 공고` 화면에서 AI 분석의 잘못을 바로잡습니다. AI 분석을 사람이 확인하는 마지막 방어선이라, 고친 분석을 AI 서버가 덮어쓰지 못하게 합니다.
- 공고마다 하나인 분석을 통째로 바꾸므로 PUT입니다. 본문은 상세 응답의 `analysis`, AI 서버 저장의 `analysis`와 같은 `Analysis` 모양이며 같은 개수 제한과 검증을 따릅니다. 같은 요청을 반복해도 결과가 같고, 콘솔의 부분 수정처럼 바뀐 공고 전체를 `data`로 돌려줍니다.
- 지금 본문 해시로 저장하므로 사용자 상세에 바로 보입니다. 분석이 없던 공고에도 저장합니다. `job_analyses`에 고친 관리자(`edited_by_user_id`)와 일시(`edited_at`)를 남기고, 분석 방법 판 번호는 비우며 모델 칸에는 `admin`을 둡니다.
- 본문 해시가 그대로인 동안 AI 서버는 이 분석을 바꾸지 못합니다. 대상 조회에 나오지 않고, 저장은 409 `JOB_ANALYSIS_EDITED_BY_ADMIN`입니다. 운영자가 부분 수정(`PATCH`)으로 본문(제목과 본문 여덟 칸)을 고치면 고친 분석을 새 본문 해시로 옮겨 그대로 보이게 하고 AI 서버가 계속 덮지 못하게 합니다(2026-11-05, LC-3567). 운영자 자신의 본문 수정이 자기 분석을 버리게 하지 않기 위해서이며, 분석과 본문을 맞추는 일은 운영자 몫입니다. AI 서버 교체가 본문을 바꾸면(운영자가 내용을 고치지 않은 공고만 바뀝니다) 분석이 낡은 것이 되어 평소처럼 AI 서버가 다시 분석하고, 그 저장이 고친 표시를 지웁니다. 낡은 분석을 계속 보여 주면 본문과 어긋나기 때문입니다. AI 서버가 만든 분석은 운영자가 본문을 고쳐도 옮기지 않고 다시 분석을 기다립니다. 전이는 [라이프사이클의 공고 분석](../../ogonggo-core/docs/domain/lifecycles.md#공고-분석)에 있습니다.
- 없거나 지워진 공고는 404 `JOB_NOT_FOUND`입니다. 게시 상태는 보지 않습니다.
- 목록 요소(`required`·`preferred`의 글, 역량의 `experiences`)의 빈 글·1000자 제한은 Kotlin 1.9가 형식 인자 주석을 바이트코드에 남기지 않아 Bean Validation이 보지 못합니다. 그래서 도메인 [`JobAnalysisContent`](../../ogonggo-core/src/main/kotlin/com/ogonggo/core/job/domain/JobAnalysisContent.kt)가 막고, 요청 변환(`AiJobAnalysisRequest.Analysis.toContent`)이 그 거절을 400 `[analysis]`로 알립니다. AI 서버 저장도 같습니다.

### 렛츠커리어 콘텐츠 추천 점수

```text
GET /api/v1/admin/lets-career-content-recommend-weights
PUT /api/v1/admin/lets-career-content-recommend-weights
```

- 결정일: 2026-10-10 / 리뷰 상태: 팀 리뷰 필요
- 공고별 콘텐츠 추천([API 성공 응답](api-response.md#채용공고별-렛츠커리어-콘텐츠-추천))의 점수 설정은 하나뿐이라 단수 리소스로 두고 통째로 바꾸는 PUT을 씁니다. 바뀐 값을 `data`로 돌려줍니다.
- 칸은 `roleScore`, `fieldScore`, `topicScore`, `maxTopicMatches`, `programBonus`, `materialBonus`, `blogBonus`, `maxPerGroup`이고 모두 필수입니다. 점수는 0~100, `maxTopicMatches`는 0~10, `maxPerGroup`은 1~10이며 벗어나면 400 `BAD_REQUEST`입니다.
- 바꾼 값은 다음 추천 요청부터 씁니다. 사용자 API가 요청마다 한 행을 읽습니다.

### 기업회원 공고 우선 노출

```text
GET /api/v1/admin/company-content-priority
PUT /api/v1/admin/company-content-priority
```

- 결정일: 2026-11-04 / 리뷰 상태: 팀 리뷰 필요
- 공개 목록의 기업회원 공고 우선 노출([API 성공 응답](api-response.md#기업회원-공고-우선-노출)) 설정은 하나뿐이라 단수 리소스로 두고 통째로 바꾸는 PUT을 씁니다. 바뀐 값을 `data`로 돌려줍니다.
- 칸은 `enabled` 하나이고 필수입니다. 빠졌거나 `null`이거나 참·거짓이 아니면 400 `BAD_REQUEST`입니다.
- 채용공고와 부트캠프를 한 값으로 켜고 끕니다. 따로 끌 이유가 생기면 칸을 더합니다.
- 이 설정은 전체 스위치입니다. 공고·과정마다 끄는 값(`priorityExposed`)은 새 리소스로 두지 않고 관리자 부분 수정(`PATCH /api/v1/admin/jobs/{jobId}`, `PATCH /api/v1/admin/bootcamps/{bootcampId}`)의 선택 칸으로 받습니다. 노출(`visibility`)처럼 공고의 운영 값이라 같은 요청에서 함께 고칠 수 있게 하기 위해서입니다. `null`이거나 보내지 않으면 그대로 두고, 운영자 내용 수정(`contentEditedAt`)으로 남지 않습니다(2026-11-05, LC-3573).
- 바꾼 값은 다음 공개 목록 요청부터 씁니다. 사용자 API가 요청마다 한 행을 읽습니다.

### AI 서버 렛츠커리어 콘텐츠 태그

```text
GET /api/v1/internal/lets-career-contents
GET /api/v1/internal/lets-career-contents/tag-targets?size={개수}
PUT /api/v1/internal/lets-career-contents/{contentId}/tags
```

- 결정일: 2026-10-09 / 리뷰 상태: 팀 리뷰 필요
- 공고별 콘텐츠 추천([API 성공 응답](api-response.md#채용공고별-렛츠커리어-콘텐츠-추천))에 쓰는 태그를 AI 서버가 붙입니다. 공고 분석과 같은 이유로 서버에는 AI 클라이언트를 두지 않습니다. 인증은 같은 내부 API 키입니다.
- 목록 조회는 렛츠커리어 목록에 있는 콘텐츠 전부와 지금 붙은 태그(`tagged`, `jobFields`, `topics`, `taggedAt`)를 페이지 없이 줍니다. AI 서버 화면에서 어떤 콘텐츠에 어떤 태그가 붙었는지 보는 데 씁니다(2026-10-13).
- 대상 조회는 렛츠커리어 목록에 있는 콘텐츠 가운데 태그가 없거나 태그한 뒤로 종류·분류·제목·설명·단서의 해시(`contentHash`)가 바뀐 것을 오래된 것부터 `size`건(기본 50, 1 이상 200 이하) 줍니다. 모집 기간만 바뀐 콘텐츠는 다시 태그하지 않습니다.
- 태그는 직군(`jobFields`)·직무(`jobRoles`)·준비 단계(`topics`)이며, 직군은 다섯 직군(IT·개발, 마케팅·광고, 영업, HR·총무, 기획·전략)만 저장하고 나머지는 버립니다([API 성공 응답](api-response.md#채용공고별-렛츠커리어-콘텐츠-추천)). 태그는 콘텐츠마다 하나뿐이라 통째로 바꾸는 PUT입니다. 200과 `data: null`로 응답합니다. 직군·직무를 모두 비우면 어느 직무에나 맞는 콘텐츠로 봅니다.
  - 요청의 `contentHash`가 지금 해시와 다르면 409 `LETS_CAREER_CONTENT_TAGS_OUTDATED`입니다. 그 콘텐츠는 다음 대상 조회에 다시 나옵니다.
  - 없거나 렛츠커리어 목록에서 빠진 콘텐츠는 404 `LETS_CAREER_CONTENT_NOT_FOUND`입니다.

### AI 서버 부트캠프

```text
POST   /api/v1/internal/bootcamps
GET    /api/v1/internal/bootcamps?sourceUrl={원문 URL}
PUT    /api/v1/internal/bootcamps/{bootcampId}
DELETE /api/v1/internal/bootcamps/{bootcampId}
```

AI 서버 채용공고와 같은 계약입니다. 소유자가 없고 원문 URL이 있는 수집 부트캠프만 다루며, 기업회원 부트캠프와 원문 URL이 없는 부트캠프는 없는 부트캠프와 같이 404 `BOOTCAMP_NOT_FOUND`로 응답합니다.

- 등록은 201과 `data.bootcampId`를 반환합니다. 같은 원문 URL의 미삭제 부트캠프가 있으면 409 `BOOTCAMP_ALREADY_EXISTS`입니다.
- 요청 본문의 선택 칸 `status`는 모집 상태이며 `RECRUITING` 또는 `CLOSED`만 받습니다. `DRAFT` 등 다른 값은 400 `BAD_REQUEST`입니다. 새싹처럼 운영 중이거나 과정이 끝난 과정도 모집 마감으로 보내 게시해 둡니다.
- 등록하면 게시(`PUBLISHED`) 상태로 곧바로 노출하며 검수는 거치지 않습니다. `status`가 없으면 모집 중(`RECRUITING`)이고, `CLOSED`면 모집 중으로 저장한 뒤 등록 시각으로 마감합니다(`closedAt` = 등록 시각).
- 교체는 PUT이며 200과 `data: null`로 응답합니다. 커리큘럼은 기존 것을 소프트 삭제하고 보낸 목록으로 바꾸며, 배열 순서가 노출 순서입니다. 게시 상태와 AI 서버가 보내지 않는 공개 기간·파트너사는 그대로 둡니다.
- 요청 본문의 선택 칸 `logoUrl`은 운영 회사 로고이며 대표 이미지(`representativeImageUrl`)와 따로 저장합니다. 빈 문자열은 400이고, 값이 없으면 보내지 않습니다. 교체에 보내지 않으면 로고를 지웁니다.
- 교체에 `status`를 보내면 모집 상태를 그 값으로 맞춥니다. `RECRUITING`→`CLOSED`는 교체 시각으로 마감하고, `CLOSED`→`RECRUITING`은 마감 일시를 지우고 다시 모집 중으로 둡니다. 같으면 그대로이며, `status`가 없으면 모집 상태를 바꾸지 않습니다.
- 삭제는 소프트 삭제이며 반복해도 200입니다.
- 부트캠프 모집 상태는 저장된 값이라 모집 종료 일시가 지나도 저절로 `CLOSED`가 되지 않습니다. 모집 종료 일시가 지난 모집 중 부트캠프는 사용자 API의 자동 마감 작업(`bootcampAutoClose`, [스케줄 작업](scheduling.md))이 마감합니다. 그 전까지는 `RECRUITING`일 수 있습니다.

### 공지사항

```text
GET    /api/v1/announcements                          사용자 API, 로그인 없이 조회
GET    /api/v1/announcements/categories               카테고리별 공지 수와 최근 공지
GET    /api/v1/announcements/{announcementId}

GET    /api/v1/admin/announcements                    관리자 콘솔
POST   /api/v1/admin/announcements
GET    /api/v1/admin/announcements/{announcementId}
PATCH  /api/v1/admin/announcements/{announcementId}
DELETE /api/v1/admin/announcements/{announcementId}
```

- 결정일: 2026-09-22 / 리뷰 상태: 팀 리뷰 필요
- 2026-10-06에 경로와 코드·테이블 이름을 `notices`에서 `announcements`로 바꿨습니다(리뷰 상태: 팀 리뷰 필요). 앞으로 생길 알림(notification)과 이름이 헷갈리지 않게 하려는 것입니다. 에러 코드도 `ANNOUNCEMENT_NOT_FOUND`로 바뀌었습니다.
- 공지는 관리자만 작성하므로 쓰기 경로는 관리자 API에만 둡니다. 사용자 API에는 GET만 열고 나머지 메서드는 거부합니다.
- 노출·상단 고정도 콘솔의 다른 콘텐츠처럼 `PATCH`로 내용과 함께 부분 수정합니다. 1절의 관리자 콘솔 예외와 같은 이유입니다.
- 응답 계약은 [API 성공 응답의 공지사항](api-response.md#공지사항)을 따릅니다.

### 취준고민

```text
GET    /api/v1/concerns                                                        로그인 없이 조회
GET    /api/v1/concerns/popular                                                로그인 없이 조회
POST   /api/v1/concerns
GET    /api/v1/concerns/{concernId}                                            로그인 선택
PUT    /api/v1/concerns/{concernId}
DELETE /api/v1/concerns/{concernId}
GET    /api/v1/concerns/{concernId}/comments                                   로그인 선택
POST   /api/v1/concerns/{concernId}/comments
GET    /api/v1/concerns/{concernId}/comments/{commentId}/replies               로그인 선택
DELETE /api/v1/concerns/{concernId}/comments/{commentId}
PUT    /api/v1/concerns/{concernId}/comments/{commentId}/likes/me
DELETE /api/v1/concerns/{concernId}/comments/{commentId}/likes/me
GET    /api/v1/admin/concerns                                                  관리자 콘솔
GET    /api/v1/admin/concerns/{concernId}
PATCH  /api/v1/admin/concerns/visibility
```

- 결정일: 2026-10-08 / 리뷰 상태: 팀 리뷰 필요
- 수정은 카테고리·제목·본문 세 값을 모두 받아 바꾸므로 PUT이며 200과 `data: null`로 응답합니다.
- 지금 가장 핫한 고민은 기간·개수가 정해진 고민글 모음이라 인기 공고(`/jobs/popular`)처럼 `/concerns/popular`에 둡니다. 목록 API의 정렬로 대신하지 않는 이유는 최근 일주일이라는 기간 조건이 목록에는 없기 때문입니다.
- 답변과 답글은 같은 `comments` 컬렉션에 두고, 답글은 요청 본문의 `parentId`로 구분합니다. 모집글 댓글과 같은 구조입니다.
- 좋아요는 로그인한 사용자 자신의 표시 하나를 가리키는 단일 리소스(`likes/me`)로 보고, 북마크와 달리 PUT·DELETE로 둡니다. 버튼을 빠르게 두 번 눌러도 409 없이 같은 결과가 되게 하려는 것입니다.
- 답변·답글 삭제는 모집글 댓글과 같이 이미 지운 댓글이면 404입니다.
- 관리자 콘솔은 목록·상세 조회와 노출 일괄 변경([관리자 콘솔 노출 일괄 변경](#관리자-콘솔-노출-일괄-변경))만 둡니다. 운영자가 고민글을 고치거나 지우는 API와 답변 관리 API는 두지 않았습니다(2026-10-08).
- 응답 계약은 [API 성공 응답의 취준고민](api-response.md#취준고민)을 따릅니다.

### 관리자 회원 조회와 역할 변경

```text
GET   /api/v1/admin/general-members                  일반 회원
GET   /api/v1/admin/general-members/{userId}         일반 회원 상세
GET   /api/v1/admin/company-members                  비즈니스(기업) 회원
GET   /api/v1/admin/company-members/{userId}         비즈니스(기업) 회원 상세
PATCH /api/v1/admin/general-members/{userId}/role    일반 회원 역할 변경
```

- 결정일: 2026-09-28 / 리뷰 상태: 팀 리뷰 필요
- 콘솔 화면이 두 회원을 다른 메뉴·필터로 다루고 응답 항목도 달라 `/users?role=` 하나로 합치지 않고 역할별 컬렉션으로 나눕니다. 이름은 `UserRole`의 `USER`(일반 회원)·`COMPANY`(기업 회원)를 따릅니다.
- 상세 조회(2026-10-29, LC-3530, 팀 리뷰 필요)는 콘솔의 회원 상세 화면이 회원의 활동을 보여 주려고 둡니다. 목록과 같은 역할별 컬렉션 아래 단건 리소스로 두며, 없는 회원이나 다른 쪽 컬렉션의 회원(일반 회원 상세에 기업 회원)은 404 `USER_NOT_FOUND`입니다. 이전에는 목록 항목이 회원 정보 전체를 담아 상세 조회를 두지 않았습니다. 정지 같은 다른 쓰기는 두지 않습니다.
- 역할 변경(2026-10-15)은 본문 `{ "role": "USER" | "MENTOR" | "ADMIN" }`으로 올리기와 내리기를 모두 합니다. 회원의 역할 칸 하나만 바꾸므로 PATCH이고 200과 `data: null`로 응답합니다. 같은 역할을 보내면 바꾸지 않고 200입니다. 변경 이력은 남기지 않습니다.
  - 역할마다 전이 규칙이 다르지 않아 4절의 명령별 엔드포인트로 나누지 않고 역할 값 하나를 받습니다.
  - 렛츠커리어로 가입한 일반 회원만 바꿉니다. `role`이 `COMPANY`이거나 없으면 400 `BAD_REQUEST`, 기업 회원이면 400 `COMPANY_MEMBER_ROLE_UNCHANGEABLE`, 탈퇴한 회원이면 409 `WITHDRAWN_USER_ROLE_UNCHANGEABLE`, 없는 회원이면 404 `USER_NOT_FOUND`입니다. 정지한 회원은 바꿀 수 있습니다.
  - 관리자는 자기 역할을 바꿀 수 없습니다(400 `OWN_ROLE_UNCHANGEABLE`). 실수로 자기를 내리면 바로 콘솔에서 막히고, 관리자가 한 명뿐이면 DB를 직접 고쳐야 하기 때문입니다.
- 응답 계약은 [API 성공 응답의 관리자 회원 조회](api-response.md#관리자-회원-조회)를 따릅니다.

### 비즈니스 회원 공고 대리 등록

```text
POST /api/v1/admin/company-members/{userId}/jobs         채용공고 대리 등록
POST /api/v1/admin/company-members/{userId}/bootcamps    부트캠프 대리 등록
```

- 결정일: 2026-11-05 (LC-3574) / 리뷰 상태: 팀 리뷰 필요
- 운영자가 비즈니스 회원 대신 채용공고·부트캠프를 등록합니다. 등록한 콘텐츠는 그 회원의 것(`owner_user_id`, `source = COMPANY`)이 되어 회원 마이페이지(`/api/v1/users/me/jobs`, `/api/v1/users/me/bootcamps`)에 보이고, 회원이 직접 등록한 것처럼 고칠 수 있습니다. 회원이 고치면 평소처럼 다시 검수를 기다립니다.
- 콘텐츠가 그 회원에게 속하므로 관리자 회원 상세와 같은 `company-members/{userId}` 아래 컬렉션으로 둡니다. 가입 환영 이메일 재발송(`general-members/{userId}/welcome-email-resends`)과 같은 모양입니다. 일반 POST 생성이라 201이며 각 상세 조회와 같은 응답을 `data`로 돌려줍니다. 멱등하지 않습니다.
- 요청 칸과 검증은 기업회원 등록(`POST /api/v1/users/me/jobs`, `POST /api/v1/users/me/bootcamps`)과 같고 노출 `visibility`(`VISIBLE`·`HIDDEN`, 보내지 않으면 `VISIBLE`)를 더합니다. 칸 사이 규칙은 core의 `JobWriteValidator`·`BootcampWriteValidator`를 두 API가 함께 씁니다.
- 운영자가 올린 콘텐츠라 검수를 거치지 않고 승인으로 등록합니다([API 성공 응답의 검수와 노출](api-response.md#검수와-노출)). 운영자가 올렸는지는 `admin_registered`에 남깁니다. 등록 일시는 `created_at`과 같아 따로 두지 않고, 올린 관리자도 남기지 않습니다.
- 없는 회원이나 비즈니스 회원이 아닌 회원은 회원 상세와 같이 404 `USER_NOT_FOUND`, 정지·탈퇴한 회원은 409 `COMPANY_MEMBER_NOT_ACTIVE`입니다. 회원이 자기 공고를 관리할 수 없는 상태라 대신 등록하지 않습니다.
- 기업회원 등록이 보내는 검수 요청 슬랙 알림(LC-3536)은 보내지 않습니다. 운영자에게 검수할 공고가 들어왔다고 알리는 것인데 이 공고는 운영자가 올려 이미 승인했기 때문입니다.
- 로고·대표 이미지는 관리자 콘솔도 사용자 API의 `POST /api/v1/images`로 올린 URL을 보냅니다. 이렇게 올린 이미지는 관리자 계정 소유이므로 회원 소유 이미지와 관리자 소유 이미지를 모두 첨부합니다([레이어와 모듈의 이미지 참조](layers-and-modules.md#이미지-참조)).

### 광고 계약 비즈니스 계정 발급

```text
POST /api/v1/admin/advertisement-contracts/{contractId}/business-account
```

- 결정일: 2026-11-11 (LC-3600) / 리뷰 상태: 팀 리뷰 필요
- 비회원 광고 신청 조회 화면을 만들지 않고, 운영자가 계약 상세에서 신청 이메일로 비즈니스 계정을 발급한다. 고객은 로그인해 내 광고 신청 내역으로 본다.
- 계정을 새로 만들 수도, 기존 계정에 신청만 붙일 수도 있는 명령이라 4절의 명령 하위 경로로 두고 200을 돌려준다. 새로 만들었는지는 `created`로 알린다.
- 같은 계약에 다시 요청하면 이미 회원이 붙은 신청이라 409 `BUSINESS_ACCOUNT_NOT_ISSUABLE`이다. 계정이 두 번 생기거나 메일이 두 번 가지 않는다.
- 자세한 요청·응답은 [광고 API 명세 A-17](../prd/2026-11-07-advertisement-api-spec.md#a-17-비즈니스-계정-발급)을 따른다.

### 광고 성과 리포트

```text
GET    /api/v1/users/me/advertisement-contracts/{contractId}/products/{contractProductId}/report?from=&to=
GET    /api/v1/users/me/advertisement-contracts/{contractId}/products/{contractProductId}/report.csv?from=&to=
GET    /api/v1/users/me/advertisement-contracts/{contractId}/report-summary
GET    /api/v1/users/me/advertisement-reports/active
GET    /api/v1/admin/advertisement-contracts/{contractId}/products/{contractProductId}/report?from=&to=
GET    /api/v1/admin/advertisement-contracts/{contractId}/products/{contractProductId}/report.csv?from=&to=
GET    /api/v1/admin/advertisement-contracts/{contractId}/report-summary
POST   /api/v1/admin/advertisement-contracts/{contractId}/targets
DELETE /api/v1/admin/advertisement-contracts/{contractId}/targets/{targetType}/{targetId}
```

- 결정일: 2026-11-19 (LC-3647) / 리뷰 상태: 팀 리뷰 필요
- 리포트는 계약 상품 하나를 단위로 계산하는 읽기 전용 리소스라 계약 상품 아래 `report`로 둔다. CSV는 같은 리소스의 다른 표현이라 `report.csv`로 두며 `text/csv; charset=UTF-8`(BOM 포함) 본문을 그대로 돌려준다. 성공 응답 봉투를 쓰지 않는 예외이고, 오류는 다른 API와 같은 JSON 오류 응답이다.
- `from`·`to`는 상품 기간 안으로 자른다. 비우면 상품 기간 전체이고 진행 중이면 오늘까지다. 자른 기간이 비거나 `from`이 `to`보다 늦으면 400 `REPORT_PERIOD_INVALID`, 기간이 없거나 채널 상품이면 409 `REPORT_NOT_AVAILABLE`이다.
- 회원 경로는 기업 회원만 쓰며(아니면 403 `COMPANY_ROLE_REQUIRED`), 남의 계약은 있는 줄 모르게 404 `ADVERTISEMENT_CONTRACT_NOT_FOUND`다. 광고 신청 폼 계약과 비즈니스 공고 계약 모두 된다.
- 대상 연결은 201 `data: null`, 해제는 200 `data: null`이다. 연결하지 않은 대상을 해제해도 200이다. 이미 연결한 대상은 409 `ADVERTISEMENT_CONTRACT_TARGET_DUPLICATED`, 비즈니스 공고 계약의 자동 대상을 해제하면 409 `ADVERTISEMENT_CONTRACT_TARGET_FIXED`다.
- 지표 정의와 응답 칸은 각 API의 OpenAPI 설명에 있다. 집계 방식은 [스케줄 작업의 `contentDailyStatAggregation`](scheduling.md#2-작업-목록)을 따른다.

### 계약 상품 게시 종료일 수정

```text
PATCH /api/v1/admin/advertisement-contracts/{contractId}/products/{contractProductId}
```

- 결정일: 2026-11-20 (LC-3653) / 리뷰 상태: 팀 리뷰 필요
- 본문은 `{ "endDate": "YYYY-MM-DD" }`이고 게시 종료일만 바꾼다(계약 연장·단축). 시작일과 광고 노출의 노출 기간은 바꾸지 않는다. 노출 기간도 맞추려면 운영자가 광고 노출 API로 따로 바꾼다.
- 리포트는 집계 기간의 데이터만 보여 준다. 집계 기간은 운영자가 리포트 설정(`PUT .../products/{contractProductId}/report-settings`의 `reportStartDate`, `reportEndDate`)으로 정하고, 정하지 않으면 게시 기간이다(2026-12-08, LC-3711). 노출 기간은 실제로 광고가 화면에 노출되는 기간이다.
- 200과 함께 상품 추가(`POST .../products`)와 같은 본문 `data.id`(바꾼 계약 상품 식별자)를 돌려준다. 3절의 `data: null` 대신 상품 추가와 같은 모양을 맞춰 화면이 두 응답을 같게 다루도록 했다.
- 기간이 없는 상품이거나 종료일이 시작일보다 앞이면 400 `ADVERTISEMENT_CONTRACT_PRODUCT_PERIOD_INVALID`, 계약에 없거나 뺀 상품이면 404 `ADVERTISEMENT_CONTRACT_PRODUCT_NOT_FOUND`다. 다른 계약 상품 쓰기와 같이 계약 행을 잠그고 바꾼다.

### 기업회원 공고 성과

```text
GET /api/v1/users/me/posting-performance?jobIds=&bootcampIds=&from=&to=
```

- 결정일: 2026-12-01 (LC-3695) / 리뷰 상태: 팀 리뷰 필요
- 기업회원 대시보드가 보이는 최근 공고 몇 건의 노출, 조회, 지원하기 클릭을 읽는 조회입니다. `/users/me/jobs` 목록 응답에 칸을 더하지 않은 것은 목록이 한 번에 100건을 받아 단계를 세는데 성과는 보이는 몇 건에만 필요하기 때문입니다. 읽을 공고 번호를 `jobIds`, `bootcampIds`(쉼표로 구분, 각각 20개까지)로 보냅니다.
- 채용공고와 부트캠프는 번호가 따로 매겨져 있어 같은 번호가 있을 수 있으므로 응답도 `jobs`, `bootcamps`로 나눕니다. 각 항목은 `id`, `impressions`, `views`, `ctaClicks`, `daily`입니다. 지원 전환율은 `ctaClicks` 나누기 `views`로 클라이언트가 계산합니다.
- 본인이 올렸고 삭제하지 않은 공고만 읽습니다. 남의 공고, 삭제한 공고, 없는 번호는 오류 없이 결과에서 빠지며 응답으로 공고의 존재 여부를 알아낼 수 없습니다. 기업 회원이 아니면 403 `COMPANY_ROLE_REQUIRED`입니다.
- `from`·`to`는 비우면 공고 카드 노출을 모으기 시작한 날(`impressionCollectedSince`)부터 오늘까지입니다. `to`가 오늘보다 뒤이면 오늘로 자릅니다. `from`이 `to`나 오늘보다 늦으면 400 `BAD_REQUEST`입니다.
- 읽는 기간은 31일까지입니다(LC-3697). `from`을 비웠을 때 수집 시작일부터 오늘까지가 31일보다 길면 오늘에서 거슬러 31일만 읽고, `from`을 직접 보냈는데 `to`(없으면 오늘)까지가 31일을 넘으면 400 `BAD_REQUEST`입니다. 응답의 `from`·`to`가 실제로 읽은 기간입니다. 일별 값이 공고 수만큼 곱해져 응답에 실리기 때문에 둔 상한입니다.
- 항목마다 `daily`(LC-3697)가 읽은 기간의 모든 날짜를 오래된 날부터 `date`, `impressions`, `views`, `ctaClicks`로 줍니다. 이벤트가 없는 날도 0으로 있어 클라이언트가 빈 날을 채우지 않아도 됩니다. `impressions`는 `impressionCollectedSince`보다 앞 날짜가 null입니다. `views`와 `ctaClicks`는 `daily`의 합이고, `impressions`는 null이 아닐 때 `daily` 노출의 합입니다. 기간이 수집 시작일 앞에 걸치면 항목의 `impressions`는 null이지만 `daily`의 수집 시작일 이후 날짜에는 노출이 있습니다.
- `impressions`는 이 공고를 대상으로 한 광고 노출과 광고가 아닌 자리의 공고 카드 노출(`CARD_IMPRESSION`)의 합이고 광고 리포트의 공고 전체 열과 같은 정의입니다. `from`이 `impressionCollectedSince`보다 앞이면 그 앞날의 노출을 센 적이 없어 null이며 0과 다릅니다. 조회와 지원하기 클릭은 값을 줍니다.

### 관리자 부트캠프 전체 수정

```text
PUT /api/v1/admin/bootcamps/{bootcampId}
```

- 결정일: 2026-11-09 (LC-3592) / 리뷰 상태: 팀 리뷰 필요
- 배경: `PATCH /api/v1/admin/bootcamps/{bootcampId}`는 과정명·상세 내용·지원 자격만 고칩니다. 대리 등록한 과정을 운영자가 고치거나 마감된 과정을 다시 모집 중으로 돌릴 길이 없었습니다.
- 요청 칸과 검증은 부트캠프 대리 등록과 같고 노출(`visibility`)은 받지 않습니다. 대표 이미지는 선택입니다. 수집 부트캠프에는 대표 이미지가 없는 과정이 있어 필수로 두면 고칠 수 없습니다.
- 전체 교체라 보내지 않은 선택 칸은 비우고, 커리큘럼·파트너사는 보낸 목록으로 바꿉니다.
- `status`는 `RECRUITING` 또는 `CLOSED`이며 `DRAFT`는 400입니다. 마감으로 바꾸면 수정 시각을 마감 일시로 남기고, 모집 중으로 되돌리면 마감 일시를 지웁니다. 임시저장 과정을 바로 마감하면 409 `INVALID_BOOTCAMP_STATUS_TRANSITION`입니다.
- 검수 상태와 노출은 바꾸지 않습니다. 운영자가 고친 내용이라 다시 검수하지 않습니다. 검수·노출은 PATCH로 바꿉니다.
- 이미지는 대리 등록처럼 과정 소유 회원과 관리자 두 소유자로 첨부합니다. 소유 회원이 없는 수집 과정은 관리자 소유만 첨부합니다.
- 200과 수정된 상세를 `data`로 돌려줍니다. PATCH와 같은 응답입니다.

### 고용24 Open API 조회

```text
GET /api/v1/admin/work24/{apiName}?{고용24 요청 파라미터}
```

- 결정일: 2026-09-27 / 리뷰 상태: 팀 리뷰 필요
- 운영자가 관리자 콘솔이나 Swagger에서 고용24 데이터를 확인하는 조회입니다. 서버가 인증키를 붙여 고용24를 대신 호출하고 저장하지 않습니다.
- `apiName`은 호출할 고용24 API로, 관리자 API의 `Work24Api` 이름을 kebab-case 소문자로 씁니다(`tomorrow-learning-card-courses`). 정의되지 않은 값은 `[apiName]` 400 `BAD_REQUEST`입니다.
- API가 24개이고 파라미터가 모두 달라 API마다 경로와 `@RequestParam`을 두지 않고, 경로 하나가 query 전체를 받아 이름 그대로 넘깁니다. [OpenAPI 명세](openapi.md)의 파라미터 이름 명시 원칙과 다른 예외이며, 파라미터 설명은 고용24 개발명세를 따릅니다. 수집·저장처럼 특정 API를 실제로 쓰게 되면 그 API는 이름 있는 파라미터와 전용 경로로 옮깁니다.
- 인증키(`authKey`), 응답 형식(`returnType`), 명세가 값을 고정한 파라미터는 서버가 채우므로 보내도 무시합니다. 값이 빈 파라미터는 보내지 않은 것으로 봅니다.
- 응답 계약은 [API 성공 응답의 고용24 Open API 조회](api-response.md#고용24-open-api-조회)를 따릅니다.

### 고용24 수집 직군

```text
GET /api/v1/admin/work24-job-fields
PUT /api/v1/admin/work24-job-fields/{jobField}
```

- 결정일: 2026-11-22 / 리뷰 상태: 팀 리뷰 필요
- 고용24 채용정보 일일 수집(`work24JobCollection`)에서 직군마다 공고를 받을지 운영자가 배포 없이 켜고 끕니다. 이전에는 받을 다섯 직군이 코드에 고정되어 있었습니다.
- 조회는 모든 직군을 `JobField` 순서대로 `[{ "jobField": "SALES", "enabled": true }]`처럼 돌려줍니다. 행이 없는 직군은 설정 전에 받던 다섯 직군(IT·개발, 기획·전략, 마케팅·광고, 영업, HR·총무)만 켜짐입니다.
- 수정은 직군 하나의 설정을 통째로 바꾸는 PUT이며 `{ "enabled": false }`를 받고 바뀐 값을 `data`로 돌려줍니다. `jobField`는 `JobField` enum 이름이고, 없는 값이거나 `enabled`가 빠졌거나 참·거짓이 아니면 400 `BAD_REQUEST`입니다.
- 바꾼 값은 다음 수집 회차부터 씁니다. 수집 중에 바꾸면 그 회차는 시작할 때의 값으로 끝납니다. 끈 직군의 이미 등록한 공고는 그대로 둡니다.
- 직무 단위로는 끄지 않습니다. 필요해지면 직무 설정을 따로 더합니다. 일학습병행 훈련과정과 부트캠프 수집에는 쓰지 않습니다.

### 관리자 EC2 인스턴스 켜고 끄기

```text
GET  /api/v1/admin/ec2-instances
POST /api/v1/admin/ec2-instances/{instance}/start
POST /api/v1/admin/ec2-instances/{instance}/stop
```

- 결정일: 2026-11-12 / 리뷰 상태: 팀 리뷰 필요
- 운영자가 리대시(`REDASH`)·크롤러(`CRAWLER`) EC2 인스턴스를 콘솔에서 켜고 끕니다. 서버가 AWS EC2 API를 대신 부르고 DB에 남기지 않습니다.
- `instance`는 관리자 API enum `Ec2Instance`(`REDASH`, `CRAWLER`)의 이름이며 대소문자를 가리지 않습니다. 콘솔은 선택지를 `/enums`의 `Ec2Instance`로 받습니다. 인스턴스 ID는 코드에 두지 않고 관리자 API 운영 설정 `ogonggo.ec2-instance.redash-instance-id`·`crawler-instance-id`에서 읽으며, 요청으로 받지도 응답으로 내보내지도 않아 콘솔은 ID를 모릅니다. 설정에 없는 인스턴스는 목록에서 `UNKNOWN`, 켜고 끄기는 503 `EC2_INSTANCE_NOT_CONFIGURED`입니다. 다른 값은 `[instance]` 400 `BAD_REQUEST`입니다.
- 켜기·끄기는 상태 전이 명령이라 동사형 하위 경로의 POST이며 200과 요청 직후 상태(`PENDING`·`STOPPING`)를 `data`로 돌려줍니다. 최종 상태는 목록을 다시 불러 확인합니다.
- 이미 켜진 인스턴스를 켜거나 꺼진 인스턴스를 끄면 AWS가 그대로 성공시키므로 반복 요청해도 됩니다. 끄는 중에 켜는 것처럼 AWS가 받지 않는 전이는 409 `EC2_INSTANCE_STATE_CONFLICT`, AWS 호출 실패는 502 `EC2_UNAVAILABLE`입니다.
- 리대시·크롤러는 S3 버킷과 다른 AWS 계정에 있어서 `cloud.aws` 접근 키를 쓰지 않습니다. 인스턴스가 있는 계정의 IAM 사용자 접근 키를 `ogonggo.ec2-instance.access-key`·`secret-key`로 따로 받고, 지역만 `cloud.aws` 지역을 씁니다. 그 사용자에게 `ec2:DescribeInstances`·`ec2:StartInstances`·`ec2:StopInstances` 권한이 필요합니다. 운영은 접근 키를 넣지 않고 ECS 태스크 역할 `ogonggo-api-admin-task`(같은 세 권한)를 씁니다. 이 역할은 태스크 정의에 붙어 있고 배포가 태스크 정의를 복사하므로 그대로 따라가며, 배포 사용자 `ogonggo-github-actions`에 이 역할의 `iam:PassRole`이 있어야 합니다.
- 매일 켜고 끄는 AWS 스케줄(크롤러 EventBridge Scheduler, 리대시 SSM Quick Setup)은 그대로 둡니다. 콘솔에서 켜도 끄는 시각이 되면 다시 꺼집니다.

## 6. 현재 보류하는 항목

다음은 실제 기능과 클라이언트 요구가 생길 때 결정합니다.

- PUT 기반 전체 교체
- 일괄 생성·삭제와 노출 외 값의 일괄 수정. 관리자 콘솔 노출 일괄 변경([5절](#관리자-콘솔-노출-일괄-변경))과 영업 리드의 회원 옮기기·여러 건 삭제([영업 리드](#영업-리드))만 정했습니다
- 요청 본문을 사용하는 복잡한 검색
- 멱등 키의 헤더명, 저장소와 만료 시간
- 생성 응답의 `Location` 헤더

## 7. 검토했지만 선택하지 않은 대안

- **관리자 URI에 `/admin` 추가:** 렛츠커리어 단일 애플리케이션에서는 구분에 필요하지만 오공고는 관리자 API가 독립 배포되어 중복이므로 제외했습니다. 관리자 콘솔 API만 1절의 예외를 따릅니다.
- **렛츠커리어 URI를 그대로 복제:** 단수·복수와 관리자 prefix 위치가 혼재해 외부 동작만 참고하고 이름 규칙은 일관되게 정리했습니다.
- **모든 상태 변경을 `PATCH /status`로 통합:** 서로 다른 명령과 허용 조건이 하나의 입력에 섞이므로 제외했습니다.
- **삭제 성공에 204 사용:** 오공고의 공통 성공 응답 계약과 맞지 않아 200을 사용합니다.
- **모든 생성에 멱등 키 적용:** 현재 중복 실행 위험보다 구현·운영 비용이 커 필요한 기능에만 적용합니다.

API 버전 변경은 기존 클라이언트가 호환되지 않는 외부 계약 변경이 있을 때만 검토합니다. 내부 리팩터링이나 응답 필드 추가 없이 구현만 바뀌는 경우에는 버전을 올리지 않습니다.

## 사용자 알림함

- 공통 공지 한 건 읽음은 `PATCH /api/v1/users/me/notifications/broadcasts/{batchId}/read`다. UUID로 개인 알림의 숫자 ID와 구분하며 최초 읽음 시각을 보존한다. 동일한 인증·활성 회원·30일·가입 이후 노출 조건을 적용한다.

- 결정일: 2026-10-21 / 리뷰 상태: 팀 리뷰 필요
- `/api/v1/users/me/notifications`는 로그인한 활성 회원의 알림함이다. GET 목록과 GET `/unread-count`, PATCH `/{notificationId}/read`, PATCH `/read-all`을 제공한다.
- 읽음은 알림의 상태 전이이며 본문 없는 명령별 PATCH를 사용한다. 최초 읽은 시각을 보존하고 반복 호출에 성공한다. 모두 읽음은 요청에서 고정한 시각·ID 상한 뒤의 신규 알림을 제외한다.
- 댓글 생성 POST의 일반 멱등성은 바꾸지 않는다. 같은 댓글 발생 건의 알림함·기기별 대기열만 DB 제약으로 중복을 방지한다. 요청·응답은 [알림함 API 계약](../../ogonggo-api-user/src/main/kotlin/com/ogonggo/userapi/usernotification/presentation/UserNotificationApi.kt)을 따른다.

## 어드민 FCM 발송 묶음

- `POST /api/v1/admin/notification-batches`는 대기열과 운영 기록을 함께 생성하고 적재 완료 후 201로 응답한다. POST마다 새 발송이며 요청 멱등성은 제공하지 않는다.
- `GET /api/v1/admin/notification-batches/{batchId}`는 30일 미만의 묶음별 처리 현황을 제공한다. 관리자 권한이 필요하며 자세한 요청·응답은 `AdminNotificationBatchApi`가 소유한다.

## 관리자 가입 환영 이메일 재발송

- `POST /api/v1/admin/general-members/{userId}/welcome-email-resends`는 지정한 일반 회원의 새 재발송 기록을 생성하므로 201을 반환한다. 요청 본문 없이 오공고 수신 회원 ID를 경로로 받는다. 발송 기록 ID(`notificationId`)와 혼용하지 않는다.
- 활성 일반 회원의 현재 가입 이메일로 기존 `sign_up_welcome` 템플릿을 적재하며 수신 주소·본문은 입력받지 않는다. 이전 발송 기록이 없어도 요청할 수 있고 반복 POST는 각각 별도 발송이다. 기존 결과를 다시 PENDING으로 바꾸지 않는다.
- 새 `notificationId`와 수신 회원·템플릿·예정 시각을 반환한다. 적재·대상 검증·24시간 발송 기한은 [알림 추가 가이드](notification-extension-guide.md#관리자-가입-환영-이메일-재발송)를 따른다.

## 관리자 최근 알림 결과

- `GET /api/v1/admin/notifications/recent-results`는 전체 채널의 최근 생성 기록을 `createdAt DESC, id DESC` 순으로 최대 100건 반환한다. 이전 기록의 처리 결과가 나중에 바뀌어도 생성 순서는 바뀌지 않는다.
- 채널 필터와 페이지 이동은 제공하지 않는다. FE가 응답에서 이메일만 추리면 이메일 100건이 아니라 전체 100건 중 이메일 일부가 보인다.
