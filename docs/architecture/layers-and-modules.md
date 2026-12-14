# 오공고 레이어와 모듈 아키텍처

- 상태: Accepted
- 결정일: 2026-08-26
- 최종 변경일: 2026-12-13
- 적용 범위: `ogonggo-server`
- 예상 독자: 오공고 서버를 개발·리뷰하는 모든 팀원
- 리뷰 상태: 팀 리뷰 필요

## 1. 먼저 알아야 할 결정

> 사용자와 관리자의 비즈니스 흐름은 각 API 모듈이 소유하고, 두 흐름이 함께 사용하는 도메인과 구현은 core가 제공한다.

```text
ogonggo-api-user  ──┐
                    ├──> ogonggo-core
ogonggo-api-admin ──┘

Controller → API Service → API/core Implement → core Repository
```

이 결정에서 가장 중요한 규칙은 다음 네 가지입니다.

1. `ogonggo-api-user`와 `ogonggo-api-admin`은 각자의 Service를 가집니다.
2. API Service는 Repository를 직접 사용하지 않습니다.
3. core는 공통 유스케이스를 대신 수행하는 Service 모듈이 아닙니다.
4. 행위자와 무관한 공통 구현은 core에, 사용자·관리자 정책에 따라 달라지는 구현은 해당 API에 둡니다.

## 2. 왜 이렇게 나누는가

사용자와 관리자는 같은 `Job`을 사용해도 목적과 흐름이 다릅니다. 사용자는 게시된 공고를 조회하거나 북마크하고, 관리자는 초안을 만들고 수정한 뒤 게시하거나 숨깁니다. 두 흐름을 core의 하나의 Service로 합치면 한쪽의 변경이 다른 쪽에 영향을 주고 역할도 불분명해집니다.

두 API는 독립된 Spring Boot 애플리케이션과 컨테이너로 운영합니다. 사용자·관리자 트래픽과 운영 요구가 다르므로 각각 독립적으로 배포하고 scale-out할 수 있어야 합니다. 실행 단위를 분리하면 장애와 변경의 영향 범위를 줄이고, 설정·모니터링·배포를 API별로 관리하기도 쉬워집니다. 모듈 경계는 이 배포 경계와 일치시킵니다.

반면 API Service가 Repository를 직접 사용하면 유스케이스와 다음 구현 세부사항이 섞입니다.

- 조회 결과가 nullable인지 `Optional`인지
- 데이터가 없을 때 발생시킬 예외
- 게시 상태나 잠금 같은 조회 정책
- 어떤 저장 기술과 쿼리를 사용하는지

따라서 API Service에는 **누가 무엇을 어떤 순서로 하는지**를 남기고, 저장소를 사용하는 반복 구현은 core의 Implement 컴포넌트로 내립니다.

## 3. 모듈과 레이어의 책임

| 위치 | 소유 레이어 | 책임 | 대표 코드 |
| --- | --- | --- | --- |
| `ogonggo-api-user` | Presentation, Business, 사용자 Implement | 사용자 HTTP 계약·유스케이스·정책 구현 | `UserJobController`, `UserJobService` |
| `ogonggo-api-admin` | Presentation, Business, 관리자 Implement | 관리자 HTTP 계약·유스케이스·정책 구현 | `AdminJobController`, `AdminJobService` |
| `ogonggo-core` | Domain, 공통 Implement, Persistence | 공통 규칙·구현, JPA·MySQL 영속성 | `Job`, `JobReader`, `JobManager`, Repository |

### core의 성격

`ogonggo-core`는 외부 기술과 분리된 순수 도메인 모듈이 아닙니다. 공유 Domain과 공통 Implement에 JPA·MySQL 기반 Persistence를 합친 모듈입니다. 각 API 컨테이너는 core를 라이브러리로 포함하므로 런타임에는 서로 독립적으로 실행됩니다.

```text
ogonggo-core = Domain + Common Implement + Persistence(JPA/MySQL)
```

core는 엔티티 매핑과 Repository를 한 곳에서 관리해 두 API가 같은 DB를 일관되게 사용하도록 합니다. 사용자·관리자 유스케이스는 포함하지 않으며, 저장 기술을 분리할 필요가 생기면 별도 Domain/Persistence 모듈 분리를 다시 검토합니다.

### Presentation

Controller와 HTTP Request/Response DTO가 위치합니다. 입력 검증, 인증 정보 해석, 응답 변환을 담당하며 API Service만 호출합니다.

### Business

API별 유스케이스와 트랜잭션 경계를 담당합니다. Reader/Manager/Appender를 조합하지만 Repository나 다른 Business Service를 직접 호출하지 않습니다.

### Domain

모든 유스케이스에서 지켜야 하는 불변식과 상태 전이를 담당합니다. 예를 들어 모집 시작일과 종료일의 관계, 삭제된 공고의 수정 금지는 `Job`이 보장합니다.

업무 enum은 core의 `EnumField`를 구현하고 양수의 고유 `code`와 한국어 `desc`를 가집니다. 두 값은 업무 메타데이터이며 JPA 저장과 기본 JSON 응답은 기존처럼 enum 이름을 사용합니다. ErrorCode enum은 문자열 이름 기반 코드 계약이 별도로 있으므로 `EnumField`를 구현하지 않습니다.

### Implement

Business Service를 돕는 조회·생성·변경·정책 구현을 제공합니다. 사용자·관리자 정책에 따라 달라지면 해당 API에, 행위자와 무관하게 함께 변경되거나 Repository를 감싸면 core에 둡니다. 렛츠커리어의 Helper와 같은 문제를 해결하지만 책임이 드러나는 이름을 사용합니다.

### Data Access

Spring Data JPA, QueryDSL 등 저장 기술을 담당합니다. Repository는 core 내부 구현이며 기본적으로 `internal`로 둡니다.

Spring Data JPA Repository는 CRUD·단순 조회·잠금처럼 메서드 의미가 바로 드러나는 작업만
담당합니다. 선택 필터·정렬·페이지네이션·DTO projection이 필요한 동적 조회는 QueryDSL
Custom Repository로 작성하며, 조건이 많은 정적 `@Query` 문자열로 확장하지 않습니다.

## 4. API Service와 core는 어떻게 함께 쓰는가

두 API가 같은 core 컴포넌트를 사용하더라도 Business Service의 역할을 core에 넘기는 것은 아닙니다.

```kotlin
// ogonggo-api-user: 사용자 조회 흐름
class UserJobService(
    private val jobReader: JobReader,
    private val bookmarkReader: JobBookmarkReader,
) {
    fun getJob(userId: Long, jobId: Long): UserJobResult {
        val job = jobReader.readPublished(jobId)
        val bookmarked = bookmarkReader.isBookmarked(userId, jobId)
        return UserJobResult.from(job, bookmarked)
    }
}

// ogonggo-api-admin: 관리자 게시 흐름
class AdminJobService(
    private val jobReader: JobReader,
    private val jobManager: JobManager,
) {
    @Transactional
    fun publish(jobId: Long) {
        val job = jobReader.readForUpdate(jobId)
        jobManager.publish(job)
    }
}
```

`JobReader`는 조회 방법을 재사용하게 하고, 두 Service는 각자의 유스케이스 순서를 소유합니다. core에 `CoreJobService.getJob()`을 만들고 API Service가 그대로 위임하는 구조는 사용하지 않습니다.

## 5. 이름 규칙

- 결정일: 2026-10-06 / 리뷰 상태: 팀 리뷰 필요
- 배경: `common`처럼 "여러 곳에서 쓴다"는 이유로 모은 패키지와 `Post`·`PublicationStatus`처럼 루트가 드러나지 않는 이름이, 새 기능(취업고민 게시글 등)이 같은 단어를 쓰려 할 때 충돌했습니다. 이름이 무엇인지를 말하게 하려고 아래 규칙을 정했습니다.

### 패키지

> 업무 패키지는 그 안의 루트 엔티티 이름으로 짓는다.

- `job` 패키지에는 `Job`, `recruitmentpost` 패키지에는 `RecruitmentPost`가 있습니다. 두 단어 이상이면 붙여 씁니다.
- `common`, `util`, `community`, `content`, `board`처럼 범주나 화면 메뉴를 뜻하는 이름은 쓰지 않습니다. 범주 이름은 나중에 다른 기능이 들어오면서 뜻이 바뀌고, 어디에 둘지 애매한 코드가 모이는 곳이 됩니다.
- 루트 엔티티가 없는 기술 패키지는 하는 일로 짓습니다. 예: `jpa`, `time`, `error`, `enumeration`, `paging`, `storage/s3`, `editor/lexical`.
- 무엇을 둘지 고민될 때는 "이것은 무엇인가"를 묻고 그 답을 이름으로 씁니다. 답이 "여러 곳에서 쓰는 것"뿐이면 아직 묶을 근거가 없는 것이고, 한 단어로 답하기 어려우면 서로 다른 것이 섞여 있는 것입니다.

### 딸린 타입

> 상태, 유형, 방식, 정렬, 지표, 검색 조건, 에러 코드 같은 딸린 타입에는 루트 이름을 앞에 붙인다.

- 예: `JobRecruitmentStatus`, `BootcampPublicationStatus`, `RecruitmentPostMetric`, `RecruitmentPostErrorCode`.
- `PublicationStatus`, `ApplicationMethod`, `Status`, `Type`처럼 단독으로 쓰면 다른 도메인이 같은 단어를 쓸 때 충돌합니다.
- 여러 루트가 같은 뜻으로 함께 쓰는 타입은 공통 개념 이름으로 짓습니다. 예: 채용공고·부트캠프·모집글 북마크가 함께 쓰는 `BookmarkSortType`, 검수 대상 콘텐츠 공통인 `ContentReviewStatus`·`ContentSource`.
- 루트 엔티티 이름 자체는 일반 명사여도 됩니다. 이 프로젝트에서 그 이름으로 부르는 것이 하나뿐이면 `Post`도 쓸 수 있습니다.
- 외부 시스템의 개념은 그 시스템 이름을 앞에 붙이고, 외부 시스템이 쓰는 용어를 그대로 씁니다. 예: `Work24Service`(고용24의 인증키 발급 단위).

### Implement 컴포넌트

`Helper`는 계층을 설명하는 포괄적 표현으로만 사용하고 클래스 이름에는 구체적인 책임을 표시합니다.

| 이름 | 사용할 때 | 예시 |
| --- | --- | --- |
| `Reader` | 조회, not-found 처리, 조회 정책, 잠금 | `readPublished()`, `readForUpdate()` |
| `Appender` | 신규 객체 생성과 최초 저장 | `append()` |
| `Manager` | 기존 객체 변경 또는 구현 작업 조율 | `publish()`, `hide()` |
| `Remover` | 삭제 정책이 따로 있는 삭제 | `remove()` |
| `Validator` | 여러 흐름이 재사용하는 검증 | `validateBookmarkable()` |
| `Policy` | 재사용 가능한 판단이나 계산 | `calculatePriority()` |
| `Client` | 외부 시스템 호출 | `Work24Client`, `S3ObjectClient` |

`CommonHelper`, `CoreHelper`, `UtilService`처럼 범위를 알 수 없는 이름은 사용하지 않습니다. `Storage`, `Registrar`처럼 위 표에 없는 이름은 역할이 정말 다를 때만 쓰며, Spring 용어를 따르는 `ScheduledJobRegistrar`가 그 예입니다. 모든 역할을 기계적으로 분리할 필요는 없지만, 변경 이유가 둘 이상이면 책임별 분리를 검토합니다.

core에는 `Service`라는 이름을 쓰지 않습니다. 유스케이스는 각 API의 Business Service가 소유합니다.

### 코드·API·DB 이름 맞추기

같은 개념은 클래스, 패키지, API 경로, 테이블 이름을 같은 단어로 씁니다. 예: `Announcement`, `announcement`, `/api/v1/announcements`, `announcements`.

새로 만드는 테이블은 단수로 짓습니다. 예: `SalesLead`, `saleslead`, `/api/v1/admin/sales-leads`, `sales_lead`. API 경로는 [REST API 설계](rest-api-design.md)대로 복수입니다.

- 결정일: 2026-11-30 (LC-3686) / 리뷰 상태: 팀 리뷰 필요
- 영업 리드부터 적용합니다. 이미 있는 복수 이름 테이블은 이름을 바꾸면 운영 DB 변경과 배포 순서가 따르므로 그대로 둡니다.
- 테이블 이름이 MySQL 예약어와 겹치면 앞에 업무 이름을 붙여 피합니다. 예: `lead`는 MySQL 8의 윈도 함수 이름이라 `sales_lead`. 백틱으로 감싸 쓰면 운영 DB나 리대시에서 직접 SQL을 쓸 때마다 백틱을 붙여야 해서 피합니다. 단수 이름은 `rank`, `order`, `group`, `key`, `range`, `window`처럼 예약어와 겹치기 쉬우니 만들기 전에 확인합니다.

이름을 바꾸면 밖으로 드러나는 것이 함께 바뀌므로 범위를 먼저 확인합니다.

| 바꾸는 것 | 함께 바뀌는 것 | 필요한 일 |
| --- | --- | --- |
| `EnumField` enum 클래스 이름 | `/enums` 응답 키(클래스 이름을 그대로 씀) | 프런트 협의, 전환 기간에는 예전 키를 함께 내려 줌 |
| 요청·응답 DTO 클래스 이름 | OpenAPI 스키마 이름 | 프런트가 명세로 타입을 생성하면 알림 |
| API 경로, `operationId`, 에러 코드 | 프런트 계약 | 프런트 협의 |
| 엔티티의 테이블·칼럼·인덱스 이름 | 운영 DB | 배포 전 운영 DB 변경, 배포 순서 |
| 패키지, 그 밖의 클래스 이름 | 없음 | 바로 변경 가능 |

### 아직 규칙과 다른 곳

루트 엔티티가 없는 패키지가 남아 있습니다. 해당 기능을 바꿀 때 함께 정리합니다(확인 필요).

- `adminapi/content`(관리 목록 공통 정렬·노출), `userapi/challenge`, `userapi/advertisement`, `userapi/scheduling`(메트릭 모듈 분리 전까지 유지)

## 6. 의존성과 구현 규칙

- 의존 방향은 Presentation → Business → Implement → Persistence입니다.
- 두 API 모듈은 서로 참조하지 않고, core도 API 모듈을 참조하지 않습니다.
- Controller는 API/core Implement 컴포넌트나 Repository를 직접 호출하지 않습니다.
- API Service는 Repository와 다른 API Service를 직접 호출하지 않습니다.
- 사용자·관리자 정책에 따라 달라지는 구현은 해당 API Implement에 둡니다.
- 행위자와 무관하게 함께 변경되는 구현은 core Implement로 추출합니다.
- API Implement는 core의 공개 계약을 사용하며 Repository를 직접 참조하지 않습니다.
- HTTP DTO는 해당 API 모듈에 두고 core에 전달하기 전에 명령이나 값으로 변환합니다.
- 외부 HTTP 타입은 `presentation/request`, `presentation/response`에 두고, 유스케이스 `Command`·`Result`는 `business` 또는 core의 공개 계약에 둡니다.
- 계층마다 기계적으로 DTO를 만들지 않으며 Persistence projection은 core 내부 구현으로 유지합니다.
- 공통 불변식과 상태 전이는 core 도메인 모델에 둡니다.
- API에 필요한 core 계약과 도메인 타입만 공개하고 구현체와 Repository는 `internal`을 우선합니다.
- 인터페이스는 **구현을 실제로 갈아끼울 수 있을 때만** 만듭니다. 모든 클래스에 만들지 않습니다.

### 인터페이스를 만들 기준

> 구현이 하나뿐이면 인터페이스를 만들지 않는다. Implement 컴포넌트는 클래스 하나로 둔다.

`Reader`, `Appender`, `Manager`는 클래스 하나로 선언하고 `*Impl`을 따로 두지 않습니다. Repository 은닉은 인터페이스가 아니라 생성자 가시성으로 지킵니다.

```kotlin
@Component
class BootcampReader internal constructor(
    private val bootcampRepository: BootcampJpaRepository,   // internal 타입
) { ... }
```

`internal constructor`를 쓰면 클래스는 API 모듈에 공개하면서 core의 Repository는 계속 숨길 수 있습니다. 생성자 인자가 모두 공개 타입이면 `internal`도 필요 없습니다.

인터페이스를 만드는 기준은 **구현을 실제로 갈아끼울 수 있는가**입니다. 메시지 브로커를 Kafka에서 RabbitMQ로 바꿀 수 있는 것처럼 두 번째 구현이 실제로 생길 수 있으면 만듭니다. 렛츠커리어 연동처럼 그 시스템을 반드시 써야 하는 경우는 대상이 아닙니다.

"테스트에서 갈아끼우려고"는 근거가 되지 않습니다. Mockito가 final 클래스를 그대로 mock 하므로 인터페이스 없이도 대역을 만들 수 있습니다. 호출 인자를 기록해야 하면 `Answer`로 받습니다. 코틀린에서는 `any()`와 `capture()`가 null을 돌려줘 non-null 파라미터에 넘길 수 없으므로 인자 매처보다 `Answer`가 안전합니다.

현재 인터페이스를 유지하는 것은 구현이 여럿인 `EnumField`(`HierarchicalEnumField` 포함)·`ErrorCode`, 알림 채널별 구현이 있는 사용자 API의 `NotificationSender`, 등록·수정 요청이 함께 구현하는 `CompanyJobWriteRequest`·`AiJobWriteRequest`입니다. Controller가 구현하는 `*Api` 인터페이스는 [OpenAPI와 API 계약](openapi.md)을 따릅니다. 구현이 하나뿐인 사용자 API의 `AdvertisementInquiryNotifier`·`AdvertisementInquiryMailer`는 아직 규칙과 다른 곳입니다(확인 필요).

### Implement가 주고받는 타입

> Implement 컴포넌트가 Service와 주고받는 타입은 `implement/dto` 패키지에 두고 이름을 `Dto`로 끝낸다.

```text
core/bootcamp/implement/
  dto/BootcampDto.kt     Service와 주고받는 타입
  BootcampReader.kt      동작
```

패키지 경로가 곧 "Implement가 Service에 넘기기 위한 것"이라는 설명이므로, 타입이 어느 계층 소속인지가 위치로 드러납니다. 도메인당 타입이 열 개 안팎이라 파일 하나로 묶습니다.

이름은 무엇을 하는 타입인지를 앞에 두고 `Dto`로 끝냅니다.

| 타입 | 쓰임 |
| --- | --- |
| `BootcampAppendDto` | 등록할 때 Appender에 넣는 값 |
| `BootcampUpdateDto` | 수정할 때 Manager에 넣는 값 |
| `BootcampPageDto` | 목록 조회로 Reader에서 받는 값 |
| `BootcampMetricDto` | 지표 조회로 Reader에서 받는 값 |

넣는 값과 받는 값의 모양이 달라 이름이 겹치면 하나로 감싸고 안에서 나눕니다.

```kotlin
object BootcampPartnerDto {
    data class Request(val partnerName: String, val displayOrder: Int = 0)
    data class Response(val name: String, val displayOrder: Int)
}
```

API 모듈의 HTTP 계약은 이 규칙을 따르지 않습니다. `presentation/request`의 `Request`와 `presentation/response`의 `Response`, `business`의 `Result`는 각자 소속 계층이 다르므로 그 계층에 두고 `Dto`를 붙이지 않습니다.

## 7. 트랜잭션과 영속성 컨텍스트 규칙

- 유스케이스 전체의 원자성을 아는 API Business Service에 `@Transactional`을 둡니다.
- 단순 조회에는 `@Transactional`과 `@Transactional(readOnly = true)`를 붙이지 않습니다.
- `readForUpdate()` 같은 잠금 조회는 호출한 Service의 트랜잭션 안에서 실행합니다.
- Implement 컴포넌트에서 근거 없이 `REQUIRES_NEW`를 사용하지 않습니다. `AFTER_COMMIT` 이벤트 리스너는 커밋된 트랜잭션에 참여할 수 없다는 근거가 있는 경우로, Spring도 이때는 `REQUIRES_NEW`나 `NOT_SUPPORTED`가 아니면 기동을 거부합니다.
- 두 API 모두 `spring.jpa.open-in-view=false`를 유지합니다.
- 비동기로 실행하는 구현은 호출자의 트랜잭션을 이어받을 수 없으므로 자신의 트랜잭션을 엽니다. 지표 기록처럼 응답의 정확성에 필요하지 않은 작업만 비동기로 두고, 응답 값과 어긋나면 안 되는 갱신은 요청 트랜잭션 안에 유지합니다.
- Controller에서 지연 로딩에 의존하지 않습니다. 응답에 필요한 연관 데이터는 Business/Implement 계층에서 fetch join, EntityGraph, projection 등 적절한 방법으로 조회합니다.
- 조회를 구현할 때 지연 로딩 예외, N+1 쿼리, DTO 변환 시점을 기능별로 검토합니다.

## 8. 엔티티 삭제와 JPA 연관관계 규칙

### 삭제

- 사용자·공고·북마크 등 업무 엔티티 삭제는 소프트 삭제로 구현합니다. `notifications` 보관 정리만 아래의 제한된 예외를 따릅니다.
- 삭제 시 행을 제거하지 않고 `deletedAt`과 같이 삭제 여부와 시각을 확인할 수 있는 값을 기록합니다.
- 업무 엔티티에는 `JpaRepository.delete*`, JPQL·QueryDSL bulk delete, `deleteAllBy*` 등 실제 행을 제거하는 코드를 사용하지 않습니다.
- 일반 조회는 소프트 삭제된 데이터를 제외하며, 삭제 데이터 조회가 필요한 관리 기능은 목적이 드러나는 별도 조회로 구현합니다.
- 북마크, 태그 연결, 파트너사, 커리큘럼 같은 연결·하위 엔티티의 취소·제거·전체 교체에도 같은 원칙을 적용합니다.
- 소프트 삭제된 행과 유니크 제약이 충돌할 수 있으므로 재등록·복구 정책과 인덱스 구성을 엔티티별로 함께 검토합니다.
- 북마크는 `(대상 식별자, 사용자 식별자)` 유니크 제약을 유지하고 재등록 시 기존 행을 복구하는 행 재사용 정책을 따릅니다. 활성 여부만 남고 등록·해제 이력은 보존되지 않으므로, 이력이 필요해지면 유니크 제약 구성부터 다시 검토합니다.
- 소프트 삭제 상태 전이가 동시 요청과 경합하는 경우 조회한 값으로 분기하지 않고 조건을 UPDATE의 `where`에 넣어 처리합니다. 낡은 스냅샷으로 판단해 등록과 해제의 순서가 뒤집히는 것을 막기 위한 것이며, 벌크 갱신은 Auditing을 거치지 않으므로 정렬 기준이 되는 수정 일시를 함께 기록합니다.

`notifications`는 사용자·공고 같은 업무 엔티티가 아니라 전달 대기열과 제한된 기간의 발송 기록입니다. 30일 보관 정책을 이행하려면 최종 상태 행의 수신 주소와 payload를 제거해야 하므로 이 테이블에 한해 물리 삭제를 허용합니다. `PENDING`은 결과가 없어 자동 정리하지 않고, `PROCESSING`은 provider 응답 대기 또는 stale 복구 중이므로 정리하지 않습니다. `SENT`·`FAILED`·`UNKNOWN`은 마지막 상태 변경 30일 후 삭제합니다. 마감 변경 시 무효화된 `PENDING` 행도 삭제하므로 같은 이벤트가 다시 적재될 수 있습니다. 자세한 정책은 [알림 추가 가이드](notification-extension-guide.md#핵심-규칙)를 따릅니다. 이 예외는 다른 엔티티로 확대하지 않습니다. 결정일: 2026-10-06 / 팀 리뷰 필요.

`content_daily_stats`(콘텐츠 일별 집계)도 업무 엔티티가 아니라 `content_events`에서 다시 만들 수 있는 파생 기록입니다. 하루를 다시 모을 때 그날 행을 물리 삭제하고 새로 써서, 같은 날을 여러 번 모아도 결과가 같게 합니다. 결정일: 2026-11-19 (LC-3647) / 팀 리뷰 필요.

`content_events`(콘텐츠 이벤트)는 고치지 않는 방문 기록이며 숫자는 일별 집계가 남기므로, 보관 기간 365일이 지난 행을 물리 삭제합니다(`contentDailyStatAggregation` 작업). 기간 순 방문자는 이 원본이 있는 동안만 정확히 셉니다. 결정일: 2026-11-19 (LC-3647) / 팀 리뷰 필요.

### JPA 연관관계

- JPA 연관관계는 기본적으로 맺지 않고 다른 엔티티의 식별자를 scalar ID 컬럼으로 보유합니다.
- 객체 탐색 편의만을 이유로 `@OneToOne`, `@OneToMany`, `@ManyToOne`, `@ManyToMany`를 추가하지 않습니다.
- 생명주기와 트랜잭션 경계가 실제로 일치하고, 연관관계 사용의 이점이 결합도와 조회 비용보다 명확한 경우에만 필요한 방향으로 일부 연관관계를 허용합니다.
- 연관관계를 추가할 때는 단방향·양방향 선택, fetch 전략, cascade, orphan removal, N+1과 삭제 정책의 영향을 검토하고 변경 이유를 코드 리뷰에 남깁니다.
- 연관관계가 없는 엔티티 조합과 목록 조회는 Reader 또는 전용 projection에서 명시적으로 처리합니다.

이 결정은 삭제 데이터 보존과 복구·감사 가능성을 확보하고, 엔티티 간 결합 및 예상하지 못한 JPA 로딩·cascade 동작을 줄이기 위한 것입니다. 기존 및 신규 엔티티, Repository, Implement 컴포넌트에 모두 적용하며 팀 리뷰 상태는 현재 `팀 리뷰 필요`입니다.

### 이미지 참조

- 결정일: 2026-10-12 / 리뷰 상태: 팀 리뷰 필요
- 이미지(`image_assets`)는 어디에 쓰이는지 모릅니다. 쓰는 쪽이 이미지 식별자와 URL을 가집니다. 모집글·고민글 첨부 사진은 `recruitment_post_images`·`concern_images`, 프로필은 `ogonggo_profile_image_id`·`logo_image_id` 같은 칼럼입니다.
- 이미지는 쓰이는지만 상태(`ATTACHED`·`UNREFERENCED`)로 압니다. 새로 쓰는 이미지는 임시·참조 해제 상태여야 하므로 한 이미지를 두 곳에서 쓸 수 없습니다. 이미 첨부된 이미지는 이전 값(이전 본문, 이전 프로필 이미지)에 있을 때만 그대로 받습니다.
- 쓰는 쪽은 바꾸거나 지울 때 이전 값과 새 값을 `ImageAssetManager`에 넘겨 첨부와 참조 해제를 맞춥니다. 첨부 목록은 `syncImages`, 사진 한 장 자리는 `replaceImage`입니다. 본문에 사진을 넣던 때의 모집글을 정리할 때만 `syncContentImages`를 씁니다. 참조 해제된 이미지는 보존 기간이 지나면 정리 작업이 S3에서 지웁니다.
- 채용공고·부트캠프의 로고·대표 이미지는 식별자가 아니라 URL(`logo_url`, `cover_image_url`, `representative_image_url`)로 저장합니다. 기업 회원이 등록·수정하면 `attachImageUrls`가 그 URL 중 그 회원이 올린 임시·참조 해제 이미지를 첨부합니다. 외부 URL, 남의 이미지, 이미 첨부된 이미지는 막지 않고 그대로 둡니다. 같은 이미지를 여러 공고가 쓸 수 있어 이전 이미지의 참조는 풀지 않습니다(결정일: 2026-11-04 / 리뷰 상태: 팀 리뷰 필요). 첨부하지 않으면 정리 작업이 하루 뒤 지워 공고 이미지가 깨집니다(LC-3564). 운영자가 회원 대신 등록하면(대리 등록) 콘솔에서 올린 이미지가 관리자 계정 소유라, 회원과 관리자 두 소유자로 `attachImageUrls`를 불러 둘 다 첨부합니다. 이미지 소유자는 바꾸지 않습니다(결정일: 2026-11-05, LC-3574 / 리뷰 상태: 팀 리뷰 필요).
- 광고 배너 노출의 이미지(`advertisement_exposures`의 `image_url`, `mobile_image_url`)도 URL로 저장합니다. 관리자가 노출을 등록·수정하면 관리자 소유로 `attachImageUrls`를 부릅니다. 첨부하지 않아 정리 작업이 하루 뒤 배너 이미지를 지운 일이 있었습니다(결정일: 2026-11-15, LC-3623 / 리뷰 상태: 팀 리뷰 필요). 공고와 달리 배너는 이전 이미지의 참조를 풉니다. 수정에서 빠진 이전 이미지와 삭제한 노출의 이미지를 `unreferenceImageUrls`로 넘깁니다. 여러 관리자가 같은 배너를 고치므로 소유자는 보지 않는 대신 배너 업로드 폴더(`ogonggo/notification/`)의 이미지만 풀고, 다른 공고·배너·푸시가 그 URL을 쓰고 있으면 풀지 않습니다. 배너 이미지를 바꿀 때마다 이전 파일이 S3에 쌓이지 않게 하려는 것입니다(결정일: 2026-11-16, LC-3623 / 리뷰 상태: 팀 리뷰 필요).
- 그 URL이 오공고에 올린 이미지인데 이미 지워졌거나 지우는 중(`DELETE_PENDING`·`DELETED`, 업로드 확인 전 `UPLOADING`)이면 `IMAGE_ASSET_NOT_AVAILABLE`(400)로 막아 다시 올리게 합니다. 하루 넘게 둔 임시 저장 글을 제출하면 이렇게 됩니다. `image_assets`에 없는 URL(외부 URL)은 막지 않습니다.
- 이 URL 칼럼은 상태를 맞추지 않고 저장되기도 합니다. 기업 로고(`logo_image_id`)를 공고 폼이 그대로 넣거나, 관리자 수정(`PATCH /api/v1/admin/jobs/{jobId}`)과 AI 등록이 URL만 저장합니다. 그래서 `ImageAssetManager`는 참조를 풀 때와 정리 작업이 지울 때 `ImageUrlReferenceQueryRepository`로 채용공고·부트캠프, 삭제되지 않은 광고 노출, 푸시 발송(`notification_batches.image_url`)이 그 URL을 쓰는지 봅니다. 쓰고 있으면 참조를 풀지 않고, 정리 대상이었으면 지우지 않고 첨부로 되돌립니다. 삭제된 공고도 함께 봅니다. 광고 노출은 되살리지 않아 삭제된 것은 보지 않고, 푸시 이미지는 지난 알림이 계속 보여 주므로 모두 봅니다. 대가로 공고가 그 URL을 더 쓰지 않아도 이미지는 첨부로 남습니다(결정일: 2026-11-05 / 리뷰 상태: 팀 리뷰 필요).
- 배경: 이전에는 이미지가 `post_id`로 모집글을 가리켰습니다. 고민글에도 사진을 붙이면서 사용처마다 칼럼을 늘리는 대신 이 방식으로 바꿨습니다. 새 사용처가 생겨도 이미지 쪽 스키마는 바뀌지 않습니다.
- 대가: 이미지에서 쓰는 곳을 거꾸로 찾을 수 없습니다(신고 이미지의 원글 찾기 등). 그런 요구가 생기면 사용처 유형·식별자 칼럼을 다시 검토합니다.

## 9. 코드를 어디에 둘지 판단하기

현재 여러 곳에서 사용하는지가 아니라 **같은 이유로 함께 변경되어야 하는지**를 기준으로 판단합니다.

1. 사용자 정책이 바뀔 때 함께 바뀌는가? → `api-user`의 Business 또는 Implement
2. 관리자 정책이 바뀔 때 함께 바뀌는가? → `api-admin`의 Business 또는 Implement
3. 진입점과 무관하게 항상 지켜야 하는 규칙인가? → core의 Domain
4. 행위자와 무관하게 같은 이유로 변경되는 구현인가? → core의 Implement
5. JPA·MySQL·Repository 때문에 변경되는가? → core의 Persistence 또는 Implement
6. HTTP 요청·응답이나 인증 방식 때문에 변경되는가? → 해당 API의 Presentation

두 API에서 사용한다는 사실만으로 core에 두지 않습니다. 반대로 한 API만 사용하더라도 공통 도메인 규칙이나 영속성 때문에 변경된다면 core에 둡니다. 현재는 같아 보여도 서로 다른 정책 때문에 독립적으로 바뀔 수 있다면 각 API에 유지합니다.

### 외부 공급원 수집(ingestion)

- 결정일: 2026-09-28 / 리뷰 상태: 팀 리뷰 필요
- 고용24처럼 외부 시스템에서 공고를 받아 채용공고·부트캠프로 등록하는 코드는 그 일을 하는 API 모듈의 `ingestion/<공급원>` 아래에 둡니다. 고용24는 관리자 API의 `adminapi/ingestion/work24`입니다.
- 공급원은 `job`·`bootcamp` 같은 업무 도메인과 같은 층의 개념이 아니므로, 도메인 패키지 옆에 공급원 이름으로 두지 않고 "수집" 아래에 둡니다. 공급원이 늘면 `ingestion/<공급원>`을 추가합니다.
- core는 공급원을 모릅니다. 외부 API 목록·클라이언트·코드 값 변환은 공급원 명세 때문에 바뀌며 공통 도메인 규칙이나 영속성과 무관하기 때문입니다. 등록은 core의 `JobAppender`·`BootcampAppender` 같은 공개 계약만 씁니다. 렛츠커리어 클라이언트를 사용자 API가 소유하는 것과 같은 이유입니다.
- AI 서버 등록(`adminapi/job`, `adminapi/bootcamp`의 `Ai*Service`)은 아직 도메인 패키지에 있습니다. `ingestion`으로 옮길지는 **확인 필요**입니다.
