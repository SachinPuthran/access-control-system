package com.yourcompany.authentication.repository

import com.yourcompany.authentication.entity.OAuthConnectionEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
interface OAuthConnectionRepository : JpaRepository<OAuthConnectionEntity, UUID> {
    fun findByProviderAndProviderId(provider: String, providerId: String): OAuthConnectionEntity?
    fun findByUserIdAndProvider(userId: UUID, provider: String): OAuthConnectionEntity?
    fun findByUserId(userId: UUID): List<OAuthConnectionEntity>
}