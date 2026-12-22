package app.quranmajeed.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.quranmajeed.ui.LocalApp
import kotlinx.coroutines.delay

/** Counts time on a reading screen while it is in front, in 15-second steps. */
@Composable
fun TrackReadingTime() {
    val app = LocalApp.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(15_000)
                app.reading.addSeconds(15)
            }
        }
    }
}
