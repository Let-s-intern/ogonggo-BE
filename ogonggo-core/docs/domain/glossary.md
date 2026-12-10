# 오공고 용어 사전

- 최종 변경일: 2026-12-08
- 예상 독자: 오공고를 처음 맡는 개발자, 기획·디자인과 대화하는 개발자
- 리뷰 상태: 팀 리뷰 필요

기획에서 쓰는 말과 코드 이름을 짝지은 사전입니다. 코드를 읽다가 모르는 이름이 나오거나, 기획 용어를 코드에서 찾을 때 씁니다. 도메인 사이의 관계는 [도메인 개념도](domain-map.md)를 봅니다.

새 개념을 추가하거나 이름을 바꾸면 이 표도 함께 고칩니다. enum 값 전체는 코드가 기준이며, 여기에는 이해에 필요한 값만 적습니다.

## 1. 채용 콘텐츠

| 용어 | 코드 | 설명 |
| --- | --- | --- |
| 채용공고, 공고 | `Job` | 회사의 채용 정보. 회원은 원문 링크로 나가서 지원합니다. |
| 직군 / 직무 | `JobField` / `JobRole` | 직군은 큰 분류(IT·개발, 마케팅·광고 등), 직무는 직군 아래의 세부 분류(백엔드 등)입니다. 직무마다 속한 직군이 정해져 있습니다. 2026-10-12 AI·데이터·디자인·상품기획·MD·회계·세무·재무·고객상담·TM·미디어·엔터 직군을 IT·개발·기획·전략·HR·총무·마케팅·광고로 합치고 그 직무를 옮겼습니다. 2026-10-15 IT·개발 직무를 16개로 묶고 기획이 뺀 직무를 지웠습니다. |
| 고용 형태 | `JobEmploymentType` | 정규직, 계약직, 인턴, 파트타임, 일학습병행, 미래내일 일경험, 기타 |
| 경력 유형 | `JobExperienceType` | 신입, 경력, 신입·경력, 경력 무관 |
| 모집 기간 유형 | `JobRecruitmentType`, `BootcampRecruitmentType` | 기간 모집(마감일 있음) 또는 상시 모집 |
| 공고 분석 | `JobAnalysis` | 채용공고를 AI로 요약한 결과. AI 서버가 만들어 보내며, 공고마다 하나입니다. 본문 해시가 달라지면 보여 주지 않고 다시 요약합니다. 운영자가 고친 분석(`editedAt`)은 본문이 바뀌기 전까지 AI 서버가 덮어쓰지 않습니다(LC-3567). |
| 태그 | `Tag`, `JobTag` | 공고에 붙는 자유 태그 |
| 공고 본문 항목 | `JobContentField` | 회사 및 팀 소개, 주요 업무, 자격 요건, 우대 사항 등 공고 상세의 구획 |
| 부트캠프 | `Bootcamp` | 취업 준비생을 위한 교육 과정. 공고처럼 외부 페이지에서 신청합니다. |
| 부트캠프 분류 | `BootcampCategory` | KDT(고용24에서 수집한 K-디지털 트레이닝), 새싹(크롤러가 수집한 과정). 저장값이 아니라 조회할 때 등록 경로로 가릅니다. |
| 커리큘럼 / 파트너사 | `BootcampCurriculum` / `BootcampPartner` | 부트캠프의 회차별 교육 내용 / 참여 기업 |
| 운영 방식 | `BootcampOperationType` | 온라인, 오프라인, 온·오프라인 |
| 수강료 유형 | `BootcampTuitionType` | 무료, 유료, 국비 지원 |
| 지표 | `JobMetric`, `BootcampMetric` | 조회 수·북마크 수 같은 집계. 인기순 정렬에 씁니다. 조회 수는 상세 조회 GET이 아니라 브라우저가 보내는 조회 이벤트(`VIEW`)로 올리며, 같은 방문자의 1분 안 재조회와 봇은 올리지 않습니다. 2026-11-24 이전 값은 상세 GET마다 올린 것이라 그대로 둡니다. |

## 2. 상태

같은 콘텐츠에 상태가 여러 개 있어 헷갈리기 쉽습니다. **모집 상태는 시간이, 게시 상태는 사람이, 검수 상태는 관리자가** 바꾼다고 기억하면 됩니다. 상태가 바뀌는 흐름은 [라이프사이클](lifecycles.md)에 있습니다.

| 용어 | 코드 | 값 | 설명 |
| --- | --- | --- | --- |
| 모집 상태 | `JobRecruitmentStatus`, `BootcampRecruitmentStatus`, `RecruitmentPostRecruitmentStatus` | 모집 중, 마감 | 마감일이 지나면 스케줄 작업이 마감으로 바꿉니다. |
| 게시 상태 | `JobPublicationStatus`, `BootcampPublicationStatus`, `RecruitmentPostPublicationStatus` | 초안(임시저장), 게시(공개), 숨김(비공개) | 회원에게 보이는지 여부입니다. |
| 검수 상태 | `ContentReviewStatus` | 검수 대기, 승인, 반려 | 기업 회원이 올린 콘텐츠에만 있고 나머지는 `null`입니다. 승인해야 게시할 수 있습니다. |
| 반려 사유 | `ContentRejection` | | 관리자가 반려하며 남긴 말. 콘텐츠마다 한 행입니다. |
| 검수 완료(공고 점검) | `Job.inspectedAt`, `Job.inspectedByUserId` | 검수 완료, 미검수(`null`) | 운영자가 이미 게시된 채용공고를 어드민 `오늘 올라온 공고` 화면에서 직접 훑어봤다는 기록입니다. 위 검수 상태(기업회원 공고의 게시 전 승인)와 다른 개념이라 코드·API 이름은 `inspection`으로 가릅니다. 노출을 바꾸지 않고, 운영자가 내용을 고쳐도 지우지 않습니다. AI 서버가 다시 수집해 본문이나 원문이 바뀌면 지웁니다(LC-3567). |
| 운영자 내용 수정 | `Job.contentEditedAt`, `Job.contentEditedByUserId` | 운영자 수정, 수정 없음(`null`) | 운영자가 관리자 콘솔에서 공고의 제목·본문·공고 정보·원문을 마지막으로 고친 기록입니다. 값이 있으면 AI 서버가 다시 수집해도 공고 내용과 원문을 바꾸지 않습니다. 자동으로 풀리지 않습니다(LC-3567). |
| 등록 경로 | `ContentSource` | 크롤링(`CRAWLER`), 고용24(`WORK24`), 비즈니스 등록(`COMPANY`) | 콘텐츠가 들어온 곳. 등록 후 바뀌지 않습니다. |
| 회원 상태 | `UserStatus` | 활성, 탈퇴, 정지 | |

## 3. 모집글과 취준고민

| 용어 | 코드 | 설명 |
| --- | --- | --- |
| 모집글 | `RecruitmentPost` | 사이드 프로젝트·스터디 팀원을 모으는 글 |
| 모집 유형 | `RecruitmentPostType` | 사이드 프로젝트, 스터디 |
| 모집 포지션 | `RecruitmentPostPosition` | 백엔드, 프론트엔드, 디자인, 기획, 마케팅, 기타 |
| 연락 수단 | `RecruitmentPostContactMethod` | 카카오톡 오픈채팅, 이메일, 슬랙, 디스코드 |
| 모집글 지원 기록 | `RecruitmentPostApplication` | 회원이 모집글의 연락처를 열었거나 스크랩을 지원 준비로 옮긴 기록. **실제 지원서 제출이 아닙니다.** |
| 댓글 신고 | `RecruitmentPostCommentReport` | 모집글 댓글에 대한 신고 |
| 취준고민, 고민글 | `Concern` | 취업 준비 고민을 묻는 게시판 글. 본문은 모집글처럼 Lexical EditorState JSON이고, 사진은 본문 밖 첨부입니다. |
| 고민글 사진 | `ConcernImage` | 고민글에 첨부한 사진. 본문 밖에 최대 3장, 순서대로 보입니다. |
| 모집글 사진 | `RecruitmentPostImage` | 모집글에 첨부한 사진. 본문 밖에 최대 3장, 순서대로 보입니다. |
| 답변 / 답글 | `ConcernComment` | 고민글의 부모 댓글이 답변, 답변에 단 1단계 대댓글이 답글입니다. |
| 공식 답변 | `ConcernComment.official` | 작성 당시 관리자가 쓴 답변. 나중에 역할이 바뀌어도 그대로 둡니다. |
| 고민 카테고리 | `ConcernCategory` | 공고 질문, 직무·커리어, 서류·면접, 사이드·경험, 기타 |

## 4. 사용자 활동

| 용어 | 코드 | 설명 |
| --- | --- | --- |
| 북마크, 스크랩 | `JobBookmark`, `BootcampBookmark`, `RecruitmentPostBookmark` | 회원이 저장한 콘텐츠. 공고·부트캠프 북마크는 지원 단계도 함께 가집니다. |
| 지원 단계 (공고) | `JobApplicationStatus` | 스크랩 → 지원 준비 중 → 지원 완료 → 면접 → 합격 / 불합격. 회원이 직접 옮깁니다. |
| 신청 단계 (부트캠프) | `BootcampApplicationStatus` | 스크랩 → 신청 전 → 신청 완료 → 활동 중 → 활동 완료 |
| 진행 단계 (모집글) | `RecruitmentPostApplicationProgressStatus` | 지원 준비 중 → 지원 완료 → 활동 중 → 활동 완료 |
| 원문 이동 | `SourceUrlClick` | 회원이 공고 원문이나 부트캠프 지원 페이지로 나간 기록. 취소할 수 없고 회원·콘텐츠마다 한 행입니다. |
| 채용공고 달력 | `JobCalendarSearchCondition` | 공고를 모집 기간·마감일 기준으로 달력에 펼쳐 보는 화면. 북마크한 공고만 거를 수 있습니다. |

## 5. 회원과 외부 연동

| 용어 | 코드 | 설명 |
| --- | --- | --- |
| 회원 | `User` | 오공고 계정. 일반 회원, 멘토, 기업 회원, 관리자를 역할로 구분합니다. |
| 일반 회원 | `UserRole.USER` | 렛츠커리어 계정과 1:1로 대응하는 회원. 오공고는 비밀번호를 갖지 않습니다. |
| 기업 회원, 비즈니스 회원 | `UserRole.COMPANY` | 공고·부트캠프를 직접 등록하는 회원. 오공고가 이메일·비밀번호를 직접 가집니다. |
| 멘토 | `UserRole.MENTOR` | 렛츠커리어 멘토. 일반 회원과 같은 기능을 쓰고 댓글에 멘토로 표시됩니다. 최초 가입 때 렛츠커리어 멘토면 부여하고, 이후에는 관리자가 바꿉니다. |
| 관리자 | `UserRole.ADMIN` | 관리자 콘솔을 쓰는 운영자. 댓글에는 멘토보다 위 등급으로 표시됩니다. |
| 회원 프로필 | `UserProfile` | 렛츠커리어 프로필의 사본과 학년·희망 조건 같은 오공고 정보 |
| 기업 프로필 | `CompanyProfile` | 기관명, 로고, 담당자 정보와 가입할 때 받는 사업자 번호, 기업 형태, 직원 수, 산업, 주소, 홈페이지, 담당자 직책·담당 업무, 추천인. 가입 정보는 형식만 검사하고 진위는 확인하지 않으며, 칼럼을 더하기 전에 가입한 회원은 비어 있습니다. |
| 사업자 번호 종류 | `CompanyBusinessNumberType` | 사업자등록번호(`BUSINESS_REGISTRATION`, 숫자 10자리), 법인등록번호(`CORPORATE_REGISTRATION`, 숫자 13자리), 해외 기업(`OVERSEAS`, 번호 없음). 번호는 종류 없이 둘 수 없고 숫자만 저장합니다. 한 회사에 담당자 계정이 여럿일 수 있어 번호는 유니크가 아닙니다. |
| 기업 형태 | `CompanyType` | 대기업, 중견기업, 중소기업, 스타트업, 외국계, 공공기관·공기업, 비영리·단체. 회원이 고른 값입니다. |
| 직원 수 구간 | `CompanyEmployeeCountRange` | 1~9명, 10~49명, 50~99명, 100~299명, 300~999명, 1,000명 이상 |
| 담당 업무 | `CompanyManagerDuty` | 기업 회원 담당자의 업무. 인사·채용, 대표·경영, 마케팅·홍보, 기타. 직책(`managerTitle`, 자유 입력)과 따로 고릅니다. |
| FCM 토큰 | `UserFcmToken` | 회원의 설치별 푸시 수신 토큰. 해제하면 원문·활성 해시·활성 슬롯을 비우고 행과 해제 시각을 남깁니다. |
| 설치 식별자 | `UserFcmToken.deviceId` | 클라이언트가 설치별로 생성·유지하는 UUID. 같은 설치의 토큰 갱신과 계정 전환을 식별합니다. 기존 클라이언트는 null입니다. |
| 활성 토큰 슬롯 | `UserFcmToken.activeSlot` | 설치 UUID 또는 `legacy:{userId}`인 DB 중복 방지 키. 활성 토큰 해시와 각각 유니크 제약을 가집니다. |
| 학년 | `UserGrade` | 1~4학년, 5학년 이상, 졸업생 |
| 렛츠커리어 | | 오공고와 연결된 외부 서비스. 일반 회원의 로그인과 프로필을 소유합니다. |
| 렛츠커리어 전송 대기 | `LetsCareerJobProfileOutbox` | 렛츠커리어로 보낼 학력·희망 조건 변경. 회원마다 한 행이고 스케줄 작업이 최신 값을 보냅니다. |
| 닉네임 전송 대기 | `LetsCareerNicknameOutbox` | 렛츠커리어로 보낼 닉네임 변경. 회원마다 한 행이고 스케줄 작업이 최신 닉네임과 수정 일시를 보냅니다. |
| 가입 경로 | `LetsCareerAuthProvider` | 렛츠커리어 가입 경로(카카오, 네이버, 구글, 이메일) |
| 유입 구분 | `UserInflowSource` | 렛츠커리어 기존 회원(`LETSCAREER`)인지 오공고로 처음 들어온 회원(`OGONGGO`)인지. 렛츠커리어 계정이 처음 로그인한 서비스로 정하고, 그 기록이 없는 과거 계정만 가입 일시 차이(1시간)로 정합니다. |
| 고용24 | `ContentSource.WORK24` | 정부 고용 정보 포털. 채용공고와 훈련 과정을 수집합니다. |
| 외부 식별값 | `externalId` | 고용24가 매긴 공고·과정 번호. 같은 콘텐츠를 다시 수집하지 않는 데 씁니다. |

## 6. 추천

오공고가 회원에게 "이걸 보세요"라고 골라 주는 개념입니다. 고르는 주체와 저장 여부가 서로 달라 헷갈리기 쉽습니다.

| 용어 | 코드 | 누가 고르나 | 설명 |
| --- | --- | --- | --- |
| 오늘의 공고 | `TodayJob` | 운영자 | 운영자가 고른 오늘의 추천 공고 목록. 공고마다 카드에 보여 줄 추천 문구(제목 30자·설명 200자)를 함께 둡니다. 목록을 바꿀 때마다 기존 행을 모두 지우고 새로 넣으며, 회원에게는 그중 게시 중인 공고만 보입니다. |
| 렛츠커리어 콘텐츠 | `LetsCareerContent` | | 렛츠커리어의 프로그램·자료집·블로그의 사본. 스케줄 작업이 렛츠커리어 목록으로 덮어쓰고, 목록에서 빠진 콘텐츠는 지운 것으로 표시했다가 다시 나오면 되살립니다. |
| 콘텐츠 종류 | `LetsCareerContentKind` | | 챌린지, 라이브, VOD, 가이드북, 서류 진단, 무료 자료집, 블로그. 추천할 때는 프로그램(앞의 다섯)·자료집·블로그 세 갈래로 묶어 섞습니다. |
| 추천 태그 | `LetsCareerContentTags` | AI 서버 | 콘텐츠에 붙인 직군·직무·준비 단계. 직군·직무는 채용공고와 같은 enum이고, 비어 있으면 모든 직무용입니다. 콘텐츠 제목·설명이 바뀌면 다시 태그합니다. 태그가 없는 콘텐츠는 추천하지 않습니다. |
| 준비 단계 | `LetsCareerContentTopic` | | 콘텐츠가 다루는 취업 준비 단계(이력서, 자기소개서, 포트폴리오, 면접, 인적성·필기 등). 공고 분석의 제출 서류·전형과 맞춰 봅니다. |
| 공고별 렛츠커리어 콘텐츠 추천 | `LetsCareerContentRecommendPolicy` | 오공고 | 채용공고 상세에서 그 공고에 맞는 콘텐츠 3개. 모집 기간인 콘텐츠 중 직무 일치 +5, 직군 일치 +3, 준비 단계 일치 하나에 +2(최대 두 개)로 점수를 매기고, 한 갈래가 두 개를 넘지 않게 섞습니다. 저장하지 않고 공고를 열 때마다 계산하며, 같은 공고는 늘 같은 결과가 나옵니다. |
| 추천 챌린지 | `challenge` 패키지 | 렛츠커리어 (무작위) | 렛츠커리어에서 모집 중인 챌린지 최대 3개. 지금은 렛츠커리어 서버가 회원과 상관없이 무작위로 고릅니다. 로그인한 일반 회원이면 렛츠커리어 회원 식별자를 함께 넘기지만 아직 고르는 데 쓰지 않습니다. 오공고는 저장하지 않고 화면을 열 때마다 받아 와 그대로 보여 주며, 실패하면 빈 목록으로 응답합니다. |

## 7. 알림

| 용어 | 코드 | 설명 |
| --- | --- | --- |
| 사용자 알림함 | `UserNotification` | 수신자에게 보관하는 댓글 소식 또는 관리자 메시지 한 건. 읽음은 `readAt`으로 표시하며, 토큰·푸시 결과와 독립적으로 최근 30일을 조회합니다. |
| 알림 종류 | `UserNotificationType` | 모집글 부모 댓글의 답글(`SIDE_STUDY_COMMENT_REPLY`), 취준고민 최상위 댓글(`CONCERN_COMMENT`), 관리자 메시지(`ADMIN_NOTIFICATION`) |
| 푸시 생략 사유 | `UserNotificationPushSkipReason` | 생성 시 활성 토큰이 없는 `NO_ACTIVE_TOKEN`. 이후 토큰 등록 때 재발송하지 않습니다. |
| 발송 묶음 | `NotificationBatch` | 어드민의 FCM 요청 운영 기록. 회원별 알림함과 토큰별 발송은 각각 `UserNotification.batchId`·`Notification.batchId`로 묶으며 DIRECT 적재 수는 토큰 수, TOPIC 적재 수는 1건입니다. 토픽 배치는 공통 공지 원문으로 사용하고 회원별 읽음은 NotificationBroadcastRead에 저장합니다. 선택한 푸시 이미지는 `imageId`·`imageUrl`로 기록합니다. |
| 발송 대상 종류 | `NotificationBatchTargetType` | 지정 회원(`USER_IDS`), 전체 활성 회원(`ALL`), 활성 일반 회원(`GENERAL_MEMBERS`, 역할 USER·MENTOR·ADMIN), 활성 기업 회원(`COMPANY_MEMBERS`, 역할 COMPANY), 희망 직무가 맞는 활성 일반 회원(`JOB_ROLES`). 전체·일반·기업은 같은 이름의 토픽 구독 대상이기도 합니다. |
| 렛츠커리어 희망 직무 선택지 | `LetsCareerWishJobCatalog` | 렛츠커리어 커리어 정보 화면의 직군·직무 고정 목록. 회원 희망 직무는 이 직무 이름을 `", "`로 이어 저장합니다. 공고 직군(`JobRole`)과 다른 목록입니다. |
| 광고성 발송 | `NotificationBatch.advertisement` | 렛츠커리어 마케팅 수신 동의자에게만 기기마다 보내는 관리자 발송. 동의 값은 렛츠커리어에만 있어 발송 등록 때 묻습니다. |
| 공통 공지 읽음 | `NotificationBroadcastRead` | 토픽 공지(전체·일반회원·기업회원)를 읽은 회원과 배치·최초 읽음 시각. 읽기 전에는 회원별 행을 만들지 않습니다. |
| 토픽 구독 동기화 | `FcmTopicSyncTask` | 토픽·토큰별 최신 구독 희망 상태와 요청 revision, 실패 재처리 정보. FCM 접수 결과와 사용자 읽음 상태와는 별개입니다. |
| 발송 기록 | `Notification` | 개별 주소 또는 FCM 토픽의 발송 대기·처리 중·결과. `PROCESSING`은 provider 요청 후 결과를 기다리는 상태이며, 알림함이 있으면 `userNotificationId`로 연결합니다. |
| 알림 처리 중 | `NotificationStatus.PROCESSING` | provider 요청을 시작해 응답 또는 결과 저장을 기다리는 상태. provider별 stale timeout을 넘기면 해당 provider 정책으로 복구합니다. |
| 알림 provider | `NotificationProvider` | 알림 발송을 맡는 시스템. 현재 NHN 알림톡, SMTP 이메일, Firebase FCM이며 stale 처리 정책을 각각 설정합니다. |
| 제공자 명시적 발송 거절 | `NotificationFailureCategory.PROVIDER_REJECTED` | NHN `-1031`처럼 전체 수신자의 실패가 확인된 결과. 세부 실패 원인을 모르는 경우에도 접수 여부 미확정인 `UNKNOWN`과 구분해 `FAILED`로 기록합니다. |

## 8. 운영·기반

| 용어 | 코드 | 설명 |
| --- | --- | --- |
| 공지 | `Announcement` | 관리자가 올리는 공지. 노출 여부와 상단 고정을 따로 관리합니다. |
| 공지 카테고리 | `AnnouncementCategory` | 오공고 업데이트(`OGONGGO_UPDATE`), 새로운 공고 노트(`NEW_JOB_NOTE`), 서비스 안내(`SERVICE_NOTICE`), 비즈니스 공지(`BUSINESS_NOTICE`). 공지사항 화면의 카테고리 칸입니다. 새로운 공고 노트는 나중에 자동으로 올릴 주기 정리 글이고, 비즈니스 공지는 기업회원에게 알리는 공지입니다. |
| 공지 푸시 대상 | `AnnouncementPushTarget` | 공지를 노출할 때 푸시를 보낼 대상. 보내지 않음(`NONE`), 전체 회원(`ALL`), 일반 회원(`GENERAL_MEMBERS`), 기업 회원(`COMPANY_MEMBERS`). 공지 하나에 한 번만 보냅니다. |
| 서비스 의견 | `ServiceFeedback` | 좋은 점·아쉬운 점 의견. 비로그인으로도 남길 수 있습니다. |
| 광고 문의 | `AdvertisementInquiry` | 기업 담당자가 남긴 광고 문의. 무료 홍보 신청을 포함한 광고 문의 전체를 한 테이블에 두고 문의 유형과 캠페인 코드로 나눕니다. 저장한 뒤 Slack과 확인 메일로 알립니다. 비회원도 남길 수 있습니다. |
| 문의 유형 | `AdvertisementInquiryType` | 무료 홍보(`FREE_PROMOTION`), 출시 알림(`LAUNCH_ALERT`). 유료 홍보 같은 문의가 생기면 값을 더합니다. |
| 캠페인 코드 | `AdvertisementInquiry.campaignCode` | 같은 문의 유형 안의 이벤트. 페이지가 보내지 않고 서버가 진입 페이지로 정합니다. `/biz` 출시 기념 무료 홍보는 `launch_free_promo`입니다. |
| 홍보 채널 | `AdvertisementInquiryPromotionChannel` | 무료 홍보를 원하는 렛츠커리어 채널. 인스타그램, 직무별 오픈채팅방 6개, 추천 요청 |
| 광고 문의 처리 상태 | `AdvertisementInquiryStatus` | 접수(`RECEIVED`), 연락함(`CONTACTED`), 집행 완료(`EXECUTED`), 반려(`REJECTED`). 영업이 바꾸며 값 사이의 전이를 막지 않습니다. |
| 광고 문의 회원 구분 | `AdvertisementInquiryMemberType` | 기업 회원(`COMPANY`), 일반 회원(`USER`), 비회원(`GUEST`). 저장할 때 토큰으로 정한 문의 시점의 값입니다. |
| 광고 문의 회사명 입력 방식 | `AdvertisementInquiryCompanyNameSource` | 검색(`SEARCH`, 오공고 회사명 검색에서 고름), 직접 입력(`MANUAL`), 회원 정보(`MEMBER_PROFILE`, 기업 회원 정보로 채움). 클라이언트가 보낸 값을 그대로 저장하며 보내지 않으면 직접 입력입니다. 영업이 표기를 정리할 행을 고르는 표시입니다. |
| 광고 문의 유입 경로 | `AdvertisementInquiryInflowChannel` | 콜드메일·인스타그램·카카오톡·뉴스레터·기타 UTM·오공고 사이트·렛츠커리어·검색·외부 사이트·직접 접속. UTM과 referrer 원본으로 저장할 때 한 번 판정합니다. 회원의 유입 구분(`UserInflowSource`)과 다릅니다. |
| 광고 상품 | `AdvertisementProduct` | 오공고가 파는 광고. 어드민이 추가하고 지웁니다. 화면에 노출되는 상품은 하나가 노출 자리 하나입니다. 가격은 소개용이며 견적 문의 상품은 비워 둡니다. |
| 광고 상품 카테고리 | `AdvertisementProductCategory` | 광고 공고(`JOB_POSTING`), 배너(`BANNER`), 인스타그램 오공고(`INSTAGRAM_1`), 인스타그램 렛츠커리어(`INSTAGRAM_2`), 카카오톡 직무별 큐레이션 톡방(`KAKAO_1`, 직무별 채용공고 큐레이션 톡방 6개), 카카오톡 렛츠커리어 공식 오픈채팅방(`KAKAO_2`, 쥬디 톡방·무료 세미나방 등), 카카오톡 CRM(`KAKAO_CRM`, 렛츠커리어 카카오 채널 친구에게 보내는 메시지). 신청 폼에서 고르는 단위입니다. 광고 공고·배너만 오공고 화면에 노출하고 나머지는 운영자가 채널에 직접 올립니다. |
| 노출 자리 | `AdvertisementProductPosition` | 광고가 노출되는 오공고 화면의 자리. 프론트가 자기 자리의 광고를 찾는 고정 이름입니다. 배너 6곳(채용공고 홈 상단·하단, 공고 상세, 부트캠프 목록 상단·하단, 부트캠프 상세)과 광고 공고 8곳(홈 히어로 "오늘의 추천 공고" 첫 탭인 오공고 PICK `JOB_PICK`, 채용공고 목록 전체·직군 탭 맨 위 `JOB_LIST`, 공고 상세 옆 추천 `JOB_DETAIL_SIDE`, 공고 달력 날짜별 목록 맨 앞 `CALENDAR_DAY`, 마이페이지 지원 관리 보드 채용공고 스크랩 칸 맨 앞 `MYPAGE_SCRAP`, 부트캠프 목록 상단 고정 `BOOTCAMP_LIST`, 부트캠프 상세 옆 `BOOTCAMP_DETAIL_SIDE`, 마이페이지 스크랩 부트캠프 칸 `BOOTCAMP_MYPAGE_SCRAP`)입니다. 광고 공고 자리는 판매 상품과 하나씩 맞추며, 부트캠프 자리 셋(목록 상단 고정·상세 옆·마이페이지 스크랩 부트캠프 칸)은 부트캠프를, 나머지는 채용공고를 띄웁니다. 자리마다 카테고리가 정해져 있습니다. |
| 광고 계약 | `AdvertisementContract` | 광고주와의 계약. 신청부터 승인·반려까지 한 행이 상태로 거칩니다. 광고 신청 폼이나 비즈니스 공고 등록으로 생깁니다. 기획의 "광고 신청"도 이 행입니다. 신청 폼 계약은 선택으로 사업자 번호(`businessNumberType`·`businessNumber`, 기업 회원가입과 같은 규칙)를 가지며 비즈니스 공고 계약은 비워 둡니다. |
| 광고 계약 상태 | `AdvertisementContractStatus` | 신청(`REQUESTED`), 협의 중(`NEGOTIATING`), 승인(`APPROVED`), 반려(`REJECTED`). 신청 폼 계약은 운영자가 바꾸며 전이를 막지 않습니다. 비즈니스 공고 계약은 검수 상태를 따라 검수 대기는 신청, 승인은 승인, 반려는 반려입니다. |
| 광고 계약 경로 | `AdvertisementContractSource` | 광고 신청 폼(`APPLICATION_FORM`), 비즈니스 공고 등록(`COMPANY_POSTING`). 경로마다 채우는 값이 다릅니다. |
| 예정 예산 | `AdvertisementContract.budgetAmount` | 광고 신청 폼에서 신청자가 직접 적는 예산 금액(원, 1 이상 정수). 선택 입력이라 적지 않은 신청과 비즈니스 공고 계약은 값이 없습니다. 실제 결제 금액(`paymentAmount`)과 다릅니다. |
| 폼 답변 | `AdvertisementContractFormAnswer` | 광고 신청 폼에서 칸이 따로 없는 문항(희망 상품, 희망 기간, 모집 형태 등)의 답. 문항 키(`key`), 신청 당시 문항 이름(`label`), 답(`value`)을 받은 순서대로 `AdvertisementContract.formAnswers`에 둡니다. 키의 뜻은 FE가 정하고 서버는 검사하지 않습니다. 이 값이 생기기 전 신청과 비즈니스 공고 계약은 없습니다. |
| 계약 상품 | `AdvertisementContractProduct` | 운영자가 계약 상세에서 붙인 광고 상품. 판매 기록입니다. |
| 게시 기간 | `AdvertisementContractProductPeriod` (`startDate`, `endDate`) | 계약 상품을 게시하기로 한 기간. 운영자가 집계 기간을 따로 정하지 않으면 리포트는 이 기간의 데이터만 보여 줍니다. 하루 단위이며 종료일도 포함합니다. 운영자가 종료일만 바꿔 계약을 연장·단축할 수 있고, 이때 노출 기간은 바뀌지 않습니다. 기간 도입 전에 붙인 상품은 없습니다. |
| 집계 기간 | `AdvertisementContractProduct.reportPeriod` (`reportStartDate`, `reportEndDate`) | 리포트가 데이터를 세는 기간. 운영자가 상품마다 정하며 정하지 않으면 게시 기간입니다(2026-12-08, LC-3711). 게시 기간 밖이어도 되고 오늘 뒤는 오늘까지만 셉니다. 어드민과 기업 회원의 상품 리포트, 진행 중 광고 숫자, 계약 전체 합계가 이 기간을 씁니다. 진행 중 판정과 남은 일수는 게시 기간 그대로입니다. 상품 몫(광고 구좌 숫자와 날짜별 추이)은 집계 기간 중 게시 기간 안의 날만 세므로 기간을 넓혀도 그대로이고, 대상 공고의 전체 숫자만 늘어납니다(2026-12-09, LC-3719). |
| 노출 기간 | `AdvertisementExposurePeriod` (`startAt`, `endAt`) | 실제로 광고가 화면에 노출되는 기간. 광고 노출마다 두며 없으면 상시입니다. 게시 기간과 따로 정합니다. |
| 광고 노출 | `AdvertisementExposure` | 상품 자리에 띄울 배너·광고 공고의 설정. 운영자가 순서·켜짐·기간을 정하며, 노출 중·꺼짐은 켜짐과 기간으로 계산합니다. 광고주 계약이 없는 우리 홍보도 둡니다. 배너는 모바일 이미지(`mobileImageUrl`)를 선택으로 가지며, 없으면 모바일에서도 이미지(`imageUrl`)를 씁니다. 채용공고 목록 자리(`JOB_LIST`)의 광고 공고는 어느 직군 탭에 띄울지(`jobField`, 채용공고 직군 `JobField`)를 가질 수 있고, 없으면 `전체` 탭에 띄웁니다. 노출 하나가 탭 하나이므로 여러 탭에 띄우려면 탭마다 노출을 둡니다. 다른 자리는 갖지 않습니다. 오공고 PICK 자리(`JOB_PICK`)의 광고 공고는 운영자 PICK(`TodayJob`)과 같은 추천 문구 제목·설명(`recommendationTitle` 30자 이하, `recommendationDescription` 200자 이하)을 반드시 가지고, 다른 자리와 배너는 갖지 않습니다. |
| 콘텐츠 이벤트 | `ContentEvent` | 방문자 브라우저가 보낸 공고 조회·CTA 클릭·스크롤과 광고 노출·클릭 한 건. 비회원도 남기며 익명 방문자 식별자(`visitorId`, 쿠키 `ogg_vid`)로 구분합니다. 시각(`occurredAt`)은 서버가 받은 시각입니다. 고치지 않고 365일이 지나면 지웁니다(숫자는 일별 집계에 남습니다). 같은 방문자의 1분 안 재조회도 모두 저장해 집계에서 한 번으로 셉니다. 광고 성과 리포트가 이것을 셉니다. 상세 조회(`VIEW`)를 저장할 때 같은 규칙(같은 방문자가 같은 대상을 직전 조회로부터 1분 안에 다시 연 것은 뺍니다)으로 대상의 누적 조회 수도 올립니다. |
| 콘텐츠 이벤트 종류 | `ContentEventType` | 상세 조회(`VIEW`), CTA 클릭(`CTA_CLICK`, 지원하러 가기·신청하러 가기), 스크롤(`SCROLL`, 떠날 때 가장 깊이 내린 위치와 화면이 보인 시간), 광고 노출(`IMPRESSION`), 광고 클릭(`AD_CLICK`), 공유(`SHARE`, 공고·부트캠프 상세에서 링크를 공유한 것), 공고 카드 노출(`CARD_IMPRESSION`, 광고가 아닌 자리에서 공고·부트캠프 카드가 화면에 절반 이상 1초 보인 것). 조회·CTA 클릭·스크롤·공유·공고 카드 노출은 대상 공고가, 광고 노출·클릭은 광고 노출이 있어야 합니다. 공고 카드 노출은 광고 노출이 없어야 하며 광고 카드의 노출은 `IMPRESSION` 으로만 보냅니다. |
| 콘텐츠 이벤트 유입 경로 | `ContentEventSource` | 광고 카드(`AD_CARD`), 배너(`BANNER`), 목록(`LIST`), 검색(`SEARCH`), 직접 방문(`DIRECT`), 외부 유입(`EXTERNAL`), 기타(`OTHER`). 브라우저가 보낸 값을 그대로 저장합니다. 광고 문의 유입 경로(`AdvertisementInquiryInflowChannel`)와 다릅니다. |
| 콘텐츠 이벤트 대상 종류 | `ContentEventTargetType` | 채용공고(`JOB`), 부트캠프(`BOOTCAMP`), 취준고민(`CONCERN`), 사이드·스터디 모집글(`RECRUITMENT_POST`). 취준고민과 모집글의 이벤트는 지금 사용자에게 보이는 글(숨기거나 지우지 않은 것, 게시 중인 것)만 저장합니다. |
| 콘텐츠 일별 집계 | `ContentDailyStat` | 하루(KST)·대상·광고 노출·유입 경로마다 모은 콘텐츠 이벤트 숫자. 상세 조회수는 같은 방문자가 같은 대상을 직전 조회로부터 1분 안에 다시 연 것을 뺍니다. 광고 노출(`impressions`, `uniqueImpressions`)과 광고가 아닌 자리의 공고 카드 노출(`cardImpressions`, `uniqueCardImpressions`)은 칼럼을 나눠 섞지 않습니다. 매일 새벽 `contentDailyStatAggregation` 작업이 전날 분을 다시 씁니다. |
| 방문자 키 | `ContentVisitorKeys` | 콘텐츠 이벤트를 쓰는 숫자가 서로 다른 방문자를 가르는 규칙. `userId`가 있으면 그 회원, 없으면 같은 브라우저(`visitorId`)가 계산 범위 안에서 로그인한 적이 있으면 그 회원, 아니면 익명 방문자입니다. 같은 브라우저가 로그인한 채로 보낸 이벤트와 로그인 정보 없이 보낸 이벤트(페이지를 떠날 때 `sendBeacon`)를 한 사람으로 잇기 위해서입니다. 한 브라우저에 회원이 여럿 이어지면 가장 작은 회원 식별자로 잇습니다. 코틀린 계산과 SQL 집계가 같은 파일(`ContentVisitorKeys`)의 규칙을 씁니다. 순 방문자·도달·순 노출수·광고 클릭 방문자·CTA 클릭 방문자·스크롤 도달·1분 중복 제거가 이 키를 쓰고, 회원 수(`memberUniqueVisitors`, `ctaUniqueMembers`)는 `userId`가 있는 이벤트만 셉니다. |
| 순 방문자 | `ContentMetricDto.uniqueVisitors` | 기간·날짜·노출 안에서 상세를 연 서로 다른 방문자(방문자 키) 수. 칸을 더하면 같은 사람이 두 번 들어가므로 기간 값과 리포트의 일별 값은 원본에서 다시 셉니다. 일별 값은 날짜 단위(모든 노출을 합쳐), CSV는 날짜·노출 단위입니다. 기간이 원본 보관 기간(365일)보다 앞이면 원본이 없어 칸 합을 쓰고 `uniqueCountsApproximate`가 참입니다. 원본에서만 세는 공유 수와 회원 나눔(직군·학년·타깃 일치)은 같은 경우 보관 기간 밖 날이 빠지며 `rawCountsApproximate`가 참입니다. |
| 도달 | `ContentAdReachDto.impressionVisitors` | 기간 동안 광고 노출을 본 서로 다른 방문자(방문자 키) 수. 광고를 누른 방문자(`adClickVisitors`)도 같은 규칙입니다. 평균 빈도는 노출수를 도달로 나눈 값입니다. 기간이 원본 보관 기간보다 앞이면 셀 수 없어 비웁니다. 광고 리포트의 날짜별 행(`AdvertisementContractReportDailyDto.reach`)에도 그날의 도달을 같은 방식으로 담고, 원본 보관 기간보다 앞날만 비웁니다. 날짜별 방문자 표는 리포트 기간 전체로 만들어 기간 도달과 이어집니다. |
| 순 노출수 | `ContentDailyStat.uniqueImpressions` | 같은 방문자(방문자 키)가 같은 광고 노출을 하루에 여러 번 봐도 한 번으로 센 노출수. 보일 때마다 센 노출수(`impressions`)와 따로 둡니다. |
| 순 공고 카드 노출수 | `ContentDailyStat.uniqueCardImpressions` | 같은 방문자(방문자 키)가 같은 대상·유입 경로의 공고 카드를 하루에 여러 번 봐도 한 번으로 센 노출수. 보일 때마다 센 수(`cardImpressions`)와 따로 둡니다. 광고 노출의 순 노출수와 섞지 않습니다. |
| 리포트 인사이트 | `AdvertisementReportInsight` | 운영자가 계약 상품의 성과 리포트에 직접 써서 기업 회원에게 보내는 제목·본문. 보내기 전에는 운영자만 봅니다. |
| 계약 대상 | `AdvertisementContractTarget` | 광고 성과 리포트가 전체 숫자를 셀 공고·부트캠프. 운영자가 계약에 연결하며 비즈니스 공고 계약의 공고는 자동 대상입니다. |
| 상품 몫 | (리포트 계산) | 계약 상품의 리포트에서 그 상품의 광고 노출 식별자로 들어온 이벤트만 센 숫자. 일반 목록·검색·외부 유입은 어느 상품 몫에도 넣지 않습니다. |
| 공고 전체 노출 | `AdvertisementContractReportTargetTotalDto.impressions` | 리포트 대상 공고 하나가 어느 경로로든 받은 노출수. 그 공고를 대상으로 한 광고 노출(`IMPRESSION`)과 광고가 아닌 자리의 공고 카드 노출(`CARD_IMPRESSION`)의 합입니다. 도달(`reach`)은 두 이벤트를 본 서로 다른 방문자를 원본에서 세며 원본 보관 기간(365일)보다 앞날이 걸리면 비웁니다. 평균 빈도(`avgFrequency`)는 노출수를 도달로 나눈 값입니다. 공고 카드 노출을 모으기 시작한 날(첫 `CARD_IMPRESSION`의 날) 앞 날짜가 기간에 걸리거나 아직 모은 적이 없으면 셋 모두 비웁니다. 상품 몫의 광고 노출은 이 안에 들어가므로 공고 전체 노출을 넘지 않습니다. |
| 공고 게시 기간 | `AdvertisementContractReportTargetDto.publicationStartAt`, `publicationEndAt` | 리포트 대상 공고가 오공고에 게시된 기간(날짜)이고 광고 게시 기간과 다릅니다. 채용공고는 사용자에게 보인 날(`Job.publicRegisteredAt`: 기업회원 공고는 처음 승인한 날, 그 밖에는 들어온 날)부터 직접 마감한 날(`closedAt`)과 모집 종료일(`recruitmentEndAt`) 중 이른 날까지이며 둘 다 없는 상시 채용은 끝이 비고, 끝이 시작보다 앞서면 시작과 같게 둡니다. 부트캠프는 공개 기간(`publicationStartAt`, `publicationEndAt`)입니다. 값이 없거나 공고 행이 없으면 비웁니다. |
| 리포트 불가 이유 | `AdvertisementContractReportUnavailableReason` | 기간 미정(`NO_PERIOD`, 계약 상품에 게시 기간이 없음), 집계 대상 아님(`NOT_EXPOSABLE`, 인스타그램·카카오톡처럼 오공고 화면에 노출하지 않는 상품), 운영자가 숨김(`HIDDEN_BY_ADMIN`, 운영자가 그 상품의 비즈니스 리포트를 끔). 운영자가 숨김은 기업 회원용 사용자 API만 쓰고 어드민 응답은 쓰지 않습니다. 여럿이 해당하면 채널 상품, 기간 없음, 운영자 숨김 순으로 먼저 걸립니다. |
| 리포트 노출 설정 | `AdvertisementContractReportSettings` | 계약 상품마다 운영자가 정하는 비즈니스 리포트(`businessReportVisible`), CSV로 내려받기(`csvDownloadVisible`), PDF로 저장하기(`pdfDownloadVisible`) 노출. 기본은 모두 켜짐이라 기존 상품은 그대로입니다. 비즈니스 리포트를 끄면 CSV, PDF도 꺼진 값으로 저장하고 다시 켜도 끄기 전의 값을 기억하지 않습니다. 비즈니스 리포트가 꺼진 상품만 사용자 API가 리포트·합계·진행 중 광고·CSV에서 거릅니다. CSV, PDF 설정은 버튼 노출 설정일 뿐 서버의 CSV 접근을 막지 않습니다. 같은 설정에 집계 기간(`reportStartDate`, `reportEndDate`)도 담습니다. |
| 이미지 | `ImageAsset` | 업로드한 이미지. 업로드 중 → 임시 → 첨부 순으로 바뀌고, 쓰이지 않으면 정리 작업이 지웁니다. 어디에 쓰이는지는 모르고, 쓰는 쪽(본문 이미지 노드, 프로필)이 이미지 식별자와 URL을 가집니다. 채용공고·부트캠프의 로고·대표 이미지와 광고 배너 이미지는 URL만 가지며, 저장할 때 그 URL의 이미지를 첨부하고 이미 지워진 이미지 URL이면 막습니다. 이 URL로 쓰이는 이미지는 참조를 풀지 않고 정리 작업도 지우지 않습니다. 배너는 바꾸거나 지울 때 빠진 이미지의 참조를 풉니다. |
| 이미지 용도 | `ImageAssetUsage` | 프로필(`ogonggo/profile`), 모집글(`ogonggo/side`), 취준고민(`ogonggo/concern`). 업로드할 때 받아 S3 폴더만 정하고, 어디에 붙일 수 있는지는 정하지 않습니다. |
| 지역 | `Region`, `SubRegion` | 시·도와 시·군·구. 행정 코드를 함께 가집니다. |
| 스케줄 작업 | `ScheduledJob` | 주기 작업의 실행 주기와 켜짐 여부. 운영자가 DB에서 바꿉니다. |
| 기능 플래그 | `FeatureFlag` | 화면이나 기능을 코드 배포 없이 켜고 끄는 스위치. 플래그 하나가 행 하나이고, 코드가 소문자 snake_case 문자열 `flagKey`로 찾습니다. 운영자는 관리자 콘솔에서 켜짐 여부만 바꾸며 마지막으로 바꾼 관리자(`updatedBy`)가 남습니다. 새 플래그는 그 플래그를 쓰는 기능의 배포 SQL로 넣고 등록 API는 없습니다. 첫 플래그는 `ad_report_cost_efficiency`(비즈니스 광고 리포트의 비용 효율 섹션)이고, `ad_report_source_breakdown`(비즈니스 광고 리포트의 유입 경로별 표)이 뒤따릅니다. 이 플래그는 꺼진 채로 넣습니다. |
| 기업회원 공고 우선 노출 | `CompanyContentPriority` | 기업회원이 비즈니스로 등록한 마감 전 채용공고·부트캠프를 공개 목록 맨 앞에 두는 혜택의 켜짐 여부. 유료 광고 구좌가 나오기 전까지의 임시 혜택이며, 행이 없으면 켜진 것으로 봅니다. 전체 스위치이며 공고별 우선 노출과 함께 켜져 있어야 앞에 둡니다. |
| 고용24 수집 직군 | `Work24JobField` | 고용24 채용정보를 매일 받을 때 그 직군의 공고를 받을지. 행이 없으면 IT·개발, 기획·전략, 마케팅·광고, 영업, HR·총무만 켜진 것으로 봅니다. 끄면 다음 수집부터 받지 않고 이미 등록한 공고는 그대로 둡니다. |
| 영업 리드 / 고객사 | `SalesLead`, `SalesLeadKind` | 운영자가 영업하거나 거래하는 회사의 담당자 한 명. 담당자를 모르면 회사명만 둡니다. 회사는 받은 표기 그대로 글자로만 가지며, 법인 표기·공백을 뺀 회사명이 같으면 같은 회사로 봅니다. 리드와 고객사는 한 테이블 `sales_lead`에 있고 구분(`kind`: 리드 `LEAD`, 고객사 `CUSTOMER`)으로 나눕니다(2026-12-07, LC-3705). 이메일(`email`)·전화(`phone`)는 각 칸에, 그 밖의 연락처(링크드인 등)는 추가 연락수단 줄로 둡니다. 담당 관리자(`managerUserId`)를 둘 수 있고, 오공고 기업 회원과는 리드 회원 연결로만 잇습니다. 테이블 이름은 `lead`가 MySQL 예약어라 `sales_lead`입니다. |
| 세일즈 단계 | `SalesLead.stageOptionId` | 리드·고객사가 같이 쓰는 단계. 세일즈 옵션의 단계(`STAGE`) 하나를 가리킵니다. 순서 없이 어느 단계로든 옮기며, 옮기면 그때의 단계 이름을 글자로 남긴 상태변경 메모가 생깁니다. 새 행은 고정 첫 단계(`시작 전`)에서 시작합니다. 2026-12-07(LC-3705)에 리드 단계와 고객사 단계 enum을 대신했습니다. |
| 첫 연락 수단 | `SalesLead.sourceOptionId` | 리드·고객사를 처음 알게 된 경로. 세일즈 옵션의 첫 연락 수단(`SOURCE`)을 가리킵니다. 시작 값은 콜드 메일·콜드콜·링크드인 DM·리서치·기타이고 운영자가 고칩니다(2026-12-07, LC-3705). 2026-12-07(LC-3706)에 화면 이름을 출처에서 첫 연락 수단으로 바꿨고 필드 이름(`sourceOptionId`, `source`)과 종류(`SOURCE`)는 그대로입니다. CSV 가져오기는 예전 `출처` 열도 같은 열로 읽습니다. |
| 추가 연락수단 | `SalesLeadContact` | 리드·고객사의 그 밖의 연락처 한 줄(`sales_lead_contact`). 종류(세일즈 옵션의 추가 연락수단 `CONTACT_CHANNEL`)와 값(255자까지, 예: 링크드인 주소, 카카오톡 아이디)이고, 한 행에 20줄까지 순서대로 둡니다. 이메일·전화는 리드의 전용 칸입니다. 2026-12-07(LC-3706)에 리드의 그 밖의 연락처 칸(`contact`)과 연락 수단 칸(`contact_channel_option_id`)을 이 줄로 옮겼습니다. 종류 시작 값은 이메일·전화·링크드인·기타이고 운영자가 고칩니다. 수정은 목록을 통째로 바꾸며 빠진 줄은 `deleted_at`만 남깁니다. |
| 리드 카테고리 | `SalesLead.categoryOptionId` | 리드·고객사 회사의 분류. 세일즈 옵션의 카테고리(`CATEGORY`)를 가리킵니다. 시작 값은 교육 플랫폼·기업 인하우스·대행사·부트캠프·기타이고 운영자가 고칩니다. 2026-12-07(LC-3706)에 코드 enum `SalesLeadCategory`(교육 플랫폼·기타)를 대신했고, CSV 가져오기는 예전 enum 이름(`EDUCATION_PLATFORM`, `ETC`)도 받습니다. |
| 세일즈 타임라인 메모 | `SalesTimelineNote`, `SalesTimelineNoteType` | 리드·고객사의 세일즈 상세 모달에 쌓는 메모(`sales_timeline_note`). 구분은 기록(`RECORD`)·예정(`SCHEDULED`)·상태변경(`STAGE_CHANGE`)·딜 변경(`DEAL_CHANGE`, 2026-12-09 LC-3721)이고, 날짜·채널(여러 개)·작성 관리자·내용을 가집니다. `target_id`로 리드·고객사 행 하나에 붙습니다. 상태변경 메모는 이전·이후 단계 이름을 글자로 남겨 단계 이름을 바꿔도 옛 메모는 그대로입니다. 그 리드의 딜 하나를 `sales_deal_id`로 붙일 수 있고 붙일 때의 딜 이름을 `sales_deal_name`에 함께 남겨, 딜을 지워도 어떤 딜이었는지 보입니다(2026-12-09, LC-3721). 2026-12-05에 리드의 컨택 기록(`SalesLeadActivity`)과 다음 액션을 대신했습니다. |
| 메모 채널 | `SalesTimelineNote.channelOptionIds` | 그 메모의 연락 수단. 한 메모에 여러 개이고 세일즈 옵션의 메모 채널(`NOTE_CHANNEL`)을 가리킵니다. 시작 값은 통화·이메일·비대면 미팅·대면 미팅·문자·메신저·기타이고 운영자가 고칩니다. |
| 마지막 컨택일 / 다음 예정 | `lastContactedDate`, `nextScheduledNote` | 마지막 컨택일은 지우지 않은 메모 중 가장 늦은 날짜(구분 상관없음, 예정 날짜일 수 있음). 다음 예정은 오늘 이후 가장 이른 예정 메모. 둘 다 조회할 때 셉니다. |
| 고객사로 바꾸기 | `SalesLead.changeKind` | 행의 구분만 리드에서 고객사로 바꾸는 일. 새 행을 만들지 않아 메모·회원 연결·단계가 그대로이고, 고객사에서 리드로 되돌릴 수도 있습니다(2026-12-07, LC-3705). 그 전에는 리드 값으로 고객사를 새로 만들고 메모·연결을 옮겼습니다(고객사로 보내기, 2026-12-05). |
| 같은 사람(리드) | `SalesLeadPersonKey`, `SalesLeadPersonIndex` | 리드·고객사 행이 같은 사람인지 보는 규칙(2026-12-07, LC-3707). 이메일이 둘 다 있고 같거나(앞뒤 공백·대소문자 무시), 법인 표기·공백을 뺀 회사명과 이름(앞뒤 공백·대소문자 무시)이 같으면 같은 사람입니다. 이름이 비면 회사명만으로는 같다고 보지 않고, 지운 행은 보지 않으며, 여럿 맞으면 가장 먼저 등록된 행입니다. CSV 가져오기의 중복 처리와 비즈니스 회원 옮기기가 씁니다. 회원 후보(`SalesLeadMemberMatchReason`)와 근거가 다릅니다. |
| 리드에 없는 비즈니스 회원 | `SalesLeadCompanyMemberDto` | 지우지 않은 리드·고객사 행과 연결되지 않은 탈퇴하지 않은 기업 회원. 리드 탭에서 골라 리드로 옮기며, 같은 사람인 연결 안 된 행이 있으면 새로 만들지 않고 그 행에 잇습니다(2026-12-07, LC-3707). |
| 리드 회원 연결 | `SalesLeadMemberLink` | 리드·고객사 행과 오공고 기업 회원을 잇는 브릿지(`sales_lead_member_link`). 연결(`LINKED`)은 행마다 하나이고, 후보 아님(`DISMISSED`)은 그 행의 후보에서 회원을 뺍니다. 자동으로 잇지 않습니다. 2026-12-07에 고객사 회원 연결(`customer_member_link`)을 이 테이블로 옮겼습니다. |
| 리드 회원 후보 | `SalesLeadMemberStatus`, `SalesLeadMemberMatchReason` | 저장하지 않고 조회할 때 기업 회원과 견줘 찾는 연결 후보. 리드·고객사 모두 같은 근거를 씁니다. 이메일 칸(`email`)·이름과 회사·이메일 도메인이 맞으면 사람 후보, 사업자등록번호만 맞으면 회사 후보입니다. |
| 오공고 가입 | `SalesLeadOverviewDto.joined` | 연결한 회원(탈퇴 제외)이 있거나 회사명이 같은 기업 회원(탈퇴 제외)이 있음. 회사 기준이라 사람 기준인 리드 회원 연결 상태와 뜻이 다릅니다. 리드·고객사 모두 저장하지 않고 조회할 때 셉니다. |
| 진행 중 딜 / 누적 거래액 | `SalesLeadOverviewDto.activeDeals`, `totalPaymentAmount` | 이 담당자의 광고 계약(이 행에 연결한 회원이 신청한 계약) 중 유료 광고 신청(`APPLICATION_FORM`)의 신청·협의 중인 계약 / 유료 광고 신청 중 승인 계약의 결제 금액 합. 비즈니스 공고 등록(`COMPANY_POSTING`) 계약은 계약 목록에만 보이고 세지 않습니다(2026-12-07, LC-3708). 연결 회원이 없으면 계약이 없고, 계약 담당자 이메일만 같은 계약은 붙이지 않습니다(2026-12-07, LC-3708. 그 전에는 이메일이 같아도 붙였습니다). 사람 기준이며 리드·고객사 모두 셉니다. 저장하지 않습니다. |
| 세일즈 보드 카드 | `SalesBoardCardDto` | 세일즈 보드(칸반·목록·캘린더)의 카드 하나. 리드나 고객사 담당자 한 명이며 저장하지 않고 조회할 때 묶습니다. 칸은 고객사 단계이고 리드는 컨택 시작 칸입니다. 리드 카드를 다른 칸으로 옮기면 고객사로 보냅니다(2026-12-05, LC-3684). |
| 세일즈 옵션 | `SalesOption`, `SalesOptionKind` | 운영자가 관리자 콘솔에서 추가하고 이름·순서를 고치는 선택지(`sales_option`, 2026-12-07, LC-3705). 종류는 단계(`STAGE`), 첫 연락 수단(`SOURCE`), 메모 채널(`NOTE_CHANNEL`), 추가 연락수단(`CONTACT_CHANNEL`, 2026-12-07 LC-3706 전 이름 연락 수단), 카테고리(`CATEGORY`, 2026-12-07 LC-3706)입니다. 이름은 같은 종류 안에서 겹치지 않고, 쓰는 리드·고객사 행이나 타임라인 메모, 추가 연락수단 줄이 있으면 지울 수 없습니다. 지우면 `deleted_at`만 남기고, 지운 이름은 다시 쓸 수 있습니다. |
| 고정 첫 단계 | `SalesOption.fixedFirst` | 단계 옵션 중 늘 맨 앞에 있는 `시작 전`. 새 리드·고객사의 기본 단계이고 칸반 맨 왼쪽 열입니다. 이름은 고칠 수 있지만 지우거나 다른 자리로 옮길 수 없고, 시작 값 SQL로만 생깁니다. 다른 단계에 의미를 붙이지 않습니다. |
| 세일즈 보드 표 문서 | `SalesBoardTable` | 세일즈 보드 목록 표(노션식)의 팀 공용 문서(`sales_board_table`, 식별자 1인 한 행, 2026-12-08, LC-3712). 운영자가 만든 속성 정의(`properties`)와 컬럼 순서·숨김·정렬·필터·폭을 담은 뷰 설정(`view_settings`)을 둡니다. 운영자마다 다른 뷰는 없고 통째로 바꾸며 마지막 저장이 이깁니다. 뷰 설정은 서버가 모양을 정하지 않고 크기(64KB)만 봅니다. 저장한 적이 없으면 빈 문서입니다. |
| 사용자 속성 | `SalesBoardTableProperty`, `SalesLead.customFields` | 운영자가 목록 표에 더한 컬럼. id(`c_`로 시작, 화면이 정함)·이름·타입·선택지(`o_`로 시작하는 id와 이름)를 가집니다. 값은 리드·고객사 행의 JSON 칸 `custom_fields`에 속성 id를 키로 두어, 컬럼을 더하거나 지워도 스키마가 바뀌지 않습니다. 값은 합칠 때 속성 정의로 검사하고, 속성을 지우거나 타입을 바꿔도 남은 값은 지우지 않습니다. 기본 컬럼(회사명·단계 등)은 리드의 칸이라 사용자 속성이 아닙니다. |
| 세일즈 딜 | `SalesDeal` | 리드·고객사 행에 붙는 거래 한 건(`sales_deal`, 2026-12-09, LC-3721). 리드 하나에 딜이 여럿 붙고 다른 리드로 옮길 수 있습니다. 이름·딜 단계·기간(시작일·종료일)·담당 관리자·메모·결제와 딜 표의 사용자 속성 값(`custom_fields`)을 가집니다. 세일즈 보드의 칸반·목록·캘린더가 딜 중심이고, 리드의 단계(`stageOptionId`)는 남아 있지만 화면은 쓰지 않습니다. 지우면 `deleted_at`만 남기고, 지운 리드에 붙은 딜은 목록에서 빠집니다. 광고 계약과는 잇지 않습니다. |
| 딜 결제 / 매출 | `SalesDeal.paymentAmount`, `paid`, `paidDate` | 딜 하나에 하나인 결제(금액·결제 완료·결제일). 딜과 따로 생기거나 지워지지 않아 딜 행의 칼럼입니다. 결제 완료인 딜의 금액이 매출이고(단계와 무관), 결제 완료가 아니고 미결제 제외 단계도 아닌 딜의 금액이 미결제 금액입니다. 매출·미결제 합계는 화면이 셉니다. 결제 완료가 아니어도 결제일을 둘 수 있습니다. |
| 딜 단계 / 미결제 제외 | `SalesDealOption`, `SalesDealStage`, `SalesDeal.stageId` | 딜의 단계 선택지 목록(`sales_deal_option`, 식별자 1인 한 행의 JSON `stages`). 운영자가 목록 전체를 통째로 바꾸며 순서가 보이는 순서이고 맨 앞 단계가 새 딜의 기본 단계입니다. 단계 id는 화면이 정하는 글자이고 딜은 그 id를 가집니다. 미결제 제외(`excludeFromUnpaid`)는 매출이 되지 않을 딜(Drop·Fail)을 미결제 금액에서 빼는 표시입니다. 시작 값은 옛 세일즈 대시보드의 8개(시작 전·논의 진행 중·사업 진행 중·광고 완료·보고 완료·완료·Drop·Fail)이고 행이 없으면 이 값으로 읽습니다. 지우지 않은 딜이 쓰는 단계는 뺄 수 없습니다. 리드의 세일즈 단계(`SalesOption`의 `STAGE`)와 다릅니다. |
| 딜 표 문서 | `SalesDealTable`, `SalesDeal.customFields` | 딜 표(노션식)의 팀 공용 문서(`sales_deal_table`, 식별자 1인 한 행). 세일즈 보드 표 문서와 모양·검사가 같고, 속성 값은 딜의 `custom_fields`에 둡니다. 보드의 목록 탭과 매출 탭이 함께 씁니다. |
| 딜 변경 메모 | `SalesTimelineNoteType.DEAL_CHANGE`, `SalesDealChangeNote` | 딜을 만들고 고치고(고정 칸·사용자 속성) 지울 때 서버가 그 딜의 리드 타임라인에 남기는 오늘 날짜의 메모. 내용은 `딜 '<이름>' 만듦`·`지움`이거나 바뀐 칸을 한 줄씩(`단계: 시작 전 → 완료`) 적은 것이고, 바뀐 것이 없으면 남기지 않습니다. 리드를 바꾸면 옛 리드와 새 리드 둘 다에 남깁니다. CSV 가져오기는 남기지 않습니다. 사람이 만들거나 고치거나 지울 수 없습니다. |
| 옛 딜 id | `SalesDeal.legacyId` | 옛 세일즈 대시보드에서 옮겨 온 딜의 그때 id. 딜 CSV 가져오기가 이미 있는(지우지 않은) 딜과 같은 id인 행을 건너뛰는 데 씁니다. 겹침은 DB가 아니라 가져오기가 막습니다. |
| 속성 타입 | `SalesBoardTablePropertyType` | 사용자 속성 값의 모양. 텍스트(`TEXT`, 2000자 이하), 숫자(`NUMBER`, 유한한 수), 날짜(`DATE`, `YYYY-MM-DD`), 선택(`SELECT`, 선택지 id 하나), 다중 선택(`MULTI_SELECT`, 겹치지 않는 선택지 id 50개까지), 체크박스(`CHECKBOX`, 참·거짓), URL(`URL`, 2048자 이하)입니다. 행에는 선택지 이름이 아니라 id를 두어 이름을 바꿔도 값이 남습니다. |
| 공고별 우선 노출 | `Job.priorityExposed`, `Bootcamp.priorityExposed` | 기업회원 공고 우선 노출을 그 공고·과정에 줄지. 등록할 때 켜짐으로 시작하고 운영자가 관리자 콘솔에서 공고마다 끕니다. 기업회원 공고(`source = COMPANY`)에만 영향이 있습니다. |
| 대리 등록 | `Job.adminRegistered`, `Bootcamp.adminRegistered` | 운영자가 비즈니스 회원 대신 채용공고·부트캠프를 등록한 것. 콘텐츠는 그 회원의 비즈니스 등록(`source = COMPANY`)이 되고 검수 없이 승인으로 시작합니다. 운영자가 올렸다는 표시만 남기며, 회원이 나중에 고쳐도 지우지 않습니다. |
| 관리 목록 / 콘솔 목록 | `*ManagementSearchCondition`, `*ConsoleSearchCondition` | 게시 상태와 무관하게 콘텐츠를 관리할 때 쓰는 목록 조건. 관리자 콘솔이나 작성자 본인의 관리 화면에서 씁니다. |
