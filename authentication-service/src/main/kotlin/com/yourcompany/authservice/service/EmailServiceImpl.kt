package com.yourcompany.authservice.service

import com.yourcompany.authentication.service.EmailService
import mu.KotlinLogging
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Service

private val logger = KotlinLogging.logger {}

/**
 * Implementation of EmailService interface
 * This is in authentication-service because email sending is infrastructure-specific
 */
@Service
class EmailServiceImpl(
    private val mailSender: JavaMailSender
) : EmailService {

    @Async
    override fun sendMagicLink(email: String, link: String) {
        try {
            val message = SimpleMailMessage().apply {
                setTo(email)
                subject = "Your Magic Link"
                text = """
                    Hello,
                    
                    Click the link below to sign in to your account:
                    
                    $link
                    
                    This link will expire in 15 minutes.
                    
                    If you didn't request this, please ignore this email.
                    
                    Best regards,
                    Your App Team
                """.trimIndent()
            }

            mailSender.send(message)
            logger.info { "Sent magic link email to $email" }
        } catch (e: Exception) {
            logger.error(e) { "Failed to send magic link email to $email" }
        }
    }

    @Async
    override fun sendVerificationEmail(email: String, token: String) {
        try {
            val verificationLink = "https://example.com/verify-email?token=$token"

            val message = SimpleMailMessage().apply {
                setTo(email)
                subject = "Verify Your Email"
                text = """
                    Hello,
                    
                    Please verify your email address by clicking the link below:
                    
                    $verificationLink
                    
                    This link will expire in 24 hours.
                    
                    Best regards,
                    Your App Team
                """.trimIndent()
            }

            mailSender.send(message)
            logger.info { "Sent verification email to $email" }
        } catch (e: Exception) {
            logger.error(e) { "Failed to send verification email to $email" }
        }
    }

    @Async
    override fun sendPasswordResetEmail(email: String, token: String) {
        try {
            val resetLink = "https://example.com/reset-password?token=$token"

            val message = SimpleMailMessage().apply {
                setTo(email)
                subject = "Reset Your Password"
                text = """
                    Hello,
                    
                    You requested to reset your password. Click the link below:
                    
                    $resetLink
                    
                    This link will expire in 1 hour.
                    
                    If you didn't request this, please ignore this email.
                    
                    Best regards,
                    Your App Team
                """.trimIndent()
            }

            mailSender.send(message)
            logger.info { "Sent password reset email to $email" }
        } catch (e: Exception) {
            logger.error(e) { "Failed to send password reset email to $email" }
        }
    }

    @Async
    override fun sendOtpEmail(email: String, code: String) {
        try {
            val message = SimpleMailMessage().apply {
                setTo(email)
                subject = "Your Verification Code"
                text = """
                    Hello,
                    
                    Your verification code is:
                    
                    $code
                    
                    This code will expire in 10 minutes.
                    
                    If you didn't request this, please ignore this email.
                    
                    Best regards,
                    Your App Team
                """.trimIndent()
            }

            mailSender.send(message)
            logger.info { "Sent OTP email to $email" }
        } catch (e: Exception) {
            logger.error(e) { "Failed to send OTP email to $email" }
        }
    }
}