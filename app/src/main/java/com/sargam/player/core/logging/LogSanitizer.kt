package com.sargam.player.core.logging

import java.util.regex.Pattern

/**
 * LogSanitizer prevents authentication tokens, session cookies, and sensitive hashes
 * from appearing in debug logs, crash reports, or exported diagnostics.
 */
object LogSanitizer {

    private val PATTERN_SAPISIDHASH = Pattern.compile("""(?i)\b(SAPISIDHASH\s+)[a-zA-Z0-9_\-]+""")
    private val PATTERN_BEARER = Pattern.compile("""(?i)\b(Bearer\s+)[a-zA-Z0-9_\-\.]+""")
    private val PATTERN_SENSITIVE_PAIRS = Pattern.compile("""(?i)\b(SAPISID|HSID|SSID|APISID|SID|LOGIN_INFO|__Secure-[a-zA-Z0-9_\-]+)\s*=\s*([^;\s&"']+)""")
    private val PATTERN_COOKIE_HEADER = Pattern.compile("""(?i)(cookie:\s*)([^\r\n]+)""")

    /**
     * Replaces sensitive tokens and cookie values with [REDACTED].
     */
    fun sanitize(message: String?): String {
        if (message == null) return ""
        var sanitized = message
        sanitized = PATTERN_SAPISIDHASH.matcher(sanitized).replaceAll("$1[REDACTED]")
        sanitized = PATTERN_BEARER.matcher(sanitized).replaceAll("$1[REDACTED]")
        sanitized = PATTERN_SENSITIVE_PAIRS.matcher(sanitized).replaceAll("$1=[REDACTED]")
        return sanitized
    }

    /**
     * Redacts an entire cookie string, masking every cookie value while keeping the cookie names.
     */
    fun redactCookieString(cookies: String?): String {
        if (cookies.isNullOrBlank()) return ""
        return cookies.split(";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("; ") { part ->
                val eqIdx = part.indexOf('=')
                if (eqIdx != -1) {
                    val key = part.substring(0, eqIdx)
                    "$key=[REDACTED]"
                } else {
                    "[REDACTED]"
                }
            }
    }
}
