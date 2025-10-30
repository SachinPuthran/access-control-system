package com.yourcompany.authentication.repository

import com.yourcompany.authentication.entity.*
import com.yourcompany.authentication.model.AuthMethod
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
interface UserCredentialRepository : JpaRepository<UserCredentialEntity, UUID> {
    fun findByEmail(email: String): UserCredentialEntity?

    fun findByEmailAndAuthMethod(email: String, authMethod: AuthMethod): UserCredentialEntity?

    fun findByUserId(userId: UUID): List<UserCredentialEntity>

    @Query("SELECT CASE WHEN COUNT(t) > 0 THEN true ELSE false END FROM TotpSecretEntity t WHERE t.userId = :userId AND t.enabled = true")
    fun hasMfaEnabled(userId: UUID): Boolean
}

@Repository
interface PasskeyCredentialRepository : JpaRepository<PasskeyCredentialEntity, UUID> {
    fun findByCredentialId(credentialId: String): PasskeyCredentialEntity?

    fun findByUserId(userId: UUID): List<PasskeyCredentialEntity>
}

@Repository
interface MagicLinkRepository : JpaRepository<MagicLinkEntity, UUID> {
    fun findByToken(token: String): MagicLinkEntity?

    fun findByUserIdAndUsedFalse(userId: UUID): List<MagicLinkEntity>
}

@Repository
interface TotpSecretRepository : JpaRepository<TotpSecretEntity, UUID> {
    fun findByUserId(userId: UUID): List<TotpSecretEntity>

    fun findByUserIdAndEnabledTrue(userId: UUID): TotpSecretEntity?
}

@Repository
interface OAuthConnectionRepository : JpaRepository<OAuthConnectionEntity, UUID> {
    fun findByProviderAndProviderId(provider: String, providerId: String): OAuthConnectionEntity?

    fun findByUserIdAndProvider(userId: UUID, provider: String): OAuthConnectionEntity?

    fun findByUserId(userId: UUID): List<OAuthConnectionEntity>
}

@Repository
interface BiometricCredentialRepository : JpaRepository<BiometricCredentialEntity, UUID> {
    fun findByCredentialId(credentialId: String): BiometricCredentialEntity?

    fun findByUserId(userId: UUID): List<BiometricCredentialEntity>
}

@Repository
interface YubiKeyCredentialRepository : JpaRepository<YubiKeyCredentialEntity, UUID> {
    fun findByPublicId(publicId: String): YubiKeyCredentialEntity?

    fun findByUserId(userId: UUID): List<YubiKeyCredentialEntity>
}

@Repository
interface YubiKeyFido2CredentialRepository : JpaRepository<YubiKeyFido2CredentialEntity, UUID> {
    fun findByCredentialId(credentialId: String): YubiKeyFido2CredentialEntity?

    fun findByUserId(userId: UUID): List<YubiKeyFido2CredentialEntity>
}