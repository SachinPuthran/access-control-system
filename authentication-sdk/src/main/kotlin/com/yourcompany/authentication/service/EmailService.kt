package com.yourcompany.authentication.service

/**
 * Interface for email operations
 * Implementations can be provided in the service layer
 */
interface EmailService {
    fun sendMagicLink(email: String, link: String)
    fun sendVerificationEmail(email: String, token: String)
    fun sendPasswordResetEmail(email: String, token: String)
    fun sendOtpEmail(email: String, code: String)
}