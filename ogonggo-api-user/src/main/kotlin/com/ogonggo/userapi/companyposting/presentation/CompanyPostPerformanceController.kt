package com.ogonggo.userapi.companyposting.presentation

import com.ogonggo.userapi.companyposting.business.CompanyPostPerformanceService
import com.ogonggo.userapi.companyposting.presentation.response.CompanyPostPerformanceResponse
import com.ogonggo.userapi.response.SuccessResponse
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate

@Validated
@RestController
@RequestMapping("/api/v1/users/me")
class CompanyPostPerformanceController(
    private val companyPostPerformanceService: CompanyPostPerformanceService,
) : CompanyPostPerformanceApi {

    @GetMapping("/posting-performance")
    override fun getPerformance(
        @AuthenticationPrincipal userId: Long,
        @RequestParam(name = "jobIds", required = false, defaultValue = "") jobIds: List<Long>,
        @RequestParam(name = "bootcampIds", required = false, defaultValue = "") bootcampIds: List<Long>,
        @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) from: LocalDate?,
        @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) to: LocalDate?,
    ): ResponseEntity<SuccessResponse<CompanyPostPerformanceResponse>> =
        SuccessResponse.ok(
            CompanyPostPerformanceResponse.from(companyPostPerformanceService.getPerformance(userId, jobIds, bootcampIds, from, to)),
        )
}
