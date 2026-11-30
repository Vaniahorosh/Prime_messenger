package com.messenger.prime

import android.content.SharedPreferences
import androidx.annotation.StringRes

/**
 * Утилиты для жесткой валидации ввода в приложении.
 */
object ValidationUtils {

    private val USERNAME_REGEX = Regex("^[a-zA-Z0-9_]+$")
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")
    private val NON_ALPHANUMERIC_REGEX = Regex("[^\\p{L}\\p{N}]")

    private val SKELETON_MAPPING = mapOf(
        'а' to 'a', 'б' to 'b', 'в' to 'v', 'г' to 'g', 'д' to 'd',
        'е' to 'e', 'ё' to 'e', 'ж' to 'z', 'з' to 'z', 'и' to 'i',
        'й' to 'i', 'к' to 'k', 'л' to 'l', 'м' to 'm', 'н' to 'n',
        'о' to 'o', 'п' to 'n', 'р' to 'p', 'с' to 'c', 'т' to 't',
        'у' to 'y', 'ф' to 'f', 'х' to 'x', 'ц' to 'c', 'ч' to 'c',
        'ш' to 's', 'щ' to 's', 'ы' to 'i', 'э' to 'e', 'ю' to 'u',
        'я' to 'a', 'і' to 'i', 'ј' to 'j', 'ь' to 'b', 'ъ' to 'b',
        '@' to 'a', '4' to 'a', '0' to 'o', '3' to 'e', '1' to 'i',
        '!' to 'i', '$' to 's', '5' to 's', '7' to 't', '8' to 'b',
        '|' to 'l', 'v' to 'v', 'w' to 'v'
    )

    private val restrictedKeywords = listOf(
        "prime",
        "прайм",
        "праим",
        "службаподдержки",
        "службаподдржки",
        "заметки",
        "support",
        "admin",
        "админ"
    )

    private val normalizedRestrictedKeywords = restrictedKeywords.map { keyword ->
        normalizeToSkeleton(keyword.replace(NON_ALPHANUMERIC_REGEX, ""))
    }

    /**
     * Проверяет формат электронной почты.
     */
    fun isValidEmailFormat(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 254) return false
        if (!EMAIL_REGEX.matches(trimmed)) return false
        val atIndex = trimmed.indexOf('@')
        if (atIndex <= 0 || atIndex >= trimmed.length - 1) return false
        val local = trimmed.substring(0, atIndex)
        val domain = trimmed.substring(atIndex + 1)
        if (local.length > 64 || local.startsWith(".") || local.endsWith(".") || local.contains("..")) return false
        if (domain.startsWith(".") || domain.endsWith(".") || domain.startsWith("-") || domain.endsWith("-") || domain.contains("..")) return false
        return true
    }

    /**
     * Полная валидация электронной почты с проверкой формата и уникальности на устройстве.
     */
    fun validateEmail(
        email: String,
        sharedPrefs: SharedPreferences? = null,
        excludeAccountId: String? = null
    ): String? {
        val trimmed = email.trim()
        if (trimmed.isEmpty()) {
            return msg(R.string.validation_email_empty, "Введите адрес электронной почты.")
        }
        if (trimmed.length > 254) {
            return msg(R.string.validation_email_long, "Адрес электронной почты слишком длинный (максимум 254 символа).")
        }
        if (!isValidEmailFormat(trimmed)) {
            return msg(R.string.validation_email_invalid, "Введите корректный адрес электронной почты (например, name@example.com).")
        }
        if (sharedPrefs != null && AccountManager.isEmailTaken(sharedPrefs, trimmed, excludeAccountId)) {
            return msg(R.string.validation_email_taken, "Эта почта уже привязана к другому профилю на данном устройстве.")
        }
        return null
    }

    /**
     * Проверяет формат юзернейма: только латиница, цифры и подчеркивание.
     */
    fun isValidUsernameFormat(text: String): Boolean {
        return USERNAME_REGEX.matches(text)
    }

    @Deprecated("Use isValidUsernameFormat instead", ReplaceWith("isValidUsernameFormat(text)"))
    fun isValidLoginFormat(text: String): Boolean = isValidUsernameFormat(text)

    private fun msg(@StringRes resId: Int, fallback: String): String {
        return try {
            PrimeApplication.appContext?.let { PrimeLocaleManager.getString(it, resId) } ?: fallback
        } catch (_: Throwable) {
            fallback
        }
    }

    /**
     * Полная валидация юзернейма с учетом формата, длины, спецслов и уникальности.
     */
    fun validateUsername(
        username: String,
        sharedPrefs: SharedPreferences? = null,
        excludeAccountId: String? = null
    ): String? {
        val trimmed = username.trim().removePrefix("@").trim()
        if (trimmed.isEmpty()) return msg(R.string.validation_login_empty, "Юзернейм не может быть пустым. Пожалуйста, придумайте уникальное имя пользователя.")
        if (trimmed.length < 3) return msg(R.string.validation_login_short, "Слишком короткий юзернейм (минимум 3 символа). Добавьте ещё несколько букв или цифр.")
        if (trimmed.length > 25) return msg(R.string.validation_login_long, "Слишком длинный юзернейм (максимум 25 символов). Постарайтесь сделать его короче.")
        if (!isValidUsernameFormat(trimmed)) return msg(R.string.validation_login_chars, "В юзернейме допускаются только латинские буквы (a-z, A-Z), цифры (0-9) и знак подчёркивания (_). Пробелы и кириллица запрещены.")
        if (isRestricted(trimmed)) return msg(R.string.validation_login_reserved, "Этот юзернейм зарезервирован системой. Пожалуйста, выберите другой.")
        if (sharedPrefs != null && AccountManager.isUsernameTaken(sharedPrefs, trimmed, excludeAccountId)) {
            return msg(R.string.validation_login_taken, "Этот юзернейм уже занят другим профилем на данном устройстве. Попробуйте добавить цифры или изменить имя.")
        }
        return null
    }

    @Deprecated("Use validateUsername instead", ReplaceWith("validateUsername(login, sharedPrefs, currentLogin)"))
    fun validateLogin(login: String, sharedPrefs: SharedPreferences? = null, currentLogin: String? = null): String? {
        return validateUsername(login, sharedPrefs, currentLogin)
    }

    /**
     * Валидация отображаемого имени пользователя (до 32 символов).
     */
    fun validateName(name: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return msg(R.string.validation_name_empty, "Имя не может быть пустым. Как к вам обращаться?")
        if (trimmed.length < 2) return msg(R.string.validation_name_short, "Имя должно содержать минимум 2 символа.")
        if (trimmed.length > 32) return msg(R.string.validation_name_long, "Имя слишком длинное (максимум 32 символа).")
        if (isRestricted(trimmed)) return msg(R.string.validation_name_reserved, "Это имя защищено системой. Выберите другое.")
        return null
    }

    /**
     * Валидация пароля (от 8 до 32 символов).
     */
    fun validatePassword(password: String): String? {
        if (password.isEmpty()) return msg(R.string.validation_password_empty, "Пароль не может быть пустым.")
        if (password.length < 8) return msg(R.string.validation_password_short, "Пароль слишком короткий (минимум 8 символов). Для безопасности используйте более длинный пароль.")
        if (password.length > 32) return msg(R.string.validation_password_long, "Пароль слишком длинный (максимум 32 символа).")
        return null
    }

    const val MAX_STATUS_LENGTH = 140

    fun validateStatus(status: String): String? {
        val trimmed = status.trim()
        if (trimmed.length > MAX_STATUS_LENGTH) {
            return msg(R.string.validation_status_long, "Статус слишком длинный (максимум 140 символов).")
        }
        return null
    }

    /**
     * Возвращает конкретную причину ошибки валидации или null, если текст корректен (совместимость).
     */
    fun getValidationError(text: String, isUsername: Boolean): String? {
        return if (isUsername) validateUsername(text) else validateName(text)
    }

    /**
     * Глубокая проверка на наличие запрещенных фраз с учетом подмены букв и шума.
     */
    fun isRestricted(text: String?): Boolean {
        if (text.isNullOrBlank()) return false

        val lower = text.lowercase()
        val skeleton = normalizeToSkeleton(lower).replace(NON_ALPHANUMERIC_REGEX, "")
        val baseClean = lower.replace(NON_ALPHANUMERIC_REGEX, "")

        return normalizedRestrictedKeywords.any { normalizedKeyword ->
            skeleton.contains(normalizedKeyword) || baseClean.contains(normalizedKeyword)
        }
    }

    /**
     * Переводит текст в "скелетный" вид, заменяя все похожие символы на один базовый.
     */
    private fun normalizeToSkeleton(input: String): String {
        val sb = StringBuilder(input.length)
        for (char in input) {
            sb.append(SKELETON_MAPPING[char] ?: char)
        }
        return sb.toString()
    }
}
