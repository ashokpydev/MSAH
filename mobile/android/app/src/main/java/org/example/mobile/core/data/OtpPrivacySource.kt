package org.example.mobile.core.data

import android.app.KeyguardManager
import android.content.Context
import android.provider.Settings
import org.example.mobile.core.domain.posture.OtpPrivacyFacts
import org.example.mobile.core.domain.posture.OtpPrivacyRules

/**
 * Reads only the phone's own lock-screen settings. No message, notification or SMS content is
 * read, and no permission is needed. A value the platform does not expose becomes unknown.
 */
class OtpPrivacySource(context: Context) {
    private val appContext = context.applicationContext

    fun read(): OtpPrivacyFacts {
        val keyguard = appContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return OtpPrivacyFacts(
            screenLock = keyguard?.isDeviceSecure,
            lockScreenContent = OtpPrivacyRules.lockScreenContent(
                showNotifications = secureInt(SHOW_NOTIFICATIONS),
                allowPrivate = secureInt(ALLOW_PRIVATE_NOTIFICATIONS),
            ),
        )
    }

    private fun secureInt(name: String): Int? = try {
        Settings.Secure.getInt(appContext.contentResolver, name)
    } catch (_: Settings.SettingNotFoundException) {
        null
    } catch (_: SecurityException) {
        null
    }

    private companion object {
        // Platform keys behind the lock-screen notification settings; not public SDK constants.
        const val SHOW_NOTIFICATIONS = "lock_screen_show_notifications"
        const val ALLOW_PRIVATE_NOTIFICATIONS = "lock_screen_allow_private_notifications"
    }
}
