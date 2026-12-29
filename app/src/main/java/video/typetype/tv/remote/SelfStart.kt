package video.typetype.tv.remote

import android.app.Activity
import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log

// Since Android 10 a closed app may only open itself when it is allowed to draw over the others.
class SelfStart(private val context: Context) {
    val allowed: Boolean get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(context)

    // Android's own settings give and take the permission away, also while the app is closed.
    fun watch(changed: () -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        context.getSystemService(AppOpsManager::class.java)
            .startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, context.packageName) { _, _ -> changed() }
    }

    fun open() {
        context.packageManager.getLeanbackLaunchIntentForPackage(context.packageName)?.let(context::startActivity)
    }

    fun ask(from: Activity) {
        val own = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", context.packageName, null))
        for (screen in listOf(own, Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION), Intent(Settings.ACTION_SETTINGS))) {
            try {
                return from.startActivity(screen)
            } catch (missing: ActivityNotFoundException) {
                Log.w("SelfStart", "No ${screen.action} on this TV", missing)
            }
        }
    }
}
