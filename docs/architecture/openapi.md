# 오공고 OpenAPI 명세

- 상태: Accepted
- 결정일: 2026-08-27
- 최종 변경일: 2026-12-13
- 적용 범위: `ogonggo-api-user`, `ogonggo-api-admin`
- 예상 독자: API를 개발·연동·검증하는 서버·클라이언트 개발자
- 리뷰 상태: 팀 리뷰 필요

## 1. 먼저 알아야 할 결정

> 각 API 모듈은 자신의 OpenAPI 명세를 소유하고, 명세 인터페이스에는 Swagger annotation과 Bean Validation만 둡니다. Spring MVC Mapping은 Controller가 가집니다.

```text
UserJobApi        ← 메서드 시그니처, 반환형, 입력 제약, OpenAPI 명세
      ↑
UserJobController ← @RestController, HTTP 경로와 입력 바인딩, 의존성, 실제 처리
```

경로를 바꾸려면 Controller만 보면 되고, 명세를 바꾸려면 인터페이스만 보면 됩니다. Bean Validation이 인터페이스에 남는 이유는 3절에 있습니다.

사용자·관리자 API는 독립 애플리케이션이므로 각각 `Ogonggo User API`, `Ogonggo Admin API` 명세와 Swagger UI를 제공합니다. core에는 OpenAPI 의존성을 넣지 않습니다.

## 2. 도구와 경로

- Spring Boot 3.2.5와 호환되는 `springdoc-openapi-starter-webmvc-ui:2.5.0`을 사용합니다.
- UI starter가 API 문서 기능을 포함하므로 `springdoc-openapi-starter-webmvc-api`를 중복 추가하지 않습니다.
- Swagger UI: `/swagger-ui.html`
- JSON 명세: `/v3/api-docs`
- YAML 명세: `/v3/api-docs.yaml`
- `/api/**`만 포함하며 `/health`는 제외합니다.
- 개발 단계에서는 기본 활성화하고 운영 환경은 `SPRINGDOC_ENABLED=false`로 비활성화할 수 있습니다.

Swagger 경로는 문서가 활성화된 환경에서 세션 없이 접근할 수 있도록 Security에서 허용합니다. API 호출 자체의 인증 정책은 바뀌지 않습니다.

## 3. API 인터페이스 규칙

- 도메인 Controller마다 `UserJobApi`, `AdminJobApi`처럼 명세 인터페이스를 둡니다.
- 인터페이스에는 `@Tag`, `@Operation`, `@ApiResponse`, `@Parameter`, `@SecurityRequirement` 같은 Swagger annotation과 Bean Validation 제약(`@Valid`, `@Min`, `@Max`, `@Size`, `@Positive`)을 둡니다.
- 구현체에는 `@RestController`, `@Validated`, `@RequestMapping`과 HTTP Method Mapping, `@PathVariable`·`@RequestParam`·`@RequestBody`·`@AuthenticationPrincipal`·`@DateTimeFormat` 같은 입력 바인딩 annotation, 의존성과 처리 로직을 둡니다.
- 인터페이스에는 `@RestController`나 기본 구현을 두지 않습니다.
- 같은 annotation을 인터페이스와 구현체에 중복해서 선언하지 않습니다. 각 annotation은 한쪽에만 둡니다.
- `@RequestParam`, `@PathVariable` 이름은 명시적으로 선언합니다.
  - 예외: 관리자 고용24 조회(`GET /api/v1/admin/work24/{apiName}`)는 고용24 API마다 파라미터가 달라 query 전체를 `Map`으로 받습니다. 이유와 범위는 [REST API 설계](rest-api-design.md#고용24-open-api-조회)에 있습니다. **팀 리뷰 필요.**
- 반환형은 `ResponseEntity<*>`가 아니라 실제 `SuccessResponse<T>` 타입까지 명시합니다.
- 인증 Principal처럼 명세 입력이 아닌 파라미터는 `@Parameter(hidden = true)`로 숨깁니다.

Spring은 구현체의 HandlerMethod 파라미터 annotation에 인터페이스 같은 자리의 annotation을 합쳐 주고, springdoc은 `@Operation`·`@Tag`를 타입 계층에서 찾습니다. 그래서 Mapping이 구현체에 있어도 인터페이스의 명세와 제약이 그대로 문서와 검증에 반영됩니다.

### Bean Validation이 인터페이스에 남는 이유

> 파라미터 제약은 상위 타입에만 선언할 수 있다.

Bean Validation 명세는 리스코프 치환을 지키기 위해 **하위 타입이 상위 타입 메서드의 파라미터 제약을 다시 선언하는 것을 금지**합니다. `@Valid`, `@Min` 같은 제약을 Controller 쪽으로 옮기면 Hibernate Validator가 메서드 검증을 시작하는 순간 `ConstraintDeclarationException(HV000151)`을 던지고, 해당 요청은 500이 됩니다. 컴파일과 애플리케이션 기동은 통과하므로 호출해 봐야 드러납니다.

그래서 Mapping·바인딩 annotation과 달리 Bean Validation 제약만 인터페이스에 남습니다. `@Min`, `@Max`, `@Size`는 OpenAPI 스키마의 `minimum`, `maximum`, `maxLength`로도 나가므로 명세의 일부이기도 합니다.

## 4. 명세 작성 범위

- Controller 인터페이스에는 기능을 구분할 수 있는 짧은 한국어 `summary`를 작성합니다.
- 사용자·관리자 명세가 분리되어 있으므로 `[사용자]`, `[어드민]` 접두사는 사용하지 않습니다.
- DTO 타입과 Bean Validation으로 알 수 있는 내용을 `@Schema`로 반복하지 않습니다.
- 의미, 단위, 예시가 타입만으로 불분명한 필드에만 `@Schema`를 사용합니다.
- 성공 응답은 구체적인 메서드 반환형에서 자동 생성합니다. 오류 `@ApiResponses` 선언으로 자동 성공 응답이 대체되는 메서드는 200 응답에 `useReturnTypeSchema = true`를 선언해 실제 반환형 스키마를 유지합니다.
- 클라이언트가 대응할 수 있는 예상 비즈니스 오류를 상태·ErrorCode와 함께 명시합니다.
- 모든 Controller에 공통 500 응답을 반복해서 나열하지 않습니다.
- 모든 작업에 `operationId`를 명시합니다. 자동 생성에 맡기지 않습니다.

### operationId

> `operationId`는 명세를 읽는 쪽이 작업을 가리키는 유일한 이름이므로 코드에서 직접 정한다.

springdoc은 `operationId`를 주지 않으면 **메서드 이름**에서 만들고, 겹치면 스캔 순서대로 `_1`, `_2`를 붙입니다.

이 저장소는 행위자로 API를 나누므로 이름이 겹치는 것이 정상입니다. `UserJobApi.getJobs`와 `CompanyJobApi.getJobs`는 같은 행위를 다른 행위자에게 제공하며, 행위자 구분은 **클래스가** 지고 있습니다. 그런데 OpenAPI의 `operationId`에는 클래스라는 개념이 없어 전역 이름 하나뿐이므로, 그 구분이 명세로 넘어가면서 사라집니다.

문제는 붙는 접미사가 아무것도 식별하지 않는다는 점입니다. `getJobs_1`은 "두 번째로 스캔된 `getJobs`"라는 뜻일 뿐입니다. 스캔 순서는 계약이 아니어서 Controller를 추가하거나 클래스를 옮기면 뒤집히고, 그러면 이름과 경로의 짝이 조용히 바뀝니다. 이 명세로 클라이언트 코드를 생성하는 쪽은 같은 함수 이름으로 **다른 API를 호출하게 됩니다.** 반환 타입이 같은 작업끼리 뒤바뀌면 컴파일도 통과합니다.

이름은 `<동사><소유><리소스>`로 짓습니다.

| 자리 | 값 |
| --- | --- |
| 동사 | HTTP 메서드를 따릅니다. GET 컬렉션은 `list`, GET 단건은 `get`, POST는 `create`, PUT은 `replace`, PATCH는 `update`, DELETE는 `delete` |
| 소유 | 로그인한 사용자의 것이면 `My`, 로그인 없이 보는 것이면 `Public`. 해당하지 않으면 생략합니다 |
| 리소스 | 컬렉션은 복수형, 단건은 단수형 |

```text
GET  /api/v1/jobs                    listPublicJobs
GET  /api/v1/jobs/{jobId}            getPublicJob
GET  /api/v1/users/me/jobs           listMyJobs
GET  /api/v1/users/me/jobs/{jobId}   getMyJob
PUT  /api/v1/users/me/jobs/{jobId}   replaceMyJob
```

상태 전이는 CRUD로 의도가 드러나지 않으므로 도메인 동사를 씁니다: `publishMyJob`, `closeMyJob`, `startMyBootcampRecruitment`.

공개 목록에도 `Public`을 붙여 양쪽을 모두 한정합니다. 한쪽을 기본 이름으로 두면 그 이름이 가리키는 경로가 바뀔 때 클라이언트가 알아채지 못합니다.

계약 테스트가 모든 `operationId`의 존재와 유일성, `_숫자` 접미사가 없음을 검증합니다. 이름이 겹치면 빌드가 깨지므로 명세가 조용히 어긋나지 않습니다.

오류 content는 API가 소유한 `ErrorResponse` 스키마를 사용합니다. 도메인 ErrorCode를 별도 `SwaggerEnum`으로 다시 모으지 않습니다. 오류 annotation 반복이 커지면 ErrorCode를 원본으로 사용하는 자동화 방식을 검토합니다.

## 5. 인증 명세

두 API는 `BearerAuth`라는 HTTP bearer/JWT Security Scheme을 제공합니다. 인증이 필요한 API 인터페이스나 메서드에만 `@SecurityRequirement`를 선언합니다. 서버 간 호출용으로 `X-Internal-Api-Key` 헤더의 `InternalApiKey` Security Scheme도 함께 제공하며, 관리자 API의 AI 서버 경로(`/api/v1/internal/**`)와 사용자 API의 렛츠커리어 동기화 경로가 씁니다(`UserOpenApiConfiguration`, `AdminOpenApiConfiguration`).

로그인과 토큰 재발급처럼 공개된 작업에는 Security Requirement를 붙이지 않습니다. 전역 인증 요구를 선언한 뒤 공개 작업에서 해제하는 방식은 실제 Security 정책과 어긋나기 쉬워 사용하지 않습니다.

### P-02 U-01 선택 인증 표현

- 상태: 결정됨
- 결정일: 2026-11-08

`POST /api/v1/advertisement-contracts`는 비회원 호출과 Bearer 토큰 호출을 모두 허용하므로 OpenAPI `security`에 `[{}, {BearerAuth: []}]`를 기록합니다. Swagger 계약에서 두 호출 방식을 모두 선택할 수 있도록 하며, 이 결정은 U-01에 적용합니다. `UserOpenApiContractTest`가 공개 호출과 Bearer 호출 요구사항을 함께 확인합니다.

### 채용·부트캠프 목록의 선택 인증 — 확인 필요

채용공고와 부트캠프의 목록·상세는 로그인 없이 호출할 수 있지만, 토큰을 보내면 응답의 `bookmarked`가 채워집니다. 인증이 필수도 아니고 무의미하지도 않은 세 번째 경우입니다.

이런 작업에는 `@SecurityRequirement`를 **붙입니다.** 붙이지 않으면 Swagger UI가 토큰을 보내지 않아 `bookmarked`가 항상 `false`인 경로밖에 시험할 수 없습니다. 현재 이 목록 명세에는 익명 호출 대안을 선언하지 않아 Security Requirement만 보면 필수처럼 읽힙니다. 실제 필수 여부는 작업 description에 적습니다.

`@SecurityRequirement`를 인터페이스가 아니라 메서드에 선언하는 이유도 여기에 있습니다. 한 인터페이스 안에서 토큰 선택 작업(`GET /api/v1/jobs`, `GET /api/v1/jobs/calendar`)과 인증 필수 작업(`POST /api/v1/jobs/{jobId}/source-url-clicks`)이 섞이고, 다른 인터페이스에는 공개 작업도 있습니다. 모든 작업이 같은 요구를 가지는 `UserJobBookmarkApi`, `UserBootcampBookmarkApi`처럼 인터페이스 단위로 선언해도 되는 경우는 예외입니다.

`security: [{}, {BearerAuth: []}]`처럼 빈 요구사항을 함께 선언하는 방법도 있습니다. 채용·부트캠프 목록에 이를 적용할지는 별도 논의가 필요하며, U-01의 결정 범위를 넘어 일반 규칙으로 정하지 않습니다. **팀 논의 필요.**

## 6. 검증

전체 OpenAPI JSON snapshot은 작은 구현 변경에도 깨지므로 사용하지 않습니다. `/v3/api-docs` 계약 테스트에서 다음 핵심만 검증합니다.

- 모든 작업의 `operationId` 존재·유일성과 자동 생성 접미사 부재
- API별 title과 Bearer 인증 스키마
- 대표 경로와 공개·인증 작업의 Security Requirement
- 페이지 기본값과 검증 범위
- 대표 도메인 오류 응답
- `/health` 제외

Controller MVC 테스트는 실제 Mapping과 검증 동작을 별도로 보장합니다. springdoc 또는 Spring Framework 버전을 올릴 때 두 테스트를 모두 실행합니다.

## 7. 검토했지만 선택하지 않은 대안

- **HTTP 계약 전체를 인터페이스에 배치(2026-08-27 ~ 2026-09-08):** Mapping과 명세가 다른 파일에서 어긋나는 것을 막으려고 `@RequestMapping`과 Method Mapping까지 인터페이스에 두었습니다. 그러나 Controller만 보고는 어떤 경로를 다루는지 알 수 없어 읽기 어렵다는 지적을 받아, 인터페이스의 역할을 OpenAPI 명세로 좁혔습니다. Mapping은 계약 테스트와 Controller MVC 테스트가 경로를 검증하므로 조용히 어긋나지 않습니다. 영향 범위는 두 API 모듈의 Controller와 명세 인터페이스이며, 생성되는 `/v3/api-docs` 문서는 이 변경 전후가 같습니다. **팀 리뷰 필요.**
- **구현체에도 Mapping·검증 annotation 반복:** 중복 Mapping과 메서드 제약 재정의 위험이 있어 제외했습니다.
- **Bean Validation까지 구현체로 이동:** Hibernate Validator가 `HV000151`로 막아 런타임에 500이 되므로 불가능합니다. 3절을 참고하세요.
- **렛츠커리어의 `SwaggerEnum` 복제:** 도메인 ErrorCode와 관리 지점이 중복되어 제외했습니다.
- **사용자·관리자 통합 명세:** 실제 배포·Security 경계와 다르므로 API별로 분리합니다.
- **전체 명세 snapshot 테스트:** 변경 비용과 노이즈가 커 핵심 계약만 검증합니다.

새 API를 추가하거나 외부 계약을 변경할 때 구현과 API 인터페이스, 관련 OpenAPI 계약 테스트를 같은 작업에서 갱신합니다.
