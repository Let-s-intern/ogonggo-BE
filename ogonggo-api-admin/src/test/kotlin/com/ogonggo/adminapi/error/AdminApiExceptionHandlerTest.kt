package com.ogonggo.adminapi.error

import com.fasterxml.jackson.databind.ObjectMapper
import com.ogonggo.adminapi.config.AdminAccessDeniedHandler
import com.ogonggo.adminapi.config.AdminAuthenticationEntryPoint
import com.ogonggo.adminapi.response.ErrorResponse
import com.ogonggo.core.error.ConflictException
import com.ogonggo.core.error.ErrorCode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.validation.BindException
import org.springframework.web.servlet.resource.NoResourceFoundException

class AdminApiExceptionHandlerTest {

    private val handler = AdminApiExceptionHandler()

    @Test
    fun `비즈니스 예외를 ErrorCode의 응답으로 변환한다`() {
        val response = handler.handleBusiness(ConflictException(TestErrorCode.CONFLICT))

        assertEquals(409, response.statusCode.value())
        assertEquals(ErrorResponse(409, "CONFLICT", "이미 존재하는 리소스입니다."), response.body)
    }

    @Test
    fun `검증 오류를 필드명 순서로 결합한다`() {
        val exception = BindException(ValidationTarget(), "request")
        exception.bindingResult.rejectValue("title", "NotBlank", "비어 있을 수 없습니다.")
        exception.bindingResult.rejectValue("companyName", "NotBlank", "비어 있을 수 없습니다.")

        val response = handler.handleBind(exception)

        assertEquals("BAD_REQUEST", response.body?.code)
        assertEquals(
            "[companyName] 비어 있을 수 없습니다., [title] 비어 있을 수 없습니다.",
            response.body?.message,
        )
    }

    @Test
    fun `여러 행의 필드 오류는 정렬하지 않고 받은 순서대로 줄바꿈으로 잇는다`() {
        val response = handler.handleInvalidRequestFields(
            InvalidRequestFieldsException(listOf("rows[1].stageId" to "고를 수 없는 값입니다.", "rows[0].salesLeadId" to "없는 리드·고객사입니다.")),
        )

        assertEquals(400, response.statusCode.value())
        assertEquals("BAD_REQUEST", response.body?.code)
        assertEquals("[rows[1].stageId] 고를 수 없는 값입니다.\n[rows[0].salesLeadId] 없는 리드·고객사입니다.", response.body?.message)
    }

    @Test
    fun `낙관적 락과 예상하지 못한 예외를 구분한다`() {
        val optimistic = handler.handleOptimisticLockingFailure(
            ObjectOptimisticLockingFailureException(Any::class.java, 1L),
        )
        val unexpected = handler.handleException(IllegalArgumentException("내부 구현 메시지"))

        assertEquals("OPTIMISTIC_LOCK_CONFLICT", optimistic.body?.code)
        assertEquals(500, unexpected.statusCode.value())
        assertEquals(AdminApiErrorCode.INTERNAL_SERVER_ERROR.message, unexpected.body?.message)
        assertFalse(unexpected.body?.message.orEmpty().contains("내부 구현 메시지"))
    }

    @Test
    fun `매핑되지 않은 경로를 도메인 조회 실패와 구분한다`() {
        val response = handler.handleNoResourceFound(NoResourceFoundException(HttpMethod.GET, "/missing"))

        assertEquals(404, response.statusCode.value())
        assertEquals("API_NOT_FOUND", response.body?.code)
        assertEquals("요청한 API를 찾을 수 없습니다.", response.body?.message)
    }

    @Test
    fun `Security 오류도 동일한 JSON 계약을 사용한다`() {
        val objectMapper = ObjectMapper()
        val request = MockHttpServletRequest()
        val unauthorizedResponse = MockHttpServletResponse()
        val forbiddenResponse = MockHttpServletResponse()

        AdminAuthenticationEntryPoint(objectMapper).commence(
            request,
            unauthorizedResponse,
            Mockito.mock(AuthenticationException::class.java),
        )
        AdminAccessDeniedHandler(objectMapper).handle(
            request,
            forbiddenResponse,
            AccessDeniedException("forbidden"),
        )

        assertEquals(401, unauthorizedResponse.status)
        val unauthorizedBody = objectMapper.readTree(unauthorizedResponse.contentAsString)
        assertEquals(401, unauthorizedBody["status"].asInt())
        assertEquals("UNAUTHORIZED", unauthorizedBody["code"].asText())
        assertEquals(AdminApiErrorCode.UNAUTHORIZED.message, unauthorizedBody["message"].asText())
        assertTrue(unauthorizedResponse.contentType.orEmpty().startsWith("application/json"))
        assertEquals("UTF-8", unauthorizedResponse.characterEncoding)
        assertEquals(403, forbiddenResponse.status)
        val forbiddenBody = objectMapper.readTree(forbiddenResponse.contentAsString)
        assertEquals(403, forbiddenBody["status"].asInt())
        assertEquals("FORBIDDEN", forbiddenBody["code"].asText())
        assertEquals(AdminApiErrorCode.FORBIDDEN.message, forbiddenBody["message"].asText())
        assertTrue(forbiddenResponse.contentType.orEmpty().startsWith("application/json"))
        assertEquals("UTF-8", forbiddenResponse.characterEncoding)
    }

    private data class ValidationTarget(
        var companyName: String? = null,
        var title: String? = null,
    )

    private enum class TestErrorCode(
        override val httpStatus: HttpStatus,
        override val message: String,
    ) : ErrorCode {
        CONFLICT(HttpStatus.CONFLICT, "이미 존재하는 리소스입니다."),
    }
}
