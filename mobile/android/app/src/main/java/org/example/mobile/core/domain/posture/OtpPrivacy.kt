package org.example.mobile.core.domain.posture

/**
 * One-time-code privacy guide. The app never reads messages or notifications: it only reads
 * the phone's own lock-screen settings and points the user to system settings to change them.
 */
enum class LockScreenContent {
    /** Notifications appear on the lock screen without their text. */
    HIDDEN,

    /** Notifications appear on the lock screen with their full text, so codes are readable. */
    SHOWN,

    /** No notifications appear on the lock screen at all. */
    NOTIFICATIONS_OFF,

    /** The setting could not be read on this phone. */
    UNKNOWN,
}

enum class OtpPrivacyLevel { PROTECTED, NEEDS_ATTENTION, UNKNOWN }

data class OtpPrivacyFacts(
    /** A PIN, pattern, password or biometric lock is set; null when it could not be read. */
    val screenLock: Boolean?,
    val lockScreenContent: LockScreenContent,
)

object OtpPrivacyRules {
    /**
     * Maps the raw `lock_screen_show_notifications` and `lock_screen_allow_private_notifications`
     * values. A missing value is UNKNOWN: the platform default is not assumed.
     */
    fun lockScreenContent(showNotifications: Int?, allowPrivate: Int?): LockScreenContent = when {
        showNotifications == null -> LockScreenContent.UNKNOWN
        showNotifications == 0 -> LockScreenContent.NOTIFICATIONS_OFF
        allowPrivate == 0 -> LockScreenContent.HIDDEN
        allowPrivate == null -> LockScreenContent.UNKNOWN
        else -> LockScreenContent.SHOWN
    }

    /**
     * Only the lock-screen part can be verified. An app lock on the messaging app is a vendor
     * feature the app cannot see, so PROTECTED never claims that the messaging app is locked.
     */
    fun level(facts: OtpPrivacyFacts): OtpPrivacyLevel = when {
        facts.screenLock == false -> OtpPrivacyLevel.NEEDS_ATTENTION
        facts.lockScreenContent == LockScreenContent.SHOWN -> OtpPrivacyLevel.NEEDS_ATTENTION
        facts.screenLock == true && facts.lockScreenContent in SAFE_CONTENT -> OtpPrivacyLevel.PROTECTED
        else -> OtpPrivacyLevel.UNKNOWN
    }

    private val SAFE_CONTENT = setOf(LockScreenContent.HIDDEN, LockScreenContent.NOTIFICATIONS_OFF)
}
