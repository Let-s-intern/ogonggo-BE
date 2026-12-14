# 오공고 스케줄 작업

- 상태: Accepted
- 결정일: 2026-09-27
- 적용 범위: `ogonggo-api-user`, `ogonggo-api-admin`의 주기 작업
- 예상 독자: 스케줄 작업을 추가하거나 운영하는 팀원
- 리뷰 상태: 팀 리뷰 필요

## 1. 먼저 알아야 할 결정

> 스케줄 작업의 실행 주기(cron)와 켜짐 여부는 DB의 `scheduled_jobs`가 정한다. 운영자는 배포 없이 SQL로 바꾼다.

```text
API config의 ScheduledJobDefinition 빈 (이름, 기본 cron, 설명, 실행 함수)
        ↓ 기동 시 행이 없을 때만 기본값으로 생성
scheduled_jobs (name, cron, enabled)
        ↓ core ScheduledJobRegistrar가 1분마다 읽어 다시 예약
스케줄러 빈의 @SchedulerLock 메서드 (ShedLock으로 한 태스크만 실행)
```

- `@Scheduled`를 쓰지 않는다. 주기를 코드나 `application.yml`에 두면 바꿀 때마다 배포해야 한다.
- 행은 기동할 때 **없을 때만** 만든다. 이미 있는 행은 배포해도 바뀌지 않으므로 코드의 기본 cron을 바꿔도 운영 값은 그대로다.
- cron은 Spring 6자리(초 분 시 일 월 요일)이며 Asia/Seoul 기준이다.
- cron을 바꾸면 1분 안에 새 주기로 다시 예약한다. 잘못된 cron이면 기존 예약을 유지하고 `error` 로그를 남긴다. 기동 시점에 잘못되어 있으면 코드의 기본 cron으로 예약한다.
- `enabled`는 예약 시각마다 읽는다. 끄면 그 회차부터 건너뛰고 켜면 다음 회차부터 돈다.
- 행을 지우면 켜진 것으로 보고 코드의 기본 cron을 쓴다. 멈추려면 지우지 말고 `enabled`를 끈다.
- 태스크가 여럿이면 모든 태스크가 예약하고, 단일 실행 작업은 메서드의 `@SchedulerLock`이 중복 실행을 막는다. 작업 이름은 잠금 이름과 같게 둔다.
- 작업은 전용 스레드 풀(4개)에서 돈다. 오래 걸리는 작업이 다른 작업의 예약을 막지 않게 하기 위해서다.

## 2. 작업 목록

| 이름 | API | 기본 cron | 내용 |
| --- | --- | --- | --- |
| `recruitmentPostAutoClose` | 사용자 | `0 0 * * * *` | 기간이 끝난 모집글 자동 마감 |
| `jobAutoClose` | 사용자 | `0 0 * * * *` | 모집 종료 일시가 지난 모집 중 채용공고 자동 마감. 직접 마감한 것이 아니므로 `closed_at`은 남기지 않는다 |
| `bootcampAutoClose` | 사용자 | `0 0 * * * *` | 모집 종료 일시가 지난 모집 중 부트캠프 자동 마감 |
| `imageAssetCleanup` | 사용자 | `0 30 * * * *` | 쓰이지 않은 업로드 이미지 정리 |
| `work24JobCollection` | 관리자 | `0 0 4 * * *` | 고용24 채용정보·일학습병행 훈련과정을 채용공고로 등록 |
| `work24BootcampCollection` | 관리자 | `0 0 5 * * *` | 고용24 국민내일배움카드(K-디지털 트레이닝) 훈련과정을 부트캠프로 등록. 채용공고 수집과 고용24 호출이 겹치지 않게 한 시간 뒤에 둔다 |
| `letsCareerJobProfileSync` | 사용자 | `*/30 * * * * *` | 오공고에서 고친 학력·희망 조건을 렛츠커리어로 전송([인증 문서](authentication.md#전달-양쪽-아웃박스)) |
| `letsCareerNicknameSync` | 사용자 | `*/30 * * * * *` | 오공고에서 고친 닉네임을 렛츠커리어로 전송([인증 문서](authentication.md#닉네임)) |
| `letsCareerContentSync` | 사용자 | `0 10 * * * *` | 공고 상세 추천에 쓰는 렛츠커리어 콘텐츠 사본을 렛츠커리어 목록으로 덮어씀([API 성공 응답](api-response.md#채용공고별-렛츠커리어-콘텐츠-추천)) |
| `jobBookmarkAlimTalkReminder` | 사용자 | 임시 미등록 (복구 시 `0 * * * * *`) | NHN `clip_remind` 템플릿 승인 대기 중. 코드에 `ScheduledJobDefinition`을 등록하지 않아 실행되지 않음. 승인 후 등록 복구 및 DB 행 활성화 필요 |
| `notificationDelivery` | 사용자 | `* * * * * *` | 모든 채널의 due notification 발송. ShedLock으로 한 인스턴스만 실행하고 기본 4건 병렬 처리. 결과 commit이 끝난 슬롯부터 보충 |
| `fcmTopicSync` | 사용자 | `*/30 * * * * *` | 전체 토픽 최초 구독, 토큰·회원 상태 동기화, 구독 실패 재처리. topic 설정 및 Firebase 활성화 시 실행 |
| `notificationCleanup` | 사용자 | `0 30 3 * * *` | 최종 상태로 바뀐 지 30일 지난 알림을 500건씩 정리. ShedLock 적용 |
| `contentDailyStatAggregation` | 사용자 | `0 20 3 * * *` | 마지막 집계일 다음 날부터 어제(KST)까지(집계가 처음이면 어제 하루, 최대 31일)의 콘텐츠 이벤트를 하루씩 광고 성과 리포트용 일별 집계(`content_daily_stats`)로 다시 쓴 뒤, 365일 지난 `content_events`를 1000건씩 지움. 며칠 멈췄다 켜져도 빠진 날을 채운다. 어제는 이미 모았어도 다시 쓴다. 같은 날을 다시 돌려도 결과가 같다. 하루를 다시 모으려면 `ContentDailyStatService.aggregate(날짜)`를 부른다. 원본 보관 기간(365일)이 지난 날은 원본이 이미 지워져 빈 결과로 덮어쓰게 되므로 지우지 않고 `IllegalArgumentException`으로 거부한다 |

2026-10-21 이전에는 `work24DailyCollection` 하나가 채용공고와 부트캠프를 함께 받아, 한쪽만 끌 수 없었다. 지금은 두 작업으로 나눠 따로 켜고 끈다.

2026-09-27 이전에는 앞의 두 작업이 기동 직후부터 1시간 간격(`fixedDelay`)으로 돌았고 주기를 `application.yml`로 바꿨다. 지금은 매시 정해진 분에 돌며 해당 설정 키는 쓰지 않는다.

## 3. 작업을 추가하는 방법

1. 스케줄러는 HTTP의 Controller처럼 진입점이므로 도메인의 `presentation`에 두고, 작업 메서드에 `@SchedulerLock(name = 작업 이름)`을 붙인다. 스케줄러는 실행 시간·결과 기록(`SchedulerExecutionObserver`)과 로그만 맡고, 할 일은 Business Service에 맡긴다.
   - 트랜잭션은 [레이어 규칙](layers-and-modules.md#7-트랜잭션과-영속성-컨텍스트-규칙)대로 Service가 연다. core Implement는 트랜잭션을 열지 않는다.
   - 외부 호출(렛츠커리어, S3, 고용24)을 기다리는 작업은 Service 전체를 트랜잭션으로 묶지 않고, 기록이 필요한 순간에만 짧게 연다.
2. 같은 API의 `*ScheduledJobConfiguration`에 `ScheduledJobDefinition` 빈을 추가한다. `action`에는 그 빈의 메서드 참조를 넘겨야 프록시를 거쳐 잠금이 걸린다.
3. 이 문서의 작업 목록을 갱신한다.

### 알림 적재·발송 스케줄

- **임시 비활성:** NHN `clip_remind` 템플릿이 승인될 때까지 `jobBookmarkAlimTalkReminder`의 `ScheduledJobDefinition` 등록을 보류한다. 이 상태에서는 리마인드 notification을 새로 적재하지 않는다. 승인 후 코드 등록을 복구하고 `scheduled_jobs.enabled`를 확인해 활성화한다.
- 리마인드 대상 적재는 매분 스크랩 대상 500건씩 조회하고, 대상이 없거나 45초 실행 예산에 도달할 때까지 페이지를 처리한다. 별도 일정 테이블이나 영속 커서는 없다. 커서는 한 번의 실행 안에서만 이동하며, 다음 실행은 처음부터 조회해 이미 적재된 알림을 건너뛴다.
- 페이지별 알림 적재는 별도 트랜잭션으로 커밋하며 커서와 함께 저장하지 않는다. 45초 예산은 다음 페이지 진입 여부만 제한하고, 진행 중인 페이지를 중단시키는 hard timeout은 아니다. 리마인드 작업의 ShedLock 최대 보유시간은 10분이다.
- delivery dispatcher는 매초 due `PENDING`을 `PROCESSING`으로 조건부 선점하고 attempt ID·처리 시작 시각을 커밋한 뒤 provider를 호출한다. `dispatch_expires_at`은 명시된 업무 기한에만 사용하며 null 일반 알림에는 만료를 적용하지 않는다. 지난 버전의 null `PENDING`은 [통합 마이그레이션](../schema/2026-10-24-lc-3489-notifications.sql)에서 기존 8분 기준의 기한을 고정해 배포 뒤 오래된 대기열을 재발송하지 않는다. 업무 전체에는 최대 90초 ShedLock도 적용한다.
- provider 발송은 Java 21의 작업별 가상 스레드로 동기 sender를 실행한다. `ogonggo.notification.delivery.max-concurrency`(기본 4)가 진행 중 알림 수를 제한하며 각 결과 commit까지 같은 슬롯을 유지한다. 먼저 완료된 슬롯부터 새 due 알림을 보충한다. 결과 commit은 `db-workers`(기본 4)의 전용 플랫폼 풀에서 실행하고, `db-queue-capacity`(기본 max-concurrency)의 bounded queue가 포화되면 새 발송을 멈추고 진행 중 요청을 drain한다. `virtual-threads=false`이면 같은 상한의 플랫폼 발송 스레드를 사용한다. 45초 실행 예산은 신규 수락만 멈추는 기준이며 이미 시작한 HTTP·DB 작업을 강제 취소하지 않는다. 상세 설정과 비교 범위는 [알림 추가 가이드](notification-extension-guide.md#발송-실행기)를 따른다.
- stale 기준은 provider 처리 시작 시각이다. 초기에는 세 provider 모두 8분을 사용한다. NHN 알림톡은 최초 시각 기준 10분 멱등성 창 안에서 같은 키로 한 번 재시도하고, 이메일 SMTP·FCM은 현재 결과 조회 연동이 없어 `UNKNOWN`으로 끝내며 자동 재발송하지 않는다. provider별 설정은 `ogonggo.notification.processing` 아래에서 조정한다.
- provider 접수 후 DB 결과 기록에 실패하면 행은 `PROCESSING`으로 남는다. stale 복구는 NHN의 제한된 재시도 외에는 `UNKNOWN`으로 마감한다. 재시도와 완료 UPDATE는 attempt ID까지 일치해야 하므로 이전 요청의 늦은 응답이 새 시도 상태를 덮지 못한다. 재시도하지 않은 stale `UNKNOWN`은 같은 요청의 늦은 결과로 정정할 수 있다. stale timeout 자체는 provider 실패 증거가 아니며, 실행 중인 HTTP 호출을 취소하지 않는다.
- dispatcher 실행이 60초 이상 걸리면 종료 시 경고 로그를 남긴다. ShedLock 만료(90초) 전 지연 신호이므로 반복 발생 시 원인과 lock 시간 상향을 검토한다. 이 로그는 실행 중 실시간 watchdog 경보가 아니며, 작업이 반환된 뒤 기록된다.
- Slack 경고를 활성화하면 `NotificationDeliveryMonitor`가 업무 스케줄러와 별도의 플랫폼 스레드 1개에서 기본 30초마다 발송 대기·공용 DB의 최근 확정 처리 유무를 확인한다. due 대기가 2분 이상 지속되고 최근 2분 처리도 없거나 provider별 stale timeout을 넘긴 `PROCESSING`이 남으면 진행 중단을 경고한다. `scheduled_jobs.enabled=false`인 발송은 제외한다. 같은 감시기가 개별 알림 발송 지연(대기 p95 3초 이상이 2분 지속)과 관리자 발송 지연(10분 넘게 대기)도 경고한다([Slack 운영 경고](notification-extension-guide.md#slack-운영-경고)). 감시 주기는 업무 cron이 아닌 `ogonggo.notification.alerts.check-interval`로 설정하며, 업무 예약 풀 정체도 감시하기 위해 분리한다. 잠금 만료 임박을 실시간 감시하는 기능은 아니다.
- 공고 마감 변경으로 새 D-1 회차가 만들어지는 것은 이전 회차와 다른 논리 알림이다. 이미 시작된 이전 회차 발송과 새 회차 발송이 모두 이뤄지는 경우는 중복 발송으로 분류하지 않는다.
- 작업을 완전히 중지하려면 두 발송 작업 모두 `enabled=false`로 설정한다. 이미 실행 중인 dispatcher는 진행 중인 외부 요청·DB 기록이 끝나야 반환될 수 있다. 45초 예산은 강제 중단 시간이 아니다. 적재만 끄면 기존 대기열은 계속 발송된다.
- MAU 5만 기준의 실제 처리량은 DB·NHN 지연과 provider 한도에 따라 달라지며 부하 검증 전에는 보장하지 않는다.

## 4. 검토했지만 선택하지 않은 대안

- **`@Scheduled` + `application.yml`:** 운영 설정이 GitHub 시크릿으로 통째 배포되어 주기를 바꾸려면 배포가 필요하다.
- **Quartz JDBC JobStore:** 클러스터링과 이력까지 주지만 테이블 11개와 설정 비용이 결정 당시 작업 세 개에 비해 크다.
- **관리자 API로 수정:** 운영자가 SQL로 직접 바꾸기로 해 이번에는 두지 않았다. 필요해지면 `scheduled_jobs`를 읽고 쓰는 콘솔 API를 추가한다.
