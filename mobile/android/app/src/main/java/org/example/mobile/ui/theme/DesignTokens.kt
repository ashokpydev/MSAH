package org.example.mobile.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object SecuritySpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 40.dp
}

object SecurityShapes {
    val card = 16.dp
    val featuredCard = 24.dp
    val actionCard = 16.dp
    val button = 16.dp
    val field = 12.dp
    val pill = 50.dp
}

@Immutable
data class SecuritySemanticColors(
    val aiAccent: Color,
    val success: Color,
    val warning: Color,
    val highRisk: Color,
    val critical: Color,
    val muted: Color,
    val unknown: Color,
)

val LocalSecuritySemanticColors = staticCompositionLocalOf {
    SecuritySemanticColors(
        aiAccent = Color(0xFF4F46E5),
        success = Color(0xFF15803D),
        warning = Color(0xFFB45309),
        highRisk = Color(0xFFC2410C),
        critical = Color(0xFFDC2626),
        muted = Color(0xFF64748B),
        unknown = Color(0xFF64748B),
    )
}
