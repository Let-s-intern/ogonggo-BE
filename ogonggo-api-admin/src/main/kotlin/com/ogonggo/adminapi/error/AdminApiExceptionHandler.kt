package com.ogonggo.adminapi.error

import com.ogonggo.core.error.BusinessException
import com.ogonggo.adminapi.response.ErrorResponse
import jakarta.validation.ConstraintViolationException
import org.slf4j.LoggerFactory
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.validation.BindException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.multipart.MaxUploadSizeExceededException
import org.springframework.web.multipart.support.MissingServletRequestPartException
import org.springframework.web.servlet.resource.NoResourceFoundException

@RestControllerAdvice
class AdminApiExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleMethodArgumentNotValid(exception: MethodArgumentNotValidException): ResponseEntity<ErrorResponse> {
        log.error("handle: MethodArgumentNotValidException", exception)
        return badRequest(validationMessage(exception.bindingResult.fieldErrors.map { it.field to it.defaultMessage }))
    }

    @ExceptionHandler(BindException::class)
    fun handleBind(exception: BindException): ResponseEntity<ErrorResponse> {
        log.error("handle: BindException", exception)
        return badRequest(validationMessage(exception.bindingResult.fieldErrors.map { it.field to it.defaultMessage }))
    }

    @ExceptionHandler(HandlerMethodValidationException::class)
    fun handleMethodValidation(exception: HandlerMethodValidationException): ResponseEntity<ErrorResponse> {
        log.error("handle: HandlerMethodValidationException", exception)
        val errors = exception.allValidationResults.flatMap { result ->
            val parameterName = result.methodParameter.parameterName ?: "parameter"
            result.resolvableErrors.map { parameterName to it.defaultMessage }
        }
        return badRequest(validationMessage(errors))
    }

    @ExceptionHandler(InvalidRequestParameterException::class)
    fun handleInvalidRequestParameter(
        exception: InvalidRequestParameterException,
    ): ResponseEntity<ErrorResponse> {
        log.error("handle: InvalidRequestParameterException", exception)
        return badRequest(validationMessage(listOf(exception.parameterName to exception.reason)))
    }

    @ExceptionHandler(InvalidRequestFieldException::class)
    fun handleInvalidRequestField(exception: InvalidRequestFieldException): ResponseEntity<ErrorResponse> {
        log.error("handle: InvalidRequestFieldException", exception)
        return badRequest(validationMessage(listOf(exception.fieldName to exception.reason)))
    }

    /** 여러 행의 문제를 보낸 순서대로 한 줄씩 알린다. 화면이 줄마다 나눠 보여 준다. */
    @ExceptionHandler(InvalidRequestFieldsException::class)
    fun handleInvalidRequestFields(exception: InvalidRequestFieldsException): ResponseEntity<ErrorResponse> {
        log.error("handle: InvalidRequestFieldsException", exception)
        return badRequest(exception.errors.joinToString("\n") { (field, reason) -> "[$field] $reason" })
    }

    @ExceptionHandler(ConstraintViolationException::class)
    fun handleConstraintViolation(exception: ConstraintViolationException): ResponseEntity<ErrorResponse> {
        log.error("handle: ConstraintViolationException", exception)
        val errors = exception.constraintViolations.map { it.propertyPath.toString() to it.message }
        return badRequest(validationMessage(errors))
    }

    @ExceptionHandler(
        MethodArgumentTypeMismatchException::class,
        MissingServletRequestParameterException::class,
        MissingServletRequestPartException::class,
        MaxUploadSizeExceededException::class,
        HttpMessageNotReadableException::class,
    )
    fun handleBadRequest(exception: Exception): ResponseEntity<ErrorResponse> {
        log.error("handle: BadRequest", exception)
        return ErrorResponse.from(AdminApiErrorCode.BAD_REQUEST).toResponseEntity()
    }

    @ExceptionHandler(BusinessException::class)
    fun handleBusiness(exception: BusinessException): ResponseEntity<ErrorResponse> {
        log.error("handle: BusinessException", exception)
        return ErrorResponse.from(exception.errorCode, exception.message ?: exception.errorCode.message)
            .toResponseEntity()
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun handleMethodNotAllowed(exception: HttpRequestMethodNotSupportedException): ResponseEntity<ErrorResponse> {
        log.error("handle: HttpRequestMethodNotSupportedException", exception)
        return ErrorResponse.from(AdminApiErrorCode.METHOD_NOT_ALLOWED).toResponseEntity()
    }

    @ExceptionHandler(NoResourceFoundException::class)
    fun handleNoResourceFound(exception: NoResourceFoundException): ResponseEntity<ErrorResponse> {
        log.error("handle: NoResourceFoundException", exception)
        return ErrorResponse.from(AdminApiErrorCode.API_NOT_FOUND).toResponseEntity()
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException::class)
    fun handleOptimisticLockingFailure(
        exception: ObjectOptimisticLockingFailureException,
    ): ResponseEntity<ErrorResponse> {
        log.error("handle: ObjectOptimisticLockingFailureException", exception)
        return ErrorResponse.from(AdminApiErrorCode.OPTIMISTIC_LOCK_CONFLICT).toResponseEntity()
    }

    @ExceptionHandler(Exception::class)
    fun handleException(exception: Exception): ResponseEntity<ErrorResponse> {
        log.error("handle: Exception", exception)
        return ErrorResponse.from(AdminApiErrorCode.INTERNAL_SERVER_ERROR).toResponseEntity()
    }

    private fun badRequest(message: String): ResponseEntity<ErrorResponse> =
        ErrorResponse.from(AdminApiErrorCode.BAD_REQUEST, message).toResponseEntity()

    private fun validationMessage(errors: List<Pair<String, String?>>): String =
        errors
            .sortedWith(compareBy<Pair<String, String?>> { it.first }.thenBy { it.second.orEmpty() })
            .joinToString(", ") { (field, message) ->
                "[$field] ${message ?: AdminApiErrorCode.BAD_REQUEST.message}"
            }
            .ifBlank { AdminApiErrorCode.BAD_REQUEST.message }

    companion object {
        private val log = LoggerFactory.getLogger(AdminApiExceptionHandler::class.java)
    }
}

/** 두 파라미터의 관계처럼 단일 제약으로 선언할 수 없는 Query·Path 규칙을 Bean Validation과 같은 400으로 알린다. */
class InvalidRequestParameterException(
    val parameterName: String,
    val reason: String,
) : RuntimeException(reason)

/** 요청 본문의 필드 사이 규칙을 Bean Validation과 같은 400으로 알린다. */
class InvalidRequestFieldException(
    val fieldName: String,
    val reason: String,
) : RuntimeException(reason)

/**
 * 한 요청에 담긴 여러 행의 필드 규칙 위반을 한꺼번에 알린다. Bean Validation과 같은 `[필드명] 검증 메시지` 400이지만 정렬하지 않고
 * 받은 순서대로 줄바꿈(`\n`)으로 잇는다. 딜 CSV 가져오기처럼 한 행이라도 틀리면 전부 거절하고 모든 문제를 알려야 할 때 쓴다.
 */
class InvalidRequestFieldsException(
    val errors: List<Pair<String, String>>,
) : RuntimeException(errors.joinToString("\n") { (field, reason) -> "[$field] $reason" }) {
    init {
        require(errors.isNotEmpty()) { "알릴 필드 오류가 없습니다." }
    }
}
