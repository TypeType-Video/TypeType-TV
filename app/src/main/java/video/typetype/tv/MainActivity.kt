package video.typetype.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import video.typetype.tv.remote.RemoteStandbyService
import video.typetype.tv.ui.AppEntry
import video.typetype.tv.ui.util.ReferenceCanvas

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as TypeTypeApp).container
        setContent { ReferenceCanvas { AppEntry(container) } }
        // Every screen paints its own background; the theme one only covers the start and would be filled again each frame.
        window.setBackgroundDrawable(null)
        container.reach.start()
        // Android only lets an app on screen start the service that keeps it reachable afterwards.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                container.reach.whenClosed.collect { if (it) RemoteStandbyService.start(this@MainActivity) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as TypeTypeApp).container.reach.shown(true)
    }

    override fun onStop() {
        (application as TypeTypeApp).container.reach.shown(false)
        super.onStop()
    }
}
