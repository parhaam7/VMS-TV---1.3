package com.example.vms.auth

import kotlin.random.Random

object AuthEngine {
    const val MAX_ATTEMPTS_BEFORE_CAPTCHA = 3
    private const val CAPTCHA_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val CAPTCHA_LENGTH = 8

    private val VALID_ACCOUNTS = listOf(
        "demo" to "m1234567",
        "admin" to "admin123",
        "operator" to "vms2026",
    )

    fun generateCaptchaCode(length: Int = CAPTCHA_LENGTH): String {
        val sb = StringBuilder(length)
        repeat(length) {
            sb.append(CAPTCHA_ALPHABET[Random.nextInt(CAPTCHA_ALPHABET.length)])
        }
        return sb.toString()
    }

    fun isCaptchaRequired(failCount: Int): Boolean = failCount >= MAX_ATTEMPTS_BEFORE_CAPTCHA

    fun validateCaptcha(input: String, expected: String): Boolean {
        return input.trim().uppercase() == expected.trim().uppercase()
    }

    fun verifyCredentials(username: String, password: String): Boolean {
        val u = username.trim().lowercase()
        val p = password
        return VALID_ACCOUNTS.any { (vu, vp) -> vu == u && vp == p }
    }
}
