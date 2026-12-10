package com.example.model

import java.security.SecureRandom

enum class PasswordStrength(val label: String, val score: Float) {
    WEAK("Lemah", 0.25f),
    MEDIUM("Sedang", 0.50f),
    STRONG("Kuat", 0.78f),
    VERY_STRONG("Sangat Kuat", 1.0f)
}

object PasswordUtils {
    private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "!@#\$%^&*-_+="
    private val secureRandom = SecureRandom()

    fun generateStrongPassword(
        length: Int = 14,
        includeUppercase: Boolean = true,
        includeDigits: Boolean = true,
        includeSymbols: Boolean = true
    ): String {
        val safeLength = length.coerceIn(8, 32)
        val requiredChars = mutableListOf<Char>()
        val pool = StringBuilder(LOWER)

        requiredChars.add(LOWER[secureRandom.nextInt(LOWER.length)])
        if (includeUppercase) {
            pool.append(UPPER)
            requiredChars.add(UPPER[secureRandom.nextInt(UPPER.length)])
        }
        if (includeDigits) {
            pool.append(DIGITS)
            requiredChars.add(DIGITS[secureRandom.nextInt(DIGITS.length)])
        }
        if (includeSymbols) {
            pool.append(SYMBOLS)
            requiredChars.add(SYMBOLS[secureRandom.nextInt(SYMBOLS.length)])
        }

        val allChars = pool.toString()
        val result = ArrayList<Char>(safeLength)
        result.addAll(requiredChars)
        while (result.size < safeLength) {
            result.add(allChars[secureRandom.nextInt(allChars.length)])
        }
        result.shuffle(secureRandom)
        return result.joinToString("")
    }

    fun evaluateStrength(password: String): PasswordStrength {
        if (password.isEmpty()) return PasswordStrength.WEAK
        var points = 0
        if (password.length >= 8) points++
        if (password.length >= 12) points++
        if (password.any { it.isLowerCase() } && password.any { it.isUpperCase() }) points++
        if (password.any { it.isDigit() }) points++
        if (password.any { !it.isLetterOrDigit() }) points++

        return when {
            points <= 1 || password.length < 6 -> PasswordStrength.WEAK
            points == 2 -> PasswordStrength.MEDIUM
            points <= 4 -> PasswordStrength.STRONG
            else -> PasswordStrength.VERY_STRONG
        }
    }

    fun maskPassword(password: String, partialVisible: Boolean = false): String {
        if (!partialVisible) {
            return "•".repeat(password.length.coerceIn(8, 14))
        }
        if (password.length <= 4) {
            return "•".repeat(password.length.coerceAtLeast(4))
        }
        val prefix = password.take(2)
        val suffix = password.takeLast(2)
        return "$prefix••••$suffix"
    }
}
