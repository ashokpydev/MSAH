package org.example.mobile.ui.navigation

object SecurityRoutes {
    const val HOME = "home"
    const val PROTECTION = "protection"
    const val SCAN = "scan"
    const val ASSISTANT = "assistant"
    const val SETTINGS = "settings"
    const val ACCOUNT = "account"
    const val NOTIFICATIONS = "notifications"
    const val INCIDENTS = "incidents"
    const val FAMILY = "family"
    const val CHECK = "check"
    const val REPORT = "report"
    const val FEATURE = "feature/{featureId}"

    fun feature(featureId: String): String = "feature/$featureId"
}
