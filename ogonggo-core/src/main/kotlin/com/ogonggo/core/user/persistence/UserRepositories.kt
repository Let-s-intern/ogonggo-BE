package com.ogonggo.core.user.persistence

import com.ogonggo.core.user.domain.CompanyProfile
import com.ogonggo.core.user.domain.LetsCareerJobProfileOutbox
import com.ogonggo.core.user.domain.LetsCareerNicknameOutbox
import com.ogonggo.core.user.domain.User
import com.ogonggo.core.user.domain.UserProfile
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDateTime

internal interface UserJpaRepository : JpaRepository<User, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :userId")
    fun findForFcmTokenUpdate(@Param("userId") userId: Long): User?

    fun findByLetsCareerUserId(letsCareerUserId: Long): User?
    fun findByEmail(email: String): User?
}

internal interface UserProfileJpaRepository : JpaRepository<UserProfile, Long> {
    fun findByUserId(userId: Long): UserProfile?
    fun findAllByUserIdIn(userIds: Collection<Long>): List<UserProfile>
}

internal interface CompanyProfileJpaRepository : JpaRepository<CompanyProfile, Long> {
    fun findByUserId(userId: Long): CompanyProfile?
    fun findAllByUserIdIn(userIds: Collection<Long>): List<CompanyProfile>
}

internal interface LetsCareerJobProfileOutboxJpaRepository : JpaRepository<LetsCareerJobProfileOutbox, Long> {
    fun findByUserId(userId: Long): LetsCareerJobProfileOutbox?

    fun findTop100BySentAtIsNullOrderByAttemptCountAscRequestedAtAsc(): List<LetsCareerJobProfileOutbox>

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        """
        update LetsCareerJobProfileOutbox o
        set o.sentAt = :sentAt
        where o.userId = :userId
          and o.requestedAt = :requestedAt
          and o.sentAt is null
        """,
    )
    fun markSent(
        @Param("userId") userId: Long,
        @Param("requestedAt") requestedAt: LocalDateTime,
        @Param("sentAt") sentAt: LocalDateTime,
    ): Int

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update LetsCareerJobProfileOutbox o set o.attemptCount = o.attemptCount + 1 where o.userId = :userId")
    fun increaseAttemptCount(@Param("userId") userId: Long): Int
}

internal interface LetsCareerNicknameOutboxJpaRepository : JpaRepository<LetsCareerNicknameOutbox, Long> {
    fun findByUserId(userId: Long): LetsCareerNicknameOutbox?

    fun findTop100BySentAtIsNullOrderByAttemptCountAscRequestedAtAsc(): List<LetsCareerNicknameOutbox>

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        """
        update LetsCareerNicknameOutbox o
        set o.sentAt = :sentAt
        where o.userId = :userId
          and o.requestedAt = :requestedAt
          and o.sentAt is null
        """,
    )
    fun markSent(
        @Param("userId") userId: Long,
        @Param("requestedAt") requestedAt: LocalDateTime,
        @Param("sentAt") sentAt: LocalDateTime,
    ): Int

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update LetsCareerNicknameOutbox o set o.attemptCount = o.attemptCount + 1 where o.userId = :userId")
    fun increaseAttemptCount(@Param("userId") userId: Long): Int
}
