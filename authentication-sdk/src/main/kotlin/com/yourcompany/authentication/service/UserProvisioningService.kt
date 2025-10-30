package com.yourcompany.authentication.service

import com.yourcompany.authentication.entity.OAuthConnectionEntity
import com.yourcompany.authentication.entity.UserCredentialEntity
import com.yourcompany.authentication.model.AuthMethod
import com.yourcompany.authentication.repository.OAuthConnectionRepository
import com.yourcompany.authentication.repository.UserCredentialRepository
import mu.KotlinLogging
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

private val logger = KotlinLogging.logger {}

@Service
class UserProvisioningService(
    private val userCredentialRepository: UserCredentialRepository,
    private val oauthConnectionRepository: OAuthConnectionRepository,
    private val passwordEncoder: PasswordEncoder
) {

    @Transactional
    fun createPasswordUser(
        email: String,
        password: String,
        verified: Boolean = false
    ): UserCredentialEntity {
        val existing = userCredentialRepository.findByEmail(email)
        if (existing != null) {
            throw IllegalArgumentException("User with email $email already exists")
        }

        val userId = UUID.randomUUID()
        val hashedPassword = passwordEncoder.encode(password)

        val credential = UserCredentialEntity(
            userId = userId,
            email = email,
            authMethod = AuthMethod.PASSWORD,
            credentialData = hashedPassword,
            verified = verified
        )

        val saved = userCredentialRepository.save(credential)
        logger.info { "Created password user: $email" }

        return saved
    }

    @Transactional
    fun createOAuthUser(
        email: String,
        provider: String,
        providerId: String,
        name: String?,
        picture: String?
    ): UserCredentialEntity {
        val userId = UUID.randomUUID()

        val credential = UserCredentialEntity(
            userId = userId,
            email = email,
            authMethod = AuthMethod.OAUTH,
            credentialData = null,
            verified = true
        )

        val saved = userCredentialRepository.save(credential)

        val connection = OAuthConnectionEntity(
            userId = userId,
            provider = provider,
            providerId = providerId
        )
        oauthConnectionRepository.save(connection)

        logger.info { "Created OAuth user: $email (provider: $provider)" }

        return saved
    }

    fun getUserById(userId: UUID): UserCredentialEntity? {
        return userCredentialRepository.findById(userId).orElse(null)
    }

    fun getUserByEmail(email: String): UserCredentialEntity? {
        return userCredentialRepository.findByEmail(email)
    }

    @Transactional
    fun updatePassword(userId: UUID, newPassword: String): Boolean {
        return try {
            val credential = userCredentialRepository.findByUserId(userId)
                .firstOrNull { it.authMethod == AuthMethod.PASSWORD }
                ?: return false

            credential.credentialData = passwordEncoder.encode(newPassword)
            userCredentialRepository.save(credential)

            logger.info { "Updated password for user $userId" }
            true
        } catch (e: Exception) {
            logger.error(e) { "Error updating password" }
            false
        }
    }

    @Transactional
    fun verifyEmail(userId: UUID): Boolean {
        return try {
            val credentials = userCredentialRepository.findByUserId(userId)
            credentials.forEach { it.verified = true }
            userCredentialRepository.saveAll(credentials)

            logger.info { "Verified email for user $userId" }
            true
        } catch (e: Exception) {
            logger.error(e) { "Error verifying email" }
            false
        }
    }

    @Transactional
    fun disableUser(userId: UUID): Boolean {
        return try {
            val credentials = userCredentialRepository.findByUserId(userId)
            credentials.forEach { it.enabled = false }
            userCredentialRepository.saveAll(credentials)

            logger.info { "Disabled user $userId" }
            true
        } catch (e: Exception) {
            logger.error(e) { "Error disabling user" }
            false
        }
    }

    @Transactional
    fun enableUser(userId: UUID): Boolean {
        return try {
            val credentials = userCredentialRepository.findByUserId(userId)
            credentials.forEach { it.enabled = true }
            userCredentialRepository.saveAll(credentials)

            logger.info { "Enabled user $userId" }
            true
        } catch (e: Exception) {
            logger.error(e) { "Error enabling user" }
            false
        }
    }
}