package org.example.mobile

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.remember
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import org.example.mobile.core.data.LocaleContext
import org.example.mobile.core.domain.ThemePreference
import org.example.mobile.core.domain.push.PushIntents
import org.example.mobile.ui.SecurityApplicationContent
import org.example.mobile.ui.state.SecurityAppViewModel
import org.example.mobile.ui.state.AccountViewModel
import org.example.mobile.ui.state.AccountViewModelFactory
import org.example.mobile.ui.state.SecurityAppViewModelFactory
import org.example.mobile.ui.theme.SecurityTheme

class MainActivity : ComponentActivity() {
    private var sharedText by mutableStateOf("")
    private var shareEvent by mutableIntStateOf(0)
    private var openAlertsEvent by mutableIntStateOf(0)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleContext.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        acceptSharedText(intent)
        acceptAlertTap(intent)

        setContent {
            val container = (application as SecurityApplication).container
            val factory = remember(container) { SecurityAppViewModelFactory(container) }
            val appViewModel: SecurityAppViewModel = viewModel(factory = factory)
            val accountFactory = remember(container) { AccountViewModelFactory(container) }
            val accountViewModel: AccountViewModel = viewModel(factory = accountFactory)
            val state by appViewModel.uiState.collectAsStateWithLifecycle()
            val darkTheme = when (state.themePreference) {
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }
            // System bar icons follow the app's theme choice, not only the phone's setting;
            // otherwise a dark app theme on a light phone shows dark icons on a dark bar.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { darkTheme },
                )
                onDispose {}
            }

            SecurityTheme(state.themePreference) {
                SecurityApplicationContent(
                    state = state,
                    viewModel = appViewModel,
                    accountViewModel = accountViewModel,
                    sharedText = sharedText,
                    shareEvent = shareEvent,
                    openAlertsEvent = openAlertsEvent,
                    onLanguageChanged = { recreate() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        acceptSharedText(intent)
        acceptAlertTap(intent)
    }

    /** A tapped alert notification opens the alerts inbox. The extra carries no data. */
    private fun acceptAlertTap(intent: Intent?) {
        if (intent?.getBooleanExtra(PushIntents.EXTRA_OPEN_ALERTS, false) == true) {
            intent.removeExtra(PushIntents.EXTRA_OPEN_ALERTS)
            openAlertsEvent += 1
        }
    }

    private fun acceptSharedText(intent: Intent?) {
        val text = when (intent?.action) {
            Intent.ACTION_SEND -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            else -> null
        }
        if (!text.isNullOrBlank()) {
            sharedText = text
            shareEvent += 1
        }
    }

}

// The scrims androidx.activity uses by default for three-button navigation bars.
private val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
