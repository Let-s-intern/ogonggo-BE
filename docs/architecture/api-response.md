# 오공고 API 성공 응답

- 상태: Accepted
- 결정일: 2026-08-27
- 최종 변경일: 2026-12-14
- 적용 범위: `ogonggo-api-user`, `ogonggo-api-admin` 관리자 콘솔 API
- 예상 독자: API를 개발하거나 사용하는 서버·클라이언트 개발자
- 리뷰 상태: 팀 리뷰 필요

## 1. 결정

도메인 API의 성공 응답은 렛츠커리어와 동일한 세 필드로 반환합니다.

```json
{
  "status": 200,
  "message": "요청이 성공했습니다.",
  "data": {}
}
```

| 필드 | 의미 |
| --- | --- |
| `status` | 실제 HTTP 상태 코드와 같은 숫자 |
| `message` | 공통 성공 메시지 `요청이 성공했습니다.` |
| `data` | 응답 데이터이며 반환할 값이 없으면 `null` |

응답에는 위 세 필드만 둡니다. 실패 응답 계약은 [예외 처리 기준](error-handling.md)을 따릅니다.

## 2. HTTP 상태

| 작업 | 상태 | 팩토리 |
| --- | --- | --- |
| 조회·수정·삭제 성공 | 200 OK | `SuccessResponse.ok(...)` |
| 생성 성공 | 201 Created | `SuccessResponse.created(...)` |

예외로 콘텐츠 이벤트 수집(`POST /api/v1/events`)은 본문 없는 202로 응답합니다. 이유는 [REST API 설계의 콘텐츠 이벤트 수집](rest-api-design.md#콘텐츠-이벤트-수집)에 있습니다.

성공 메시지는 현재 상태별로 다르지 않으므로 별도의 `SuccessCode` enum을 만들지 않습니다. 상태별 메시지나 추가 정책이 실제로 필요해질 때 도입을 검토합니다.

## 3. 소유 위치

`SuccessResponse`는 HTTP 표현 계약이므로 core가 아니라 각 API 모듈이 소유합니다. 사용자 API(`com.ogonggo.userapi.response`)와 관리자 API(`com.ogonggo.adminapi.response`)가 `SuccessResponse`·`PageResponse`로 같은 외부 계약을 각각 구현합니다.

두 API의 독립 배포와 변경 경계를 유지하기 위해 API 모듈끼리 응답 클래스를 공유하지 않습니다. 작은 DTO 중복을 제거하려는 목적으로 core에 HTTP 타입을 넣거나 별도 `web-common` 모듈을 만들지 않습니다.

도메인별 외부 Response는 `presentation/response`에 두고 Controller 파일에는 선언하지 않습니다. 관련된 Summary·Detail·하위 Response는 `UserJobResponses.kt`처럼 한 파일로 묶을 수 있습니다.

Business Service는 Response를 만들지 않고 유스케이스 `Result`를 반환합니다. Result는 `business`의 별도 `*Results.kt`에 두며, 단순한 엔티티나 값 하나로 충분하면 불필요한 Result를 추가하지 않습니다. Persistence 전용 projection은 core 내부에 유지하고 외부 Response로 재사용하지 않습니다.

## 4. 페이지네이션

목록 조회의 외부 요청과 응답은 모두 1부터 시작하는 페이지 번호를 사용합니다.

| 항목 | 규칙 |
| --- | --- |
| 요청 파라미터 | `page`, `size` |
| 기본값 | `page=1`, `size=10` |
| 허용 범위 | `page >= 1`, `1 <= size <= 100` |
| 정렬 | `sort` 파라미터로 고르며 기본값은 `LATEST` |

```json
{
  "items": [],
  "pageInfo": {
    "pageNum": 1,
    "pageSize": 10,
    "totalElements": 0,
    "totalPages": 0
  }
}
```

정렬은 서버가 정한 값 중에서만 고를 수 있습니다. 클라이언트가 임의의 정렬 필드를 전달하는 기능은 제공하지 않습니다.

목록의 선택 필터도 서버가 정한 파라미터만 받습니다. 보내지 않으면 그 조건을 적용하지 않으며, 여러 필터와 검색어와 정렬은 함께 사용할 수 있습니다.

| 목록 | 필터 | 검색어 |
| --- | --- | --- |
| `GET /api/v1/jobs` | `employmentType`, `experienceType`, `jobField`, `jobRole`, `region`, `subRegion`, `recruitmentStatus`(보내지 않으면 `RECRUITING`) | `keyword` — 회사명, 공고 제목, 공고 분석의 자격 요건·우대 사항 |
| `GET /api/v1/job-bookmarks` | `GET /api/v1/jobs`와 같음. 다만 `recruitmentStatus`는 보내지 않으면 거르지 않고, `applicationStatus`를 더 받습니다([REST API 설계의 지원·신청 관리 단계](rest-api-design.md#지원신청-관리-단계)) | `GET /api/v1/jobs`와 같음 |
| `GET /api/v1/bootcamps` | `category`, `recruitmentStatus`(보내지 않으면 거르지 않음) | `keyword` — 운영 회사명 또는 프로그램명 |
| `GET /api/v1/bootcamp-bookmarks` | `GET /api/v1/bootcamps`와 같음. `applicationStatus`를 더 받습니다 | `GET /api/v1/bootcamps`와 같음 |
| `GET /api/v1/announcements` | `category`, `pinned`. `sort`는 받지 않습니다([공지사항](#공지사항) 참고) | `keyword`(제목·요약·본문, 1자 이상 100자 이하) |
| `GET /api/v1/concerns` | `category`. `sort`는 `LATEST`·`VIEW_COUNT`·`COMMENT_COUNT`([취준고민](#취준고민) 참고) | 없음 |

검색어는 대소문자를 가리지 않는 부분 일치이며 2자 이상 100자 이하입니다. 직군(`jobField`)과 직무(`jobRole`)는 [enum 선택지](#enum-선택지)의 `JobField`·`JobRole` 값을 받으며, `jobField`만 보내면 그 직군의 직무 공고도 함께 걸립니다. 고용 형태(`employmentType`), 경력 유형(`experienceType`), 직무(`jobRole`)는 `jobRole=IT_BACKEND&jobRole=IT_FRONTEND_FULLSTACK`처럼 여러 번 보내 여러 개를 고를 수 있고 그중 하나라도 맞는 공고가 걸리며(고용 형태·경력 유형은 2026-10-10부터), 나머지 필터는 하나씩 고릅니다. 근무 지역은 시·도(`region`)와 시·군·구(`subRegion`) enum이며 [enum 선택지](#enum-선택지)의 `Region`·`SubRegion` 값을 받습니다. `region`만 보내면 그 시·도의 시·군·구 공고도 함께 걸립니다. 북마크 목록의 정렬은 최근 저장순(`sort=RECENTLY_SAVED`) 하나뿐이라 최근 북마크 순을 유지합니다. 모집 상태 `recruitmentStatus`는 `RECRUITING`(모집 중)·`CLOSED`(모집 마감)이며, 채용공고 공개 목록은 보내지 않으면 `RECRUITING`으로 보고 마감 공고를 뺍니다(2026-10-12). 부트캠프의 `recruitmentStatus`는 공개 목록이 다루는 `RECRUITING`과 `CLOSED`만 받고, `DRAFT`처럼 공개 목록에 없는 값을 보내면 빈 목록 대신 400 `BAD_REQUEST`로 응답하며 메시지가 `[recruitmentStatus]`로 문제가 된 파라미터를 알립니다. 값 자체가 enum에 없으면 다른 파라미터와 같이 400 `BAD_REQUEST`입니다.

부트캠프의 `category`는 [enum 선택지](#enum-선택지)의 `BootcampCategory` 값을 받으며 하나만 고를 수 있습니다(2026-09-30, 리뷰 상태: 팀 리뷰 필요). 같은 날 `tuitionType`과 `status` 필터를 없앴습니다. 없앤 파라미터를 보내도 오류 없이 무시합니다.

| `category` | 의미 | 기준 |
| --- | --- | --- |
| `KDT` | K-디지털 트레이닝 | 등록 경로가 고용24이고 프로그램 유형이 `K-디지털 트레이닝`인 부트캠프. 고용24가 같은 조건으로 함께 주는 국가기간전략산업직종 등은 들지 않습니다 |
| `SESAC` | 새싹 | AI 서버가 등록한 부트캠프. 지금 AI 서버가 수집하는 곳이 새싹뿐이라 등록 경로로 가릅니다. AI 서버가 다른 곳도 수집하게 되면 기준을 다시 정해야 합니다(**확인 필요**) |

분류는 부트캠프에 저장하지 않고 조회할 때 가릅니다. 기업회원이 등록한 부트캠프와 고용24의 다른 훈련유형은 어느 분류에도 들지 않아 `category`를 보내지 않은 전체 목록에서만 보입니다.

| `sort` | 의미 | 순서 |
| --- | --- | --- |
| `LATEST` | 최신순 (기본값) | 채용공고: `listSortKey DESC, id DESC`, 부트캠프: `id DESC` |
| `VIEW_COUNT` | 조회수순 | `viewCount DESC, id DESC` |
| `DEADLINE` | 마감 임박순 | 모집 중이고 종료 일시가 남은 것 → 종료 일시 없는 상시 모집 → 마감된 것 순서로 묶고, 묶음 안에서 `recruitmentEndAt ASC, id DESC` |

마감 임박순은 채용공고·부트캠프에 2026-12-14(LC-3699)부터 있습니다. 상시 모집은 종료 일시가 없어 임박한 것들 뒤에 두고, 마감된 것은 맨 뒤에 둡니다. 자동 마감 작업은 매시 돌므로 종료 일시가 지났지만 아직 모집 중으로 남은 것도 요청 시각으로 보고 마감 쪽에 둡니다. 묶음을 정렬식으로 가르므로 인덱스를 타지 못하고, 조건에 맞는 행을 읽어 정렬합니다(조회수순과 같은 방식). 공개 목록의 기업회원 우선 노출과 부트캠프의 기업 연계 과정 우선은 이 정렬에도 그대로 앞에 둡니다. 사이드·스터디 모집글 공개 목록(`GET /api/v1/recruitment-posts`)은 같은 날부터 **어느 정렬이든 모집 중인 글을 먼저** 두고 마감된 글을 뒤에 둡니다. 그 안에서 고른 정렬을 따르므로, `DEADLINE`은 모집 중인 글을 마감일(`recruitmentEndDate`) 순서로 보여 줍니다. 전에는 마감 여부를 보지 않아서 마감 임박순에서는 마감된 글이 맨 앞에 왔고, 최신순에서는 마감된 글이 섞여 있었습니다. 모집글의 마감일은 날짜 단위이고 날짜가 바뀐 뒤 자동으로 마감되므로 저장된 모집 상태로만 가릅니다. 관리자 콘솔 목록에는 적용하지 않습니다. 처음에는 모집 상태 열을 내림차순으로 정렬했는데, 운영 열이 MySQL `ENUM('RECRUITING','CLOSED')`이라 이름이 아니라 선언 순서로 정렬되어 모집 중인 글이 오히려 맨 뒤로 갔습니다. 2026-12-15(LC-3750)부터 모집 중이면 0, 아니면 1인 식으로 정렬합니다. 테스트의 H2 열은 문자열이라 이 차이를 테스트로 재현할 수 없습니다.

채용공고 공개 목록의 최신순은 **늦게 등록한 날의 공고를 등록 경로와 관계없이 먼저** 보이고, 같은 날 등록한 공고 안에서 AI 서버가 수집한 공고와 기업회원이 등록한 공고를 고용24 수집 공고보다 먼저 보입니다. 2026-11-16까지는 경로를 등록일보다 먼저 봐서, 오늘 올라온 고용24 공고가 지난 AI 서버 공고 전부의 뒤로 밀렸습니다(2026-11-17 결정, 리뷰 상태: 팀 리뷰 필요). 바꿀 때 저장된 정렬 키를 [한 번 다시 썼습니다](../schema/2026-11-17-job-list-sort-key-day-first.sql). 기업회원 공고는 2026-11-04(LC-3568)부터 AI 서버 공고와 같은 층에 두어, [기업회원 공고 우선 노출](#기업회원-공고-우선-노출)을 꺼도 등록일 기준으로 섞입니다. 같은 날 같은 경로로 등록한 공고끼리는 무작위로 섞습니다. AI 서버가 한 회사의 직무를 한꺼번에 등록해 한 페이지가 한 회사로 채워지는 것을 막기 위해서입니다. 요청마다 섞으면 조건에 맞는 공고를 모두 읽어 정렬해야 하므로, 등록할 때 정렬 키(`list_sort_key`)를 한 번 정해 저장하고 인덱스 순서로 읽습니다. 그래서 같은 요청은 항상 같은 순서를 받고 페이지를 넘겨도 빠지거나 겹치지 않습니다. 무작위라 같은 회사 공고가 드물게 이어질 수 있고, 같은 날 안에서는 마감된 AI 서버·기업회원 공고도 고용24 공고보다 앞에 옵니다. 관리자 목록의 등록일순은 이 키를 쓰지 않고 `id DESC`입니다.

같은 날 같은 경로로 등록한 공고 안에서는 **오늘의 공고(오공고 PICK)와 직군이 같은 공고를 먼저** 두고, 그 안에서 무작위로 섞습니다(2026-10-19, LC-3478, 리뷰 상태: 팀 리뷰 필요). 홈의 PICK과 목록 첫 페이지에 비슷한 공고가 보이게 하기 위해서입니다. 직군은 게시 중인 PICK 공고에서 모으고, PICK 공고가 한 건뿐인 직군도 넣습니다. 등록일보다 아래 자리에 두므로 오래된 PICK 직군 공고가 그날 공고를 앞지르지 않습니다.

- 조회할 때 정렬하면 목록마다 모집 중인 공고를 모두 읽어 정렬해야 합니다(운영 실측: 최신순 약 75ms, 같은 방식인 조회수순 약 160ms). PICK은 하루 한 번쯤 바뀌므로, 정렬 키에 PICK 직군 비트를 두고 운영자가 PICK을 저장할 때 같은 트랜잭션에서 모든 공고의 비트를 벌크 갱신으로 다시 씁니다. 그 뒤에 등록한 공고는 등록할 때 지금 PICK의 직군을 보고 비트를 정합니다.
- 키 구조는 `[AI 서버·기업회원 여부 1비트][등록일 20비트][PICK 직군 1비트][무작위 31비트]`입니다([`JobListSortKey`](../../ogonggo-core/src/main/kotlin/com/ogonggo/core/job/domain/JobListSortKey.kt)).
- 공고 수정으로 직군이 바뀌거나 PICK 공고를 숨겨도 바로 맞추지 않고, 다음에 PICK을 저장할 때 맞춥니다.

채용공고·부트캠프 공개 목록은 위 순서보다 앞에 마감 전 기업회원 공고를 둡니다. 운영자가 끌 수 있으며 [기업회원 공고 우선 노출](#기업회원-공고-우선-노출)에 있습니다.

부트캠프 공개 목록(`GET /api/v1/bootcamps`)은 어느 정렬이든 **기업 연계 과정을 먼저** 두고 그 안에서 위 순서를 따릅니다(`enterprise_linked DESC`가 맨 앞, 2026-09-30, 리뷰 상태: 팀 리뷰 필요). 기업 연계 과정은 등록할 때 정해지며 지금은 고용24 수집이 [연계 기업 이름표](#연계-기업을-파트너사로-넣는-기준)에 걸린 과정에만 표시합니다. 북마크 목록과 관리자 목록에는 적용하지 않습니다.

조회 수는 지표 테이블이 소유하고 공고·부트캠프와 연관관계가 없으므로 정렬 시 명시적으로 조인합니다. 지표 행은 첫 조회 시점에 생기므로 아직 조회되지 않은 항목은 `0`으로 봅니다. 조회 수가 같으면 페이지가 흔들리지 않도록 식별자 내림차순으로 순서를 확정합니다. 정의되지 않은 값을 보내면 400 `BAD_REQUEST`로 응답합니다.

조회 수 기록은 비동기이므로 조회수순 정렬에도 가장 최근 조회가 즉시 반영되지는 않습니다.

Controller는 외부 `page`에서 1을 빼 API Service에 전달합니다. core와 Spring Data는 0 기반 번호를 유지하며 `PageResponse`가 응답 번호에 1을 더합니다. 변환은 HTTP 경계에서만 수행합니다.

`hasNext`는 `pageNum < totalPages`로 계산할 수 있어 응답에 두지 않습니다. Controller와 Business 계약에 Spring `Pageable`을 전달하지 않으며, 클라이언트가 임의의 정렬 필드를 전달하는 기능도 제공하지 않습니다.

## 5. 적용 범위와 예외

- `/api/v1` 도메인 엔드포인트에 적용합니다.
- `/health`는 배포 환경이 직접 확인하는 운영 상태 계약이므로 감싸지 않습니다.
- 페이지 데이터는 성공 응답의 `data` 안에 둡니다.

### 채용공고 달력

`GET /api/v1/jobs/calendar?from=YYYY-MM-DD&to=YYYY-MM-DD`는 요청 날짜 범위와 모집 기간이 겹치는 게시 공고를 반환합니다. 달력 항목은 달력 칸과 날짜별 목록 카드를 그리는 데 필요한 `id`, `companyName`, `title`, `coverImageUrl`, `logoUrl`, `employmentType`, `experienceType`, `jobField`, `jobRole`, `recruitmentStartAt`, `recruitmentEndAt`, `bookmarked`만 포함하며 마감 임박 일수, 원문 URL, 지표는 포함하지 않습니다. 대표 이미지(`coverImageUrl`)와 기업 로고(`logoUrl`)를 따로 주며, 없는 값은 `null`입니다. 날짜별 목록의 더보기는 받은 목록을 클라이언트가 나눠 보여 줍니다.

시작·종료 일시가 모두 있는 미삭제 `PUBLISHED` 공고만 대상으로 하고 종료 일시, 식별자 오름차순으로 정렬합니다. `ALWAYS_OPEN` 등 기간이 없는 공고는 제외합니다. D-day 문구는 클라이언트가 `recruitmentEndAt`으로 계산합니다.

달력은 채용공고 목록과 같은 선택 필터 `employmentType`, `experienceType`, `jobField`, `jobRole`, `region`, `subRegion`과 검색어 `keyword`를 받습니다. 의미와 검증 범위는 목록과 같고, 보내지 않은 조건은 적용하지 않습니다.

달력 전용 조건 `excludeClosed`, `deadlineOnly`, `bookmarkedOnly`는 모두 기본값이 `false`입니다. `excludeClosed=true`는 마감 처리됐거나 모집 종료 일시가 조회 시각보다 이전인 공고를 뺍니다. `deadlineOnly=true`(마감일 기준)는 기간이 겹치는 공고 대신 모집 종료 일시가 조회 범위 안에 있는 공고만 반환합니다. `bookmarkedOnly=true`는 로그인한 사용자가 북마크한 공고만 반환하며, 토큰이 없으면 401 `UNAUTHORIZED`로 응답합니다.

달력 응답에는 페이지네이션이 없어 조회 기간이 곧 응답 크기가 되므로 **`from`부터 `to`까지 최대 92일**만 허용합니다. 시작일이 종료일보다 늦거나 기간이 92일을 넘으면 400 `BAD_REQUEST`로 응답하며, 메시지는 `[from]` 또는 `[to]`로 문제가 된 파라미터를 알립니다. 더 넓은 기간이 필요하면 클라이언트가 구간을 나눠 요청합니다.

### 채용공고 상세 내용

채용공고 상세는 단일 `content` 대신 선택형 `companyAndTeamIntroduction`, `responsibilities`, `qualifications`, `preferredQualifications`, `compensation`, `benefits`, `hiringProcess`, `recruitmentNotice`를 반환합니다. 채용 안내사항(`recruitmentNotice`)은 2026-10-08에 추가했습니다(리뷰 상태: 팀 리뷰 필요). 공고 분석의 본문 해시와 '공고 속 문구'가 이 칸까지 보므로, 사용자가 원문에서 그 문장을 찾을 수 있게 하려는 것입니다. 값이 없는 항목도 필드는 유지하고 `null`로 반환해 클라이언트가 섹션 표시 여부를 판단하게 합니다.

사용자 채용공고 목록(`GET /api/v1/jobs`, 인기·비슷한 공고, 북마크 목록), 오늘의 공고(`GET /api/v1/jobs/today`), 상세(`GET /api/v1/jobs/{jobId}`)는 공고 등록 일시 `registeredAt`(한국 시간)을 싣습니다(2026-11-04, LC-3567). 사용자에게 보이기 시작한 시각이며 모집 시작 일시(`recruitmentStartAt`)와 다릅니다. 수집 공고는 등록과 함께 게시되므로 관리자 목록·상세의 `registeredAt`과 같은 `jobs.created_at`입니다. 기업회원 공고는 검수 승인 뒤에야 보이므로 처음 승인한 일시 `jobs.first_approved_at`이고, 다시 승인해도 바뀌지 않습니다(`Job.publicRegisteredAt`, 2026-11-05). 이 칸을 두기 전에 승인한 공고는 승인 시각을 알 수 없어 `created_at`을 씁니다. 관리자 화면의 `registeredAt`은 오공고에 들어온 시각이라 늘 `created_at`입니다. **확인 필요:** 공개 목록 최신순 정렬 키(`JobListSortKey`)의 등록일 자리는 기업회원 공고도 `created_at` 날짜라, 승인이 늦은 공고는 `registeredAt`보다 오래된 자리에 놓입니다. 웹은 이 값이 24시간 안이면 카드와 상세 머리에 `NEW`를 답니다.

### 채용공고 공고 분석

채용공고 상세(`GET /api/v1/jobs/{jobId}`)의 `analysis`는 상세 화면 '공고 분석' 탭의 내용입니다. AI 서버가 만들어 보내며([REST API 설계의 AI 서버 공고 분석](rest-api-design.md#ai-서버-공고-분석)), 목록·달력에는 싣지 않습니다.

- 결정일: 2026-10-08 / 리뷰 상태: 팀 리뷰 필요
- 분석은 `job_analyses`에 공고마다 한 행으로 두고, 분석한 본문의 해시를 함께 남깁니다. 본문 해시는 제목과 본문 여덟 칸(`recruitmentNotice` 포함)으로 셉니다.
- 분석은 AI 서버가 만들고, 운영자가 관리자 콘솔에서 고칠 수 있습니다. 운영자가 고친 분석도 사용자에게 같은 모양으로 보입니다.
- 분석이 아직 없거나, 분석한 뒤 운영자·AI 서버가 본문을 바꿔 해시가 다르면 `analysis`는 `null`입니다. 다시 분석될 때까지 예전 분석을 보여 주지 않으며, 클라이언트는 원문만 보여 줍니다. 저장된 분석을 읽지 못해도 상세 조회는 실패하지 않고 `null`입니다.
- 항목과 개수는 다음과 같습니다. 개수를 넘는 분석은 저장할 때 거절합니다.

| 필드 | 내용 |
| --- | --- |
| `tasks` | 실제 하는 일 3개까지. `{ tag, text }` |
| `required`, `preferred` | 필수·우대 지원 조건 각 8개까지. 화면에서 사용자가 체크해 보는 목록이며 체크 결과는 서버에 저장하지 않습니다 |
| `employment` | 고용 형태 `type`·`conversion`·`salary`·`affiliation`. 칸마다 `{ value, note }` |
| `submission` | 제출물과 전형 `documents`·`essay`·`process`·`deadline`. 칸마다 `{ value, note }` |
| `competencies` | 연결하기 좋은 경험. 역량 3개까지 `{ name, quote, description, experiences }`, 역량마다 경험 3개까지 |

- `value`가 `null`이면 공고에서 확인할 수 없는 값이며 화면은 '공고에 명시 없음'으로 그립니다. `note`는 짧은 보충이고 없으면 `null`입니다.
- `quote`는 그 역량을 요구하는 공고 문장입니다. AI 서버가 제목과 본문 여덟 칸에서 찾을 수 있는 문장만 보내므로, 상세 응답의 본문 칸에서 그대로 찾을 수 있습니다.
- 관리자 상세(`GET /api/v1/admin/jobs/{jobId}`)도 같은 칸의 `analysis`를 싣지만, 사용자 상세와 달리 본문 해시가 달라도 저장된 분석을 주고 `analysisCurrent`(boolean)로 지금 본문으로 만든 것인지 알립니다. 운영자는 "분석이 낡아 다시 분석을 기다린다"는 사실도 봐야 하기 때문입니다. 분석이 없거나 저장된 내용을 읽지 못하면 `analysis`는 `null`, `analysisCurrent`는 `false`입니다. `analysisEditedAt`은 운영자가 고친 분석이면 고친 일시이고 AI 서버 분석이면 `null`입니다([REST API 설계의 관리자 채용공고 공고 분석 수정](rest-api-design.md#관리자-채용공고-공고-분석-수정))(2026-11-04, LC-3567). 관리자 API는 사용자 API와 응답 클래스를 공유하지 않으므로 OpenAPI 스키마 이름은 AI 서버 저장 요청과 같은 `Analysis`입니다.

### 지표

채용공고와 부트캠프의 목록·상세 응답은 `viewCount`, `bookmarkCount`, `commentCount`를 포함합니다. 세 값은 `job_metrics`, `bootcamp_metrics`가 소유하며 지표 행이 아직 없으면 `0`으로 응답합니다. 댓글 기능은 아직 없어 `commentCount`는 항상 `0`입니다. 달력 응답은 카드에 필요한 필드만 두므로 지표를 추가하지 않습니다.

목록 조회는 공고·부트캠프 식별자 목록으로 지표를 한 번에 읽어 N+1을 만들지 않습니다.

상세 조회 GET은 조회 수를 올리지 않습니다. 목록·상세를 읽거나 HTML을 가져가는 것만으로는 `viewCount`가 변하지 않습니다(2026-11-24, LC-3664, 리뷰 상태: 팀 리뷰 필요). 조회 수는 브라우저가 상세를 열 때 보내는 조회 이벤트(`POST /api/v1/events`의 `VIEW`)를 저장하면서 올립니다. 대상 종류는 채용공고·부트캠프·취준고민·사이드 스터디 모집글이고, 지금 사용자에게 보이는 글만 셉니다. 같은 방문자(회원이면 회원 식별자)가 같은 대상을 직전 조회로부터 1분 안에 다시 연 것은 올리지 않으며, 봇·요청 제한에 막힌 요청도 올리지 않습니다. 이 규칙은 광고 성과 리포트의 상세 조회수와 같습니다. 이벤트 수집 서비스는 조회 수를 직접 올리지 않고 `JobViewedEvent`, `BootcampViewedEvent`, `ConcernViewedEvent`, `RecruitmentPostViewedEvent`로 조회 사실만 발행하고, 실제 증가는 지표 전용 실행기에서 비동기로 처리하므로 **이벤트를 보낸 직후의 `viewCount`에는 이번 조회가 반영되지 않습니다.** 2026-11-24 이전에 쌓인 조회 수는 상세 GET마다 올린 값이라 그대로 두고 다시 계산하지 않습니다.

지표 실행기는 스레드를 하나만 두어 지표 기록이 DB 커넥션을 최대 1개만 점유하게 합니다. 지표는 조회 응답의 정확성에 필요하지 않으므로 기록이 실패하거나 대기 큐가 가득 차면 로그만 남기고 버립니다.

`bookmarkCount`도 Business Service가 직접 올리지 않고 `JobBookmarkChangedEvent`, `BootcampBookmarkChangedEvent`, `RecruitmentPostBookmarkChangedEvent`로 변경 사실만 발행합니다. 모집글도 같은 방식입니다. 수신자는 등록·해제를 구분하지 않고 활성 북마크를 다시 세므로 갱신을 한 번 놓쳐도 다음 변경에서 값이 스스로 복구됩니다.

북마크가 롤백되면 지표도 바뀌면 안 되므로 이 이벤트는 `AFTER_COMMIT`에만 처리합니다. 그 결과 북마크 직후 목록을 다시 조회하면 이전 `bookmarkCount`가 보일 수 있습니다. 사용자 본인의 `bookmarked` 상태는 북마크 행에서 직접 읽으므로 항상 정확합니다.

### 채용공고 원문 이동

`POST /api/v1/jobs/{jobId}/source-url-clicks`는 사용자가 공고 원문으로 이동하는 버튼을 눌렀다는 사실을 기록합니다. 이동할 주소는 상세 응답의 `sourceUrl`을 사용하며 이 API는 주소를 반환하지 않습니다.

기록은 사용자와 공고마다 한 행만 남기고 `source_url_clicks`의 `(target_type, target_id, user_id)` 유니크 제약으로 보장합니다. 채용공고와 부트캠프의 이동 기록은 이 테이블 하나에 종류(`target_type`)로 나눠 둡니다. 같은 사용자가 버튼을 다시 눌러도 실패로 만들지 않고 최초 기록을 유지한 채 200으로 응답합니다. 버튼이 항상 동작해야 하므로 북마크와 달리 409를 사용하지 않으며, 새 행이 생기지 않는 호출이 있어 201 대신 200과 `data: null`로 응답합니다.

북마크와 달리 취소할 수 있는 상태가 아니라 일어난 사실이므로 소프트 삭제 컬럼을 두지 않습니다.

### 부트캠프 지원 페이지 이동

`POST /api/v1/bootcamps/{bootcampId}/source-url-clicks`도 같은 계약을 사용합니다. 2026-10-06에 경로를 채용공고와 맞췄습니다(예전 경로 `application-url-clicks`). 이동할 주소는 상세 응답의 `applicationUrl`이며 이 API는 주소를 반환하지 않습니다.

채용공고는 원문(`sourceUrl`) 이동을 기록하지만 부트캠프는 외부 지원 페이지(`applicationUrl`) 이동을 기록합니다. 부트캠프에서 세어야 하는 것이 지원 전환이기 때문입니다. `applicationMethod`가 `EMAIL`이라 `applicationUrl`이 없는 부트캠프는 클라이언트가 이동 버튼을 띄우지 않으므로, 서버는 링크 유무를 따로 검사하지 않습니다. 원문(`sourceUrl`) 이동을 함께 세야 하면 그때 링크 종류를 구분하는 컬럼을 추가할지 검토합니다.

### 채용공고 북마크

일반 채용공고 목록과 상세 응답은 현재 사용자의 상태를 나타내는 `bookmarked`를 포함합니다. `GET /api/v1/job-bookmarks`는 게시 중인 미삭제 북마크 공고만 최근 북마크 순으로 반환하며 일반 목록과 같은 페이지 응답과 선택 필터·검색어를 사용합니다. 달력 응답도 날짜별 목록 카드에 북마크 표시가 있어 같은 방식으로 `bookmarked`를 채웁니다.

### 부트캠프 북마크

부트캠프도 같은 계약을 사용합니다. 목록과 상세 응답에 `bookmarked`를 포함하고, `GET /api/v1/bootcamp-bookmarks`는 지금 공개된 미삭제 북마크 부트캠프만 최근 북마크 순으로 반환하며, 일반 목록과 같은 선택 필터·검색어를 사용합니다. `recruitmentStatus`에 `DRAFT`를 보내면 일반 목록과 같이 400입니다.

공개 여부는 목록 조회와 같은 조건, 즉 `RECRUITING`·`CLOSED` 상태이면서 공개 기간 안에 있는지로 판단합니다. 북마크해 둔 부트캠프라도 공개가 끝나면 목록에서 빠지며, 이때도 해제는 계속 할 수 있도록 해제는 삭제 여부를 가리지 않고 조회합니다.

### 오늘의 공고

`GET /api/v1/jobs/today`는 운영자가 관리자 콘솔에서 고른 채용공고를 고른 순서대로 반환합니다. 페이지가 없으므로 `data`는 배열이고, 항목은 채용공고 목록 항목에 추천 문구 `recommendationTitle`·`recommendationDescription`을 더한 것입니다.

- 결정일: 2026-09-30 / 리뷰 상태: 팀 리뷰 필요
- 추천 문구는 카드에 굵게 보이는 제목(30자 이하)과 그 아래 설명(200자 이하, 2026-10-17 50자에서 늘림)이며 운영자가 공고를 고를 때 둘 다 적습니다. 오늘의 공고 카드에만 쓰는 운영 문구라 공고가 아니라 `today_jobs` 행에 둡니다. 같은 공고를 다시 고르면 문구도 다시 적습니다(2026-10-10 추가, 팀 리뷰 필요).
- 응답 항목은 목록 항목의 필드를 감싸지 않고 같은 높이에 펼칩니다. 클라이언트가 목록 카드와 같은 코드로 그리고 문구만 더하기 위해서입니다.
- 고른 공고는 `today_jobs`에 노출 순서와 함께 둡니다. 삭제되지 않은 행 전체가 지금의 오늘의 공고이며, 날짜별로 나누지 않습니다. 개수는 운영자가 정하고 서버는 제한하지 않습니다.
- 로그인 없이 조회할 수 있고, 토큰을 보내면 목록처럼 `bookmarked`를 채웁니다. 고른 공고가 없으면 빈 배열입니다.
- 사용자에게는 게시 중인 미삭제 공고만 보입니다. 고른 뒤에 숨기거나 삭제한 공고는 목록에 남아 있어도 응답에서 빠지고, 숨긴 공고를 다시 게시하면 다시 나옵니다.
- 마감 처리됐거나 모집 종료 일시가 지난 공고는 운영자가 뺄 때까지 그대로 나옵니다. 클라이언트는 `closedAt`·`recruitmentEndAt`으로 마감을 표시합니다. 마감 공고를 자동으로 뺄지는 **확인 필요**입니다.
- 관리자 조회 `GET /api/v1/admin/jobs/today`는 숨긴 공고도 운영자가 알아보고 뺄 수 있게 게시 상태와 무관하게 미삭제 공고를 고른 순서대로 주며, 항목은 관리자 채용공고 목록 항목(`visibility`, `recruitmentStatus` 포함)에 추천 문구를 더한 것입니다.
- 관리자 설정 `PUT /api/v1/admin/jobs/today`는 목록 전체를 `jobs`(공고 식별자와 추천 문구)로 바꾸고 바뀐 목록을 `data`로 돌려줍니다. 게시 상태는 가리지 않습니다. 고른 뒤에도 공고가 숨겨질 수 있어 노출 여부는 조회할 때 거르기 때문입니다.
  - `jobs`가 없거나 `null` 항목 또는 같은 공고가 두 번 들어 있으면 400 `BAD_REQUEST`이며 메시지는 `[jobs]`로 시작합니다(필드 자체가 없으면 기본 메시지).
  - 항목의 `jobId`가 양수가 아니거나 추천 문구가 비었거나 길이를 넘으면 400 `BAD_REQUEST`이며 메시지는 `[jobs[0].recommendationTitle]`처럼 항목 위치와 필드로 시작합니다.
  - 없거나 삭제된 공고가 하나라도 있으면 404 `JOB_NOT_FOUND`이고 기존 목록은 바뀌지 않습니다.
- 교체는 기존 행을 소프트 삭제하고 새 행을 넣습니다. 그래서 같은 공고의 지난 행이 여러 개 남고 유니크 제약을 두지 않습니다.
- 오늘의 공고 수신 이메일(`notificationEmail`)로 이 목록을 보내는 발송은 아직 없습니다. **미정**입니다.


### 홈 히어로 공고 수

`GET /api/v1/jobs/headline-count`는 홈 히어로의 "채용공고가 NN개 올라왔어요"에 쓰는 숫자를 `count`로, 그 숫자가 희망 직무에 맞춘 것인지를 `matchedWishJob`으로 줍니다(2026-11-06, LC-3580·LC-3581).

- 결정일: 2026-11-06 / 리뷰 상태: 팀 리뷰 필요
- 로그인 없이 조회할 수 있습니다. 토큰을 보내고 희망 직무를 직무로 옮길 수 있으면 이번 주(월요일 0시부터) 올라온 그 직무의 마감 전 공고 수이고 `matchedWishJob`은 `true`입니다. 옮기는 표는 [채용공고 직군·직무](#채용공고-직군직무)에 있습니다.
- 비로그인, 기업 회원, 희망 직무가 비었거나 옮길 직무가 없는 회원, 이번 주 맞는 공고가 0건인 회원은 오늘(0시부터) 올라온 마감 전 공고 수이고 `matchedWishJob`은 `false`입니다. 클라이언트는 이때 비로그인 문구를 씁니다.
- 0시와 월요일은 서비스 Clock 기준 `Asia/Seoul`입니다. 올라온 일시는 목록의 `registeredAt`과 같아 기업회원 공고는 처음 승인한 일시, 그 밖에는 등록 일시입니다.
- 마감 전 공고는 게시 중이고 미삭제이며 모집 상태가 `RECRUITING`이고 모집 종료 일시가 없거나 지나지 않은 공고입니다. 자동 마감 작업이 돌기 전이라 모집 중으로 저장돼 있어도 종료 일시가 지났으면 세지 않습니다(LC-3581).

### 기업회원 공고 우선 노출

채용공고 공개 목록(`GET /api/v1/jobs`)과 부트캠프 공개 목록(`GET /api/v1/bootcamps`)은 어느 정렬이든 기업회원이 비즈니스로 등록한(`source = COMPANY`) 마감 전 공고·과정을 맨 앞에 둡니다. 유료 광고 구좌가 나오기 전까지의 임시 혜택이라 운영자가 관리자 콘솔에서 전체로 끄거나 공고·과정마다 끕니다.

- 결정일: 2026-10-19(#99, 우선 노출), 2026-11-04(LC-3568, 켜고 끄는 설정), 2026-11-05(LC-3573, 공고별 설정) / 리뷰 상태: 팀 리뷰 필요
- 앞에 두려면 전체 설정이 켜져 있고 그 공고·과정의 `priority_exposed`도 참이어야 합니다. 전체 설정이 꺼지면 공고별 값과 관계없이 아무것도 앞에 두지 않습니다.
- 공고별 값은 `jobs.priority_exposed`·`bootcamps.priority_exposed`이며 등록할 때 참으로 시작하고, 칸을 더하기 전 공고도 참으로 채웠습니다. 그래서 배포만으로 순서가 바뀌지 않습니다. 관리자 부분 수정(`PATCH /api/v1/admin/jobs/{jobId}`, `PATCH /api/v1/admin/bootcamps/{bootcampId}`)의 `priorityExposed`로 바꾸고, 관리자 목록·상세 응답에 같은 이름으로 싣습니다. 기업회원 공고가 아닌 공고·과정도 값을 저장하고 보여 주지만 순서에는 영향이 없습니다.
- 공고별 값은 정렬 키(`list_sort_key`)가 아니라 우선 묶음을 고르는 조회 조건에서 봅니다. 그래서 바꾼 값은 다음 공개 목록 요청부터 보이고, 정렬 키를 다시 쓰는 벌크 갱신이 필요 없습니다. 우선 묶음은 기업회원 공고만큼 작으므로 조건이 하나 늘어도 나머지 공고를 인덱스 순서로 읽는 방식은 그대로입니다.
- 공고별 값만 끈 공고는 전체 설정을 끈 때와 같은 자리, 즉 정렬 키에서 AI 서버 공고와 같은 층의 등록일 자리로 갑니다. 부트캠프는 기업 연계 과정 뒤 다른 과정 사이로 갑니다.
- 마감 전은 마감 처리되지 않았고 모집 종료 일시가 없거나 지나지 않은 것입니다. 자동 마감 작업은 매시 돌므로 그 사이에 종료 일시가 지난 공고도 바로 뺍니다.
- 앞에 둔 묶음과 나머지 안에서는 고른 정렬을 따르고, 부트캠프는 앞에 둔 묶음 다음에 기업 연계 과정을 둡니다. 북마크·달력·인기 공고·관리자 목록에는 적용하지 않습니다.
- 채용공고는 우선 여부를 정렬식으로 앞에 두면 정렬 키 인덱스를 타지 못하므로, 우선 공고 수를 세고 두 묶음을 따로 읽어 이어 붙입니다. 부트캠프는 정렬식 맨 앞에 둡니다.
- 켜짐 여부는 `company_content_priorities`의 식별자 1인 한 행이며 행이 없으면 켜짐입니다. 식별자를 고정해 두 요청이 함께 처음 저장해도 행이 둘 생기지 않습니다. 사용자 API가 목록 요청마다 읽으므로 바꾼 값은 다음 요청부터 보입니다.
- 사용자 API는 설정을 읽지 못하면(테이블이 없을 때 등) 켜짐으로 보고 오류 로그를 남겨 공개 목록을 계속 보입니다. 관리자 API는 같은 오류를 그대로 500으로 돌려줍니다. 바꾸는 API는 [REST API 설계](rest-api-design.md#기업회원-공고-우선-노출)에 있습니다.
- 끄면 채용공고는 묶음을 나누지 않고 한 번에 읽고, 부트캠프는 기업 연계 과정만 먼저 둡니다. 기업회원 공고는 정렬 키에서 AI 서버 공고와 같은 층이므로 최신순에서 등록일 기준으로 섞이고, 같은 날 고용24 공고보다는 앞에 둡니다.
- 정렬 키의 기업회원 공고 등록일은 공고를 만든 날(`created_at`)이며 검수 승인일이 아닙니다. 승인이 며칠 늦은 공고는 끈 상태의 최신순에서 만든 날 자리에 놓입니다. 사용자 API 공고 응답의 등록 일시(`registeredAt`)는 2026-11-05부터 처음 승인한 일시(`jobs.first_approved_at`)라, 이런 공고는 순서와 표시 날짜가 어긋날 수 있습니다([채용공고 상세 내용](#채용공고-상세-내용)의 **확인 필요** 참고).

### 추천 렛츠커리어 챌린지

`GET /api/v1/recommended-challenges`는 렛츠커리어에서 모집 중인 챌린지를 최대 3개 반환합니다. 페이지가 없으므로 `data`는 배열입니다.

- 결정일: 2026-09-28 / 리뷰 상태: 팀 리뷰 필요
- 챌린지는 렛츠커리어가 소유하고 신청도 렛츠커리어에서 합니다. 오공고는 저장하지 않고 요청마다 렛츠커리어 내부 API(`/api/v1/internal/challenges/recommend`)를 불러 그대로 보여줍니다. 몇 개를 어떻게 고를지도 렛츠커리어가 정합니다. 지금은 무작위이며, 사용자에 맞춘 추천으로 바뀌어도 이 계약은 그대로입니다.
- 프론트가 렛츠커리어를 직접 부르지 않는 이유는 로그인 이후 프론트가 오공고 토큰만 쓰기 때문입니다([인증](authentication.md#1-먼저-알아야-할-결정)). 사용자에 맞춘 추천에는 누구인지가 필요한데, 오공고 토큰으로는 렛츠커리어가 사용자를 알 수 없습니다.
- 로그인하면 `users.letscareer_user_id`를 함께 넘깁니다. 기업 회원은 렛츠커리어 계정이 없어 비로그인과 같이 보냅니다.
- 렛츠커리어가 응답하지 않거나 오류를 주면 **오류 대신 빈 배열과 200**으로 응답합니다. 추천은 화면의 한 구역이라 렛츠커리어 장애가 오공고 화면을 깨면 안 됩니다. 클라이언트는 빈 배열이면 구역을 숨깁니다.
- 식별자나 제목이 없는 항목은 카드를 그릴 수 없어 뺍니다.
- 응답 항목은 `challengeId`, `title`, `shortDescription`, `thumbnailUrl`, 모집 기간(`recruitmentStartAt`·`recruitmentEndAt`), 진행 기간(`programStartAt`·`programEndAt`)입니다. 렛츠커리어 챌린지 상세 주소는 담지 않으며, `challengeId`로 어느 주소를 만들지는 **확인 필요**입니다.
- 렛츠커리어 호출은 트랜잭션 밖에서 하고, 로그인 교환과 같은 클라이언트 설정(연결 2초·읽기 5초)을 씁니다.

### 채용공고별 렛츠커리어 콘텐츠 추천

`GET /api/v1/jobs/{jobId}/recommended-lets-career-contents`는 게시 중인 채용공고에 맞는 렛츠커리어 프로그램·무료 자료집·블로그를 섞어 3개 반환합니다. 페이지가 없으므로 `data`는 배열입니다. 렛츠커리어 콘텐츠 사본이 비어 있을 때만 빈 배열이며 그때 클라이언트는 구역을 숨깁니다. 없거나 게시 중이 아닌 공고는 404 `JOB_NOT_FOUND`입니다.

- 결정일: 2026-10-09 / 리뷰 상태: 팀 리뷰 필요
- 콘텐츠는 렛츠커리어가 소유합니다. 사용자 API가 매시 렛츠커리어 내부 API(`/api/v1/internal/catalog`)의 목록으로 사본(`lets_career_contents`)을 덮어쓰고([스케줄 작업](scheduling.md)의 `letsCareerContentSync`), 목록에서 빠진 콘텐츠는 지운 것으로 표시합니다. 그래서 요청마다 렛츠커리어를 부르지 않으며 렛츠커리어 장애가 이 API를 실패시키지 않습니다. 받은 목록이 비어 있으면 덮어쓰지 않습니다.
- 사본마다 AI 서버가 직군·직무·준비 단계 태그를 붙입니다([AI 서버 렛츠커리어 콘텐츠 태그](rest-api-design.md#ai-서버-렛츠커리어-콘텐츠-태그)). 태그가 없거나 태그한 뒤 내용이 바뀐 콘텐츠는 추천하지 않습니다.
- 고르는 규칙은 사용자 API의 `LetsCareerContentRecommendPolicy`이고, 점수 값은 운영자가 관리자 API(`GET`·`PUT /api/v1/admin/lets-career-content-recommend-weights`)로 바꿉니다. 값은 `lets_career_content_recommend_settings` 한 행에 두며 없으면 기본값을 씁니다. 아래 괄호 안이 기본값입니다(2026-10-10 로컬 공고로 비교해 공고마다 프로그램이 보통 1~2개 섞이도록 정함).
  - 모집 기간이 아닌 콘텐츠와 다른 직군 전용 콘텐츠는 뺍니다. 직군·직무 태그가 없는 콘텐츠는 모든 공고에 나올 수 있습니다.
  - 콘텐츠 직군 태그는 다섯 직군(IT·개발, 마케팅·광고, 영업, HR·총무, 기획·전략)만 씁니다(`LetsCareerContentFieldGroup`). 같은 날 직군을 합쳐 AI·데이터 같은 직무의 공고도 이 다섯 직군에 속합니다([채용공고 직군·직무](#채용공고-직군직무)). 나머지 직군(게임, 법률 등)의 공고는 직군 태그가 없는 콘텐츠만 받습니다.
  - 직무가 같으면(+5), 직군이 같으면(+3), 공고가 요구하는 준비 단계와 겹치면 하나에(+2, 최대 두 개) 더합니다.
  - 이 합이 0보다 크면 갈래 가산점을 더합니다: 프로그램(+2), 자료집(+1), 블로그(0). 블로그가 가장 많아 가산점이 없으면 블로그가 자리를 차지하고, 공고와 하나도 맞지 않는 콘텐츠는 가산점만으로 올라오지 않습니다. 준비 단계는 공고 분석의 제출 서류·자소서·전형 칸과 본문의 전형 절차·채용 안내사항에서 찾고(자기소개서·이력서·포트폴리오·면접·인적성 등), 인턴·일경험 공고는 인턴, 경력 전용이 아닌 공고는 취업 준비 시작을 더합니다.
  - 점수가 같으면 공고 식별자로 섞은 순서를 씁니다. 같은 공고는 다시 열어도 같은 결과이고, 같은 직무의 다른 공고끼리는 다른 콘텐츠가 섞여 나옵니다.
  - 한 갈래(프로그램·자료집·블로그)는 정한 개수(2)까지 고르고, 모자라면 남은 것으로 채웁니다.
  - 그래도 3개가 안 되면(태그가 없거나 다른 직군 전용이라 뺀 경우) 모집 기간인 콘텐츠로 채워 **늘 3개**를 돌려줍니다. 태그가 없는 콘텐츠를 먼저, 다른 직군 전용 콘텐츠를 나중에 씁니다(2026-10-13 결정). 렛츠커리어 콘텐츠가 3개보다 적을 때만 3개보다 적습니다.
- 응답 항목은 `kind`(`LetsCareerContentKind`), `letsCareerContentId`, `title`, `description`, `thumbnailUrl`, `url`, 모집 기간(`recruitmentStartAt`·`recruitmentEndAt`)입니다. `url`은 렛츠커리어 웹 상세 주소이며 카드를 누르면 그대로 이동합니다. 도메인은 운영 주소(`https://www.letscareer.co.kr`)로 코드에 둡니다.
- 사용자에 맞춘 추천(렛츠커리어 희망 직무 등)은 아직 넣지 않았습니다. 기존 `GET /api/v1/recommended-challenges`는 프런트가 옮기는 동안 남겨 둡니다. 제거 시점은 **확인 필요**입니다.

### B2B 광고 문의

`POST /api/v1/advertisement-inquiries`는 기업 담당자가 남긴 광고 문의를 `advertisement_inquiries`에 저장한 뒤 영업 슬랙 채널과 담당자 확인 메일로 알립니다.

- 결정일: 2026-10-27 (LC-3514) / 리뷰 상태: 팀 리뷰 필요
- 제출할 때마다 새 행이 생기므로 201과 `data.id`로 응답합니다. 2026-10-27까지는 저장하지 않고 슬랙으로만 전달해 200과 `data: null`로 응답했습니다.
- 로그인 없이 보낼 수 있고 토큰이 선택입니다. 토큰이 있으면 그 회원의 현재 역할로 회원 구분(`COMPANY`·`USER`, 멘토·관리자는 `USER`)과 회원 식별자를 함께 저장하고, 토큰이 없거나 유효하지 않으면 `GUEST`로 저장합니다. 요청 본문의 회원 구분·회원 식별자는 받지 않습니다.
- 캠페인 코드는 서버가 정합니다. 지금 이 API를 부르는 진입 페이지는 `/biz` 하나라 `launch_free_promo`로 저장합니다.
- 유입 경로(`inflowChannel`)는 저장할 때 `utmSource`와 `referrer`로 한 번 판정해 함께 저장합니다(`AdvertisementInquiryInflowChannel.classify`). 판정에 쓴 원본 값도 그대로 남깁니다.
- 회사명 입력 방식(`companyNameSource`)은 회사명 검색에서 골랐으면 `SEARCH`, 기업 회원 정보로 채웠으면 `MEMBER_PROFILE`, 직접 입력했으면 `MANUAL`이고 선택입니다. 보내지 않으면 `MANUAL`로 저장합니다. 검증 수단이 아니라 영업이 표기를 정리할 행을 고르는 표시라 보낸 값을 그대로 믿습니다(2026-10-28).
- 직함·채용 직무명·공고 링크·마케팅 동의·유입 원본 필드는 선택입니다. 이 필드가 생기기 전의 폼(`apps/launch-notice`)이 이전될 때까지 같은 API를 부르기 때문입니다. 마케팅 동의를 보내지 않으면 동의하지 않은 것으로 저장합니다.
- 슬랙 알림은 저장한 뒤 동기로 보내고, 실패하면 `error` 로그만 남기고 성공으로 응답합니다. 문의는 저장돼 어드민에서 다시 볼 수 있으므로 알림 실패로 접수를 실패로 만들 이유가 없습니다. 이전의 503 `ADVERTISEMENT_INQUIRY_NOTIFICATION_FAILED`는 없앴습니다.
- 저장은 한 행이라 유스케이스에 트랜잭션을 열지 않습니다. 열면 슬랙 응답을 기다리는 동안 커넥션을 붙잡고 커밋 전에 알림이 나갑니다.

관리자 콘솔은 `GET /api/v1/admin/advertisement-inquiries`로 목록을 봅니다. 최근에 들어온 순(`id DESC`)이고 정렬은 고를 수 없으며, 항목에 문의의 모든 값(유입 원본 포함)과 처리 상태·메모·접수 일시(`registeredAt`)를 싣습니다. 카드에 모든 값을 보이므로 상세 조회는 두지 않습니다. 접수 기간 `createdFrom`·`createdTo`(`YYYY-MM-DD`)는 두 날짜를 모두 포함하고, 시작일이 종료일보다 늦으면 400 `BAD_REQUEST`이며 메시지는 `[createdFrom]`으로 시작합니다. 처리 상태 `status`는 `status=RECEIVED&status=CONTACTED&status=EXECUTED`처럼 여러 번 보내 그중 하나인 문의를 고릅니다(2026-10-28, LC-3525). 콘솔의 `광고 문의` 탭은 반려 외의 세 상태를, `반려한 문의` 탭은 `status=REJECTED`를 보냅니다. 반려 제외 전용 파라미터는 두지 않습니다. 값을 하나만 보내면 이전과 같습니다. 현재 조건의 건수는 `pageInfo.totalElements`입니다.

메뉴 숫자용 `GET /api/v1/admin/advertisement-inquiries/today-count`는 `{ "count": 3 }`만 줍니다. 한국 시간 오늘 0시부터 들어온 문의 중 반려(`REJECTED`)하지 않은 문의 수이며 문의 유형은 가리지 않습니다. 반려로 바꾸면 바로 줄고, 접수·연락함·집행 완료 사이를 오가면 그대로입니다(2026-10-28 변경, LC-3525. 이전에는 처리 상태를 가리지 않았습니다). 목록을 크기 1로 불러 총 건수를 쓰면 클라이언트가 시간대까지 맞춰 기간을 보내야 해서 따로 둡니다.

슬랙 알림과 함께 문의를 남긴 담당자에게 접수 확인 메일을 보냅니다. 이 메일은 실패해도 접수를 되돌리지 않고 `warn` 로그만 남깁니다. 슬랙 알림이 실패해도 메일은 보냅니다.

메일은 응답의 정확성에 필요하지 않고 SMTP 응답이 늦어질 수 있어 전용 실행기에서 비동기로 보냅니다. 지표 실행기는 스레드가 하나뿐이고 큐가 차면 버리도록 되어 있어 함께 쓰지 않습니다. 확인 메일은 버리면 담당자가 접수 여부를 알 수 없으므로 큐가 차면 호출한 스레드가 직접 보냅니다. 공통 발신 주소(`ogonggo.mail.from`)가 비어 있으면 발송을 건너뜁니다.

**확인 필요:** 외부 알림 연동(슬랙·메일 등)의 배치, 실패 처리, 동기·비동기 선택, 메일 본문과 발신 주소 관리는 아직 팀 규칙으로 문서화되어 있지 않습니다. 위 내용은 이 엔드포인트의 응답 계약을 설명한 것이며 팀 규칙으로 확정된 것이 아닙니다. 현재 SMTP는 렛츠커리어와 같은 SES 계정과 발신 주소(`official@letscareer.co.kr`)를 함께 쓰고 있어, 오공고 전용 발신 도메인이 필요한지도 함께 확인이 필요합니다.

### 회사명 검색

`GET /api/v1/company-names?keyword=`는 `keyword`를 포함하는 회사명을 최대 10개 문자열 배열로 반환합니다. 페이지가 없으므로 `data`는 배열입니다.

- 결정일: 2026-10-28 (LC-3514) / 리뷰 상태: 팀 리뷰 필요
- 찾는 곳은 삭제되지 않은 채용공고(마감·비노출 포함)의 `jobs.company_name`, 삭제되지 않은 부트캠프(마감 포함)의 `bootcamps.company_name`, 기업 회원의 `company_profiles.organization_name`입니다. 앞뒤 공백만 다듬어 같은 이름을 하나로 합치고 `(주)`를 지우는 식의 정규화는 하지 않습니다. 광고 문의에 직접 입력한 회사명은 확인되지 않은 이름이라 넣지 않습니다.
- 대소문자를 가리지 않는 부분 일치입니다. 검색어로 시작하는 이름이 먼저, 그다음 포함하는 이름이고 같은 묶음 안에서는 짧은 이름, 이름 순입니다.
- `keyword`는 앞뒤 공백을 지우고 찾으며 50자 이하입니다. 보내지 않거나 비면 빈 배열이고, 50자를 넘으면 400 `BAD_REQUEST`입니다. 목록 검색어(2자 이상)와 달리 1자부터 찾습니다. 폼이 한 글자부터 후보를 띄우기 때문입니다.
- 세 테이블을 `like '%검색어%'`로 훑어 인덱스를 쓰지 못합니다. 테이블마다 같은 순서로 앞의 10개만 가져와 합칩니다. 운영 데이터에서 응답 시간을 재고 느리면 그때 이름 목록 테이블이나 캐시를 검토합니다.

### 서비스 개선 의견

`POST /api/v1/service-feedbacks`는 사용자의 서비스 개선 의견을 `service_feedbacks`에 저장합니다.

- 결정일: 2026-09-28 / 리뷰 상태: 팀 리뷰 필요
- 두 문항 `satisfaction`, `improvement`는 모두 선택이지만 하나 이상은 채워야 합니다. 공백만 있는 문항은 비운 것으로 보고 `null`로 저장합니다. 두 문항이 모두 비면 400 `BAD_REQUEST`이며 메시지는 `[satisfaction]`으로 시작합니다.
- 각 문항은 1000자 이하이며 넘으면 해당 필드명으로 400 `BAD_REQUEST`입니다.
- 제출한 의견은 고치거나 지우는 기능이 없어 소프트 삭제 칼럼을 두지 않습니다.
- 관리자 목록 `GET /api/v1/admin/service-feedbacks`는 필터·정렬 없이 최근에 남긴 순(`id DESC`)으로 주며, 항목은 `id`, `userId`(비로그인이면 `null`), `userName`, `userNickname`, `userEmail`, `satisfaction`, `improvement`, `registeredAt`입니다. 작성자 이름·닉네임·이메일은 사용자 프로필(`UserProfile`)에서 가져오며, 비로그인 작성이거나 프로필이 없으면 `null`입니다.

### 기능 플래그

`GET /api/v1/feature-flags`(사용자 API)는 페이지네이션 없이 모든 플래그를 key 순으로 `items`에 담아 돌려줍니다(결정일: 2026-11-24, LC-3660 / 리뷰 상태: 팀 리뷰 필요). 플래그는 몇 개 안 되고 화면이 한 번에 모두 읽기 때문입니다.

```json
{
  "status": 200,
  "message": "요청이 성공했습니다.",
  "data": {
    "items": [{ "key": "ad_report_cost_efficiency", "enabled": true }]
  }
}
```

- 항목은 `key`와 `enabled`뿐입니다. 설명과 변경자는 내리지 않습니다.
- 플래그가 하나도 없으면 `items`는 빈 배열입니다.
- 관리자 콘솔 목록(`GET /api/v1/admin/feature-flags`)도 같은 모양이며 항목에 `description`, `updatedAt`, `updatedBy`(바꾼 적이 없으면 `null`)가 더해집니다. 켜고 끄는 `PATCH /api/v1/admin/feature-flags/{key}`는 200과 `data: null`입니다.

### 영업 리드

관리자 콘솔 리드·고객사(결정일: 2026-11-30, LC-3686, 리드·고객사 통합 2026-12-07, LC-3705 / 리뷰 상태: 팀 리뷰 필요). 경로와 상태 코드는 [REST API 설계의 영업 리드](rest-api-design.md#영업-리드)에 있습니다.

- 목록 `GET /api/v1/admin/sales-leads`는 콘솔 공통 `PageResponse`이고 등록 역순(`id DESC`)이며 `sort`는 받지 않습니다. 필터는 `kind`(`SalesLeadKind`), `stageOptionId`(단계 옵션 id), `categoryOptionId`(카테고리 옵션 id), `managerUserId`, `memberStatus`, `joined`(참·거짓), `hasActiveDeal`(참·거짓)이고, 검색어 `keyword`는 회사명·담당자 이름·이메일·추가 연락수단 값(지우지 않은 줄)을 대소문자 없이 부분 일치로 보며 숫자·하이픈·공백·`+`만인 검색어는 전화번호도 숫자만 견줍니다.
- 항목은 `{ id, kind, companyName, name, title, additionalContacts, email, phone, source, category, websiteUrl, businessNumber, stage, manager, memberStatus, joined, latestActiveDeal, activeDealCount, totalPaymentAmount, lastContactedDate, nextScheduledNote, registeredAt, updatedAt }`입니다. `additionalContacts`는 추가 연락수단 `[{ channel: { id, name }, value }]`이고 저장한 순서이며 없으면 빈 배열입니다. 2026-12-07(LC-3706)에 `contact`와 `contactChannel`을 이것으로 바꿨습니다. `stage`·`source`(첫 연락 수단)·`category`(카테고리)는 세일즈 옵션 `{ id, name }`(첫 연락 수단·카테고리는 없으면 `null`. 카테고리는 2026-12-07 LC-3706 전에 enum `SalesLeadCategory`였습니다), `manager`는 `{ userId, name }`(이름은 프로필 이름 또는 닉네임), `lastContactedDate`는 삭제되지 않은 타임라인 메모 중 가장 늦은 날(없으면 `null`), `nextScheduledNote`는 `{ id, date, content }`(오늘 이후 가장 이른 예정 메모, 없으면 `null`)입니다. 메모·타임라인은 싣지 않습니다.
- `memberStatus`는 화면의 "오공고 회원 연결"입니다. 연결이 있으면 `LINKED`, 없으면 사람 후보가 있을 때 `CANDIDATE`, 회사 후보만 있을 때 `COMPANY_CANDIDATE`, 그 밖은 `NONE`입니다.
- `joined`(오공고 가입)는 연결한 회원이 있거나, 법인 표기·공백을 뺀 회사명이 같은 기업 회원이 있으면 `true`입니다. 탈퇴 회원은 보지 않습니다. 회사 기준이라 사람 기준인 `memberStatus`와 다릅니다.
- 딜과 거래액은 사람 기준입니다(2026-12-01 결정). 그 행에 연결한 오공고 회원이 신청한 계약(`advertisement_contract.user_id`)만 이 사람의 계약으로 봅니다. 연결 회원이 없으면 계약이 없고, 계약 담당자 이메일만 같은 계약은 붙이지 않습니다(2026-12-07, LC-3708. 그 전에는 이메일 칸이 같아도 붙였습니다). 구분과 상관없어 리드라도 연결 회원의 계약이 보입니다. 진행 중 딜은 그중 유료 계약(광고 신청 `APPLICATION_FORM`, 어드민 등록 `ADMIN`)의 신청(`REQUESTED`)·협의 중(`NEGOTIATING`)이고, 계약은 `{ contractId, recruitmentTitle, status, source, budgetAmount, paymentAmount, startDate, endDate, productCount, registeredAt }`입니다. `source`(`APPLICATION_FORM` 광고 신청·`COMPANY_POSTING` 비즈니스 공고 등록·`ADMIN` 어드민 등록)와 `startDate`·`endDate`(상품 게시 기간 중 가장 이른 시작·가장 늦은 종료, 기간이 정해진 상품이 없으면 `null`)·`productCount`(계약 상품 수)는 [세일즈 보드](#세일즈-보드) 카드의 `contract`와 같은 이름·뜻입니다(2026-12-07, LC-3708). `latestActiveDeal`은 가장 최근 진행 중 딜, `totalPaymentAmount`는 유료 계약 중 승인 계약(승인 `APPROVED`·진행 중 `IN_PROGRESS`·완료 `COMPLETED`, 진행 중·완료는 2026-12-14 LC-3740부터)의 `paymentAmount` 합(원)입니다. 어드민 등록 계약은 승인으로 시작하므로 만들자마자 거래액에 들어가고, 상태를 신청·협의 중으로 바꾸면 진행 중 딜이 됩니다(2026-12-11, LC-3730). 세일즈 보드 매출(결제 완료인 계약의 금액, 화면이 셈)과는 따로 셉니다. 딜은 2026-12-14(LC-3740)부터 금액·결제를 갖지 않습니다. 비즈니스 공고 등록(`COMPANY_POSTING`) 계약은 공고 검수를 따라 신청·승인이 되지만 딜도 거래액도 아니며 `advertisementContracts`에만 담깁니다(2026-12-07, LC-3708). `hasActiveDeal` 필터와 필터 칩의 `activeDeal`도 이 진행 중 딜로 셉니다.
- 필터 칩 `GET /api/v1/admin/sales-leads/filter-counts`는 `{ "total": 18, "joined": 11, "notJoined": 7, "activeDeal": 6, "candidate": 3, "companyCandidate": 1 }`이고 `kind`·`stageOptionId`·`keyword`·`managerUserId`만 받습니다. 칩 자체의 조건(`memberStatus`·`joined`·`hasActiveDeal`)은 받지 않습니다. `candidate`·`companyCandidate`는 연결하지 않은 행 중 사람 후보가 있는 수와 회사 후보만 있는 수입니다.
- 단계 탭 숫자 `GET /api/v1/admin/sales-leads/stage-counts`는 `{ "total": 9, "counts": [{ "stageOptionId": 1, "name": "시작 전", "count": 2 }] }` 모양입니다. 목록과 같은 조건 중 `stageOptionId`만 받지 않습니다. `counts`는 지우지 않은 단계 옵션 전부를 옵션 순서대로 담고 행이 없는 단계는 0입니다.
- 세일즈 상세·추가·수정·단계 변경·구분 바꾸기·회원 연결·후보 아님 응답은 같은 모양이며 목록 항목에 `memo`, `customFields`, `timelineNotes`, `advertisementContracts`(모든 상태의 이 사람 계약, 등록 역순), `activeDeals`(등록 역순), `sameCompanyPeople`, `linkedMember`, `memberCandidates`, `companyCandidates`를 더합니다. `sameCompanyPeople`은 법인 표기·공백을 뺀 회사명이 같은 다른 행 `{ id, kind, name, title }`(구분 무관, 등록 역순)입니다. 회원은 `{ userId, email, status, organizationName, managerName }`이고 후보는 `{ member, reasons }`입니다. `reasons`는 `EMAIL`·`NAME_AND_COMPANY`·`EMAIL_DOMAIN`·`BUSINESS_NUMBER` 중 맞은 근거를 정의 순서로 담습니다. 연결이 있으면 두 후보 목록은 비어 있습니다. 2026-12-07에 응답의 `targetType`을 없앴습니다. `customFields`는 [세일즈 보드](#세일즈-보드) 목록 표의 사용자 속성 값으로 키가 속성 id인 객체이고 없으면 `{}`입니다(2026-12-08, LC-3712). 속성을 지우거나 타입을 바꿔도 남은 값은 그대로 오므로, 화면은 정의에 없거나 타입이 맞지 않는 값을 빈 값으로 봅니다. 사용자 속성 값 합치기 `PATCH .../custom-fields`는 200과 `{ salesLeadId, customFields }`입니다.
- 타임라인 메모(`timelineNotes`)는 날짜가 늦은 순(같으면 나중에 쓴 순)이며 `{ id, type, date, channels, content, fromStage, toStage, author, salesDealId, salesDealName, registeredAt, updatedAt }`입니다. `channels`는 메모 채널 옵션 `[{ id, name }]`이고 옵션 순서, `fromStage`·`toStage`는 상태변경 메모만 있고 그때 단계 이름 글자입니다. 2026-12-07 전 메모는 마이그레이션에서 enum 이름을 그때 화면 이름으로 바꿨고, 단계 이름을 바꿔도 옛 메모는 그대로입니다. `author`는 `{ userId, name }`이고 컨택 기록에서 옮긴 메모는 `null`입니다. `salesDealId`·`salesDealName`은 붙은 딜과 붙일 때의 딜 이름이고 없으면 `null`입니다(2026-12-09, LC-3721). 메모 추가는 201, 수정은 200과 메모 하나를, 삭제는 200과 `data: null`을 돌려줍니다.
- 추가는 201, 연결 끊기와 삭제는 200과 `data: null`입니다. 여러 건 삭제 `POST /api/v1/admin/sales-leads/deletions`는 200과 `{ deletedCount, skippedCount }`(없거나 이미 지운 식별자 수)입니다(2026-12-07, LC-3707).
- 담당자 이름(`name`)은 회사만 있는 행이면 `null`입니다. 이메일은 `email`, 전화는 `phone`, 그 밖의 연락처(링크드인 프로필 URL 등)는 `additionalContacts`입니다.

리드에 없는 비즈니스 회원(2026-12-07, LC-3707):

- 목록 `GET /api/v1/admin/sales-leads/unlinked-company-members`는 콘솔 공통 `PageResponse`이고 가입 역순(같으면 회원 id 역순)입니다. 항목은 `{ userId, email, organizationName, managerName, managerTitle, managerPhone, notificationEmail, homepageUrl, businessNumber, joinedAt, similarSalesLeadId }`입니다. `email`은 로그인 이메일, 기업 정보가 없는 계정이면 기업 칸이 `null`입니다. `keyword`는 기업명·담당자 이름·로그인 이메일·수신 이메일을 대소문자 없이 부분 일치로 봅니다. `pageInfo.totalElements`가 화면의 `리드에 없는 비즈니스 회원 N`입니다.
- `similarSalesLeadId`는 회원과 연결되지 않은 지우지 않은 행 중 같은 사람(CSV 가져오기의 규칙)인 가장 먼저 등록된 행이고 없으면 `null`입니다. 회원 쪽 값은 이메일=수신 이메일(없으면 로그인 이메일), 회사=기업명, 이름=담당자 이름이고, 맞는 행이 없으면 로그인 이메일로 한 번 더 찾습니다.
- 옮기기 `POST /api/v1/admin/sales-leads/member-imports`는 200과 `{ createdCount, linkedCount, skippedCount }`입니다. 새 리드는 회사명=기업명, 이름=담당자 이름, 직함=담당자 직책, 이메일=수신 이메일(없거나 255자를 넘으면 로그인 이메일), 전화=담당자 연락처, 웹사이트=홈페이지, 사업자등록번호이고 구분 리드, 단계 시작 전, 첫 연락 수단·카테고리·추가 연락수단은 비웁니다. 리드 칸보다 긴 이름은 자릅니다. 한 요청에서 두 회원이 한 비슷한 행에 맞으면 앞 회원만 그 행에 잇고 뒤 회원은 새로 만듭니다.

CSV 업로드 `POST /api/v1/admin/sales-leads/csv-import`의 양식입니다. 한 행이 리드·고객사 한 명이고 첫 줄은 열 이름이며 순서는 자유, 없는 열은 빈 값입니다. 양식에 없는 열 이름이나 같은 열이 두 번 있으면 오타를 잡으려고 파일 전체를 거절합니다.

| 열 이름 | 들어가는 곳 | 값 규칙 |
| --- | --- | --- |
| 회사명 | `companyName` | 필수, 150자 이하 |
| 이름 | `name` | 50자 이하 |
| 직함 | `title` | 50자 이하 |
| 추가 연락수단 | 추가 연락수단 한 줄의 종류 | 지우지 않은 추가 연락수단 옵션의 이름과 같아야 함. 예전 열 이름 `연락 채널`도 이 열로 읽음. 비고 추가 연락처만 있으면 `기타` |
| 추가 연락처 | 추가 연락수단 한 줄의 값 | 255자 이하. 비면 그 행의 줄을 만들지 않음(추가 연락수단만 있으면 버림). 예전 열 이름 `연락처`도 이 열로 읽음. 중복 판정에 씀 |
| 이메일 | `email` | 255자 이하. 중복 판정에 씀 |
| 전화 | `phone` | 20자 이하 |
| 구분 | `kind` | `리드`·`고객사`(또는 `LEAD`·`CUSTOMER`), 비우면 리드 |
| 첫 연락 수단 | `sourceOptionId` | 지우지 않은 첫 연락 수단 옵션의 이름과 같아야 함. 예전 열 이름 `출처`도 이 열로 읽고, 둘 다 있으면 같은 열이 두 번 있는 것으로 거절 |
| 카테고리 | `categoryOptionId` | 지우지 않은 카테고리 옵션의 이름과 같아야 함. 예전 enum 이름 `EDUCATION_PLATFORM`(교육 플랫폼)·`ETC`(기타)도 받음(대소문자 무시) |
| 웹사이트 | `websiteUrl` | 2048자 이하 |
| 사업자등록번호 | `businessNumber` | 20자 이하, 받은 그대로 |
| 단계 | `stageOptionId` | 지우지 않은 단계 옵션의 이름과 같아야 함(앞뒤 공백 제외). 비우면 고정 첫 단계(`시작 전`) |
| 다음 액션일 | 예정 메모의 날짜 | 날짜. 있으면 예정 메모 하나를 만듦 |
| 다음 액션 | 예정 메모의 내용 | 100자 이하. 다음 액션일이 있는데 비면 `다음 액션`. 다음 액션일이 없으면 메모 끝에 `다음 액션: …` 줄로 붙임 |
| 메모 | `memo` | 10,000자 이하 |
| 컨택일 | 기록 메모의 날짜 | 날짜. 컨택 기록이 있는데 비면 올린 날. 기록이 없으면 버림 |
| 컨택 기록 | 기록 메모의 내용 | 10,000자 이하. 있으면 기록 메모 하나를 만듦. 작성자는 올린 관리자 |

- `단계`·`첫 연락 수단`·`추가 연락수단` 열은 옵션 이름만 받습니다(앞뒤 공백 제외). 옵션에는 enum 이름이 없어 `CONTACTED`, `COLD_EMAIL` 같은 값은 없는 이름으로 행 오류입니다(2026-12-07). `구분` 열은 enum의 `desc`(화면 라벨, 예: `고객사`)나 `name`(예: `CUSTOMER`)을 받습니다. `카테고리` 열은 옵션 이름과 예전 enum 이름을 받습니다(2026-12-07, LC-3706). `이메일`·`전화`·`구분` 열이 없는 옛 양식도 읽습니다.
- 같은 사람은 이메일이 둘 다 있고 같거나(앞뒤 공백·대소문자 무시), 법인 표기·공백을 뺀 회사명과 이름(앞뒤 공백·대소문자 무시)이 같은 지우지 않은 행입니다(구분 무관). 이름이 비면 회사명만으로 같다고 보지 않고, 여럿 맞으면 가장 먼저 등록된 행입니다(2026-12-07, LC-3707). 프런트 미리보기의 `기존 있음`도 이 규칙입니다.
- 파일 안에서 앞 행과 같은 사람인 행, 한 기존 행에 이미 다른 파일 행이 맞은 행은 건너뜁니다. 기존 행과 같은 사람이면 `duplicatePolicy`를 따릅니다. `SKIP`(기본)은 건너뛰고, `OVERWRITE`는 파일에서 값이 있는 칸만 덮어쓰고(구분·단계도, 바뀌면 상태변경 메모 대신 기록 메모 `CSV 가져오기로 바꿈` 하나, 담당 관리자는 그대로) 추가 연락처는 같은 값이 없을 때만 끝에 붙이며 날짜·구분·내용이 같은 메모는 다시 넣지 않습니다. `CREATE`는 새로 만듭니다.
- 응답은 `{ createdCount, overwrittenCount, skippedCount, skippedRowNumbers }`이고 `skippedRowNumbers`는 건너뛴 행 번호(헤더가 1행)를 파일 순서로 담습니다.
- 날짜는 `2025-11-14`, `2025.11.14`, `2025/11/14`를 받습니다. 엑셀이 저장하며 구분자를 바꾸는 일이 있어서입니다. 두 자리 연도는 받지 않습니다.
- 칸의 앞뒤 공백은 지우고 빈 칸은 없는 값입니다. 모든 칸이 빈 행은 건너뜁니다. 리드 행은 2,000개까지입니다.
- 인코딩은 UTF-8로 읽어 보고 아니면 엑셀 기본 저장인 MS949(EUC-KR 포함)로 읽습니다. UTF-8의 BOM은 지웁니다.
- 오류 message의 행 번호는 헤더를 1행으로 센 CSV 레코드 순서입니다. 칸 안 줄바꿈이 있으면 엑셀의 줄 번호와 다를 수 있습니다.
- 양식 파일은 프런트의 정적 파일로 둡니다.

### 세일즈 보드

관리자 콘솔 세일즈 보드(결정일: 2026-12-05, LC-3684, 칸을 단계 옵션으로 2026-12-07, LC-3705 / 리뷰 상태: 팀 리뷰 필요). 경로와 상태 코드는 [REST API 설계의 세일즈 보드](rest-api-design.md#세일즈-보드)에 있습니다.

- 카드 목록 `GET /api/v1/admin/sales-board/cards`는 `PageResponse`가 아니라 `{ total, columns, cards }`입니다. 칸반이 칸마다 모든 카드를 한 번에 그려야 해서 쪽을 나누지 않습니다. `columns`는 지우지 않은 단계 옵션 전부를 옵션 순서로 담고 `{ stageOptionId, name, fixedFirst, count, amount }`이며 카드가 없는 칸도 0입니다. `fixedFirst`는 고정 첫 단계(`시작 전`)만 `true`이고 늘 맨 앞입니다. `amount`는 그 칸 카드의 `contract.amount` 합(원)입니다. `cards`는 마지막 컨택일이 늦은 순(없으면 뒤), 같으면 등록 역순이며 프런트가 `stage.id`로 칸별로 나눠 그립니다. 목록 보기도 같은 응답을 씁니다.
- 카드는 `{ kind, id, companyName, name, title, stage, source, category, manager, memberLinked, latestNote, recordCount, lastContactedDate, scheduledNote, stageEnteredDate, contract, registeredAt, customFields }`입니다. `customFields`는 목록 표의 사용자 속성 값으로 [영업 리드](#영업-리드) 상세와 같고 없으면 `{}`입니다(2026-12-08, LC-3712). `kind`는 리드(`LEAD`)·고객사(`CUSTOMER`)이고 `id`는 리드·고객사 행 id 라 상세 API 에 그대로 씁니다. `stage`·`source`(첫 연락 수단)·`category`(카테고리)는 세일즈 옵션 `{ id, name }`(첫 연락 수단·카테고리는 없으면 `null`)입니다. `memberLinked`는 오공고 회원 연결이 있는지입니다. 2026-12-07에 `targetType`과 `leadStage`를 없앴습니다.
- `latestNote`(`{ id, type, date, content, salesDealId, salesDealName }`)는 가장 늦은 메모, `recordCount`는 화면의 "컨택 N회"로 기록 메모 수, `lastContactedDate`는 [영업 리드](#영업-리드)와 같은 규칙입니다. `scheduledNote`(`{ id, date, content, overdue, salesDealId, salesDealName }`)는 오늘 이후(당일 포함) 가장 이른 예정이고, 없으면 가장 최근에 지난 예정을 `overdue: true`로 줍니다. 화면의 "팔로업 n일 지남"은 프런트가 날짜로 셉니다. `stageEnteredDate`는 이후 단계(`toStage`)가 지금 단계 이름과 같은 마지막 상태변경 메모의 날짜이고 없으면 등록일입니다. 단계 이름을 바꾸면 옛 메모의 이름과 달라져 등록일로 돌아갑니다.
- `contract`는 그 사람의 계약([영업 리드](#영업-리드)의 사람 기준) 중 유료 계약(광고 신청 `APPLICATION_FORM`, 어드민 등록 `ADMIN`)이면서 반려가 아닌 가장 최근 계약이고 없으면 `null`입니다(2026-12-07, LC-3708 전에는 비즈니스 공고 등록 계약도 대표 계약이 됐습니다). 칸의 `amount`도 이 계약으로 셉니다. `{ contractId, recruitmentTitle, status, source, amount, amountConfirmed, startDate, endDate, productCount, endedProductCount }`이며 `amount`는 결제 금액, 없으면 예산 금액이고 `amountConfirmed`는 결제 금액인지(화면의 완료·예정)입니다. 기간은 계약 상품 게시 기간 중 가장 이른 시작·가장 늦은 종료, `endedProductCount`는 종료일이 오늘보다 앞인 상품 수(화면의 "광고 항목 n/m 완료")입니다. `source`(`APPLICATION_FORM` 광고 신청·`ADMIN` 어드민 등록)로 화면의 신청 경로 배지를 그립니다. 대표 계약이 유료 계약만이 된 뒤로 `COMPANY_POSTING`은 오지 않습니다(어드민 등록은 2026-12-11, LC-3730부터).
- 카드 옮기기는 200과 옮긴 뒤의 카드 하나입니다. 구분과 `id`는 바뀌지 않습니다.
- 캘린더 `GET /api/v1/admin/sales-board/calendar`는 `{ notes, advertisementPeriods }`입니다. `notes`는 기간 안의 메모(기록·예정·상태변경·딜 변경)를 날짜 순으로 담고(2026-12-15 LC-3754, 어느 종류를 보일지는 화면이 정한다) `{ id, type, date, content, fromStage, toStage, overdue, card, salesDealId, salesDealName }`입니다. 딜 필드는 붙은 딜과 붙일 때의 딜 이름이고 없으면 `null`입니다. `overdue`는 오늘보다 앞 날짜의 예정만 `true`입니다. `advertisementPeriods`는 반려가 아닌 계약(두 경로 모두, 대표 계약과 같은 연결 회원 규칙)의 상품 중 게시 기간이 조회 기간과 겹치는 것을 시작일 순으로 담고 `{ contractId, contractProductId, productName, recruitmentTitle, contractStatus, startDate, endDate, card }`입니다. `card`는 `{ id, kind, companyName, name, stage }`로 누르면 세일즈 상세를 엽니다.
- 목록 표 문서 `GET·PUT /api/v1/admin/sales-board/table`은 `{ properties, view }`입니다(2026-12-08, LC-3712). `properties`는 `[{ id, name, type, options: [{ id, name }] }]`이고 `type`은 enum 이름(`TEXT`·`NUMBER`·`DATE`·`SELECT`·`MULTI_SELECT`·`CHECKBOX`·`URL`)이며 `options`는 늘 배열입니다. `view`는 저장한 객체 그대로입니다. 저장한 적이 없으면 `{ "properties": [], "view": {} }`입니다.

### 세일즈 옵션

관리자 콘솔 세일즈 옵션(결정일: 2026-12-07, LC-3705 / 리뷰 상태: 팀 리뷰 필요). 경로와 상태 코드는 [REST API 설계의 세일즈 옵션](rest-api-design.md#세일즈-옵션)에 있습니다.

- 목록 `GET /api/v1/admin/sales-options`는 `PageResponse`가 아니라 `{ items }`입니다. 종류마다 옵션이 몇 개뿐이고 화면이 한 번에 모두 읽어서 쪽을 나누지 않습니다. 순서는 종류 정의 순서(`STAGE`, `SOURCE`, `NOTE_CHANNEL`, `CONTACT_CHANNEL`, `CATEGORY`), 그 안에서 정렬 순서이며 지운 옵션은 없습니다.
- 항목은 `{ id, kind, name, sortOrder, fixedFirst, usageCount }`입니다. `fixedFirst`는 고정 첫 단계(`시작 전`)만 `true`입니다. `usageCount`는 그 옵션을 고른 지우지 않은 리드·고객사 행 또는 타임라인 메모의 수이고(추가 연락수단은 지우지 않은 행의 지우지 않은 줄 수), 0보다 크면 지울 수 없습니다.
- 추가는 201과 항목 하나(`usageCount` 0), 이름 수정은 200과 항목 하나, 순서 변경은 200과 그 종류의 `{ items }`, 삭제는 200과 `data: null`입니다.

### 광고 성과 리포트 CSV

`.../products/{contractProductId}/report.csv`(사용자·관리자)는 성공 응답 봉투 없이 `text/csv; charset=UTF-8` 본문을 돌려줍니다. 엑셀이 UTF-8로 열도록 맨 앞에 BOM을 붙이고 `Content-Disposition: attachment`로 내려받게 합니다. 파일 다운로드라 JSON으로 감싸면 브라우저가 그대로 저장할 수 없기 때문입니다. 오류는 다른 API와 같은 JSON 오류 응답입니다(결정일: 2026-11-19, LC-3647 / 리뷰 상태: 팀 리뷰 필요). 경로와 상태 코드는 [REST API 설계의 광고 성과 리포트](rest-api-design.md#광고-성과-리포트)에 있습니다.

### 관리자 콘솔 목록

관리자 콘솔(`/api/v1/admin/**`) 목록도 같은 `PageResponse` 모양이지만 기본값과 정렬 이름이 다릅니다. 콘솔 화면이 목 핸들러로 먼저 만들어져 그 계약을 따릅니다.

| 항목 | 규칙 |
| --- | --- |
| 기본 크기 | `size=20` (1 이상 100 이하) |
| 정렬 | `REGISTERED_AT`(기본값, `id DESC`), `VIEW_COUNT`(`viewCount DESC, id DESC`) |
| 빈 필터 값 | 보내지 않은 것과 같이 전체로 봅니다 |
| 검색어 | 대소문자를 가리지 않는 부분 일치, 최대 100자. 사용자 목록과 달리 최소 길이가 없습니다 |

| 목록 | 필터 | 검색어 |
| --- | --- | --- |
| `GET /api/v1/admin/jobs` | `visibility`, `source`, `reviewStatus`, `recruitmentStatus`, `jobField`, `jobRole`, `registeredFrom`, `registeredTo`, `inspected` | 제목, 회사명 |
| `GET /api/v1/admin/bootcamps` | `visibility`, `source`, `reviewStatus`, `status`(`RECRUITING`·`CLOSED`) | 과정명, 운영사 |
| `GET /api/v1/admin/recruitment-posts` | `visibility`, `recruitmentType`(`SIDE_PROJECT`·`STUDY`), `recruitmentStatus` | 제목 |
| `GET /api/v1/admin/concerns` | `visibility`, `category`(`ConcernCategory`) | 제목 |
| `GET /api/v1/admin/content-rejections` | `type`(`JOB`·`BOOTCAMP`) | 제목, 회사명, 반려 사유 |
| `GET /api/v1/admin/announcements` | `visibility`, `pinned`, `category`(`AnnouncementCategory`) | 제목 |
| `GET /api/v1/admin/service-feedbacks` | 없음. `sort`도 받지 않습니다([서비스 개선 의견](#서비스-개선-의견) 참고) | 없음 |
| `GET /api/v1/admin/general-members` | `status`, `joinedFrom`, `joinedTo`, `role`(`USER`·`MENTOR`·`ADMIN`), `inflowSource`(`UserInflowSource`: `LETSCAREER`·`OGONGGO`). `sort`는 받지 않습니다([관리자 회원 조회](#관리자-회원-조회) 참고) | 이름, 닉네임, 이메일 |
| `GET /api/v1/admin/company-members` | `status`, `joinedFrom`, `joinedTo`. 세일즈 상세의 회원 찾기용 `managerName`(공백 빼고 같음), `phone`(숫자만 같음), `email`(계정·수신 이메일, 대소문자 무시 같음) | 회사명, 담당자 이름, 로그인 이메일 |
| `GET /api/v1/admin/advertisement-inquiries` | `inquiryType`, `campaignCode`, `status`(여러 값), `memberType`, `inflowChannel`, `companyNameSource`, `createdFrom`, `createdTo`. `sort`는 받지 않습니다([B2B 광고 문의](#b2b-광고-문의) 참고) | 없음 |
| `GET /api/v1/admin/sales-leads` | `kind`, `stageOptionId`, `categoryOptionId`, `managerUserId`, `memberStatus`, `joined`, `hasActiveDeal`. `sort`는 받지 않습니다([영업 리드](#영업-리드) 참고) | 회사명, 담당자 이름, 이메일, 추가 연락수단 값, 전화번호(숫자만) |

- `visibility`는 게시 상태 네 값을 둘로 접습니다. `PUBLISHED`만 `VISIBLE`이고 나머지는 `HIDDEN`입니다.
- 사이드·스터디 모집글 목록은 임시저장을 싣지 않으므로 `HIDDEN`은 운영자가 숨긴 모집글입니다. 항목에는 작성자 `authorUserId`와 프로필 닉네임 `authorNickname`(프로필이 없으면 `null`)을 싣고, 조회·북마크·댓글 수를 함께 줍니다. 상세·수정·삭제 API는 아직 두지 않았습니다.
- `source`는 등록할 때 정해 `source` 칼럼에 저장합니다(`COMPANY` 비즈니스 등록, `CRAWLER` 크롤링, `WORK24` 고용24 수집). 비즈니스 등록만 소유자가 있고 고용24 수집만 외부 식별값(`external_id`)을 가지며, 도메인이 이 관계를 강제합니다. 등록 경로는 바꿀 수 없어 수정 요청으로 받지 않습니다. 2026-09-29까지는 저장하지 않고 소유자 유무로 계산했으나, 소유자가 없는 크롤링과 고용24 수집을 구분하려고 저장으로 바꿨습니다. AI 서버 API(`/api/v1/internal/**`)는 `CRAWLER` 행만 다룹니다.
- 채용공고 `recruitmentStatus`는 `jobs.recruitment_status`에 저장한 값입니다. 마감 처리 일시가 있거나 모집 종료 일시가 지났으면 `CLOSED`, 그 밖에는 `RECRUITING`입니다. 등록·수정·마감할 때 정하고, 종료 일시가 지난 공고는 매시 정각 자동 마감 작업(`jobAutoClose`)이 `CLOSED`로 바꾸므로 그 전까지는 `RECRUITING`일 수 있습니다. 직접 마감한 공고는 종료 일시를 늘려도 `CLOSED`로 남습니다. 2026-10-02까지는 저장하지 않고 조회할 때 계산했으나, 부트캠프처럼 칼럼으로 거르려고 저장으로 바꿨습니다. 상시 채용은 모집 종료 일시를 둘 수 없습니다.
- 목록에는 본문 칸을 싣지 않고 상세에서만 줍니다.
- 채용공고 등록일 `registeredFrom`·`registeredTo`(`YYYY-MM-DD`, 한국 시간)는 항목의 `registeredAt`(`jobs.created_at`)으로 거르며 두 날짜를 모두 포함합니다. 회원 가입일·광고 문의 접수일 필터와 같은 형식입니다. 시작일이 종료일보다 늦으면 400 `BAD_REQUEST`이며 메시지는 `[registeredFrom]`으로 시작합니다. `inspected`는 `true`면 검수 완료한 공고만, `false`면 미검수 공고만 고릅니다(2026-11-04, LC-3567). 어드민 `오늘 올라온 공고` 화면은 `registeredFrom`·`registeredTo`에 오늘 날짜를 넣어 부릅니다. `created_at`·`inspected_at`에는 인덱스를 두지 않았습니다. **확인 필요:** 공고 수가 늘어 이 필터의 조회가 느려지면 인덱스를 정합니다.
- 채용공고 부분 수정(`PATCH /api/v1/admin/jobs/{jobId}`)은 원문 HTML `sourceHtml`도 받습니다(2026-11-04, LC-3567). AI 서버 원문과 같은 거르기(`JobSourceHtmlSanitizer`)로 안전한 태그만 남기고, 상대 주소는 수정을 반영한 `sourceUrl` 기준 절대 주소로 바꿔 `job_sources`에 저장합니다. `null`이거나 보내지 않으면 그대로 둡니다. 원문은 지우는 경로를 두지 않아(`job_sources`에 삭제 일시가 없습니다) 공백이거나 걸러서 남는 글·이미지가 없으면 400 `BAD_REQUEST`(`[sourceHtml]`)입니다. 원문은 공고 분석의 본문 해시(제목과 본문 여덟 칸)에 들어가지 않으므로 원문만 고치면 분석은 낡지 않습니다. 제목·본문을 고치면 AI 서버 분석은 낡지만 운영자가 고친 분석은 새 본문으로 옮겨 그대로 보입니다(2026-11-05). 내용 수정은 검수 완료를 풀지 않습니다.
- 채용공고 목록·상세·오늘의 공고 항목은 검수 완료 일시 `inspectedAt`(한국 시간, 미검수면 `null`)을 싣습니다(2026-11-04, LC-3567). 표시와 해제는 [REST API 설계의 관리자 채용공고 검수 완료](rest-api-design.md#관리자-채용공고-검수-완료)를 따릅니다.
- 채용공고 목록·오늘의 공고 항목은 상세와 같은 원문 주소 `sourceUrl`(없으면 `null`)을 싣습니다(2026-11-05, LC-3572). 운영자가 목록에서 원문을 열어 내려간 공고인지 보고 바로 숨길 수 있게 하기 위해서입니다.
- 채용공고 상세는 운영자가 공고 내용(제목·본문·공고 정보·원문)을 마지막으로 고친 일시 `contentEditedAt`(한국 시간, 고친 적이 없으면 `null`)을 싣습니다(2026-11-05, LC-3567). 값이 있으면 AI 서버의 다시 수집이 내용과 원문을 바꾸지 않습니다([REST API 설계의 AI 서버 채용공고](rest-api-design.md#ai-서버-채용공고)).
- 채용공고·부트캠프 목록·상세·오늘의 공고 항목은 운영자가 비즈니스 회원 대신 등록한 콘텐츠인지 `adminRegistered`(boolean)를 싣습니다(2026-11-05, LC-3574). 회원이 나중에 고쳐도 바뀌지 않습니다. 등록 일시는 `registeredAt`과 같습니다. 대리 등록 응답은 각 상세 조회와 같은 `AdminJobDetailResponse`·`AdminBootcampDetailResponse`를 201로 돌려줍니다.
- 채용공고·부트캠프 목록·상세·오늘의 공고 항목은 등록한 비즈니스 회원의 기관명 `ownerOrganizationName`과 담당자 이름 `ownerManagerName`을 싣습니다(2026-12-08, LC-3709). 공고의 회사명(`companyName`)과 다를 수 있어 운영자가 누가 올렸는지 보기 위해서입니다. 소유자가 없는 수집 공고이거나 회원의 기업 정보가 없으면 둘 다 `null`입니다. 목록은 한 페이지의 소유자를 한 번에 읽습니다.
- 검수 대기(`GET /api/v1/admin/content-reviews`)는 페이지를 나누지 않고 등록일이 오래된 순으로 줍니다.
- 콘솔의 부분 수정(`PATCH`)과 반려 사유 수정은 수정된 리소스 전체를 `data`로 돌려줍니다. 노출 일괄 변경(`PATCH /visibility`)은 여러 건이라 `data: null`로 응답합니다([REST API 설계](rest-api-design.md#관리자-콘솔-노출-일괄-변경)).
- 공지 목록은 `sort`를 받지 않고 상단 고정 공지를 먼저 둔 뒤 등록일 역순(`pinned DESC, id DESC`)으로 줍니다. 공지는 조회 수를 두지 않아 `VIEW_COUNT`가 의미가 없습니다.

### 관리자 회원 조회

관리자 콘솔은 일반 회원과 비즈니스(기업) 회원을 따로 조회합니다.

- 결정일: 2026-09-28 / 리뷰 상태: 팀 리뷰 필요
- 일반 회원 목록은 렛츠커리어로 가입한 계정(`role`이 `USER`·`MENTOR`·`ADMIN`), 비즈니스 회원 목록은 `role = COMPANY`만 줍니다. 역할 변경을 일반 회원 목록에서 하므로 멘토와 관리자도 일반 회원 목록에 나오고, 항목의 `role`로 구분하며 `role` 파라미터로 거릅니다(2026-10-15). `role=COMPANY`는 400 `BAD_REQUEST`이며 메시지는 `[role]`로 시작합니다.
- 탈퇴·정지 회원도 운영자가 확인해야 하므로 기본 목록에 포함하고 `status`(`ACTIVE`·`SUSPENDED`·`WITHDRAWN`)로 거릅니다.
- 가입 기간은 `joinedFrom`·`joinedTo`(`YYYY-MM-DD`)로 받고 두 날짜를 모두 포함합니다. 화면의 "최근 7일" 같은 선택지는 클라이언트가 날짜로 바꿔 보냅니다. 시작일이 종료일보다 늦으면 400 `BAD_REQUEST`이며 메시지는 `[joinedFrom]`으로 시작합니다.
- 정렬은 고를 수 없고 최근 가입 순(`id DESC`)입니다.
- 목록 항목은 일반 회원은 계정(`userId`, `letsCareerUserId`, `role`, `status`, `joinedAt`, `withdrawnAt`, 유입 구분 `inflowSource`)과 프로필(`name`, `nickname`, `email`, `profileImageUrl`, 학력, 희망 조건)을, 비즈니스 회원은 계정(`userId`, 로그인 `email`, `status`, `joinedAt`, `withdrawnAt`)과 기업 정보(`organizationName`, `managerName`, `managerPhone`, `notificationEmail`, `logoUrl`)를 펼쳐서 줍니다. 프로필·기업 정보 행이 없는 회원은 해당 칸이 `null`입니다. 비즈니스 회원 항목에는 가입 때 받은 기업·담당자 정보(`businessNumberType`부터 `recommender`까지)도 함께 펼칩니다. 가입 때 받은 마케팅 수신 동의 `marketingAgreed`와 동의 일시 `marketingAgreedAt`(동의했을 때의 가입 시각)도 싣습니다. 묻기 전에 가입한 회원은 둘 다 `null`이라 거부(`false`)와 구분됩니다(2026-12-11, LC-3727).
- 상세(`GET .../general-members/{userId}`, `GET .../company-members/{userId}`, 2026-10-29, LC-3530)는 목록 항목과 같은 필드를 같은 높이에 펼치고 활동 목록을 더합니다. 활동 목록은 응답이 끝없이 커지지 않도록 각각 최대 50건이며 페이지를 나누지 않습니다.
  - 일반 회원: `bookmarkedJobs`(`id`, `title`, `companyName`, `viewCount`)는 지금 게시 중인 북마크 공고, `bookmarkedBootcamps`(`id`, `title`, `companyName`, `status`)는 지금 공개된 북마크 부트캠프이며 둘 다 최근 저장 순입니다. 회원이 마이페이지에서 보는 북마크와 같습니다. `status`는 관리자 부트캠프 목록과 같은 모집 상태(`BootcampRecruitmentStatus`)입니다. `authoredSideStudies`(`id`, `title`, `kind`, `appliedCount`, `capacity`, `closed`, `viewCount`)는 작성한 사이드·스터디 모집글 중 콘솔 목록에 나오는 것(임시저장·삭제 제외, 숨긴 글 포함)을 최근 작성 순으로 줍니다. `kind`는 모집 구분, `appliedCount`는 연락처를 열어 생긴 지원 이력 수(작성자의 내 모집글 관리와 같은 값), `closed`는 모집 상태가 `CLOSED`인지입니다.
  - 비즈니스 회원: `jobs`(`id`, `title`, `visibility`, `reviewStatus`, `registeredAt`, `viewCount`)는 이 회원이 등록한 공고를 검수 중·숨김을 포함해 최근 등록 순으로 줍니다. 삭제한 공고는 뺍니다.
- 일반 회원의 이메일 검색은 렛츠커리어에서 받은 프로필 이메일(`user_profiles.email`)을 봅니다. 일반 회원은 로그인 이메일(`users.email`)이 없습니다.
- 목록에는 등록한 공고·부트캠프 수처럼 다른 도메인에서 모아야 하는 값을 싣지 않았습니다. 화면에 필요해지면 추가를 검토합니다(**확인 필요**). 비즈니스 회원이 등록한 부트캠프는 상세에도 아직 싣지 않습니다.

### 채용공고 직군·직무

채용공고의 직군 `jobField`(`JobField`)와 직무 `jobRole`(`JobRole`)은 enum입니다. 요청·응답·필터 모두 enum 이름으로 주고받습니다.

- 결정일: 2026-09-28 / 리뷰 상태: 팀 리뷰 필요
- 값과 순서는 기획의 직군·직무 분류를 따릅니다. 직무 이름은 `직군_직무`(예: `IT_BACKEND`)이고, `JobRole`의 `parent`가 속한 직군입니다.
- 2026-10-12 직군 여섯 개를 다섯 직군으로 합쳐 지금은 직군 19개, 직무 296개입니다. 리뷰 상태: 팀 리뷰 필요.
  - AI·데이터 → IT·개발, 디자인·상품기획·MD → 기획·전략, 회계·세무·재무·고객상담·TM → HR·총무, 미디어·엔터 → 마케팅·광고.
  - 합친 직군의 직무는 합쳐진 직군 아래로 옮겼습니다. 그래서 `/enums`에서 IT·개발을 고르면 AI·데이터 직무도 함께 나오고, 목록 필터 `jobField=IT_DEVELOPMENT`는 AI·데이터 직무 공고도 고릅니다. 직무 이름(`AI_DATA_ENGINEER` 등)은 바꾸지 않아 앞부분이 직군과 다를 수 있습니다.
  - 없앤 직군 값(`AI_DATA` 등)을 보내면 400 `BAD_REQUEST`입니다. 운영 DB의 `jobs.job_field`는 배포 전에 합친 직군으로 바꿉니다.
  - 나머지 14개 직군(게임, 법률 등)은 그대로입니다.
- 2026-10-15 기획의 직무 필터 개선에 따라 지금은 직군 19개, 직무 229개입니다. 리뷰 상태: 팀 리뷰 필요.
  - IT·개발 직무 42개를 16개로 묶었습니다. 백엔드, 프론트 풀스택, 웹, 안드로이드, iOS, 인프라·DevOps, 정보보호·보안, 임베디드·IoT·로봇, ERP·SAP, 개발PM, 기타IT·개발, 데이터분석·사이언티스트, 데이터엔지니어, 머신러닝·MLOps, LLM·생성형AI, 기타AI·데이터입니다. 어느 묶음에도 들지 않는 직무(DBA, 크로스플랫폼, QA, RAG, NLP 등)는 기타IT·개발로, AI 직무(컴퓨터비전, AI리서치 등)는 기타AI·데이터로 옮겼습니다.
  - 기획이 뺀 직무 41개(방송작가 등 미디어·엔터 직무 19개, 웹디자인 등 디자인 직무 14개, 리크루터·헤드헌터, IR·공시, 경리·회계보조, 인바운드, 아웃바운드, 기타고객상담, 기술기획, 금융·보험영업)를 지웠습니다. 이미 등록된 공고는 같은 직군의 "기타" 직무로 옮기고, 고용24 직종 표에서도 지워 그 직종의 공고는 더 받지 않습니다.
  - 남긴 직무는 이름과 코드를 그대로 두고, 라벨만 기획 표에 맞췄습니다(서버·백엔드 → 백엔드, UXUI·프로덕트 → UXUI·프로덕트디자인, 디자인리서치 → 리서치).
  - 없앤 직무 값을 보내면 400 `BAD_REQUEST`입니다. 운영 DB의 `jobs.job_role`과 렛츠커리어 콘텐츠 직무 태그(`lets_career_contents.tag_job_roles`)는 배포 전에 새 직무로 바꿉니다.
- 둘 다 선택 값입니다. 직무를 보내면 같은 직군이어야 하며 어긋나면 400 `BAD_REQUEST`(`[jobRole]`)입니다.
- 사용자 채용공고 목록·상세·달력·북마크 목록과 관리자 채용공고 목록·상세 응답에 `jobField`, `jobRole`을 싣습니다. 정하지 않은 공고는 `null`입니다.
- 관리자 목록 필터도 사용자 목록과 같습니다. `jobField`만 보내면 그 직군의 직무 공고도 걸리고, `jobRole`은 여러 번 보내 그중 하나라도 맞는 공고를 고릅니다.
- AI 서버와 기업회원 공고 등록은 enum 이름으로 보냅니다.
- 고용24 채용정보는 직종코드(`jobsCd`)를 `Work24JobRoles` 표로 직무에 옮기고, 직군은 그 직무의 직군입니다. 표는 고용24 직종 분류와 오공고 분류가 달라 세분류마다 가장 가까운 직무를 고른 것이며, 분류에 맞는 자리가 없는 농림어업·군인 등은 가까운 직군의 "기타" 직무에 둡니다. **기획 검토 필요.**
- 비슷한 공고 추천은 렛츠커리어 프로필의 희망 직무 문자열이 직무 라벨(`desc`)과 같을 때만 그 직무로 봅니다. 렛츠커리어 희망 직무 값이 이 라벨과 같은 형식인지는 **확인 필요**입니다.
- 렛츠커리어 희망 직무는 렛츠커리어 커리어 정보 화면의 목록(`LetsCareerWishJobCatalog`)이라 직무 라벨과 이름이 거의 겹치지 않습니다(2026-11-06 확인). 홈 히어로 공고 수(`GET /api/v1/jobs/headline-count`)는 `LetsCareerWishJobCatalog.jobRolesByWishJob` 표로 렛츠커리어 직무를 직무에 옮깁니다. 표는 뜻이 가장 가까운 직무를 고른 것이고, 맞는 직무가 없는 값(그래픽·광고·운영·BI/BX 디자인)은 빈 집합입니다. **기획 검토 필요.** 비슷한 공고 추천은 아직 라벨 비교 그대로입니다.

### 채용공고 근무 지역

채용공고의 근무 지역은 시·도 `region`(`Region`)과 시·군·구 `subRegion`(`SubRegion`) 두 enum입니다. 요청·응답·필터 모두 enum 이름으로 주고받습니다.

- 결정일: 2026-09-28 / 리뷰 상태: 팀 리뷰 필요
- 값은 고용24 공통코드(지역코드)를 따릅니다. 행정구역이 바뀌면 이 목록도 함께 바꿉니다. 시·도는 17개이고, 행정구역이 아닌 `NATIONWIDE`(전국)와 `OVERSEAS`(해외)를 더합니다.
- 광주와 전남은 행정구역 통합에 맞춰 `JEONNAM_GWANGJU`(전남광주) 하나이고, 인천은 개편 뒤의 제물포구·영종구·서해구·검단구를 씁니다.
- 일반구(수원시 장안구 등)는 두지 않고 소속 시로 합칩니다. 세종은 시·군·구가 없습니다.
- 시·군·구 이름은 `시·도_시·군·구`(예: `SEOUL_GANGNAM_GU`)입니다. 중구·동구처럼 같은 이름의 구가 여러 시·도에 있어 시·도를 앞에 붙입니다.
- 둘 다 선택 값입니다. 시·도만 정할 수 있고, 시·군·구를 보내면 같은 시·도의 값이어야 하며 어긋나면 400 `BAD_REQUEST`(`[subRegion]`)입니다.
- AI 서버와 기업회원 공고 등록은 지역을 자유 문자열 대신 이 enum으로 보냅니다.

### enum 선택지

`GET /api/v1/enums`(사용자 API, 로그인 불필요)와 `GET /api/v1/admin/enums`(관리자 API, 관리자 토큰 필요)는 업무 enum을 enum 이름별로 묶어 반환합니다. 두 API의 응답 형식과 목록은 같고, 값은 선언 순서를 따릅니다.

```json
{
  "JobEmploymentType": [
    { "name": "FULL_TIME", "desc": "정규직", "parent": null }
  ],
  "SubRegion": [
    { "name": "SEOUL_GANGNAM_GU", "desc": "강남구", "parent": "SEOUL" }
  ]
}
```

- `name`은 요청과 응답에 쓰는 값이고, `desc`는 화면 라벨입니다. `EnumField.code`는 업무 메타데이터이므로 싣지 않아 클라이언트가 코드 번호로 요청하지 않게 합니다.
- `parent`는 다른 enum 값에 속하는 값(`HierarchicalEnumField`)의 상위 값 이름이고, 그 밖에는 `null`입니다. 시·군·구(`SubRegion`)의 `parent`는 시·도(`Region`)입니다.
- 값은 enum의 전체 값입니다. 부트캠프 목록의 `status`처럼 일부 값만 받는 곳의 범위는 해당 API 명세를 따릅니다.
- 목록은 core의 `EnumOptionReader`가 한 곳에서 관리합니다. core에 업무 enum을 새로 만들면 이 목록에 추가하며, 빠뜨리면 core 테스트가 실패합니다.
- core가 볼 수 없는 API 전용 enum만 각 API의 `UserEnumService`·`AdminEnumService`가 덧붙입니다(관리자: 관리 목록 정렬·노출, EC2 인스턴스 `Ec2Instance`, 리드 CSV 중복 처리 `AdminSalesLeadCsvDuplicatePolicy`. 사용자 API는 지금 전용 enum이 없습니다. 광고 문의 유형·홍보 채널은 2026-10-27 저장하는 값이 되면서 core로 옮겼습니다). 각 API의 presentation에 쓰인 `EnumField` enum이 응답에 없으면 그 API의 테스트가 실패합니다.
- 2026-10-06에 enum 이름에 루트 접두어를 붙이면서 키가 바뀌었습니다(예: `RecruitmentType` → `RecruitmentPostType`, `EmploymentType` → `JobEmploymentType`). 프런트 전환 기간에 내려 주던 예전 키는 2026-10-12에 제거했습니다.

#### 목록을 한 곳에서 관리하는 이유

- 결정일: 2026-10-06 / 리뷰 상태: 팀 리뷰 필요
- 배경: 처음에는 "내보낼 enum은 각 API의 계약이 정한다"는 기준으로 사용자 API만 목록을 두었고, 관리자 API에 선택지 API를 추가하면서 목록이 두 벌이 되었습니다. 두 목록의 대부분이 같은 core enum이라, enum을 추가하거나 바꿀 때마다 두 곳을 함께 고쳐야 했습니다.
- 변경: 공통 목록을 core로 옮기고, 각 API는 자기 전용 enum만 덧붙입니다.
- 감수한 점: 목록을 바꾸면 두 API를 모두 배포해야 합니다. 두 API가 상대 API에서만 쓰는 enum도 함께 내보냅니다(예: 사용자 API가 `ContentReviewTargetType`, `ContentSource`, `JobContentField`, `BootcampContentField`를, 관리자 API가 사용자 화면의 정렬·지원 상태 enum을 내보냄). 선택지는 화면 라벨이고 접근 권한과 무관하므로 노출해도 문제가 없다고 보았습니다.

### 공지사항

공지는 운영자가 관리자 콘솔(`/api/v1/admin/announcements`)에서만 작성·수정·삭제하고, 사용자 API(`/api/v1/announcements`)는 로그인 없이 목록과 상세를 읽기만 합니다.

- 본문 `content`는 커뮤니티 모집글과 같은 Lexical EditorState JSON 문자열이며 200,000자 이하입니다. JSON이 아니면 400 `BAD_REQUEST`이고 메시지는 `[content]`로 시작합니다.
- 노출 여부는 콘솔의 `visibility`(`VISIBLE`·`HIDDEN`)로 다룹니다. 채용공고와 달리 검수·게시 상태 네 값이 없고 노출·비노출 둘뿐입니다.
- 상단 고정(`pinned`)은 노출과 별개입니다. 비노출 공지도 고정해 둘 수 있고 다시 노출하면 고정된 채로 나옵니다.
- 사용자 목록은 노출 중인 미삭제 공지만 고정 공지를 먼저 두고 최신순으로 줍니다. 목록에는 본문을 싣지 않습니다. 고정 공지도 정렬로 앞에 오는 것이라 2쪽부터는 반복되지 않습니다.
- 사용자 상세는 비노출·삭제 공지를 없는 공지와 같이 404 `ANNOUNCEMENT_NOT_FOUND`로 응답합니다. 조회 수는 세지 않습니다.
- 콘솔 등록은 201과 등록한 공지 전체를, 수정(`PATCH`)은 수정된 공지 전체를 `data`로 돌려줍니다. 삭제는 소프트 삭제이며 반복해도 200입니다.
- 공지 본문에는 이미지를 넣지 않습니다. 관리자 API에도 이미지 업로드를 두지 않습니다.
- 공지는 카테고리(`category`, `AnnouncementCategory`: `OGONGGO_UPDATE` 오공고 업데이트, `NEW_JOB_NOTE` 새로운 공고 노트, `SERVICE_NOTICE` 서비스 안내), 썸네일 주소(`thumbnailUrl`, 선택, 2048자 이하), 요약(`summary`, 선택, 300자 이하)을 가집니다(2026-11-12, LC-3614, 리뷰 상태: 팀 리뷰 필요). 콘솔 등록은 카테고리가 필수이고, 수정에서 썸네일·요약에 빈 글자를 보내면 지웁니다. 썸네일은 콘솔이 사용자 API `POST /api/v1/images`(`usage=NOTIFICATION`)로 올린 이미지이며, 등록·수정할 때 관리자 본인이 올린 이미지면 첨부해 정리 작업이 지우지 않게 합니다. `NEW_JOB_NOTE`는 나중에 백엔드가 새 공고 수를 정리해 자동으로 올릴 카테고리이며, 그 전까지는 콘솔에서 직접 올립니다.
- 사용자 목록은 `category`, `pinned`, `keyword`로 거릅니다. 검색어는 제목·요약·본문에서 대소문자를 가리지 않는 부분 일치입니다. 본문은 Lexical JSON이라 JSON 키(영문)에도 걸릴 수 있으나 글자만 편 칸을 따로 두지 않았습니다. 공지사항 화면의 맨 위 추천 카드는 고정 공지(`pinned=true`)입니다.
- `GET /api/v1/announcements/categories`는 공지사항 화면의 `전체 카테고리` 칸들입니다. 모든 카테고리를 정의 순서대로 주고, 카테고리마다 노출 중인 공지 수(`count`)와 최근 공지 3건(`recentAnnouncements`, 고정 여부와 상관없는 최신순)을 싣습니다. 공지가 없는 카테고리도 0건과 빈 목록으로 줍니다.

### 취준고민

취준생이 고민글을 올리고 다른 사용자와 운영자가 답변을 다는 게시판입니다. 코드·테이블 이름은 `Concern`(고민글)입니다.

- 결정일: 2026-10-08 / 리뷰 상태: 팀 리뷰 필요
- 고민글은 `category`(`ConcernCategory`: `JOB_POSTING` 공고 질문, `CAREER` 직무·커리어, `APPLICATION_INTERVIEW` 서류·면접, `SIDE_EXPERIENCE` 사이드·경험, `ETC` 기타), 제목(100자 이하), 본문으로 이루어집니다.
- 본문은 모집글과 같이 Lexical EditorState JSON 문자열(`LONGTEXT`, 직렬화 20만 자 이하)입니다. JSON이 아니면 400 `BAD_REQUEST`(`content` 필드)입니다. 사진은 본문에 넣지 않으며, 이미지 노드가 있으면 400 `BAD_REQUEST`(`content`)입니다. 2026-10-12에 일반 텍스트로 바꿨다가 2026-10-13에 다시 Lexical JSON으로 되돌렸습니다.
- 사진은 본문 밖 첨부입니다. 요청의 `imageIds`에 이미지 식별자를 보일 순서대로 최대 3장 넣고, 목록·상세 응답의 `images`(`[{ id, url }]`, 없으면 빈 배열)로 내려 줍니다. 관리자 상세에도 같은 `images`를 싣습니다. 사진은 `POST /api/v1/images/presigned-urls`에 `usage=CONCERN`으로 올리고 완료한 JPG·PNG만 됩니다. 수정은 남길 사진을 포함해 `imageIds`를 통째로 보내고, 보내지 않으면 사진이 없는 글이 됩니다. 3장을 넘거나 같은 사진이 두 번이면 400 `BAD_REQUEST`, 내가 올리고 완료한 사진이 아니거나 다른 곳에서 쓰는 사진이면 400 `IMAGE_ASSET_NOT_AVAILABLE`, JPG·PNG가 아니면 400 `IMAGE_FILE_TYPE_NOT_SUPPORTED`입니다. 뺀 사진과 지운 고민글의 사진은 참조를 풀어 정리 작업이 지우게 합니다. 고민글은 `concern_images`에 이미지 식별자와 URL을 함께 기억합니다([이미지 참조](layers-and-modules.md#이미지-참조), 2026-10-12).
- 목록·상세·답변 조회는 로그인 없이 할 수 있고, 작성·수정·삭제·좋아요는 로그인한 활성 사용자만 합니다. 수정·삭제는 작성자 본인만 할 수 있으며, 남의 글이면 403 `CONCERN_PERMISSION_DENIED`·`CONCERN_COMMENT_PERMISSION_DENIED`입니다.
- 작성자는 렛츠커리어 프로필의 `nickname`·`profileImageUrl`로 보여 주고 사용자 식별자는 싣지 않습니다. 대신 상세와 답변에 내가 쓴 것인지(`mine`)를 줍니다. 프로필이 없는 회원(기업 회원 등)은 두 값이 `null`입니다.
- 목록 정렬은 `LATEST`(최신순, 기본값, `id DESC`), `VIEW_COUNT`(조회 많은 순), `COMMENT_COUNT`(답변 많은 순)이며 같은 값이면 `id DESC`입니다.
- "지금 가장 핫한 고민"(`GET /api/v1/concerns/popular`)은 **최근 일주일**, 즉 조회 시각부터 7일 전까지 등록한 고민글 중 `sort`(`ConcernPopularSortType`: `VIEW_COUNT` 기본값, `COMMENT_COUNT`) 값이 큰 것을 최대 3건 배열로 줍니다. 값이 같으면 최근 글이 앞이고, 조회·답변이 없는 글도 대상이라 일주일 안에 글이 있으면 비지 않습니다. 항목은 목록과 같습니다. 카테고리로 거르지 않습니다.
- 목록 항목은 본문 JSON 전체를 싣고 미리보기 텍스트 추출과 줄임은 클라이언트가 합니다.
- 조회 수와 답변 수는 `concern_metrics`가 소유합니다. 조회 수는 채용공고처럼 조회 이벤트(`POST /api/v1/events`의 `VIEW`, 대상 종류 `CONCERN`)로 비동기로 올리며 상세 GET은 올리지 않습니다. 같은 방문자의 1분 안 재조회를 거르는 규칙은 채용공고와 같습니다. 지표 행은 고민글을 등록할 때 함께 만듭니다.
- 고민글을 지우면 소프트 삭제하고 목록·상세에서 빠집니다(404 `CONCERN_NOT_FOUND`). 이미 지운 내 고민글을 다시 지워도 200입니다.
- 운영자가 관리자 콘솔에서 숨긴 고민글(`concerns.hidden = true`)은 목록·인기 고민에서 빠지고 상세·수정·답변 조회·답변 작성과 삭제·좋아요가 404 `CONCERN_NOT_FOUND`입니다. 작성자에게도 같고, 작성자가 지우는 것만 막지 않습니다. 다시 내놓는 것은 운영자만 합니다(2026-10-08).

#### 답변과 답글

- 부모 댓글이 화면의 **답변**, 대댓글이 **답글**입니다. 답글에는 다시 답글을 달 수 없습니다(400 `CONCERN_COMMENT_NESTING_NOT_ALLOWED`). 댓글은 1000자 이하이며 수정 기능은 없습니다.
- `commentCount`는 남아 있는 답변 수이고 답글은 세지 않습니다. 답변마다의 답글 수는 `replies.pageInfo.totalElements`입니다.
- `ADMIN` 역할 계정이 쓴 댓글은 운영자 답변(`official=true`, 화면의 "렛츠커리어 매니저" 배지)입니다. 관리자도 사용자 API로 로그인하므로([인증](authentication.md#7-3-관리자-콘솔-인증)) 별도 관리자 API를 두지 않았습니다. 작성할 때의 역할을 저장하므로 나중에 역할이 바뀌어도 배지는 그대로입니다. 운영자 답변이 남아 있는 고민글은 목록·상세의 `hasOfficialComment`가 `true`입니다(화면의 "오공고 답변" 배지).
- 답변 목록은 운영자 답변도 구분 없이 등록 순서(`createdAt ASC, id ASC`)로 줍니다. 답변마다 먼저 단 답글 5개를 함께 주고 나머지는 답글 더보기로 읽습니다.
- 고민글 작성자(질문자)가 쓴 답변·답글은 `concernAuthor=true`입니다. 응답에 사용자 식별자를 싣지 않으므로 클라이언트가 비교할 수 없어 서버가 알려 줍니다.
- 답변·답글 작성자(`author`)에는 작성자의 현재 역할 `role`(`USER`·`MENTOR`·`ADMIN`·`COMPANY`)을 싣습니다. 화면은 `MENTOR`를 멘토로, `ADMIN`을 멘토보다 위 등급으로 표시합니다. 사이드·스터디 모집글 댓글과 답글의 `author.role`도 같습니다(2026-10-15). `official`과 달리 지금 역할이라 관리자가 역할을 바꾸면 이미 쓴 댓글의 표시도 바뀝니다. 고민글 작성자 응답에는 싣지 않습니다.
- 지운 답변은 남은 답글이 있으면 `"삭제된 댓글입니다"`와 `deleted=true`로 자리를 지키고, 남은 답글이 없으면 목록에서 빠집니다.
- 좋아요(`likeCount`, 내가 눌렀는지 `liked`)는 답변과 답글 모두에 누를 수 있습니다. 화면에는 "도움돼요"로 보이지만 서버는 일반 좋아요로 다룹니다(2026-10-08). 누르기(`PUT`)와 취소(`DELETE`)는 반복해도 결과가 같고 200입니다. 사용자와 댓글마다 `concern_comment_likes` 한 행을 두고 `(comment_id, user_id)` 유니크 제약을 걸며, 취소는 소프트 삭제, 다시 누르면 그 행을 복구합니다. 내 댓글에 누르는 것을 막을지는 **확인 필요**입니다.
- 신고는 아직 없습니다.

#### 관리자 콘솔

- 결정일: 2026-10-08 / 리뷰 상태: 팀 리뷰 필요
- 목록(`GET /api/v1/admin/concerns`)은 [관리자 콘솔 목록](#관리자-콘솔-목록) 규칙을 따르며 숨긴 고민글도 싣습니다. 항목은 `id`, `category`, `title`, `viewCount`, `commentCount`, `hasOfficialComment`, `visibility`, 작성자 `authorUserId`·`authorNickname`(프로필이 없으면 `null`), `registeredAt`이고 본문은 싣지 않습니다.
- 상세(`GET /api/v1/admin/concerns/{concernId}`)는 목록 항목에 `content`와 `updatedAt`을 더해 줍니다. 숨긴 고민글도 주고, 사용자 상세와 달리 조회 수를 올리지 않습니다. 없거나 삭제된 고민글은 404 `CONCERN_NOT_FOUND`입니다. 답변 목록은 싣지 않습니다.

### 사이드·스터디 모집글 사진

- 결정일: 2026-10-12 / 리뷰 상태: 팀 리뷰 필요
- 사진은 본문 밖 첨부입니다. 작성(`POST /api/v1/recruitment-posts`)·임시저장(`POST /api/v1/users/me/recruitment-posts/drafts`)·수정(`PUT /api/v1/recruitment-posts/{postId}`) 요청의 `imageIds`에 보일 순서대로 최대 3장 넣고, 상세 응답과 작성 폼 응답의 `images`(`[{ id, url }]`, 없으면 빈 배열)로 내려 줍니다. 목록·북마크 목록에는 사진 목록 대신 첫 번째 사진의 URL을 `thumbnailUrl`로 싣고, 사진이 없으면 `null`입니다(2026-10-13).
- 사진은 `POST /api/v1/images/presigned-urls`에 `usage=RECRUITMENT_POST`로 올리고 완료한 JPG·PNG만 됩니다. 수정은 남길 사진을 포함해 `imageIds`를 통째로 보내고, 보내지 않으면 사진이 없는 글이 됩니다.
- 본문(`content`, Lexical JSON)에는 사진을 넣지 않습니다. 이미지 노드가 있으면 400 `BAD_REQUEST`(`content`)입니다. 본문에 사진을 넣던 때의 글도 고칠 때 본문 사진을 빼야 저장되고, 뺀 사진은 참조를 풀어 정리합니다.
- 3장을 넘거나 같은 사진이 두 번이면 400 `BAD_REQUEST`, 내가 올리고 완료한 사진이 아니거나 다른 곳에서 쓰는 사진이면 400 `IMAGE_ASSET_NOT_AVAILABLE`, JPG·PNG가 아니면 400 `IMAGE_FILE_TYPE_NOT_SUPPORTED`입니다.
- 모집글을 복사하면 첨부 사진도 새 이미지로 복제해 붙입니다. 지운 모집글과 뺀 사진은 참조를 풀어 정리 작업이 지우게 합니다. 모집글은 `recruitment_post_images`에 이미지 식별자와 URL을 함께 기억합니다([이미지 참조](layers-and-modules.md#이미지-참조)).

### 고용24 Open API 조회

`GET /api/v1/admin/work24/{apiName}`는 고용24 응답을 가공하지 않고 `data`에 담아 돌려줍니다. 응답 항목은 고용24 개발명세를 따르며 오공고가 정한 필드가 없습니다.

- 대부분의 고용24 API는 XML만 지원하므로 서버가 JSON으로 바꿉니다. 최상위 요소는 벗기고, 자식이 없는 요소는 문자열(빈 요소는 빈 문자열), 같은 이름이 여러 번 나오는 요소는 배열이 됩니다. **한 번만 나오면 배열이 아니라 객체**이므로 목록을 읽는 쪽이 두 경우를 모두 처리해야 합니다.
- 직무정보는 JSON만 주므로 받은 그대로 돌려줍니다. 훈련과정은 JSON도 지원하지만 명세에 구조가 적힌 XML로 받아, 매일 수집과 같은 모양을 씁니다.
- 고용24는 인증키·파라미터 오류도 HTTP 200에 `error` 항목으로 알립니다. 서버는 이를 502 `WORK24_REQUEST_REJECTED`로 바꾸고 고용24가 준 사유는 `error` 로그로만 남깁니다. 오류 응답에 내부 메시지를 싣지 않는 [예외 처리 기준](error-handling.md)을 따르기 때문입니다.
- 호출·해석 실패는 502 `WORK24_UNAVAILABLE`, 인증키를 설정하지 않은 서비스는 503 `WORK24_AUTH_KEY_NOT_CONFIGURED`입니다. 인증키는 서비스마다 따로 발급되므로 승인되지 않은 서비스만 실패하고 애플리케이션 기동은 막지 않습니다.
- 인증키는 요청 URL의 query로 나가므로, 호출 실패 로그에는 원본 예외 대신 인증키를 가린 메시지만 남깁니다.

### 고용24 일일 수집

관리자 API의 스케줄 작업 `work24JobCollection`(채용공고, 매일 04:00)과 `work24BootcampCollection`(부트캠프, 매일 05:00)이 Asia/Seoul 기준으로([DB에서 변경](scheduling.md)) 고용24 목록을 받아, 새 항목을 등록 경로 `WORK24`로 소유자 없이 곧바로 게시합니다. HTTP 응답이 없는 작업이지만 등록 계약을 여기에 함께 적습니다.

- 결정일: 2026-09-28, 범위·중복 판단 변경 2026-09-29, 과정 상세 화면 수집·프로그램 유형 변경·일학습병행을 채용공고로 이동·훈련기관 이미지 이전 2026-09-30 / 리뷰 상태: 팀 리뷰 필요
- 채용정보는 채용공고(`jobs`)로, **K-디지털 트레이닝** 조건(국민내일배움카드 훈련유형 `C0104`)의 훈련과정은 부트캠프(`bootcamps`)로, **일학습병행** 훈련과정은 고용 형태가 일학습병행(`WORK_STUDY`)인 채용공고로 등록합니다. 원본을 따로 저장하지 않습니다.
  - 일학습병행은 학습기업에 채용되어 일하면서 훈련기관 교육을 함께 받는 제도라 부트캠프가 아닙니다. 2026-09-30에 부트캠프에서 채용공고로 옮겼습니다.
  - 국민내일배움카드 전체는 90일 안 개강만 11만 건이 넘고 대부분 재직자·원격·단기 자격증 과정입니다. 20대 취업준비생 서비스에 맞는 부트캠프 성격의 과정만 받습니다(2026-09-29 기준 90일 안 개강 699건).
  - 고용24는 `C0104` 조건에 K-디지털 트레이닝이 아닌 과정도 함께 줍니다. 2026-09-30 기준 717건 중 목록의 훈련유형(`trainTargetCd`)이 K-디지털 트레이닝인 것은 373건이고, 국가기간전략산업직종 295건, 과정평가형훈련 44건, 스마트혼합훈련 4건, 기업맞춤형훈련 1건입니다. 모두 구직자 대상 장기 과정이라 빼지 않고 받으며, 프로그램 유형에는 각 과정의 훈련유형 이름을 넣습니다. 이 과정들을 계속 받을지는 **확인 필요**입니다.
- 채용정보는 최근 3일 등록분, 훈련과정은 오늘부터 90일 안에 시작하는 과정만 받습니다. 기간을 겹쳐 잡아 빠진 날을 메웁니다.
- 채용정보는 일용직 성격의 공고를 뺍니다. 고용형태가 정규직·계약직(`empTp=10|20`)인 공고만 받아 시간제·파견·대체인력을 빼고, 급여가 시급·일급인 공고는 상세를 부르지 않고 제외합니다(2026-09-29 기준 최근 3일 6,550건 → 약 4,100건). 급여 형태 검색 조건(`salTp`)은 고용24가 무시해 목록에서 거르며, 채용구분의 일용직(`empTpGb=2`)은 이 API로 조회되지 않습니다.
- 채용정보는 직종코드(`jobsCd`)가 `Work24JobRoles` 표에 있어 오공고 직군·직무로 분류할 수 있는 공고만 받습니다. 표에 없는 직종(2026-09-29 표본 기준 약 14%)은 상세를 부르지 않고 제외합니다. 경력 조건은 걸지 않습니다.
- **같은 항목은 고용24 식별값으로 판단하고, 이미 등록했으면 내용이 바뀌었어도 건너뜁니다.** 식별값은 채용정보 구인인증번호(`wantedAuthNo`), 훈련과정 과정 ID와 회차(`trprId-trprDegr`)이며 `external_id`에 저장합니다. 삭제된 행도 등록한 것으로 보므로 운영자가 지운 공고는 다시 들어오지 않습니다. AI 서버가 같은 원문 URL로 먼저 등록한 공고도 건너뜁니다.
- **같은 공고를 구인인증번호만 새로 받아 다시 올리면 가장 최근 것만 남기고 나머지를 마감합니다**(2026-11-18, LC-3645 / 리뷰 상태: 팀 리뷰 필요). 채용정보를 새로 등록할 때마다 회사명·제목이 글자까지 같은 모집 중 고용24 공고를 찾고, 고용24 등록일(`regDt`)이 가장 늦은 것(같으면 구인인증번호가 큰 것)만 남깁니다. 기업이 공고를 다시 올려 이전 공고와 함께 모집 중으로 보였기 때문입니다(2026-11-18 모집 중 고용24 공고 2,461건 중 32쌍). 새 공고를 건너뛰면 이전 공고가 먼저 마감된 뒤 공고가 사라지므로 새 공고를 남깁니다. 다른 지점의 같은 이름 공고처럼 회사명·제목이 같은 다른 공고도 하나만 남는 대가가 있습니다. 크롤러 공고와 겹치는 것은 보지 않습니다. 이 규칙 전에 쌓인 중복은 `docs/schema/2026-11-18-lc-3645-work24-repost-close.sql`로 한 번 정리합니다.
- 새 항목만 상세 API(채용정보 상세, 훈련과정 과정·기관정보)를 불러 본문을 채웁니다. 본문 칸은 고용24 항목을 `라벨: 값` 줄로 모은 일반 텍스트이고, 고용24의 `\r\n` 줄바꿈은 `\n`으로 맞춥니다.
- 국민내일배움카드 훈련과정은 **고용24 과정 상세 화면**도 읽습니다. Open API에는 훈련목표·훈련대상 요건·교과편성·시간표가 없고 화면에만 있기 때문입니다. 과정 하나에 세 번 호출합니다.
  - 상세 화면(목록의 `titleLink`, `selectTracseDetl.do`): 훈련과정 개요, 훈련강사, 훈련교재
  - 교과편성 화면(`selectCurriculum.do`): 교과목별 세부내용과 시간. NCS를 적용한 과정은 능력단위 표만 있고 세부내용이 없어 읽지 않습니다
  - 시간표 엑셀(`selectTimeTableExcelDownload.do`): 날짜별 교과목. 화면의 일별 시간표는 수업일마다 따로 불러야 하지만 엑셀은 전체가 한 번에 옵니다
  - 화면은 명세와 인증키가 없고 고용24가 예고 없이 바꿀 수 있습니다. 어느 호출이 실패하든 그 항목만 비우고 Open API 값으로 등록하며, 실패로 세지 않습니다. 화면 구조는 2026-09-30 실제 과정 5개로 확인했습니다.
  - 상세 화면의 숨은 입력값에 있는 담당자 개인 연락처와 교과편성 화면의 강사 실명은 읽지 않습니다. 강사 이름은 상세 화면이 가려 보여 주는 그대로(`민*식`) 넣습니다.
  - 이미 등록한 부트캠프는 다시 수집하지 않으므로 이 값이 채워지지 않습니다.
- 부트캠프는 **훈련기관 이미지**(로고와 훈련기관 사진)도 옮깁니다(2026-09-30). Open API는 과정 이미지를 주지 않고 과정·기관정보의 로고 주소(`filePath`)는 직접 열면 이미지 대신 경고 스크립트가 옵니다. 훈련기관 소개 화면의 이미지는 로그인 없이 받아지지만 고용24가 파일 내려받기 형식(`application/octet-stream`, 캐시 금지)으로 주고 원본이 수 MB라, 화면에 직접 걸지 않고 받아서 저장소에 올립니다.
  - 긴 변이 1280픽셀을 넘거나 1MB를 넘는 이미지는 1280픽셀에 맞춰 줄여 JPEG로 다시 만듭니다. EXIF 회전값이 있는 사진은 다시 만들면 누워 보이므로 원본을 그대로 올립니다. JPEG·PNG만 받습니다.
  - 저장 키는 `ogonggo/work24/<원본 주소의 해시>.<확장자>`입니다(2026-10-12 이전에 옮긴 이미지는 `images/work24/`에 그대로 둡니다). 같은 이미지를 다시 옮기면 같은 자리에 덮어씁니다. 사용자가 올린 이미지가 아니라 `image_assets` 행을 만들지 않고 고아 이미지 정리 대상도 아닙니다.
  - 같은 훈련기관은 애플리케이션이 떠 있는 동안 한 번만 받습니다. 관리자 API에 저장소(`cloud.aws.s3.bucket`)가 설정되지 않았으면 고용24를 부르지 않고 이미지를 비웁니다.
  - 2026-09-30에 훈련기관 7곳의 소개 화면을 확인했고 모두 로고와 사진 5장이 있었습니다. 실제로 받아 보니 첫 장이 시상식 인물 사진이거나 로고인 기관이 있어, 사진은 상세에서만 보여 줍니다. 상세에는 사람이 찍힌 사진도 그대로 나옵니다. 훈련기관이 올린 사진을 오공고에 싣는 것의 이용 허락 여부는 **확인 필요**입니다.
- 한 항목이 실패하면(값 부족, 상세 조회 실패) 건너뛰고, 10번 연달아 실패하면 고용24 장애로 보고 그 대상을 멈춥니다. 항목마다 등록되므로 멈춰도 그 전까지 등록한 공고는 남습니다.
- 인증키가 없는 서비스는 호출하지 않습니다.

| 채용공고 칸 | 고용24 값 |
| --- | --- |
| 회사명·제목·산업 | `corpNm`·`wantedTitle`·`indTpCdNm` |
| 직군·직무 | 목록의 직종코드(`jobsCd`)를 `Work24JobRoles` 표로 직무에 옮기고 직군은 그 직무의 직군. 표에 없는 코드는 비웁니다 |
| 근무 지역 | 목록의 도로명코드(`strtnmCd`) 앞 5자리 행정구역 코드. 일반구는 소속 시로, 통합·개편 전 코드(강원 42, 전북 45, 광주 29, 전남 46)는 현재 코드로 바꿔 찾습니다. 코드가 없으면 지역명(`region`)으로 찾고, 못 찾으면 비웁니다 |
| 고용 형태 | `empTpCd` 10 정규직, 20 계약직, 11·21 파트타임, 그 밖 기타 |
| 경력·학력 | `enterTpCd` N·E·Z → 신입·경력·무관, `minEdubgIcd` 03~07 → 고졸~박사(그 밖 무관) |
| 모집 기간 | 등록일~접수마감일 23:59:59. 상세 마감일(`receiptCloseDt`)은 `채용시까지`처럼 날짜 없이 오기도 해서 목록 마감일(`closeDt`)과 함께 보고 날짜가 있는 쪽을 씁니다. 날짜가 없으면 상시 채용, 마감일에 `채용시까지`가 있으면 접수 시 마감 |
| 급여 | 목록의 `salTpNm`·`sal`(예: `연봉 3000만원 ~ 3500만원`), 없으면 상세 `salTpNm` |

| 일학습병행 채용공고 칸 | 고용24 값 |
| --- | --- |
| 회사명 | 학습기업. Open API에 이름 항목이 없어 상세 화면의 학습기업 이름을 씁니다. 화면을 못 읽으면 과정명(`2026년_공동훈련센터형_선박도장_L2_25V1_거제대학교_주식회사화인기업`)의 마지막 `_` 뒤를 쓰고(2026-09-30 기준 21건 모두 같은 모양), `_`도 없으면 훈련기관명(`inoNm`). 과정명과 화면의 표기가 다른 경우가 있습니다(`(주)자이솜`과 `주식회사자이솜`) |
| 제목 | 과정명(`trprNm`) 그대로 |
| 고용 형태 | 일학습병행(`WORK_STUDY`) |
| 직군·직무·산업 | 비웁니다. 과정은 NCS 코드로 분류되어 있고 `Work24JobRoles` 표는 직종코드 기준입니다 |
| 경력·학력 | 조건을 주지 않아 경력 무관·학력 무관 |
| 근무 지역 | 목록의 지역코드(`trngAreaCd`, 5자리 행정구역 코드). 없으면 주소(`address`)의 지역명 |
| 모집 기간·인원 | 수집 시각부터 훈련 시작일 23:59:59까지, 시작일이 지났으면 상시 채용. 인원은 `yardMan`(0이면 비움) |
| 본문 | 기업·팀 소개에 학습기업·훈련기관·주소·홈페이지, 담당 업무에 훈련 분야(`ncsNm`)·훈련 유형·훈련 기간과 상세 화면의 OJT·Off-JT 훈련시간·`[훈련목적]`·`[주요 훈련 내용]`·`[현장 교육훈련(OJT) 편성]`(교과목, 능력단위, 필수 여부, 시간), 자격 요건에 상세 화면의 훈련 대상 요건, 채용 안내에 문의 전화(`telNo`) |
| 지원 | 외부 페이지, 원문 링크(`titleLink`) |

일학습병행도 **고용24 과정 상세 화면**(`selectJobAndStudyTracseDetail.do`)을 과정마다 한 번 읽습니다. Open API에는 학습기업 이름과 훈련 내용이 없기 때문입니다. 화면을 못 읽으면 Open API 값만으로 등록합니다.

- 화면 구조는 2026-09-30 실제 과정 6개(공동훈련센터형 5개, 도제학교 1개)로 확인했습니다.
- 확인한 과정은 모두 주요 훈련 내용과 훈련 대상 요건에 `PDMS 시스템 개발보고서 참고`라는 안내 문구만 있었습니다. 이 문구와 `-`는 값이 없는 것으로 보고 비웁니다.
- 사업장 외 교육훈련(Off-JT)은 확인한 과정 모두 훈련내용과 편성이 비어 있어 훈련시간만 읽습니다.
- 화면에도 급여·근무시간 같은 채용 조건은 없습니다. 제목을 과정명 그대로 두는 것은 **확인 필요**입니다.

| 부트캠프 칸 | 고용24 값 |
| --- | --- |
| 운영 회사·과정명 | `inoNm`·`trprNm` |
| 프로그램 유형 | 목록의 훈련유형 이름(`trainTarget`, 예: `K-디지털 트레이닝`, `국가기간전략산업직종`) |
| 진행 방식 | 훈련방법 코드 `traingMthCd`: M1005 인터넷 → 온라인, M1010 혼합·M1014 스마트혼합 → 온·오프라인, 그 밖 오프라인 |
| 교육 기간·정원 | `traStartDate`~`traEndDate`, `yardMan`(0이면 비움) |
| 수강료 | 교육생이 내는 **본인부담액**(`tgcrGnrlTrneOwepAllt`). 목록의 수강비(`courseMan`)는 정부 지원금을 포함한 총 훈련비라(예: 2,268만 원 과정의 본인부담 60만 원) 쓰지 않습니다. 수강료 유형은 국비 지원 |
| 모집 기간 | 목록에 없어 수집 시각부터 개강일 23:59:59까지 |
| 로고 | 훈련기관 소개 화면(목록의 `subTitleLink`, `selectTrainInstitution.do`)의 로고를 오공고 이미지 저장소(S3)로 옮긴 주소. 옮기지 못했으면 `null` |
| 대표 이미지 | 비웁니다. 부트캠프 목록·상세의 `representativeImageUrl`은 `null`이며 클라이언트가 기본 이미지를 그립니다. 훈련기관 사진에는 사람이 찍힌 행사 사진이나 로고가 섞여 있어 목록에 자동으로 걸지 않습니다. 기업회원·AI 서버 등록 요청은 계속 대표 이미지를 필수로 받습니다 |
| 상세 사진 | 훈련기관 소개 화면의 훈련기관 사진(확인한 기관은 모두 5장)을 저장소로 옮겨 `bootcamp_images`에 화면 순서대로 넣습니다. 설명은 훈련기관이 붙인 이름(강의실, 안내데스크 등) |
| 지원 | 외부 페이지, 지원 링크는 원문 링크(`titleLink`)와 같습니다 |
| 파트너사 | 과정명 앞 괄호의 기업 이름이 `Work24PartnerCompanies` 표에 있으면 그 기업 하나(예: `[kt cloud] 생성형AI 과정` → `kt cloud`). 없으면 비웁니다 |
| 본문 | Open API 값의 `라벨: 값` 줄 뒤에 상세 화면의 `[훈련목표]`, `[교과목]`(교과목명·시간·세부내용, 수업 순서), `[훈련교재]`(교재명)를 빈 줄로 띄워 덧붙입니다 |
| 지원 자격 및 전형 | 상세 화면 개요 표의 훈련대상 요건. 과정에 따라 `훈련대상자요건` 한 칸이거나 선수학습·직무경력·기취득자격 세 칸입니다 |
| 교육 특징 | 상세 화면 개요 표의 훈련과정의 장점. 없는 과정이 많습니다 |
| 강사 정보 | 상세 화면의 훈련강사를 `가려진 이름 (전공): 자격` 줄로 |
| 커리큘럼 | 시간표에서 교과목마다 수업이 있는 주를 찾아 이어진 주끼리 한 구간으로 묶습니다. 1주차는 첫 수업이 있는 주(월~일)이고, 중간에 수업이 없는 주가 있으면 구간을 나눕니다. 입학 OT·수료식처럼 짧은 교과목도 그대로 넣습니다. 시간표가 없으면 비웁니다 |

- 2026-09-29 실제 인증키로 목록·상세 응답을 확인했습니다. 날짜 모양(`26-09-28`, `2026-10-30`), 코드 값, 항목 위치는 명세와 같았습니다.

#### 연계 기업을 파트너사로 넣는 기준

- 결정일: 2026-09-30 / 리뷰 상태: 팀 리뷰 필요
- 고용24에는 기업 연계 과정인지 알려 주는 항목이 없습니다. 목록·상세 API의 항목, 공통코드(훈련종류의 산업맞춤형·하이테크형·아카데미형, 훈련기관 구분의 사업주 시설), K-디지털 훈련 검색 화면의 세부 유형(K-디지털트레이닝·단기·기초역량훈련·AI캠퍼스)을 확인했지만 구분할 수 없었습니다. 훈련종류 코드는 목록 조건으로 넣어도 무시되고, 훈련기관 구분은 기업 연계 과정을 운영하는 협회·교육원과 맞지 않습니다.
- 그래서 과정명 앞 괄호를 봅니다. 기업과 함께 운영하는 과정은 과정명을 기업 이름 괄호로 시작하는 관례가 있습니다. 직종이나 과정 성격을 적은 괄호(`[취업기업확대]`, `(스마트웹&콘텐츠개발)`)가 더 많아, 괄호 안 글자를 그대로 쓰지 않고 표에 있는 이름만 인정합니다.
- 표는 2026-09-30 목록(717건)의 괄호 68개 중 기업·브랜드 이름으로 고른 26개 표기입니다. 과정 브랜드 이름은 운영 기업 이름으로 바꿉니다(`이스트캠프` → `이스트소프트`, `MBC 미디어 캠퍼스` → `MBC`). **새 기업은 표에 추가해야 잡힙니다.**
- 괄호 없이 기업이 직접 운영하는 과정(훈련기관이 기업인 경우)과 이미 등록된 부트캠프에는 들어가지 않습니다.
- 이름표에 걸린 과정은 기업 연계 과정(`bootcamps.enterprise_linked`)으로도 표시해 공개 목록에서 앞에 옵니다. 필터로는 제공하지 않습니다.

### 부트캠프 상세 사진

- 결정일: 2026-09-30 / 리뷰 상태: 팀 리뷰 필요
- 사용자 `GET /api/v1/bootcamps/{bootcampId}`와 관리자 부트캠프 상세 응답의 `images`는 상세에서만 보여 주는 사진 배열입니다. 항목은 `{ url, caption, displayOrder }`이고 `displayOrder` 오름차순이며, `caption`은 없으면 `null`입니다.
- 사진이 없으면 빈 배열입니다. 지금은 고용24 수집만 사진을 넣고, 기업회원·AI 서버 등록과 수정 API에는 사진 입력이 없습니다. 수정해도 사진은 그대로입니다.
- 목록 응답에는 넣지 않습니다.

### 검수와 노출

기업회원이 올린 채용공고·부트캠프는 검수 대기(`PENDING`)이면서 비노출로 시작합니다. 크롤링 수집분은 검수 상태가 없고(`null`) 등록하면 곧바로 게시합니다.

| 동작 | 검수 상태 | 노출 |
| --- | --- | --- |
| 기업회원 등록 | `PENDING` | 비노출 |
| 운영자 승인 | `APPROVED` | 곧바로 게시 |
| 운영자 대리 등록 | `APPROVED` | 요청의 `visibility`(기본 노출) |
| 운영자 반려(사유 필수) | `REJECTED` | 비노출 |
| 기업회원 수정, 운영자 판정 되돌리기 | `PENDING` | 비노출 |

- 운영자 대리 등록([REST API 설계의 비즈니스 회원 공고 대리 등록](rest-api-design.md#비즈니스-회원-공고-대리-등록))은 기업회원 등록과 같이 검수 대기로 만든 뒤 같은 트랜잭션에서 승인합니다. 승인 경로를 그대로 타므로 채용공고는 처음 승인 일시(`first_approved_at`)가 남아 사용자 화면의 `registeredAt`이 됩니다. 비노출을 고르면 승인한 뒤 숨깁니다(2026-11-05, LC-3574).
- 승인되지 않은 기업회원 콘텐츠의 게시는 도메인이 막습니다(409 `REVIEW_NOT_APPROVED`). 게시 요청이 사용자 API에서 오든 관리자 API에서 오든 같습니다.
- AI 서버 교체는 값만 바꾸고 노출은 바꾸지 않습니다. 운영자가 관리자 콘솔에서 내용을 고친 공고(`jobs.content_edited_at`)는 AI 서버 교체가 내용과 원문을 바꾸지 않습니다([REST API 설계의 AI 서버 채용공고](rest-api-design.md#ai-서버-채용공고), 2026-11-05, LC-3567).
- 승인과 동시에 게시하는 이유는 승인 결과를 기업회원에게 알릴 경로가 아직 없어서입니다. 다시 게시를 누르게 하면 승인된 콘텐츠가 비노출로 남습니다.
- 반려 기록은 `content_rejections`에 콘텐츠마다 한 행으로 둡니다. 반려가 풀리면 소프트 삭제했다가 다시 반려하면 되살리고, 콘텐츠를 삭제해도 기록은 남깁니다.
- 부트캠프도 채용공고와 같은 `publication_status`·`review_status` 칼럼을 둡니다. 사용자 공개 조회는 게시 상태, 모집 상태, 공개 기간을 모두 확인합니다.
- 이미 게시 중이던 기업회원 콘텐츠는 승인으로 봅니다.
- **확인 필요:** 반려 사유를 기업회원에게 전달하는 경로(메일·알림)는 정하지 않았습니다. 지금은 기록만 합니다.

## 6. 검토했지만 선택하지 않은 대안

- **core에서 응답을 공유:** API 중복은 줄지만 core가 HTTP 응답 형식을 소유하게 되어 제외했습니다.
- **`web-common` 모듈 추가:** 현재 공유 대상이 작은 DTO 하나뿐이라 모듈 비용이 더 커 제외했습니다.
- **`ResponseBodyAdvice`로 자동 래핑:** Controller 반환형만으로 외부 계약을 알기 어렵고 예외·파일 응답을 구분하는 숨은 규칙이 생겨 제외했습니다.
- **렛츠커리어의 페이지 번호를 그대로 복제:** 요청은 1 기반이고 응답은 0 기반인 불일치가 있어 양쪽을 1 기반으로 통일했습니다.
- **Spring `Pageable`을 계층 전체에 전달:** Spring 타입과 임의 정렬 입력이 Business·core 계약으로 퍼지므로 제외했습니다.

관리자 도메인 API를 추가할 때 이 문서의 적용 범위와 구현 상태를 갱신해야 합니다.

### 사용자 알림함

- 개인 알림과 가입 이후 공통 공지를 같은 목록으로 제공한다. 개인은 source=PERSONAL·숫자 id, 공통은 source=BROADCAST·id=null·UUID batchId이며 sourceId는 문자열 식별자다. 공통 항목 body는 전체 본문이고 preview는 최대 100자다. 공통 한 건 읽음은 PATCH `/api/v1/users/me/notifications/broadcasts/{batchId}/read`를 사용하며 목록·미읽음·전체 읽음에도 포함한다.

- 결정일: 2026-10-21 / 리뷰 상태: 팀 리뷰 필요
- `GET /api/v1/users/me/notifications`는 댓글 소식을 `items`, `nextCursor`, `hasNext`로 반환한다. 1부터 시작하는 page 목록의 예외로 커서를 쓰며 기본 `size=20`, 최대 100이다. 생성 시각·ID 내림차순으로 새 소식 삽입 중 페이지 이동을 지원한다.
- 최근 30일 경계의 본인 미삭제 알림만 반환한다. 목록 항목의 표시 이름·이미지·제목·미리보기는 생성 당시 스냅샷이며 `isRead`는 `readAt` 존재 여부다. 비어 있으면 `items: []`, 다음 페이지가 없으면 `nextCursor: null`, `hasNext: false`다.
- `GET /api/v1/users/me/notifications/unread-count`의 `data.count`는 실제 Long 개수다. 두 읽음 PATCH는 본문 없이 호출하고 200, `data: null`로 응답한다. 한 건 읽음의 타인·만료·삭제·없는 알림은 404 `USER_NOTIFICATION_NOT_FOUND`다.
- 인증·요청·응답·예외는 [알림함 API 계약](../../ogonggo-api-user/src/main/kotlin/com/ogonggo/userapi/usernotification/presentation/UserNotificationApi.kt)을, 댓글 생성의 알림 적재는 [알림 추가 가이드](notification-extension-guide.md#댓글-자동-알림과-사용자-알림함)를 따른다.

### 어드민 FCM 발송 묶음

- deliveryTargetType=DIRECT는 기기별 작업, TOPIC은 전체 토픽 작업이다. TOPIC enqueuedCount는 1이며 결과도 요청 한 건 단위다. noTokenUserCount는 DB상 토큰 없는 활성 회원 수이고 기존 skippedNoTokenUserCount는 호환용 별칭이다. 토픽 전환 설정과 알림함 동작은 [알림 가이드](notification-extension-guide.md#전체-토픽-발송과-공통-알림함)를 따른다. 아래 토큰별 설명은 DIRECT에 해당한다.

- 생성은 201이며 `batchId`와 대상 회원 수·실제 수신 회원 수·토큰별 적재 수·토큰 없음/비활성 제외 회원 수를 반환한다. 토큰이 없어 0건이어도 묶음은 생성한다.
- 조회는 200이며 운영 정보, `sentCount`·`failedCount`·`unknownCount`·`pendingCount`·`expiredCount`, `completed`와 상태·`resultCode`별 사유 건수를 반환한다. `pendingCount`는 `PENDING`과 `PROCESSING`을 포함하며, 24시간 뒤 `PENDING`은 `expiredCount`로 이동하지만 아직 처리 중인 `PROCESSING`이 있으면 `completed=false`다. 성공은 provider 접수이며 미확정과 기한 초과를 실패에 합치지 않는다.
- `dispatchExpiresAt`은 발송 대기 종료 시각, `resultsAvailableUntil`은 조회 종료 시각이다. 생성 후 정확히 30일부터 404이며 관련 정책은 [어드민 FCM 발송](notification-extension-guide.md#어드민-fcm-발송)을 따른다.

### 관리자 가입 환영 이메일 재발송

- `POST /api/v1/admin/general-members/{userId}/welcome-email-resends`는 요청 본문 없이 수신 회원 ID로 새 발송 기록을 생성한다. 201 응답의 `data`는 `notificationId`, `recipientUserId`, `templateCode`(`sign_up_welcome`), `scheduledAt`이다.
- `notificationId`는 새 발송 기록, `recipientUserId`는 수신 회원을 가리킨다. `scheduledAt`은 서울 기준 적재·발송 예정 시각이며 실제 접수 시각이 아니다. `sentAt`은 실제 처리가 끝난 뒤 최근 알림 결과 조회에서 확인한다.
- 수신 이메일·본문·배치 ID는 반환하지 않는다. 실패와 반복 호출 규칙은 [관리자 이메일 재발송](notification-extension-guide.md#관리자-가입-환영-이메일-재발송)을 따른다.
