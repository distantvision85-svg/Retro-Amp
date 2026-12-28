package com.retroamp.player.data

/**
 * Client-side chat moderation, anti-spam rate limiting, and invite-only room helpers.
 */
object ChatSafetyModerator {

    val PUBLIC_LOUNGE_CODES: Set<String> = setOf(
        "#lounge", "#synthwave", "#rock", "#chill", "#vinyl"
    )

    val REPORT_REASONS: List<String> = listOf(
        "Harassment or Hate Speech",
        "Spam or Scam",
        "Inappropriate / Explicit Content",
        "Other Policy Violation"
    )

    const val MODERATION_EMAIL = "distantvision85@gmail.com"

    private val blockedTermsRegex: Regex = Regex(
        pattern = "\\b(" + listOf(
            "fuck", "fucking", "fucker", "shit", "bullshit", "bitch", "asshole",
            "bastard", "dickhead", "cunt", "slut", "whore", "faggot", "nigger",
            "nigga", "retard", "kys", "kill yourself", "nazi"
        ).joinToString("|") + ")\\b",
        option = RegexOption.IGNORE_CASE
    )

    private val recentSendTimestamps = ArrayDeque<Long>()
    private var lastSentText: String = ""
    private var lastSentAtMs: Long = 0L

    fun isPublicLounge(roomCode: String): Boolean {
        val norm = roomCode.trim().lowercase()
        return norm in PUBLIC_LOUNGE_CODES
    }

    fun filterMessage(text: String, enabled: Boolean): String {
        if (!enabled || text.isBlank()) return text
        if (text.startsWith(UltraChessEngine.CHESS_PREFIX)) return text
        return blockedTermsRegex.replace(text) { match ->
            "*".repeat(match.value.length.coerceIn(3, 8))
        }
    }

    /**
     * Returns a user-facing moderation reason if an outgoing message violates
     * anti-spam limits, or null if allowed.
     */
    fun checkOutgoingSpam(text: String, nowMs: Long = System.currentTimeMillis()): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return "Message is empty."
        if (trimmed.startsWith(UltraChessEngine.CHESS_PREFIX)) return null

        // Duplicate rapid repeat check (within 3 seconds)
        if (trimmed.equals(lastSentText, ignoreCase = true) && (nowMs - lastSentAtMs) < 3_000L) {
            return "Moderation: Please wait before repeating the same message."
        }

        // Flood check: max 5 messages per 10 seconds
        while (recentSendTimestamps.isNotEmpty() && (nowMs - recentSendTimestamps.first()) > 10_000L) {
            recentSendTimestamps.removeFirst()
        }
        if (recentSendTimestamps.size >= 5) {
            return "Moderation: Slow down — too many messages in 10 seconds."
        }

        // Excessive single-character spam check (e.g., 16+ identical chars in a row)
        if (trimmed.length >= 16) {
            var run = 1
            for (i in 1 until trimmed.length) {
                if (trimmed[i] == trimmed[i - 1]) {
                    run++
                    if (run >= 16) {
                        return "Moderation: Repeated-character spam blocked."
                    }
                } else {
                    run = 1
                }
            }
        }

        recentSendTimestamps.addLast(nowMs)
        lastSentText = trimmed
        lastSentAtMs = nowMs
        return null
    }
}
