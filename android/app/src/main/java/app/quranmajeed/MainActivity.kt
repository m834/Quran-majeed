package app.quranmajeed

import app.quranmajeed.reminders.Reminders
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.quranmajeed.ui.AppNavigation
import app.quranmajeed.ui.theme.QuranTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val app = application as QuranApp
        openRequest.value = intent?.getStringExtra(Reminders.EXTRA_OPEN)
        setContent {
            val settings by app.user.settings.collectAsState()
            QuranTheme(settings.accent) { AppNavigation(app, openRequest.value) { openRequest.value = null } }
        }
    }

    /** Where a tapped reminder asked to go: "continue" or "kahf". */
    private val openRequest = androidx.compose.runtime.mutableStateOf<String?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(Reminders.EXTRA_OPEN)?.let { openRequest.value = it }
    }
}
