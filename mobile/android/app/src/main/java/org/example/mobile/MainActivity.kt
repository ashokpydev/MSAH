package org.example.mobile

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.remember
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import org.example.mobile.core.data.LocaleContext
import org.example.mobile.ui.SecurityApplicationContent
import org.example.mobile.ui.state.SecurityAppViewModel
import org.example.mobile.ui.state.SecurityAppViewModelFactory
import org.example.mobile.ui.theme.SecurityTheme

class MainActivity : ComponentActivity() {
    private var sharedText by mutableStateOf("")
    private var shareEvent by mutableIntStateOf(0)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleContext.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        acceptSharedText(intent)

        setContent {
            val container = (application as SecurityApplication).container
            val factory = remember(container) { SecurityAppViewModelFactory(container) }
            val appViewModel: SecurityAppViewModel = viewModel(factory = factory)
            val state by appViewModel.uiState.collectAsStateWithLifecycle()

            SecurityTheme(state.themePreference) {
                SecurityApplicationContent(
                    state = state,
                    viewModel = appViewModel,
                    sharedText = sharedText,
                    shareEvent = shareEvent,
                    onLanguageChanged = { recreate() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        acceptSharedText(intent)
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
