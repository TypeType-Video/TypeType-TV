package video.typetype.tv.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import video.typetype.tv.data.device.DeviceStore
import video.typetype.tv.data.device.UpdateSettings
import video.typetype.tv.data.update.AppRelease
import video.typetype.tv.data.update.AppVersion
import video.typetype.tv.data.update.ReleaseSource
import video.typetype.tv.data.update.UpdateManifest
import video.typetype.tv.ui.update.InstallResult
import video.typetype.tv.ui.update.InstalledApp
import video.typetype.tv.ui.update.UpdateController
import video.typetype.tv.ui.update.UpdateHost
import video.typetype.tv.ui.update.UpdateInstaller
import video.typetype.tv.ui.update.UpdateState
import java.io.File

class UpdatePanelTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private class MemoryStore : DeviceStore {
        override fun flag(key: String, fallback: Boolean) = fallback
        override fun putFlag(key: String, value: Boolean) = Unit
        override fun text(key: String, fallback: String) = fallback
        override fun putText(key: String, value: String) = Unit
    }

    private object Releases : ReleaseSource {
        override suspend fun releases() = listOf(
            AppRelease(AppVersion(0, 2, 0), "v0.2.0", "- See new videos at once", "apk", "manifest", apkBytes = 20_000_000),
        )

        override suspend fun manifest(release: AppRelease) = UpdateManifest(PACKAGE, "0.2.0", 2, "app.apk", "sha")
    }

    private object Installer : UpdateInstaller {
        override val packageName = PACKAGE
        override suspend fun install(apk: File, profile: File?): InstallResult = awaitCancellation()
    }

    private fun controller() = UpdateController(
        releases = Releases,
        download = { _, _, _, onProgress ->
            onProgress(0, TOTAL)
            delay(600)
            onProgress(5_000_000, TOTAL)
            awaitCancellation()
        },
        installer = Installer,
        settings = UpdateSettings(MemoryStore()),
        installed = InstalledApp(PACKAGE, "0.1.0", 1),
        apkFile = File(rule.activity.cacheDir, "update-test/update.apk"),
        scope = scope,
        automatic = false,
    )

    @After
    fun stop() = scope.cancel()

    @Test
    fun thePanelShowsBothVersionsThenTheSpeedAndCanBeCancelled() {
        val updates = controller()
        rule.setContent { UpdateHost(updates) }
        rule.runOnIdle { updates.checkNow() }
        shown("0.1.0")
        shown("0.2.0")
        focused("Download and install")
        rule.onNode(hasText("Download and install")).performClick()
        shown("25%")
        shown("second left")
        focused("Hide")
        rule.onNode(hasText("Cancel")).performClick()
        shown("Download and install")
        assertTrue(updates.state.value is UpdateState.Available)
    }

    private fun focused(text: String) = rule.waitUntil(5_000) {
        rule.onAllNodes(hasText(text) and isFocused()).fetchSemanticsNodes().isNotEmpty()
    }

    private fun shown(text: String) = rule.waitUntil(5_000) {
        rule.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    private companion object {
        const val PACKAGE = "video.typetype.tv"
        const val TOTAL = 20_000_000L
    }
}
