package org.example.mobile.ui

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import org.example.mobile.core.domain.incident.IncidentGuidance

/**
 * Every external launch goes through here. Callers must already have the user's
 * explicit confirmation (QR-007); nothing is opened automatically.
 */
object ExternalActions {
    /** Opens the dialler with 1930 pre-filled; the user still places the call. */
    fun dialHelpline(context: Context): Boolean =
        start(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:${IncidentGuidance.HELPLINE}")))

    fun openPortal(context: Context): Boolean = openLink(context, IncidentGuidance.PORTAL)

    fun openLink(context: Context, target: String): Boolean {
        val uri = Uri.parse(target)
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http" && scheme != "upi") return false
        return start(context, Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))
    }

    fun openSecuritySettings(context: Context): Boolean =
        start(context, Intent(Settings.ACTION_SECURITY_SETTINGS)) ||
            start(context, Intent(Settings.ACTION_SETTINGS))

    fun openSystemUpdate(context: Context): Boolean =
        start(context, Intent("android.settings.SYSTEM_UPDATE_SETTINGS")) ||
            start(context, Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))

    fun openDeveloperSettings(context: Context): Boolean =
        start(context, Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) ||
            start(context, Intent(Settings.ACTION_SETTINGS))

    /** Lock-screen notification options ("hide sensitive content"); location varies by maker. */
    fun openLockScreenSettings(context: Context): Boolean =
        start(context, Intent("android.settings.LOCK_SCREEN_SETTINGS")) ||
            start(context, Intent("android.settings.NOTIFICATION_SETTINGS")) ||
            start(context, Intent(Settings.ACTION_SETTINGS))

    /**
     * App lock is a vendor feature whose screen is not exported (for example vivo's app
     * encryption), so the main Settings page is opened and the guide tells the user what to search.
     */
    fun openAppLockSettings(context: Context): Boolean = start(context, Intent(Settings.ACTION_SETTINGS))

    fun openWifiSettings(context: Context): Boolean = start(context, Intent(Settings.ACTION_WIFI_SETTINGS))

    /** APP-010: the user removes permissions in system settings; the app cannot. */
    fun openAppSettings(context: Context, packageName: String): Boolean = start(
        context,
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
    )

    /** APP-011: Android shows its own uninstall confirmation. */
    fun requestUninstall(context: Context, packageName: String): Boolean =
        start(context, Intent(Intent.ACTION_DELETE, Uri.fromParts("package", packageName, null)))

    fun shareText(context: Context, subject: String, text: String): Boolean = start(
        context,
        Intent.createChooser(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, subject)
                .putExtra(Intent.EXTRA_TEXT, text),
            subject,
        ),
    )

    fun isCallScreeningRoleHeld(context: Context): Boolean {
        val roles = context.getSystemService(RoleManager::class.java) ?: return false
        return roles.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
            roles.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    }

    fun callScreeningRoleIntent(context: Context): Intent? {
        val roles = context.getSystemService(RoleManager::class.java) ?: return null
        if (!roles.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) return null
        return roles.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
    }

    private fun start(context: Context, intent: Intent): Boolean = try {
        if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
