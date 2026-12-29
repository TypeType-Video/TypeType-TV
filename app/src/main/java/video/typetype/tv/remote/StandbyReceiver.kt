package video.typetype.tv.remote

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import video.typetype.tv.TypeTypeApp

// The TV was restarted, or the app was updated while closed.
class StandbyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val container = (context.applicationContext as TypeTypeApp).container
        if (container.reach.standby.current.value) RemoteStandbyService.start(context)
    }
}
