# 알림 추가 가이드

- 기준: 현재 구현
- 목적: 새 알림의 적재 방식과 책임 경계를 빠르게 결정한다.
- 민감한 운영 설정값은 문서나 로그에 기록하지 않는다.

다중 기기·댓글 알림·알림함의 정책과 동작 흐름, 기존 알림 체계의 구현·확장·운영 기준을 다룬다.

## 브랜치 최초 배포

`LC-3489` 이전 알림·FCM 배포가 끝난 DB에는 [`2026-10-24-lc-3489-notifications.sql`](../schema/2026-10-24-lc-3489-notifications.sql) 하나를 한 번 실행한다. 다중 기기 토큰부터 댓글·관리자 알림함, 관리자 발송 묶음, 전체 토픽, PROCESSING 복구까지 기존 개별 SQL 6개의 적용 순서를 유지한 통합 파일이다. 이후 각 기능 절의 스키마 확인은 이 파일의 적용 여부를 확인하는 뜻이며 같은 파일을 다시 실행하는 절차가 아니다.

- 전제: 기존 `users.fcm_token`과 `notifications`의 초기 배포·후속 변경이 적용된 DB. 이전 초기 배포 SQL은 다시 실행하지 않는다.
- 제외: 개별 SQL을 일부라도 적용한 DB, 통합 파일을 적용한 DB, Hibernate `update`·`create-drop`으로 이미 새 스키마를 만든 DB. 실제 스키마와 적용 내역을 확인해 필요한 변경만 별도로 적용한다.
- MySQL DDL은 자동 커밋된다. 실패 시 파일 전체가 롤백되지 않으므로 `--force` 없이 오류에서 중단하고, 적용 내역 확인 없이 처음부터 재실행하지 않는다. 운영 DB에 실행한 기록을 뜻하지 않는다.

소규모 초기 배포에서 전환 중 토큰 변경 누락·알림 실패를 허용한다면 **백업·스키마 확인 → 통합 SQL 실행 → 기존 워크플로의 두 API 병렬 배포 → 구버전 종료·토큰 등록·알림 발송 확인**으로 진행할 수 있다. 이 경우 아래 1번의 유지보수 차단과 3번의 순차 배포를 생략한다. 토픽 전체 발송은 최초 구독 확인 전까지 비활성으로 유지한다.

전환 중 변경 유실을 막아야 할 때는 다음 절차를 따른다.

1. 운영 스키마와 백업을 확인한다. 토큰 PUT·DELETE와 기존 `notificationDelivery`를 중단하고 진행 중 요청·발송 종료를 확인한다. 기존 enabled 값을 기록한다. 배포 중 댓글 알림 누락도 막아야 한다면 댓글 쓰기를 중단한다.
2. 대상 DB를 지정해 통합 파일을 실행하고 이관 건수·중복 제외 건수를 확인한다. 토큰·수신 주소·payload 원문은 출력하지 않는다.

   ```bash
   mysql --default-character-set=utf8mb4 --host="$DB_HOST" --user="$DB_USER" --password "$DB_NAME" \
     < docs/schema/2026-10-24-lc-3489-notifications.sql
   ```

3. 사용자 API를 먼저 배포하고 구버전 인스턴스가 모두 종료됐는지 확인한 뒤 관리자 API를 배포한다. 현재 `main` 푸시·수동 `target=all`은 병렬 배포이므로 최초 전환에서는 이 순서를 별도로 보장한다. 수동 배포는 `target=user` 완료 후 `target=admin`을 실행할 수 있다.
4. 토큰 등록·해제, 댓글·관리자 알림함, 발송 결과를 확인하고 중단한 쓰기와 기존 발송 enabled 값을 복원한다. 새 토큰 쓰기 재개 뒤에는 `users.fcm_token`이 최신이 아니므로 구버전으로 단순 롤백하지 않는다. 새 컬럼·테이블·저장된 행을 제거하지 않는다.
5. 전체 토픽 전환은 [전체 토픽 이관·배포](#전체-토픽-이관배포)를 따른다. 최초 구독·실기기 수신·클라이언트 준비 확인 전까지 관리자 `broadcast.enabled=false`를 유지한다.

## 핵심 규칙

1. 업무 기능은 수신 대상·발송 시각·템플릿 변수를 결정하고 provider를 직접 호출하지 않는다.
2. 공통 발송 대상은 `notifications`에 저장한다. 한 행은 개별 주소 또는 FCM 토픽 하나·채널 한 개의 발송 기록이다. DIRECT 다중 기기 FCM은 설치마다, TOPIC 발송(전체·일반회원·기업회원)은 토픽에 한 행을 만든다.
3. `deduplication_key`는 같은 논리 알림의 재처리에도 변하지 않게 만든다. 별도 회차로 다시 보낼 때는 회차 식별자를 포함한다.
4. 발송 상태는 `PENDING → PROCESSING → SENT | FAILED | UNKNOWN`이다. `SENT`는 provider 접수, `FAILED`는 명시적 거절, `UNKNOWN`은 접수 여부를 판단할 수 없는 결과다. `SENT`는 사용자 도착을 뜻하지 않는다.
5. `dispatch_expires_at`은 업무가 지정한 발송 기한만 저장한다. null 일반 알림은 업무 만료 없이 대기하며 provider별 stale timeout은 `PROCESSING` 시작 시각에 적용한다. stale 복구는 provider 정책에 따라 제한 재시도하거나 `UNKNOWN`으로 남긴다.
6. provider 호출·요청/응답 변환은 채널 sender가 맡고, dispatcher에는 채널별 분기 로직을 추가하지 않는다.
7. `SENT`·`FAILED`·`UNKNOWN`은 자동 재발송하지 않고 30일 후 정리한다. 단, stale timeout으로 남은 `UNKNOWN`은 새 시도가 시작되지 않았다면 같은 요청의 늦은 결과로 정정할 수 있다. `PENDING`과 `PROCESSING`은 자동 정리하지 않는다. 삭제된 행의 중복 키는 다시 사용할 수 있다.

```mermaid
flowchart LR
    Business[업무 기능] --> Appender[NotificationAppender]
    Appender --> DB[(notifications)]
    DB --> Dispatcher[NotificationDispatcher]
    Dispatcher --> Sender[채널 NotificationSender]
    Sender --> Provider[외부 provider]
```

## provider별 PROCESSING stale 처리

일반 알림은 업무상 발송 기한을 저장하지 않는다. dispatcher는 due `PENDING`을 `PROCESSING`으로 원자적으로 선점하고, `processing_attempt_id`와 `processing_started_at`을 기록한 트랜잭션을 provider 호출 전에 끝낸다. stale timeout은 적재 시각이 아니라 provider 처리 시작 시각부터 계산한다. 관리자 일괄 발송의 명시적인 24시간 `dispatchExpiresAt`은 업무 기한으로 계속 유지한다.

초기 provider별 설정은 다음과 같다.

```yaml
ogonggo:
  notification:
    processing:
      nhn-alim-talk:
        stale-timeout: 8m
        stale-action: RETRY_WITH_IDEMPOTENCY
        idempotency-window: 10m
        max-recovery-retries: 1
      email-smtp:
        stale-timeout: 8m
        stale-action: MARK_UNKNOWN
      firebase-fcm:
        stale-timeout: 8m
        stale-action: MARK_UNKNOWN
      slack-webhook:
        stale-timeout: 8m
        stale-action: MARK_UNKNOWN
```

- stale timeout·행동은 provider마다 따로 설정하며 timeout과 멱등성 창은 양수 Duration이어야 한다. 설정하지 않은 action은 `MARK_UNKNOWN`이다.
- NHN은 stale 8분이 지난 뒤 최초 처리 시각 기준 10분 멱등성 창 안이고 복구 재시도 1회를 넘지 않은 경우, 기존 deduplication key 그대로 한 번 재시도한다. 첫 시도 시각은 재시도해도 갱신하지 않는다. NHN 멱등성 응답도 end-to-end exactly-once를 뜻하지 않는다.
- 이메일 SMTP, FCM, Slack 웹훅은 현재 stale 결과 조회 연동이 없으므로 stale 행을 `UNKNOWN`으로 끝내고 자동 재발송하지 않는다. timeout은 provider가 실패했다는 증거가 아니다. 업무 상태를 오도하지 않도록 stale 자체를 `FAILED`로 기록하지 않는다.
- 재시도와 결과 저장은 attempt token을 조건으로 갱신한다. 재시도 뒤 도착한 이전 요청은 새 시도의 상태를 덮지 못하고, 재시도하지 않은 stale `UNKNOWN`은 같은 시도의 늦은 provider 응답으로 정정할 수 있다. 이 token은 이미 시작한 외부 요청을 취소하지는 않는다.
- 기존 null 기한 `PENDING` 행은 배포 SQL에서 기존 8분 기한을 고정한다. 새 일반 알림은 `dispatch_expires_at`을 null로 두고, 관리자 알림처럼 업무 기한이 있는 경우에만 값을 저장한다.

### 새 provider의 stale timeout을 정하는 기준

stale timeout은 `PROCESSING`을 복구 대상으로 볼 때까지 기다리는 시간이다. 정상 provider 요청과 결과 DB 저장에 걸리는 시간을 반영해야 하며, 업무상 발송 기한이나 재시도 안전성을 대신하지 않는다.

1. provider 요청과 결과 저장의 정상 지연을 확인해 stale timeout을 정한다.
2. timeout 후 사실 조회 API가 있으면 조회를 우선하고, 없으면 `UNKNOWN` 또는 provider 멱등성 보장 안의 제한된 재시도만 선택한다.
3. 중복 발송과 미발송 중 어느 쪽을 더 줄일지 정하고 provider 보장과 운영 결과를 근거로 남긴다.

## 알림 유형별 적재 방식

| 상황 | 구현 규칙 | 참고 구현 |
| --- | --- | --- |
| 이벤트 알림, 적재 유실 허용 | 커밋 후 listener에서 전용 실행기로 전달하고 `appendInNewTransaction` 호출 | 가입 알림 |
| 업무 변경과 알림 행을 함께 저장 | 업무 트랜잭션 안에서 `append` 호출. 알림 저장 실패 시 업무도 롤백 | 공통 appender |
| 업무와 같은 DB에서 적재 유실을 허용할 수 없음 | 업무 트랜잭션 안에서 알림함과 `appendAll`을 함께 저장 | 댓글 자동 알림 |
| 미래 시각·다수 대상 | 업무 소유 API에서 대상과 시각을 계산하고 페이지별 `appendAll` 사용 | 스크랩 리마인드 |

**선택 기준:** 이벤트 처리인지 예약 대상 평가인지 먼저 결정한다. 채널과 템플릿 선택은 별도 결정이다. 예를 들어 FCM 예약 알림은 예약형 적재와 FCM sender가 모두 필요하다.

### 이메일 설정과 템플릿

이메일 sender는 SES SMTP를 `spring.mail.*`로 쓰고, 발신 주소는 광고 문의 확인 메일과 함께 쓰는 공통 키 `ogonggo.mail.from`에서 읽는다. 발신 주소가 비어 있으면 발송하지 않고 `CHANNEL_NOT_CONFIGURED`로 기록한다.

```yaml
spring:
  mail:
    properties:
      mail:
        smtp:
          # 발송 실행기 스레드가 SMTP 응답을 무한정 기다리지 않게 한다. JavaMail 기본값은 무제한이다.
          connectiontimeout: 5000
          timeout: 10000
          writetimeout: 10000

ogonggo:
  mail:
    from: ${OGONGGO_MAIL_FROM:}
```

메일은 provider에 템플릿을 등록하지 않으므로 제목과 본문을 `EmailTemplate`이 소유한다. 알림 행에는 template code와 변수만 저장한다. 본문은 `ogonggo-api-user/src/main/resources/mail/`에 HTML(`*.html`)과 같은 내용의 텍스트(`*.txt`)로 두고 둘 다 보낸다. 문구를 고칠 때는 두 파일을 함께 고친다. 새 메일은 `EmailTemplate`에 항목과 본문 파일을 추가하고 같은 `template_code`로 적재한다. SMTP 예외 메시지에는 수신 주소가 섞일 수 있어 `result_detail`에 원문을 남기지 않는다.

| 결과 | 저장 분류 |
| --- | --- |
| 발신 주소 미설정 | `FAILED` / `CHANNEL_NOT_CONFIGURED` |
| 미등록 template code | `FAILED` / `TEMPLATE_CONFIGURATION` |
| payload 해석 불가, 수신 주소 형식 오류 | `FAILED` / `INVALID_REQUEST` |
| SMTP 인증 실패 | `FAILED` / `AUTHENTICATION_CONFIGURATION` |
| SMTP 서버의 수신자 거절(`SendFailedException`) | `FAILED` / `CLIENT_ERROR` |
| 연결 실패·중단 등 그 밖의 SMTP 오류 | `UNKNOWN` / `TRANSPORT_ERROR` |

### 관리자 가입 환영 이메일 재발송

- `POST /api/v1/admin/general-members/{userId}/welcome-email-resends`는 오공고 수신 회원 ID로 가입 환영 메일을 수동 재발송한다. 관리자 Bearer 인증과 양수 `userId`가 필요하며 요청 본문은 없다.
- 활성 일반 회원(USER·MENTOR·ADMIN)의 현재 `user_profiles.email`을 사용한다. 기업 회원은 403 `GENERAL_MEMBER_REQUIRED`, 정지·탈퇴 회원은 403 `USER_SUSPENDED`·`USER_WITHDRAWN`, 없는 회원은 404 `USER_NOT_FOUND`, 프로필 또는 비어 있지 않은 가입 이메일이 없으면 409 `WELCOME_EMAIL_RECIPIENT_UNAVAILABLE`이다.
- `sign_up_welcome`·빈 변수 객체(`{}`)로 기존 사용자 API 이메일 sender를 재사용한다. 최초 발송 기록이 없어도 적재할 수 있고, 기존 성공·실패·미확정 기록은 바꾸지 않는다. 요청마다 관리자 ID와 UUID 회차를 포함한 새 중복 방지 키로 별도 EMAIL 기록을 만든다. 요청 자체의 멱등성·중복 클릭 방지는 제공하지 않는다.
- 조회·적재는 관리자 Business Service의 한 트랜잭션으로 처리한다. `NotificationAppender.appendAndGetId`는 기존 적재·이벤트 발행 규칙을 유지하고 새 기록 ID를 반환한다. 관리자 요청은 24시간 발송 기한을 가지며 `batchId`·알림함은 생성하지 않는다.
- 201과 `notificationId`, `recipientUserId`, `templateCode`, `scheduledAt`을 반환한다. 응답은 적재 완료이며 실제 SMTP 접수 성공을 의미하지 않는다. 사용자 API dispatcher가 발송하고 최근 결과 조회의 같은 `notificationId`에서 `status`·`sentAt`·실패 사유를 확인한다. 로그에는 기록 ID·관리자 ID·수신 회원 ID만 남긴다.

### 관리자 비즈니스 계정 발급 메일

- 운영자가 광고 계약에서 비즈니스 계정을 새로 만들 때(`POST /api/v1/admin/advertisement-contracts/{contractId}/business-account`) 관리자 API가 `company_account_issued` EMAIL 기록 하나를 적재한다. 기존 계정에 신청만 붙일 때는 적재하지 않는다.
- 변수는 `managerName`, `companyName`, `email`, `temporaryPassword`이고 사용자 API의 `EmailTemplate.COMPANY_ACCOUNT_ISSUED`가 본문을 만든다. 중복 방지 키는 `company_account_issued:user:{userId}`로 계정마다 한 번이다.
- 임시 비밀번호가 없으면 로그인할 수 없으므로 발송 기한(`dispatch_expires_at`)을 두지 않는다. 변수에 평문 임시 비밀번호가 남으며 30일 정리 때 행과 함께 지워진다. 로그에는 남기지 않는다.

### 비즈니스 회원 비밀번호 찾기 메일

- `POST /api/v1/auth/company/password-resets`로 비밀번호를 임시 비밀번호로 바꾸면 사용자 API가 `company_password_reset` EMAIL 기록 하나를 적재한다. 변수는 `managerName`, `email`, `temporaryPassword`다.
- 요청마다 새 비밀번호라 중복 방지 키에 UUID 회차(`company_password_reset:user:{userId}:{uuid}`)를 넣는다. 발송 기한은 두지 않는다.

### 광고 계약 신청 접수 메일·Slack

- 광고 신청(`POST /api/v1/advertisement-contracts`)을 저장하면 사용자 API가 신청자에게 보낼 `advertisement_contract_received` EMAIL 기록과 영업 채널로 보낼 `advertisement_contract_submitted` SLACK 기록 두 건을 함께 적재한다(`AdvertisementContractNotificationAppender`). 두 기록은 같은 변수(기업명·공고명·담당자·연락처 등)를 쓰고, 중복 방지 키는 `advertisement-contract:{contractId}:email`·`advertisement-contract:{contractId}:slack`이다. 발송 기한은 두지 않는다.
- 신청을 저장한 뒤 별도 트랜잭션(`REQUIRES_NEW`)에서 적재한다. 적재가 실패해도 신청은 되돌리지 않고 오류 로그만 남긴다.
- SLACK 기록의 `recipient_address`는 웹훅 주소가 아니라 수신처 이름(`advertisement-inquiry`)이다. `SlackNotificationSender`가 이 이름을 `ogonggo.slack.advertisement-inquiry` 웹훅으로 바꿔 보낸다. 웹훅 미설정은 `FAILED / CHANNEL_NOT_CONFIGURED`, 모르는 수신처·payload 해석 불가·변수 누락은 `FAILED / INVALID_REQUEST`, 미등록 template code는 `FAILED / TEMPLATE_CONFIGURATION`, HTTP 오류 응답은 `FAILED / HTTP_ERROR`, 통신 오류는 `UNKNOWN / TRANSPORT_ERROR`로 기록한다.

### FCM 설정과 payload

FCM sender를 활성화하려면 사용자 API 설정에 Firebase 서비스 계정 정보를 넣는다. 모든 값을 생략하면 Google Application Default Credentials를 사용한다. 일부 값만 설정하면 기동 시 실패한다.

```yaml
ogonggo:
  firebase:
    enabled: true
    project-id: ${OGONGGO_FIREBASE_PROJECT_ID:}
    client-id: ${OGONGGO_FIREBASE_CLIENT_ID:}
    client-email: ${OGONGGO_FIREBASE_CLIENT_EMAIL:}
    private-key-id: ${OGONGGO_FIREBASE_PRIVATE_KEY_ID:}
    private-key: ${OGONGGO_FIREBASE_PRIVATE_KEY:}
```

서비스 계정 값은 저장소에 커밋하지 않는다. 로컬은 gitignored `application-dev.yml`, 운영은 배포 환경의 Secret YAML에 넣는다. `private-key`는 실제 줄바꿈 또는 escaped `\\n`을 사용할 수 있다.

FCM 알림의 `payload_json`은 다음 형태다. `data`는 Firebase 메시지 데이터 규칙에 맞춰 문자열 값만 사용한다.

```json
{
  "title": "마감 임박",
  "body": "스크랩한 공고가 내일 마감됩니다.",
  "data": {"jobId": "7"}
}
```

수동 발송 경로를 확인할 때는 로그인한 사용자의 FCM 토큰을 먼저 저장한 뒤 다음 API를 호출한다.

```http
POST /api/v1/users/me/notifications/fcm/test
Content-Type: application/json
Authorization: Bearer {ogonggo-access-token}
```

```json
{
  "title": "오공고 FCM 테스트",
  "body": "FCM 알림 발송 테스트입니다.",
  "data": {"source": "manual-test"}
}
```

- API는 임의 토큰을 받지 않고 저장된 본인 토큰으로 `FCM/PENDING` notification만 적재한다.
- 응답의 `deduplicationKey`는 적재된 행을 DB에서 찾을 때 사용한다. 실제 provider 요청과 결과는 기존 dispatcher가 비동기로 처리한다.
- Firebase 설정이 비활성화된 환경에서는 dispatcher가 `CHANNEL_NOT_CONFIGURED`로 결과를 기록하므로, provider 호출 테스트 전 설정 활성화를 확인한다.
- 잘못된 토큰 테스트는 이 API의 응답 `200`이 아니라 이후 `notifications.status`, `result_code`, CloudWatch 로그에서 확인한다.

### 다중 기기 FCM 토큰

회원별 토큰은 core의 `UserFcmToken`과 `user_fcm_tokens`에 저장한다. `users.fcm_token`은 이관 원본으로만 남기고 런타임에는 읽거나 쓰지 않는다.

| API | 요청·응답 |
| --- | --- |
| `PUT /api/v1/users/me/fcm-token` | `{ "token": "...", "deviceId": "a03a7396-907a-4e7f-a127-0cf5a80565ca" }`. 해당 설치만 등록·갱신하고 기존 `{ token }` 응답 유지 |
| `GET /api/v1/users/me/fcm-token` | 가장 최근 등록·갱신된 활성 토큰 한 개를 `{ token }`으로 반환. 없으면 null |
| `DELETE /api/v1/users/me/fcm-token` | 본문 `{ "token": "..." }`. 본인 소유의 일치하는 활성 토큰만 해제. 이미 해제됐거나 남의 토큰이어도 200, `data: null` |

- 토큰은 공백만 있는 값을 제외한 최대 4,096자다. `deviceId`는 설치별로 생성·유지하는 UUID 문자열이며 대소문자는 같은 설치로 정규화한다.
- 기존 PUT의 `token` 단독 요청과 `deviceId: null`은 회원별 기존 클라이언트 슬롯만 교체한다. 다른 UUID 설치의 서로 다른 토큰은 유지한다.
- 클라이언트는 로그아웃 전에 해당 설치의 토큰으로 DELETE를 호출한다. 다른 설치의 토큰은 보내지 않으며, 설치 UUID는 다음 로그인에도 유지한다.
- 실제 설치의 활성 슬롯은 계정과 무관한 UUID, 기존 클라이언트는 `legacy:{userId}`다. `active_slot`은 이 슬롯의 DB 유니크 제약을 위한 파생 키다. 같은 설치의 토큰 갱신은 행 ID를 유지한다.
- 같은 설치나 토큰을 다른 계정에 등록하면 이전 연결을 소프트 삭제한다. 같은 토큰을 다른 슬롯에 다시 등록해도 활성 연결은 하나만 유지한다. 해제 시 토큰 원문·해시·활성 슬롯을 null로 비우고 `device_id`, 회원 ID, 해제 시각을 남긴다.
- 회원 행과 기존 연결을 잠가 등록을 처리한다. 활성 해시·슬롯 유니크 제약이 아직 행이 없는 동시 등록도 방어하며, 충돌·교착은 409 `FCM_TOKEN_CONFLICT`다. 클라이언트는 요청 전체를 재시도한다. 자동 재시도는 하지 않는다.
- 세 API와 수동 테스트 발송은 활성 회원만 허용한다. 미인증은 401, 정지·탈퇴는 403, 없는 회원은 404다.
- `UserFcmTokenReader.readActive`는 다음 알림 적재에 사용할 토큰 행 ID와 원문을 반환한다. 토큰을 로그로 출력하지 않는다. 기존 수동 테스트 API는 가장 최근 활성 토큰 한 개만 사용한다.
- sender는 provider 호출 직전에 회원의 활성 상태와 해당 토큰의 현재 소유권을 확인한다. 해제·갱신·계정 전환으로 대상이 달라졌으면 `FAILED / CLIENT_ERROR / FCM_RECIPIENT_INACTIVE`로 끝낸다. 확인과 외부 호출 사이까지 잠그지는 않으므로 이미 시작한 provider 요청을 취소하는 보장은 없다.
- `UNREGISTERED`만 발송한 회원 ID와 토큰 해시가 여전히 일치할 때 조건부 해제한다. 이전 토큰 응답이 새 토큰이나 다른 소유자의 연결을 지우지 않는다. 다른 Firebase 오류는 토큰을 해제하지 않는다.

### 다중 기기 토큰 이관·배포

1. 운영 스키마와 백업을 확인한다. 기존 초기 SQL의 `users.fcm_token`·`notifications`가 필요하다.
2. 토큰 PUT·DELETE 요청을 유지보수 응답으로 막고 진행 중 요청을 마친다. DB의 기존 `notificationDelivery` 작업을 비활성화하고 진행 중 발송을 마친다. 기존 enabled 값을 기록해 재개할 때 복원한다.
3. [브랜치 최초 배포](#브랜치-최초-배포)의 통합 SQL을 한 번 적용한다. 새 테이블 생성·수신 주소 4,096자 확장·기존 토큰 이관과 나머지 알림 스키마를 함께 적용한다. 여러 회원에게 같은 토큰이 있으면 모두 제외하며 원문은 출력하지 않는다. DDL은 MySQL에서 자동 커밋되므로 트랜잭션으로 되돌릴 수 없다.
4. 새 사용자 API를 배포하고 이전 인스턴스를 모두 내린다. 관리자 API도 새 core를 포함해 통상 배포하되, 토큰 API·발송기의 소유권은 사용자 API에 있다.
5. 이관 건수·중복 제외 건수와 새 API 동작을 확인하고 토큰 등록·해제와 기존 발송 작업을 재개한다. 대기열의 이전 토큰도 발송 전 확인을 받는다. 유지보수 중 8분 창을 지난 대기 알림은 자동 재발송하지 않는다.

새 토큰 쓰기를 재개하기 전에는 이전 버전으로 되돌리고 새 테이블·확장 컬럼을 그대로 둘 수 있다. 재개 후에는 `users.fcm_token`이 새 등록·해제를 반영하지 않으므로 곧바로 이전 버전으로 되돌리면 해제한 토큰을 다시 쓰거나 다른 계정에 발송할 수 있다. 다시 요청·발송을 중단하고 현재 소유권 기준의 별도 역이관을 검토하거나 수정 버전을 배포한다. 새 테이블을 삭제하거나 과거 원본을 무조건 덮어쓰는 롤백은 하지 않는다.

## 댓글 자동 알림과 사용자 알림함

회원용 소식은 `user_notifications`, 설치별 발송 기록은 `notifications`에 저장한다. `notifications.user_notification_id`로 연결하며 기존 수동 발송·알림톡은 null을 유지한다. 알림함은 토큰·발송 성공 여부와 독립적이다.

| 종류 | 수신자 | 푸시 제목 |
| --- | --- | --- |
| `SIDE_STUDY_COMMENT_REPLY` | 사이드·스터디 부모 댓글 작성자 | 내 댓글에 답글이 달렸어요 |
| `CONCERN_COMMENT` | 새 최상위 댓글이 달린 취준고민 글 작성자 | 내 고민에 댓글이 달렸어요 |

- 본인·정지·탈퇴 수신자는 제외한다. 취준고민 대댓글과 모집글 작성자 대상 최상위 댓글 알림은 생성하지 않는다.
- 두 댓글 Service는 자기 도메인의 `ConcernCommentCreatedEvent`·`RecruitmentPostCommentCreatedEvent`를 발행한다. 이벤트에는 작성 시점의 값만 담으며 알림 종류·발송 방법은 알지 않는다.
- 알림 대상 조건과 적재는 `notification/intake/implement/comment`의 `CommentNotificationEventListener`가 담당한다. `CommentNotificationPreparer`는 표시 스냅샷을 반환하고, 리스너가 core Appender로 알림함·발송 대기열을 저장한다. 알림함 API는 `usernotification`에 유지한다.
- 리스너는 `@Async`·`AFTER_COMMIT` 없이 동기 `@EventListener`와 `MANDATORY`로 댓글 트랜잭션에 참여한다. DB 적재 실패를 전파해 댓글·지표·알림함·발송 대기열을 함께 롤백한다. 커밋 뒤 기존 dispatcher가 provider를 호출한다. 가입 알림과 달리 적재 유실을 허용하지 않는 정책이므로 커밋 후 비동기 처리로 바꾸지 않는다.
- 알림함은 `(type, comment_id, recipient_user_id)` 유니크 제약으로 중복을 막는다. 재처리 때 기존 행이 있으면 아무것도 추가하지 않고, 동시 insert 제약 경합은 전체 트랜잭션을 롤백한다. 댓글 POST 자체의 멱등성은 제공하지 않는다.
- 발송 중복 키는 `user-notification:{알림함 ID}:token:{토큰 행 ID}`다. 두 설치면 알림함 1건·발송 2건이며 payload의 `notificationId`는 동일한 알림함 ID다.
- 토큰이 없으면 알림함에 `push_skip_reason=NO_ACTIVE_TOKEN`만 기록한다. 나중에 토큰을 등록해도 지난 알림을 재전송하지 않는다.
- 표시 닉네임·이미지·글 제목·댓글 미리보기는 생성 시점 스냅샷이다. 이미지 없음은 null, 닉네임 없음·공백은 `회원`이다. 두 댓글 본문은 일반 텍스트이며 공백을 정리하고 Unicode 문자 기준 최대 100자를 사용한다. 푸시 본문은 `{닉네임}: {미리보기}`다.
- payload의 `data`는 문자열인 `notificationId`, `type`, `postId`, `commentId` 네 값이다. sender는 작업 1의 활성 회원·현재 토큰 소유권 확인을 그대로 적용한다.
- 최근 30일 경계(`created_at >= 현재 시각 - 30일`)를 목록·개수·읽음 모두에 적용한다. 서울 `LocalDateTime`의 ISO-8601 형식이며 offset을 추가하지 않는다. 조회 기간과 물리 보관은 별개이고, 알림함에는 자동 물리 삭제 작업을 추가하지 않았다.
- 목록은 `(created_at DESC, id DESC)` 커서다. 커서의 위치와 무관하게 항상 로그인한 수신자·미삭제·30일 조건을 적용한다. 별도 카운터·Redis·읽음 인덱스는 추가하지 않는다.
- 한 건 읽음은 `read_at is null` 조건으로 최초 시각만 저장한다. 모두 읽음은 요청 시각과 그 시점 조회된 ID 상한을 고정하고 같은 조건으로 갱신한다. 경계 뒤에 삽입된 새 알림은 읽지 않는다. 요청 전에 시작돼 아직 커밋하지 않은 삽입까지 엄밀한 스냅샷으로 구분하는 계약은 아니다.
- 삭제·비공개 글의 권한은 기존 상세 API가 판단한다. 알림 스냅샷을 바꾸거나 원문 접근 권한을 우회하지 않는다.
- dispatcher 로그에 발송 기록 ID와 `userNotificationId`를 함께 남긴다. 적재 실패 로그는 알림 종류·원글 ID·댓글 ID·예외 타입·안전한 스택만 포함하며 원본 예외 메시지와 cause를 전달하지 않는다. DB의 안전한 결과 필드로 실패를 확인한다.
- 댓글 알림은 `PENDING → PROCESSING → SENT | FAILED | UNKNOWN`으로 처리한다. FCM의 stale timeout은 초기 기본 8분이며 provider 결과가 미확정이면 `UNKNOWN`으로 남겨 자동 재발송하지 않는다. 업무 만료는 적용하지 않고 관리자 일괄발송의 24시간 정책도 적용하지 않는다.

외부 요청·응답과 오류는 [알림함 API 계약](../../ogonggo-api-user/src/main/kotlin/com/ogonggo/userapi/usernotification/presentation/UserNotificationApi.kt)에서 확인한다. 운영 확인용 조회 예시는 [통합 SQL](../schema/2026-10-24-lc-3489-notifications.sql) 하단에 있다.

### 댓글 알림 이관·배포

1. 작업 1의 토큰 테이블·수신 주소 확장과 기존 `notifications` 스키마가 적용돼 있는지 확인한다. 백업과 DDL 잠금 영향도 확인한다.
2. [브랜치 최초 배포](#브랜치-최초-배포)의 통합 SQL에 포함된 `user_notifications`와 `notifications.user_notification_id` 적용 여부를 확인한다. 기존 댓글·알림을 소급 생성하지 않는다. 통합 파일을 이미 적용했다면 다시 실행하지 않는다.
3. 사용자 API를 배포하고 이전 인스턴스를 종료한다. 이전 인스턴스가 처리한 댓글은 소급 알림을 만들지 않으므로 모든 댓글의 알림이 필요한 배포 구간에는 댓글 쓰기를 잠시 중단한다. 스키마 적용 중 발송 작업도 중단한다면 기존 enabled 값을 기록하고 복원한다.
4. 개발 환경에서 두 설치 수신, 알림함 1건·발송 2건, 토큰 없는 수신자와 조회·읽음 동작을 확인한다. Firebase 설정과 기존 `notificationDelivery` 활성화 상태를 확인하고 알림함 ID로 결과를 조회한다. SQL 실행·실제 기기 수신은 자동 테스트로 대체하지 않는다.
5. 같은 core를 포함하는 관리자 API도 통상 절차로 배포한다. 관리자용 알림함 API는 추가하지 않는다.

코드 롤백은 작업 1 버전으로 되돌리고 새 테이블·컬럼·행을 유지한다. 롤백 이후 댓글은 새 알림을 만들지 않고 알림함 API가 없어지므로 클라이언트 배포도 맞춰야 한다. 새 PROCESSING 상태를 모르는 이전 사용자 API로 되돌리면 해당 행을 처리하지 못하므로, 알림 dispatcher를 중지하고 현재 PROCESSING 요청을 종료하거나 stale 복구한 뒤 호환 버전으로 전환한다. UNKNOWN을 PENDING으로 일괄 변경하면 중복 발송 위험이 있으므로 수행하지 않는다. 작업 1 이전 버전으로의 롤백은 토큰 역이관 제약까지 별도로 검토한다.

## 어드민 FCM 발송

아래의 회원·토큰별 적재 설명은 USER_IDS와 토픽 전환 전 ALL·GENERAL_MEMBERS·COMPANY_MEMBERS에 해당한다. 토픽 전환 후 ALL은 [전체 토픽 발송과 공통 알림함](#전체-토픽-발송과-공통-알림함)을, GENERAL_MEMBERS·COMPANY_MEMBERS는 [회원 종류 토픽 발송](#회원-종류-토픽-발송)을 따른다.

- `POST /api/v1/admin/notification-batches`: `targetType`, `userIds`, `title`, `body`, `data`와 선택 값 `jobRoles`·`advertisement`를 받는다. `USER_IDS`는 양수 ID 1~1,000개를 중복 제거하고, `ALL`은 `userIds` 없이 전체 활성 회원을 평가한다. `GENERAL_MEMBERS`는 활성 일반 회원(역할 USER·MENTOR·ADMIN), `COMPANY_MEMBERS`는 활성 기업 회원(역할 COMPANY)만 평가하며 `userIds`를 보내면 400이다. 없는 지정 회원이 있으면 404 `USER_NOT_FOUND`로 전체 롤백한다.
- 제목과 본문은 공백만 있는 값을 거부하며 각각 최대 100자·1,000자다. `data`는 최대 20개의 문자열 맵이며 `url`에 http(s) 이동 주소가 필요하다. FCM 예약 키·문자열이 아닌 값·직렬화한 전체 메시지 4,096바이트 초과는 400 `BAD_REQUEST`다.
- 500명씩 대상과 토큰을 조회해 기존 `NotificationAppender`로 적재한다. 응답은 적재 완료 후 201이며 `batchId`, `targetUserCount`, `recipientUserCount`, `enqueuedCount`, `skippedNoTokenUserCount`, `skippedInactiveUserCount`를 반환한다. 적재 건수는 활성 토큰별, 나머지는 중복 제거한 회원 수다. 전체 발송은 정지·탈퇴 회원을 처음부터 제외한다.
- `notification_batches`에 요청 관리자·시각·대상 유형·지정 ID·제목·본문·data·건수를 남긴다. 기록과 대기열은 같은 트랜잭션으로 저장하고, 0건도 기록한다. 요청 성공 로그에는 묶음 ID·관리자·대상 유형·건수만 남긴다.
- 실제 발송은 사용자 API의 기존 FCM sender가 맡는다. 어드민은 적재 시점부터 24시간 동안 대기하고, 일반 알림을 먼저 발송한다. 어드민 요청은 활성 회원마다 `ADMIN_NOTIFICATION` 알림함 한 건을 생성하고, 토큰이 없으면 `NO_ACTIVE_TOKEN`으로 푸시만 생략한다. 알림함·대기열·요청 기록은 같은 트랜잭션으로 저장하며 정지·탈퇴 회원은 알림함도 생성하지 않는다. POST마다 새 묶음을 만들며 요청 멱등 키·업무 재예약은 제공하지 않는다. stale FCM 결과는 `UNKNOWN`으로 남고 자동 재발송하지 않는다.
- `GET /api/v1/admin/notification-batches/{batchId}`: 운영 정보와 `sentCount`, `failedCount`, `unknownCount`, `pendingCount`, `expiredCount`, `completed`, `failureReasons`를 반환한다. 사유는 `status`, `resultCode`, `count`이며 토큰·provider 응답 원문을 노출하지 않는다. `SENT`는 FCM 접수이고 단말 도착은 아니다.
- 24시간 경계부터 남은 `PENDING`은 DB 상태를 바꾸지 않고 `expiredCount`로 구분한다. 아직 provider 요청 중인 `PROCESSING`은 `pendingCount`에 포함하며, 처리 중인 행이 남으면 `completed=false`다. `UNKNOWN`·기한 초과는 실패와 합치거나 자동 재발송하지 않는다.
- 알림함은 `batch_id`와 수신자 유니크 제약으로 묶음별 한 건을 보장한다. `actorNickname`은 `오공고`, `postTitle`은 요청 제목, `preview`는 본문의 유니코드 최대 100자, `url`은 `data.url`이다. 관리자 알림의 `postId`·`commentId`는 null이며 댓글 알림은 기존 필수 식별자를 유지한다. 알림함 목록·안 읽은 개수·읽음은 기존 최근 30일 규칙을 따른다. 푸시 data에는 서버가 정한 `notificationId`·`type=ADMIN_NOTIFICATION`을 넣고 이 값까지 FCM 4,096바이트 제한에 포함한다. 푸시 실패나 기한 초과는 알림함과 읽음 상태를 바꾸지 않는다.
- 결과는 생성 후 30일 미만까지 조회하며 만료·없는 묶음은 404 `NOTIFICATION_BATCH_NOT_FOUND`다. 이후 원본 발송 기록은 기존 정리 작업의 대상이 되고 요청 운영 기록은 남는다. 별도 작업 시스템과 요청 기록 자동 삭제는 추가하지 않았다.
- 관리자 발송 묶음과 알림함 확장 스키마는 [브랜치 최초 배포](#브랜치-최초-배포)의 통합 SQL에 포함된다. 새 유형·nullable 식별자·URL을 처리하는 사용자 API를 먼저 배포한 뒤 관리자 API를 배포한다. 클라이언트는 `ADMIN_NOTIFICATION`을 표시하고 `url`로 이동해야 한다. 이전 관리자 발송의 알림함은 소급 생성하지 않는다. 새 유형이 저장된 뒤에는 이를 읽지 못하는 구버전 사용자 API로 롤백하지 않는다. SQL 실행과 실기기 수신은 자동 테스트로 대체하지 않는다.

### 전체 토픽 발송과 공통 알림함

- 전환: `ogonggo.notification.broadcast.enabled=true`인 ALL은 공통 공지인 배치 1건과 `recipient_type=TOPIC` 발송 1건을 같은 트랜잭션으로 저장한다. 회원별 알림함·기기별 발송 행은 만들지 않는다. 기본값 false 동안 기존 ALL 직접 발송을 유지하며 USER_IDS의 최대 1,000명 계약도 유지한다.
- 대상: 토픽 이름은 `ogonggo.notification.broadcast.topic`에 환경별로 고정한다. 200자 이내의 FCM 토픽 이름을 사용하고 두 API의 설정을 맞춘다. 회원·토큰별 대상 집계는 DB 한 번의 COUNT 조회이며 실제 FCM 구독자·도착 수가 아니다.
- 본문: title 100자·body 1,000자·문자열 data 최대 20개·http(s) data.url 계약을 유지한다. TOPIC 푸시는 Unicode 최대 100자 미리보기와 batchId·type·source=BROADCAST를 보낸다. 요청 notificationId는 제거하며 시스템 식별자는 서버 값으로 덮어쓴다. 실제 직렬화 메시지가 2,048바이트를 넘으면 400이다. 전체 본문은 배치와 공통 알림함 응답 body에 보존한다.
- 결과: 생성·결과 응답의 `deliveryTargetType`은 DIRECT/TOPIC이다. TOPIC의 enqueuedCount는 1, sentCount·failedCount·unknownCount는 토픽 요청 단위다. 기존 배치는 topic_name=null이어서 DIRECT로 조회한다. `noTokenUserCount`는 토큰 없는 활성 회원 수이며 `skippedNoTokenUserCount`는 호환용 별칭으로 유지한다.
- 알림함: 기존 개인 알림과 공통 공지를 각각 페이지 크기+1만큼 조회해 `(createdAt DESC, 공통 우선, 각 종류 ID DESC)`로 합친다. 공통 공지는 현재 활성 회원에게 가입 이후 게시된 최근 30일 내용을 표시한다. 과거 개별 배치는 공통 조회에 포함하지 않아 기존 알림함과 중복되지 않는다. 발송 당시의 활성 회원 명단은 저장하지 않으며 현재 활성 상태로 노출을 판단한다.
- 식별자: 개인 항목은 source=PERSONAL·숫자 id, 공통 항목은 source=BROADCAST·id=null·UUID batchId다. sourceId는 두 종류의 문자열 식별자다. 공통 공지 읽음은 `PATCH /api/v1/users/me/notifications/broadcasts/{batchId}/read`를 사용한다. 기존 개인 읽음 경로와 숫자 커서는 유지하고 공통 UUID 커서를 함께 해석한다.
- 읽음: `notification_broadcast_reads`에 읽은 회원·배치·최초 시각만 저장한다. `(user_id,batch_id)` 유니크와 회원 잠금으로 단건/전체 읽음의 경합을 직렬화한다. 전체 읽음은 공지 ID 목록을 한 번 고정하고 500개씩 저장하며 이후 추가된 공지를 포함하지 않는다. 목록·미읽음·읽음에 같은 가입/30일/현재 시각 경계를 사용한다. 읽음 기록 자동 정리는 추가하지 않는다.
- 구독: topic 설정이 있으면 토큰 등록·교체·해제 트랜잭션에서 `fcm_topic_sync_tasks`에 최신 구독 희망 상태를 저장한다. 해제 전에 원문을 작업에 옮기므로 토큰 연결이 지워져도 해제 요청을 수행할 수 있다. topic 설정만 먼저 배포하고 enabled는 나중에 켤 수 있다.
- 동기화: 사용자 API의 `fcmTopicSync`가 30초마다 실행된다. 기존 토큰 중 작업이 없는 대상과 회원 상태 변경을 토픽마다 찾아 최대 1,000개를 재평가한다. 후보는 50개씩 별도 트랜잭션에서 고친다. 한 트랜잭션에 1,000개를 넣으면 작업을 저장할 때마다 그동안 읽은 엔티티 전체를 다시 검사해 처리 시간이 후보 수의 제곱으로 늘기 때문이다(2026-10-31 변경). 같은 회원→토큰→작업 잠금 순서로 후보를 다시 확인한다. 이미 기록한 대상을 제외하므로 재기동 후에도 최초 구독을 이어간다. FCM 요청은 1,000개 이내로 나누고 DB 트랜잭션 밖에서 수행한다.
- 재처리: 구독 성공·실패를 원하는 상태의 revision이 같을 때만 기록한다. 이후 해제·재구독 요청이 있으면 이전 결과를 버린다. 성공 시 작업 token 원문을 지우고 실패 시 코드·횟수·다음 시각을 기록한다. 실패는 5초부터 지수 지연하며 최대 1시간 간격으로 재처리한다. 종료 상태 푸시의 자동 재발송 정책과는 별개다.
- 실행: 동기화는 45초 동안 새 묶음을 시작하고 개별 SDK 대기는 20초로 제한한다. 진행 중 묶음이 있어 45초는 hard timeout이 아니다. 작업 전체에는 5분 ShedLock을 적용한다. 로그에는 재평가·완료·실패·대기 수만 기록하며 외부 오류 메시지·토큰 원문은 기록하지 않는다.
- 한계: DB의 희망 상태와 Firebase 구독은 즉시 일치하지 않는다. 구독 해제 지연 중 푸시가 도착할 수 있고 토픽은 접근 제어 수단이 아니므로 공개 공지에 사용한다. Firebase 콘솔 직접 발송은 이 배치·공통 알림함 기록을 만들지 않는다. 토픽·회원 관리 화면, 특정 회원 발송 100명 제한은 이번 범위에서 제외한다. 회원 종류 토픽은 [회원 종류 토픽 발송](#회원-종류-토픽-발송), 희망 직무·광고성 발송은 [희망 직무 발송과 광고성 발송](#희망-직무-발송과-광고성-발송)을 따른다.

### 전체 토픽 설정

```yaml
ogonggo:
  notification:
    broadcast:
      topic: ogonggo-all-prod  # 사용자·관리자 API에 동일 값, 개발은 다른 이름
      enabled: false         # 최초 구독·클라이언트 준비 후 관리자 API에서 true
```

### 전체 토픽 이관·배포

1. [브랜치 최초 배포](#브랜치-최초-배포)의 통합 SQL에 포함된 `recipient_type`, `topic_name`, 공통 읽음·토픽 동기화 테이블 적용 여부를 확인한다. 통합 파일을 다시 실행하지 않으며 운영 ddl-auto=none을 유지한다.
2. 새 source·id=null·batchId·body와 공통 읽음 경로를 처리하는 클라이언트를 준비한다. 현재 프론트 저장소에는 이 알림 API 연동이 없어 API 계약을 전달한다.
3. 사용자 API를 배포하고 구버전 발송기를 종료한다. Firebase를 활성화하고 topic 이름을 설정하되 관리자 broadcast.enabled는 false로 유지한다.
4. fcmTopicSync의 DB 예약과 실제 실행을 확인한다. SQL의 미생성 구독/대기 조회가 0이 되고 실패 코드를 해결한 뒤 테스트 기기 수신을 확인한다. 등록이 계속 발생하므로 집계는 시점 값이다.
5. 같은 topic을 설정한 관리자 API의 broadcast.enabled를 true로 바꾸고 배포한다. 새 ALL 배치의 TOPIC/작업 1건과 토큰 없는 회원의 알림함 조회를 확인한다. SQL·실기기 확인은 자동 테스트로 대신하지 않는다.
6. 되돌릴 때 먼저 관리자 전환 게이트를 끈다. TOPIC 대기열·공통 공지·읽음이 남아 있으므로 이를 읽는 사용자 API와 스키마를 유지한다. 새 테이블/컬럼을 지우거나 TOPIC을 모르는 발송기로 되돌리지 않는다.

최초 구독 확인은 사용자 API 배포·동기화 뒤 수행한다. 아래 변수에 두 API의 `ogonggo.notification.broadcast.topic`과 같은 실제 운영 토픽을 넣는다. 두 결과가 0이고 실기기 수신을 확인한 뒤 관리자 전환 게이트를 켠다. 등록이 계속 발생하므로 집계는 조회 시점 값이며, 마이그레이션 직후 0을 보장하는 검사가 아니다.

```sql
set @notification_broadcast_topic = 'REPLACE_WITH_ENV_TOPIC';

select count(*) as missing_active_subscriptions
from user_fcm_tokens t join users u on u.id = t.user_id
left join fcm_topic_sync_tasks s
    on s.token_hash = t.token_hash and s.topic = @notification_broadcast_topic
where t.deleted_at is null and t.token is not null and u.status = 'ACTIVE'
  and (s.id is null or s.desired_subscribed = false or s.pending = true);

select count(*) as pending_sync_count
from fcm_topic_sync_tasks
where topic = @notification_broadcast_topic and pending = true;
```

### 회원 종류 토픽 발송

- 결정일: 2026-10-31 / 리뷰 상태: 팀 리뷰 필요
- 결정: 정보성 관리자 발송 중 전체·일반회원·기업회원은 토픽으로, 지정 회원은 기기마다 보낸다. 대상이 많은 발송일수록 기기마다 펼쳐 보내는 일(팬아웃)을 FCM에 맡기는 이점이 크다. 일반회원은 회원 대부분이라 전체 발송과 규모가 같다.
- 대상: 일반 회원은 역할 USER·MENTOR·ADMIN, 기업 회원은 역할 COMPANY인 활성 회원이다. 기업 회원 역할은 가입 때 정해지고 바뀌지 않으며 관리자는 일반 회원 역할 사이에서만 바꾼다([사용자 역할](authentication.md#5-사용자-역할과-기업-회원)). 그래서 회원 종류 구독은 토큰 등록·해제와 회원 상태 변경만 따라가면 된다.
- 구독: 토큰 등록 트랜잭션에서 설정된 토픽마다 회원이 대상인지 계산해 구독 또는 해제를 기록한다(`FcmTopicSyncTaskManager.requestMembership`). 해제·교체·계정 전환은 모든 토픽에서 해제한다. 작업이 없는 토픽에는 해제 기록을 만들지 않는다 → 기업 회원 기기에 일반회원 토픽 해제 요청을 보내지 않는다. 정지·탈퇴 같은 상태 변경은 30초마다 도는 재평가가 반영한다.
- 발송: `member-topics-enabled=true`이면 GENERAL_MEMBERS·COMPANY_MEMBERS는 [전체 토픽 발송과 공통 알림함](#전체-토픽-발송과-공통-알림함)과 같은 방식으로 배치 1건과 TOPIC 발송 1건을 저장한다. 대상 수는 해당 역할의 활성 회원만 센다. 꺼져 있으면 해당 역할의 활성 회원마다 알림함을, 기기마다 발송 행을 만든다.
- 알림함: 토픽 공지는 알림함을 볼 때 회원의 지금 역할로 판정한다. 전체 공지는 모든 활성 회원, 일반회원 공지는 일반 회원, 기업회원 공지는 기업 회원에게만 보이며 읽음 처리도 같은 조건을 쓴다. 발송 당시 대상 명단은 저장하지 않는다.
- 희망 직무·광고성 발송은 토픽을 쓰지 않고 기기마다 보낸다. [희망 직무 발송과 광고성 발송](#희망-직무-발송과-광고성-발송)을 따른다.

```yaml
ogonggo:
  notification:
    broadcast:
      topic: ogonggo-all-prod
      general-topic: ogonggo-general-prod  # 사용자·관리자 API에 동일 값, 개발은 다른 이름
      company-topic: ogonggo-company-prod
      member-topics-enabled: false         # 최초 구독 확인 후 관리자 API에서 true
```

- 토픽 이름은 서로 달라야 하며, `member-topics-enabled=true`에는 두 이름이 모두 필요하다. 어긋나면 기동 시 실패한다.

### 회원 종류 토픽 이관·배포

1. [`2026-10-31-notification-member-topics.sql`](../schema/2026-10-31-notification-member-topics.sql)을 적용해 개별 알림 조회 인덱스와 관리자 발송 기록의 희망 직무·광고성·마케팅 미동의 제외 수 컬럼을 추가한다. 렛츠커리어 마케팅 동의 조회 API 배포와 관리자 API 전환 순서는 [희망 직무 발송과 광고성 발송](#희망-직무-발송과-광고성-발송)을 따른다.
2. 사용자 API에 `general-topic`·`company-topic`을 설정해 배포한다. `fcmTopicSync`가 기존 토큰을 두 토픽에 구독시킨다. 관리자 API는 `member-topics-enabled=false`로 둔다.
3. [전체 토픽 이관·배포](#전체-토픽-이관배포)의 확인 SQL에서 토픽 변수만 바꿔 두 토픽의 미처리 구독이 0인지 보고, 테스트 기기 수신을 확인한다. 일반회원 토픽은 `u.role in ('USER','MENTOR','ADMIN')`, 기업회원 토픽은 `u.role = 'COMPANY'` 조건을 더한다.
4. 관리자 API의 `member-topics-enabled`를 true로 바꿔 배포한다. 그 전까지 두 대상은 기기마다 보내므로 기능은 바로 쓸 수 있다.
5. 되돌릴 때는 `member-topics-enabled`를 먼저 끈다. 이미 저장한 회원 종류 토픽 공지와 읽음을 읽는 사용자 API는 유지한다.

### 희망 직무 발송과 광고성 발송

- 결정일: 2026-11-02 / 리뷰 상태: 팀 리뷰 필요
- 희망 직무(`targetType=JOB_ROLES`): `jobRoles`(1~100개)와 희망 직무가 하나라도 겹치는 활성 일반 회원에게 기기마다 보낸다. 회원별 알림함을 만든다.
  - 선택지는 렛츠커리어 커리어 정보 화면의 고정 목록이다(`LetsCareerWishJobCatalog`). 회원 프로필의 희망 직무(`user_profiles.wish_job`)는 이 목록의 직무 이름을 `", "`로 이은 값이다. `GET /api/v1/admin/notification-batches/job-role-options`가 같은 목록을 내려준다.
  - 공고 직군 enum(`JobRole`)과는 다른 목록이다. 이름이 같은 직무는 66개 중 4개뿐이라 공고 직군으로 고르지 않는다.
  - `<직군> 직무 전체`는 양쪽 모두 그 직군의 모든 직무로 펼쳐 비교한다. 회원이 직군 전체를 골랐으면 그 직군의 어느 직무 발송이든 받는다.
  - `직무 무관`과 목록에 없는 옛 값은 어떤 직무와도 겹치지 않는다. 관리자는 `직무 무관`을 고를 수 없다.
  - 대상은 활성 일반 회원 전체의 희망 직무를 읽어 앱에서 거른다(`GeneralMemberAudienceReader`). 회원이 수만 명으로 늘면 희망 직무를 회원·직무 행으로 따로 저장하는 방식으로 바꾼다.
  - 렛츠커리어가 목록을 바꾸면 이 목록과 오공고 웹(`careerOptions.ts`)을 함께 맞춘다.
- 광고성(`advertisement=true`): 대상 중 렛츠커리어 마케팅 수신 동의자에게만 기기마다 보내고 토픽은 쓰지 않는다. 토픽은 보낼 때 받는 사람을 거르지 못하기 때문이다.
  - 동의 값은 렛츠커리어 회원 테이블(`user.marketing_agree`)에만 있다. 오공고 일반 회원 가입 화면의 선택 동의도 렛츠커리어 가입 API로 저장된다.
  - 관리자 API가 발송을 등록하는 순간 렛츠커리어 내부 API(`POST /api/v1/internal/users/marketing-agreements`, 1,000명씩)에 묻는다. 렛츠커리어에서 철회하면 다음 발송부터 바로 빠진다. 등록 뒤 실제 발송까지(최대 24시간) 사이의 철회는 반영하지 않는다.
  - 동의를 확인하지 못하면 503 `MARKETING_AGREEMENT_UNAVAILABLE`로 등록 전체를 거부한다. 동의 여부를 모른 채 보내지 않기 위해서다.
  - 기업 회원은 가입에 동의 항목이 없어 대상이 아니다. 기업 회원 대상 광고성 발송은 400이고, 전체·지정 회원 광고성 발송에서는 기업 회원을 동의하지 않은 회원으로 센다.
  - 대상 수(`targetUserCount`)는 동의와 무관하게 조건에 맞는 회원 수다. 동의하지 않아 뺀 회원은 `noMarketingConsentUserCount`로 따로 보인다.
  - 야간 발송 제한, "(광고)" 표시, 수신 거부 안내, 동의 이력 보관은 넣지 않았다(2026-11-02 결정).

```yaml
ogonggo:
  letscareer:                      # 관리자 API. 사용자 API와 같은 키를 쓴다
    base-url: ${OGONGGO_LETSCAREER_BASE_URL:}
    internal-api-key: ${OGONGGO_LETSCAREER_INTERNAL_API_KEY:}
```

- 관리자 API에 위 설정이 없어도 기동한다. 광고성 발송만 503으로 거부한다.
- 배포 순서: 렛츠커리어에 동의 조회 API를 먼저 배포한 뒤, [`2026-10-31-notification-member-topics.sql`](../schema/2026-10-31-notification-member-topics.sql)의 `notification_batches` 칸 추가를 적용하고 관리자 API를 배포한다.

### 공지 노출 푸시

- 결정일: 2026-11-13
- 공지(`Announcement`)에 푸시 대상(`pushTarget`: `NONE`·`ALL`·`GENERAL_MEMBERS`·`COMPANY_MEMBERS`)을 둔다. 관리자가 공지를 등록·수정할 때 고른다. 기본값은 `NONE`이다.
- 공지가 노출 상태가 되는 순간 한 번 보낸다. 노출로 등록할 때, 숨김에서 노출로 바꿀 때, 노출 중인 공지에 대상을 정할 때다. `NONE`이면 노출해도 보내지 않는다.
- 보낸 뒤에는 발송 묶음 식별자(`push_batch_id`)와 일시(`pushed_at`)를 남겨, 숨겼다 다시 노출하거나 내용을 고쳐도 다시 보내지 않는다. 보낸 공지의 대상을 바꾸면 409 `ANNOUNCEMENT_PUSH_ALREADY_SENT`다.
- 발송은 [어드민 FCM 발송](#어드민-fcm-발송)과 같은 `NotificationBatchCreator`(관리자 API `notificationbatch/implement`)를 부른다. 토픽 게이트, 알림함, 24시간 발송 기한, 결과 조회가 관리자 발송과 같다. 공지 저장과 발송 적재는 한 트랜잭션이라, 적재가 실패하면 공지 저장도 되돌린다.
- 제목은 공지 제목을 유니코드 100자까지, 본문은 요약(없으면 기본 문구), `data.url`은 `{ogonggo.announcement.push.web-base-url}/notices/{id}`다. 설정의 기본값은 `https://www.ogonggo.co.kr`이고 개발 환경은 이 키로 바꾼다.
- 스키마: [`2026-11-13-lc-3614-announcement-push.sql`](../schema/2026-11-13-lc-3614-announcement-push.sql).

## 구현 규칙

### 적재와 중복 방지

- API 모듈은 `NotificationAppender`를 사용하고 Repository/JPA Entity를 직접 조작하지 않는다.
- `append`·`appendAll`은 호출자의 트랜잭션에 참여한다. 한 번의 적재를 원자적으로 저장할 때 사용한다.
- `appendInNewTransaction`은 호출자와 분리된 저장이 필요한 경우에만 사용한다. 가입 알림은 커밋 후 전용 실행기에서 호출하므로 프로세스 종료 시 적재가 유실될 수 있다.
- `deduplication_key`의 DB unique 제약을 최종 중복 방지 수단으로 유지한다. 선행 조회 뒤 동시 insert가 경합하면 해당 배치 트랜잭션이 롤백될 수 있으며, 현재 별도 무시·복구 처리는 하지 않는다. `INSERT IGNORE`는 중복 키 외 오류까지 경고로 낮출 수 있으므로 기본 대안으로 쓰지 않는다.
- 주소와 payload 원문은 로그에 남기지 않는다.

### 예약형 알림

- 대상 자격, 예정 시각, 늦은 실행, 취소·변경 정책은 해당 업무 기능이 소유한다.
- 재시작 시 `notifications` 행이 진행 기록으로 충분하면 별도 일정/커서 테이블을 만들지 않는다. 공고 리마인드의 D-1은 `jobs.recruitment_end_at - 24시간`으로 조회 시 계산하고, 안정적인 알림 키에 이 시각을 포함한다. D-1이 지났더라도 실제 마감 전이면 기존 적격 스크랩을 처리하며, D-1 이후 새로 활성화한 스크랩은 `active_since`로 제외한다.
- scheduler는 소유 API의 `ScheduledJobDefinition`과 `@SchedulerLock`을 사용한다. 실행 주기와 활성화는 `scheduled_jobs`에서 관리한다.
- 페이지 커서는 한 scheduler 실행 안에서만 유지한다. 재실행은 처음부터 조회하되, 이미 적재된 알림은 중복 키와 `notifications` 조회로 건너뛴다. provider 호출은 적재 트랜잭션 밖에서 한다.

### 템플릿과 채널

- 같은 채널의 새 템플릿은 새 알림 적재 로직만 추가하고 기존 sender를 재사용한다. 승인된 `templateCode`와 payload 키를 일치시킨다.
- NHN 템플릿 본문은 provider에 둔다. 애플리케이션은 template code와 변수만 전달한다.
- 새 채널은 `NotificationChannel`과 해당 채널의 `NotificationSender`·provider adapter·설정·오류 변환을 추가한다. dispatcher 수정은 필요하지 않도록 유지한다.
- sender 미등록 채널은 `CHANNEL_NOT_CONFIGURED`로 실패한다. enum 값만 추가해도 발송되지는 않는다.
- provider 결과는 원본 `result_code`, 공통 의미 `result_category`, 민감정보를 제거한 `result_detail`을 함께 저장한다. 의미가 확인된 명시적 거절은 `FAILED`, 접수 여부가 불명확한 응답은 `UNKNOWN`으로 기록하며 둘 다 자동 재발송하지 않는다. provider 응답 원문은 저장하지 않고, 채널 sender가 정규화한 안전한 상세만 최대 500자로 보존한다.
- NHN의 현재 코드표는 API 요청 응답 코드만 분류한다. `SENT`는 NHN 접수이며, NHN→카카오 실제 전달 결과 코드는 조회하지 않는다.
- NHN `-1031`은 전체 수신자의 확정 실패이므로 `FAILED / PROVIDER_REJECTED`로 기록한다. 헤더의 `result_code=-1031`을 보존하고, 단일 수신자의 실패 코드가 있으면 코드와 내부 코드표의 안전한 설명만 `result_detail`에 덧붙인다. 상세가 없거나 미등록 코드여도 전체 실패 판정은 유지하며 provider 원문 메시지는 저장하지 않는다.
- FCM은 `messagingErrorCode`를 우선하고, 없으면 SDK 공통 `errorCode`를 보존한다. `FirebaseMessagingException` 전체를 확정 실패로 취급하지 않는다. 코드가 없거나 의미를 확인할 수 없으면 `UNKNOWN / UNKNOWN_PROVIDER_ERROR`로 남긴다. 메시지 생성 단계에서 거부된 형식은 provider 호출 전 `FAILED / INVALID_REQUEST / INVALID_FCM_MESSAGE`로 기록한다.
- 채널의 멱등성·재시도 정책은 해당 provider 특성으로 검토한다. 현재 공통 자동 재시도는 없다.

| 코드/응답 | 저장 분류 | 해석 |
| --- | --- | --- |
| NHN `-1005` | `UNKNOWN` / `DUPLICATE_REQUEST` | 같은 멱등성 키 응답만으로는 최초 요청의 접수 여부를 확인할 수 없음 |
| NHN `-1000`, `-1001` | `FAILED` / `AUTHENTICATION_CONFIGURATION` | 앱키·비밀 키 설정 오류로 명시적 거절 |
| NHN `-1031` | `FAILED` / `PROVIDER_REJECTED` | 요청한 전체 수신자 발송 실패. 수신자별 상세 코드는 안전한 설명과 함께 보존 |
| NHN `-3003` ~ `-3005` | `FAILED` / `TEMPLATE_CONFIGURATION` | 템플릿 없음·파라미터·승인 상태 오류로 명시적 거절 |
| HTTP `429` / 일반 `4xx` | `FAILED` / `RATE_LIMITED`·`HTTP_ERROR` | provider의 명시적 요청 거절 |
| HTTP `5xx`, 통신·client 예외, 해석 불가 응답 | `UNKNOWN` / 해당 `result_category` | provider 접수 여부를 확인할 수 없음 |
| 미등록 NHN 코드 | `UNKNOWN` / `UNKNOWN_PROVIDER_ERROR` | 원본 코드는 보존하지만 의미를 확인할 수 없어 재발송하지 않음 |
| FCM `UNREGISTERED` | `FAILED` / `CLIENT_ERROR` | 현재 회원·토큰의 연결만 조건부 해제 |
| FCM `INVALID_ARGUMENT`, 공통 `FAILED_PRECONDITION`·`OUT_OF_RANGE` | `FAILED` / `INVALID_REQUEST` | 요청 형식·조건 오류로 명시적 거절 |
| FCM `SENDER_ID_MISMATCH`·`THIRD_PARTY_AUTH_ERROR`, 공통 `UNAUTHENTICATED`·`PERMISSION_DENIED` | `FAILED` / `AUTHENTICATION_CONFIGURATION` | 인증·권한·프로젝트 설정 오류 |
| FCM `QUOTA_EXCEEDED`, 공통 `RESOURCE_EXHAUSTED` | `FAILED` / `RATE_LIMITED` | 발송 한도 초과로 명시적 거절 |
| FCM 공통 `NOT_FOUND`·`CONFLICT`·`ALREADY_EXISTS` | `FAILED` / `HTTP_ERROR` | 리소스 없음·충돌로 명시적 거절 |
| FCM `INTERNAL`·`UNAVAILABLE` | `UNKNOWN` / `PROVIDER_UNAVAILABLE` | 서버·서비스 오류로 접수 여부 미확정 |
| FCM 공통 `DEADLINE_EXCEEDED`·`CANCELLED` | `UNKNOWN` / `TRANSPORT_ERROR` | 시간 초과·중단으로 접수 여부 미확정 |
| FCM 공통 `UNKNOWN`·`ABORTED`·`DATA_LOSS`, 코드 없음 | `UNKNOWN` / `UNKNOWN_PROVIDER_ERROR` | 접수 여부를 판단할 근거가 없음 |

2026-10-24 오류 분류 보완: [NHN 오류 코드](https://docs.nhncloud.com/ko/Notification/KakaoTalk%20Bizmessage/ko/error-code/), [FCM 오류 코드](https://firebase.google.com/docs/cloud-messaging/error-codes), [사용 중인 Firebase Admin SDK 9.11.0의 통신 오류 변환](https://github.com/firebase/firebase-admin-java/blob/v9.11.0/src/main/java/com/google/firebase/internal/AbstractHttpErrorHandler.java)을 기준으로 위 분류를 적용한다. 기존에 저장된 terminal 행은 이 변경으로 다시 분류하거나 재발송하지 않는다. 팀 리뷰 필요.

## 발송 실행기

2026-10-22부터 사용자 API는 Java 21에서 실행한다. 기본값은 알림 한 건마다 가상 스레드를
생성하는 방식이며, 다른 요청·적재·지표 실행기는 기존 플랫폼 스레드를 유지한다.

```yaml
ogonggo:
  notification:
    delivery:
      virtual-threads: true
      max-concurrency: 4
      db-workers: 4
      db-queue-capacity: 4
```

`max-concurrency`는 양수이며 진행 중인 알림 수를 제한한다. 발송용 가상 스레드가 동기
sender를 호출하고 결과 commit이 끝날 때까지 슬롯을 유지한다. 먼저 끝난 알림의 슬롯은
다른 알림의 완료를 기다리지 않고 보충하며, 같은 실행에서 이미 시도한 ID는 다시 제출하지 않는다.

`db-workers`는 행별 결과 commit을 실행하는 플랫폼 스레드 수이며 `db-queue-capacity`는 그
실행기의 유한한 메모리 큐 크기다. 기본값은 각각 4와 `max-concurrency`다. 결과 저장이
거절되면 해당 건은 미해결로 남기고 신규 발송을 멈춰 이미 시작한 작업을 drain한다.
가상 스레드 작업이 DB 완료를 기다리므로 진행 중 알림 상한에는 HTTP와 DB 대기가 모두 포함된다.
`virtual-threads=false`는 같은 상한의 플랫폼 발송 스레드로 비교·복귀할 때 사용한다.

발송 작업은 빈 자리마다 개별 알림(관리자 발송 묶음이 아닌 것)을 먼저 예정 시각 순으로 꺼내고, 남은 자리만 관리자 발송 알림으로 채운다. 두 조회 모두 정렬이 인덱스 순서와 같아 limit 건에서 멈춘다. 이전에는 "관리자 발송이면 뒤로" 하는 계산식이 정렬 맨 앞에 있어 꺼낼 때마다 대기 행 전체를 읽고 정렬했다(2026-10-31 변경, 인덱스 `idx_notification_due_direct`). 관리자 발송 조회는 발송 기한이 지나 상태가 바뀌지 않은 대기 행이 많으면 그만큼 더 읽는다.

발송 작업이 알림을 꺼낼 때 예정 시각부터 꺼낸 시각까지의 대기 시간을 `ogonggo.notification.dispatch.wait`(꼬리표 `channel`, `admin_batch`)로 기록한다. 개별 알림의 대기 시간은 [Slack 운영 경고](#slack-운영-경고)의 발송 지연 판단에도 쓴다.

`max-concurrency`는 코드 기본값 4를 유지한다. 운영 설정값은 실제 provider 할당량·호출 지연과
DB 결과 저장 여력을 확인해 정한다.
설정은 `OGONGGO_NOTIFICATION_DELIVERY_MAX_CONCURRENCY`,
`OGONGGO_NOTIFICATION_DELIVERY_DB_WORKERS`, `OGONGGO_NOTIFICATION_DELIVERY_DB_QUEUE_CAPACITY`
환경변수로 덮어쓸 수 있다. 동기 AlimTalk client의 URLConnection 유휴 keep-alive 한도는
JVM 전역 `http.maxConnections`이고 컨테이너에서는 `OGONGGO_HTTP_MAX_CONNECTIONS`로 설정한다.
이 기본 128은 활성 요청 수가 아니라 목적지별 유휴 연결 보관 한도다.

`executor.active`는 발송과 결과 commit이 끝나지 않은 in-flight 수다. 발송 실행기의
`executor.queued`는 0이고, `name=notificationResultDbTaskExecutor`의 동일 지표는 결과 DB 풀의
실제 대기 작업 수를 표시한다. 발송 실행기는 종료 시 최대 20초, 결과 DB 실행기는 최대 15초
진행 작업을 기다린다.

DB 전용 풀은 `NotificationManager.complete`의 결과 저장을 분리한다. FCM sender 내부의 토큰
확인·회수 JDBC는 여전히 가상 스레드에서 실행되므로 FCM의 모든 JDBC 경계를 분리하는 변경은 아니다.

## 운영상 한계

- `/actuator/metrics`는 `127.0.0.1` 요청만 허용한다. 적재·발송 카운터는 인스턴스별 누적값이고, 대기량 gauge는 공용 DB를 조회한다.
- 카운터는 재시작 시 초기화된다. 아래 Slack 경고 외의 시간대별 대시보드·외부 생존 감시는 구성되어 있지 않다.
- 업무 기한을 지난 `PENDING`과 stale 복구가 보류한 `UNKNOWN`은 자동 발송·정리하지 않는다. 결과 확인과 후속 판단은 운영에서 수행한다.
- PROCESSING 컬럼·인덱스와 기존 null `PENDING`의 8분 기한 backfill은 [통합 SQL](../schema/2026-10-24-lc-3489-notifications.sql)의 마지막 단계에 포함된다. 사용자 API 배포 전에 [브랜치 최초 배포](#브랜치-최초-배포) 절차로 한 번 적용하며, DDL과 backfill은 자동 롤백되지 않으므로 사전 백업·적용 여부 확인이 필요하다.

### Slack 운영 경고

`notification/alert`는 정리 적체·실행 실패, 잠금 만료 위험, 발송 중단·발송 지연·관리자 발송 지연·기한 초과·결과 기록 실패,
적재 실패, 감시 이상을 위한 10종 템플릿과 전송기를 제공한다. 자동 감지는 아래 경로에 연결한다.

- 결과 기록 실패: dispatcher의 `recordUnresolved` 지표 기록 시 `DELIVERY_UNRESOLVED` 경고를 제출한다.
- 가입 적재 실패: 알림톡·환영 메일의 실행기 제출 거절·등록 실패·적재 실패 시 `ENQUEUE_FAILURE`를 제출한다. 필수 정보 누락에 따른 정상 생략은 경고하지 않는다.
- 발송 진행 중단: `NotificationDeliveryMonitor`가 기본 30초마다 공용 DB를 확인한다. due 대기가 2분 이상 유지되고 최근 2분의 `SENT`·`FAILED`·`UNKNOWN` 수정 기록이 없거나 provider별 stale timeout을 넘긴 `PROCESSING`이 남으면 `DELIVERY_STALLED`를 제출한다. 다른 인스턴스의 확정 처리도 진행으로 인정하며 의도적으로 비활성화한 발송 작업은 제외한다.
- 개별 알림 발송 지연(2026-10-31 추가): 같은 감시기가 최근 1분 동안 꺼낸 개별 알림(관리자 발송 제외)의 대기 시간 p95가 3초 이상인 상태가 2분 이어지면 `DELIVERY_LAGGING`을 제출한다. 정상일 때 대기는 발송 작업 주기인 1초 이내다. 관리자 발송은 한꺼번에 쌓여 차례로 나가 원래 오래 기다리므로 표본에서 뺀다. 대기 시간은 발송 작업을 돌린 인스턴스의 메모리에만 있어, 잠금을 잡은 인스턴스가 바뀌거나 재기동하면 처음부터 다시 센다.
- 관리자 발송 지연(2026-10-31 추가): 관리자 발송 알림이 예정 시각부터 10분 넘게 대기 중이면 `ADMIN_BATCH_SLOW`를 제출한다. 공용 DB로 판단하고 발송 기한이 지난 행은 세지 않는다. 반복되면 기기마다 보내는 방식이 한계에 가까워졌다는 뜻이므로 토픽 전환이나 묶음 발송을 검토한다.
- 감시 조회 실패: 예외 원문 없이 `MONITORING_FAILURE`를 제출한다. 다음 감시 주기는 계속 실행한다.

정리 적체·실행 누락, 실행 중 잠금 만료 위험, 새 기한 초과는 템플릿만 제공하며 자동 감지는 아직 연결하지 않았다.
감지기는 `NotificationAlertNotifier.notify`를 통해 전송한다. 알림 테이블·dispatcher를 거치지 않고
작업자 1개·대기열 최대 10개(경고 유형 수)의 전용 실행기를 사용한다.

```mermaid
flowchart LR
    Event[실패·진행 중단 감지] --> Gate[유형·상태별 억제 시각 확인]
    Gate -->|최초 한 건| Queue[메모리 큐 최대 10개]
    Gate -->|15분 내 중복| Drop[버림]
    Queue --> Worker[전용 작업자 1개]
    Worker --> Slack[Slack]
    Queue -->|포화| Drop
```

`OGONGGO_NOTIFICATION_ALERTS_ENABLED=true`와 비밀값 `OGONGGO_NOTIFICATION_ALERT_WEBHOOK`을
함께 주입해야 전송한다. 기본값은 비활성화이며 환경·인스턴스 표시는 `OGONGGO_ENVIRONMENT`와
`HOSTNAME`을 사용한다. 주소·토큰·알림 본문·원본 예외는 경고에 넣지 않는다.

중복 억제는 큐 제출 **전**에 수행한다. 키는 유형·상태뿐이며 범위·채널·개별 알림 ID는 키에 넣지 않는다.
10유형 × 3상태의 고정 배열에 다음 허용 시각 30개만 보관하므로 1만 건이 몰려도 상태 크기는 증가하지 않는다.
같은 유형·상태는 기본 15분 동안 최초 한 건만 제출하고 나머지는 버린다. 첫 경고의 범위·관측값만 남는다.
제출 거절·전송 실패에도 억제 시각을 유지한다. 경고 유실을 허용하며 별도 저장·재시도·누적 목록은 두지 않는다.
`FIRING`·`RESOLVED`·`TEST`는 각자 억제하고 복구가 발생 억제를 해제하지 않아 상태 반복으로 인한 폭주를 막는다.
자동 복구 알림은 추가하지 않았다. 필요할 때 호출자가 `RESOLVED`를 명시한다.

요청 간격은 인스턴스별 최소 1초이며 HTTP 429의 `Retry-After` 동안 전송을 중단한다.
`ogonggo.notification.alerts.cooldown`·`min-send-interval`로 전송 간격을,
`check-interval`·`stalled-after`로 감시 간격·중단 기준을,
`lag-threshold`(3초)·`lag-window`(1분)·`lag-sustained-for`(2분)·`admin-batch-slow-after`(10분)로 지연 기준을 조정한다.
감시기는 경고 활성화 시에만 전용 플랫폼 스레드 1개를 시작하고 종료 시 중단한다. 업무 스케줄러가
막힌 경우에도 관측할 수 있도록 업무 cron과 분리하며 감시 상태는 대기 최초 관측 시각 한 개만 둔다.
최근 확정 처리 확인은 기존 정리 인덱스(`status, updated_at, id`)를 활용하는 존재 조회다.

억제는 인스턴스 메모리에만 있으므로 인스턴스 수만큼 경고가 올 수 있고 재기동 시 초기화된다.
15분 이후에도 장애가 지속되면 새 한 건을 허용한다. 클러스터 전체 단일 전송을 보장하지 않는다.
억제·거절·전송 결과는 `ogonggo.notification.alerts` 카운터로 기록한다.
프로세스 종료·전체 감시기 정지·Slack 경로 단절 감지는 외부 감시가 필요하다.

### Slack 웹훅 설정

사용자 API의 Slack 웹훅은 모두 `ogonggo.slack` 아래에 알림 이름별로 한 줄씩 둔다(`SlackProperties`).
도메인 설정(`ogonggo.<도메인>.slack` 등)에 따로 두지 않는다. 연결·응답 타임아웃과 HTTP 클라이언트(`slackRestClient`)는 함께 쓴다.

```yaml
ogonggo:
  slack:
    company-posting: https://hooks.slack.com/services/...       # 기업회원 공고·부트캠프 등록
    advertisement-inquiry: https://hooks.slack.com/services/... # 광고 문의 접수, 광고 계약 신청 접수(SLACK 채널 sender)
    notification-alerts: https://hooks.slack.com/services/...   # 알림 운영 경고(OGONGGO_NOTIFICATION_ALERT_WEBHOOK)
    admin-base-url: https://admin.ogonggo.co.kr                 # 어드민 바로가기 링크 앞부분(기본값)
    connect-timeout: 2s
    read-timeout: 5s
```

새 Slack 알림은 `SlackProperties`에 필드를 하나 붙이고 `toString`에는 설정 여부만 남긴다. 웹훅 주소가 비어 있을 때 건너뛸지 실패로 볼지는 알림마다 정한다.

알림 끝에는 처리할 어드민 화면으로 가는 링크를 붙인다(`SlackText.link`, 주소는 `SlackProperties.adminUrl(경로)`).
경로는 어드민 프론트(ogonggo-FE `apps/admin`)의 라우트와 맞춘다. 알림 받은 건은 목록에서 다른 대기 건과 함께 처리하므로 목록으로 보낸다.
공고·부트캠프 등록은 검수 목록(`/ads/review`), 광고 문의는 문의 목록(`/business/ad-inquiries`)이다.

## 관리자 푸시 이미지와 기간 통계

- 운영 DB에는 관리자 API 배포 전에 [`2026-11-03-notification-image-admin-metrics.sql`](../schema/2026-11-03-notification-image-admin-metrics.sql)을 적용한다. 이미지가 있는 발송을 처리할 사용자 API의 FCM sender를 먼저 배포한다. SQL 적용·실기기 표시 확인은 자동 테스트로 대체하지 않는다.
- 관리자 콘솔은 사용자 API의 기존 `POST /api/v1/images?usage=NOTIFICATION`에 JPEG 또는 PNG 파일(최대 10 MiB)을 multipart `file`로 올린다. 로그인 때 받은 오공고 액세스 토큰을 그대로 사용한다. 응답의 `id`를 관리자 발송 요청 `imageId`에 넣는다. 업로드 자체는 공용 API이며, 발송 연결 시 관리자 권한·같은 계정 소유·미사용 이미지 조건을 검사한다. 이미지 URL은 S3/CDN에서 공개 HTTPS로 접근 가능해야 한다. S3 공개 접근성은 운영 환경에서 확인한다.
- `POST /api/v1/admin/notification-batches`의 `imageId`는 선택이다. 같은 관리자 계정이 알림 용도로 올리고 완료했으며 다른 곳에 붙어 있지 않은 이미지만 연결한다. 다른 용도·형식·소유자·상태 또는 HTTPS가 아닌 URL은 저장 전에 400으로 거부한다. 연결된 자산은 `ATTACHED`가 되어 다른 배치에 다시 연결할 수 없다. 배치에는 `image_id`·`image_url`을, FCM payload에는 `imageUrl`을 보관하며 DIRECT와 TOPIC sender 모두 Firebase 알림 이미지 필드로 전달한다. 이미지가 없으면 기존 payload 형식을 유지한다.
- `GET /api/v1/admin/notification-batches/{batchId}`는 이미지 ID·URL을 함께 돌려준다. `GET /api/v1/admin/notification-batches/statistics`는 `from` 이상 `to` 미만의 배치를 대상 유형과 DIRECT/TOPIC별로 집계한다. 둘 다 생략하면 현재 시각을 포함한 최근 30일이며, 지정하면 둘 다 필요하다. 시작은 최근 30일 이내, 최대 범위는 30일, 종료는 현재 시각 다음 날까지 허용한다. 생성 후 정확히 30일이 된 배치는 단건 결과와 같이 제외한다.
- `sentCount`는 Firebase가 접수한 발송 작업 수다. DIRECT는 기기별, TOPIC은 토픽 요청별이므로 두 단위를 합친 단일 성공률을 제공하지 않는다. `readUserCount`는 배치마다 중복 없이 읽은 회원 수의 합이다. DIRECT는 회원 알림함, TOPIC은 조회 시점 활성 상태와 대상 역할에 맞는 공통 알림 읽음에서 센다. 같은 회원이 여러 배치를 읽으면 배치마다 한 번씩 센다. `readEligibleUserCount`는 DIRECT 알림함 행 수와 TOPIC 발송 당시 대상 회원 수의 합이다. `readRate`는 두 수의 비율이며 분모가 0이면 null이다. 푸시 탭이나 단말 도착은 측정하지 않는다.

## 패키지 컨벤션

- 도메인 대상 조회·projection: 대상 도메인의 core 패키지 (채용공고 리마인드는 `ogonggo-core/job`)
- 알림 대상 정책·예정 시각·payload 구성: 소유 API의 `notification/intake`
- 공통 모델·적재 계약·발송 결과·저장소: `ogonggo-core/notification` (intake, delivery, persistence)
- polling·dispatcher·sender 계약·정리 scheduler: 소유 API의 `notification/delivery`
- 채널별 provider client·요청/응답 DTO·인증 설정·sender 구현: 소유 API의 `notification/channel/<channel>`
- FCM sender·Firebase 초기화·연동 설정: `notification/channel/fcm`. 토큰 관리·테스트 발송 API와 유스케이스는 `notification/fcm`에 둔다.
- Actuator 지표: 소유 API의 `notification/metrics`
- 운영 경고 전송·템플릿: 소유 API의 `notification/alert`
- scheduler 정의는 소유 API의 `config`, 실행 주기와 활성 상태는 `scheduled_jobs`

## 새 알림 체크리스트

- [ ] 유실 허용 여부와 적재 방식(커밋 후 / 업무 트랜잭션 / 예약형)을 정했는가?
- [ ] 수신 대상·예정 시각·취소/변경 규칙을 업무 기능에 두었는가?
- [ ] 안정적인 `deduplication_key`, 채널, template code, payload, 수신 주소를 준비했는가?
- [ ] 새 provider의 stale timeout과 stale 복구 action을 정상 처리 지연·조회 API·멱등성 보장에 근거해 정했는가?
- [ ] 대상 선정·payload·중복 실행·트랜잭션 경계 테스트를 작성했는가?
- [ ] provider 성공/실패와 미등록 채널 처리를 테스트했는가?
- [ ] scheduler나 스키마가 필요하면 작업 행·enabled 상태·SQL 배포 순서를 확인했는가?

테스트는 한국어 `@DisplayName`, 백틱 함수명, `// given / when / then`을 사용한다. 세부 규칙은 [테스트 작성 가이드](testing.md)를 따른다.

## 현재 구현상 유의점

- 실제 발송 sender는 `KAKAO`, `EMAIL`, `SLACK`과 설정이 활성화된 `FCM`이다. FCM 토큰은 설치별 `user_fcm_tokens`에서 조회하고, 알림 행의 `recipient_address`에 대상 토큰을 넣어 발송한다.
- 일반 회원 가입(오공고 계정 최초 생성) 이벤트는 가입 알림톡과 가입 환영 메일을 listener별로 따로 적재한다. 한 채널의 생략·적재 실패는 다른 채널에 영향을 주지 않는다. 기업 회원 가입은 이 이벤트를 발행하지 않는다.
- 스크랩 리마인드 scheduler는 템플릿 승인 전까지 코드 등록이 보류되어 있어 현재 실행되지 않는다.
- 템플릿 코드는 알림 행의 `template_code`를 사용한다. `nhn.templateCode`는 호환용 설정이다.
- NHN 멱등성은 provider의 단기 중복 억제일 뿐 애플리케이션 재시도 정책이 아니다. provider 접수 이후 사용자 도착 여부도 현재 추적하지 않는다.
- 일반 알림은 업무 기한 없이 due `PENDING`으로 대기한다. 어드민 발송은 명시한 24시간 `dispatch_expires_at`을 유지한다. provider 요청을 시작할 때 `PROCESSING`으로 선점하고, 초기 설정은 네 provider 모두 8분 stale timeout을 적용한다. stale 상태는 provider 요청이 실패했다는 증거가 아니다.
- dispatcher 전체 ShedLock은 최대 90초다. DB의 상태 전이는 별도 attempt ID로 fencing하므로 만료된 lock 중복 claim과 새 시도 상태의 덮어쓰기를 막는다. 재시도 없는 stale `UNKNOWN`은 같은 요청의 늦은 결과로 정정할 수 있다. 이미 진행 중인 외부 요청을 취소하거나 NHN 외 provider의 end-to-end exactly-once를 보장하지는 않는다.

## 기준 코드

- 적재 계약: [NotificationAppender](../../ogonggo-core/src/main/kotlin/com/ogonggo/core/notification/intake/implement/NotificationAppender.kt), [NotificationAppendDto](../../ogonggo-core/src/main/kotlin/com/ogonggo/core/notification/intake/implement/dto/NotificationAppendDto.kt)
- provider stale 복구: [NotificationManager](../../ogonggo-core/src/main/kotlin/com/ogonggo/core/notification/delivery/implement/NotificationManager.kt), [NotificationProcessingProperties](../../ogonggo-core/src/main/kotlin/com/ogonggo/core/notification/delivery/implement/NotificationProcessingProperties.kt), [NotificationProcessingPolicy](../../ogonggo-core/src/main/kotlin/com/ogonggo/core/notification/delivery/implement/NotificationProcessingPolicy.kt)
- 가입 이벤트: [UserSignUpAlimTalkEventListener](../../ogonggo-api-user/src/main/kotlin/com/ogonggo/userapi/notification/intake/implement/signup/UserSignUpAlimTalkEventListener.kt), [UserSignUpEmailEventListener](../../ogonggo-api-user/src/main/kotlin/com/ogonggo/userapi/notification/intake/implement/signup/UserSignUpEmailEventListener.kt)
- 예약형 적재: [JobBookmarkReminderEnqueueService](../../ogonggo-api-user/src/main/kotlin/com/ogonggo/userapi/notification/intake/business/JobBookmarkReminderEnqueueService.kt), [JobBookmarkReminderScheduler](../../ogonggo-api-user/src/main/kotlin/com/ogonggo/userapi/notification/intake/implement/reminder/JobBookmarkReminderScheduler.kt)
- 발송 확장: [NotificationDispatcher](../../ogonggo-api-user/src/main/kotlin/com/ogonggo/userapi/notification/delivery/implement/NotificationDispatcher.kt), [NotificationSender](../../ogonggo-api-user/src/main/kotlin/com/ogonggo/userapi/notification/delivery/implement/NotificationSender.kt), [KakaoNotificationSender](../../ogonggo-api-user/src/main/kotlin/com/ogonggo/userapi/notification/channel/alimtalk/KakaoNotificationSender.kt), [EmailNotificationSender](../../ogonggo-api-user/src/main/kotlin/com/ogonggo/userapi/notification/channel/email/EmailNotificationSender.kt), [SlackNotificationSender](../../ogonggo-api-user/src/main/kotlin/com/ogonggo/userapi/notification/channel/slack/SlackNotificationSender.kt)
- FCM 토큰·sender: [FcmTokenController](../../ogonggo-api-user/src/main/kotlin/com/ogonggo/userapi/notification/fcm/presentation/FcmTokenController.kt), [FcmNotificationSender](../../ogonggo-api-user/src/main/kotlin/com/ogonggo/userapi/notification/channel/fcm/FcmNotificationSender.kt)
- 관리자 발송·공지 노출 푸시: [NotificationBatchCreator](../../ogonggo-api-admin/src/main/kotlin/com/ogonggo/adminapi/notificationbatch/implement/NotificationBatchCreator.kt), [AdminAnnouncementService](../../ogonggo-api-admin/src/main/kotlin/com/ogonggo/adminapi/announcement/business/AdminAnnouncementService.kt)
- 운영 주기: [스케줄 작업 가이드](scheduling.md), [시간 처리 가이드](time-handling.md)
