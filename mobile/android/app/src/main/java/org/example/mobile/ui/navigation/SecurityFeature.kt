package org.example.mobile.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Message
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material.icons.outlined.Report
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.ui.graphics.vector.ImageVector
import org.example.mobile.R

enum class FeatureGroup(@StringRes val title: Int) {
    COMMUNICATION(R.string.category_communication),
    FINANCIAL(R.string.category_financial),
    DEVICE(R.string.category_device),
    APPLICATION(R.string.category_application),
    NETWORK(R.string.category_network),
    PRIVACY(R.string.category_privacy),
}

enum class FeatureAvailability(
    @StringRes val label: Int,
    val tone: FeatureTone,
) {
    LOCAL_PREVIEW(R.string.state_local_preview, FeatureTone.NEUTRAL),
    NOT_ASSESSED(R.string.state_not_assessed, FeatureTone.WARNING),
    NOT_CONFIGURED(R.string.state_not_configured, FeatureTone.WARNING),
    NOT_IMPLEMENTED(R.string.state_not_implemented, FeatureTone.WARNING),
    NOT_SUPPORTED(R.string.state_not_supported, FeatureTone.WARNING),
    NOT_CONNECTED(R.string.state_not_connected, FeatureTone.WARNING),
}

enum class FeatureTone {
    NEUTRAL,
    WARNING,
}

enum class SecurityFeature(
    val routeId: String,
    val group: FeatureGroup,
    @StringRes val title: Int,
    @StringRes val description: Int,
    val availability: FeatureAvailability,
    val icon: ImageVector,
) {
    CALL(
        "call",
        FeatureGroup.COMMUNICATION,
        R.string.feature_call,
        R.string.feature_call_description,
        FeatureAvailability.NOT_IMPLEMENTED,
        Icons.Outlined.Phone,
    ),
    MESSAGE(
        "message",
        FeatureGroup.COMMUNICATION,
        R.string.feature_message,
        R.string.feature_message_description,
        FeatureAvailability.LOCAL_PREVIEW,
        Icons.Outlined.Message,
    ),
    URL(
        "url",
        FeatureGroup.COMMUNICATION,
        R.string.feature_url,
        R.string.feature_url_description,
        FeatureAvailability.LOCAL_PREVIEW,
        Icons.Outlined.Link,
    ),
    QR_UPI(
        "qr-upi",
        FeatureGroup.FINANCIAL,
        R.string.feature_qr,
        R.string.feature_qr_description,
        FeatureAvailability.NOT_IMPLEMENTED,
        Icons.Outlined.QrCode,
    ),
    FINANCIAL(
        "financial",
        FeatureGroup.FINANCIAL,
        R.string.feature_financial,
        R.string.feature_financial_description,
        FeatureAvailability.NOT_CONNECTED,
        Icons.Outlined.AccountBalance,
    ),
    APPLICATIONS(
        "applications",
        FeatureGroup.APPLICATION,
        R.string.feature_app,
        R.string.feature_app_description,
        FeatureAvailability.NOT_SUPPORTED,
        Icons.Outlined.Apps,
    ),
    DEVICE(
        "device",
        FeatureGroup.DEVICE,
        R.string.feature_device,
        R.string.feature_device_description,
        FeatureAvailability.NOT_ASSESSED,
        Icons.Outlined.Smartphone,
    ),
    NETWORK(
        "network",
        FeatureGroup.NETWORK,
        R.string.feature_network,
        R.string.feature_network_description,
        FeatureAvailability.NOT_ASSESSED,
        Icons.Outlined.Wifi,
    ),
    PRIVACY(
        "privacy",
        FeatureGroup.PRIVACY,
        R.string.feature_privacy,
        R.string.feature_privacy_description,
        FeatureAvailability.LOCAL_PREVIEW,
        Icons.Outlined.Lock,
    ),
    INCIDENTS(
        "incidents",
        FeatureGroup.PRIVACY,
        R.string.feature_incidents,
        R.string.feature_incidents_description,
        FeatureAvailability.NOT_CONNECTED,
        Icons.Outlined.Report,
    ),
    FAMILY(
        "family",
        FeatureGroup.PRIVACY,
        R.string.feature_family,
        R.string.feature_family_description,
        FeatureAvailability.NOT_CONNECTED,
        Icons.Outlined.People,
    ),
    NOTIFICATIONS(
        "notifications",
        FeatureGroup.PRIVACY,
        R.string.feature_notifications,
        R.string.feature_notifications_description,
        FeatureAvailability.NOT_CONNECTED,
        Icons.Outlined.Notifications,
    );

    companion object {
        fun fromRouteId(value: String?): SecurityFeature? =
            entries.firstOrNull { it.routeId == value }
    }
}
