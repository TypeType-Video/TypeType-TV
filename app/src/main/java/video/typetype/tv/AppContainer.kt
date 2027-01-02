package video.typetype.tv

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.provider.Settings
import androidx.core.content.pm.PackageInfoCompat
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import video.typetype.tv.data.ContentRepository
import video.typetype.tv.data.PresenceReport
import video.typetype.tv.data.device.AccountSettings
import video.typetype.tv.data.device.CodecSettings
import video.typetype.tv.data.device.InterfaceSettings
import video.typetype.tv.data.device.PerformanceSettings
import video.typetype.tv.data.device.PreferencesDeviceStore
import video.typetype.tv.data.device.RemoteIdentity
import video.typetype.tv.data.device.HomeServices
import video.typetype.tv.data.device.LiveServices
import video.typetype.tv.data.device.ScreensaverSettings
import video.typetype.tv.data.device.UpdateSettings
import video.typetype.tv.data.dto.UserProfileDto
import video.typetype.tv.data.net.AndroidConnectivity
import video.typetype.tv.data.net.Connectivity
import video.typetype.tv.data.net.HttpClients
import video.typetype.tv.data.net.LazySecretStore
import video.typetype.tv.data.net.TinkSecretStore
import video.typetype.tv.data.remote.AndroidTextProvider
import video.typetype.tv.data.remote.RemoteContentRepository
import video.typetype.tv.data.remote.RemotePresence
import video.typetype.tv.data.remote.RemoteSettings
import video.typetype.tv.data.remote.RemoteTwitchRepository
import video.typetype.tv.data.remote.RemoteUserSettings
import video.typetype.tv.data.session.Backend
import video.typetype.tv.data.session.DeviceProfileStore
import video.typetype.tv.data.session.SessionManager
import video.typetype.tv.data.session.StreamAccess
import video.typetype.tv.data.update.ReleaseFeed
import video.typetype.tv.data.update.UpdateDownloader
import video.typetype.tv.playback.CodecSupport
import video.typetype.tv.playback.DecoderFailures
import video.typetype.tv.playback.DeviceCodecSupport
import video.typetype.tv.playback.DeviceScreenHeight
import video.typetype.tv.playback.LearnedCodecSupport
import video.typetype.tv.playback.MeasuredSpeed
import video.typetype.tv.playback.MediaBandwidth
import video.typetype.tv.playback.mimeType
import video.typetype.tv.playback.PlaybackProvider
import video.typetype.tv.playback.RoutingPlaybackProvider
import video.typetype.tv.playback.ScreenHeight
import video.typetype.tv.remote.RemoteReach
import video.typetype.tv.ui.update.InstalledApp
import video.typetype.tv.ui.update.SessionUpdateInstaller
import video.typetype.tv.ui.update.UpdateController
import java.io.File

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val texts = AndroidTextProvider(appContext)
    private val secrets = LazySecretStore { TinkSecretStore(appContext) }
    val session: SessionManager = SessionManager(secrets) { accountSettings.askAtLaunch }
    val connectivity: Connectivity = AndroidConnectivity(appContext)
    val appVersion: String by lazy {
        appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName.orEmpty()
    }

    private val deviceProfile by lazy { DeviceProfileStore(appContext, appVersion) }
    val performance by lazy { PerformanceSettings(PreferencesDeviceStore(appContext)) }
    val updateSettings by lazy { UpdateSettings(PreferencesDeviceStore(appContext, PreferencesDeviceStore.UPDATES)) }
    private val codecSettings by lazy { CodecSettings(PreferencesDeviceStore(appContext)) }
    val screensaver by lazy { ScreensaverSettings(PreferencesDeviceStore(appContext)) }
    val interfaceSettings by lazy { InterfaceSettings(PreferencesDeviceStore(appContext)) }
    private val accountSettings by lazy { AccountSettings(PreferencesDeviceStore(appContext), session.accounts) }
    val homeServices by lazy { HomeServices(PreferencesDeviceStore(appContext)) }
    val liveServices by lazy { LiveServices(PreferencesDeviceStore(appContext)) }
    val remoteIdentity by lazy {
        RemoteIdentity(PreferencesDeviceStore(appContext)) {
            Settings.Global.getString(appContext.contentResolver, Settings.Global.DEVICE_NAME) ?: Build.MODEL
        }
    }

    val reach by lazy { RemoteReach(appContext, session, remoteIdentity) }
    val asksAtLaunch: Boolean get() = accountSettings.askAtLaunch

    fun warmUp() {
        Thread({ secrets.warmUp() }, "secrets-warmup").start()
    }

    // One account's view of the server: the repository and the players share its settings and how streams are asked.
    fun services(backend: Backend, profile: UserProfileDto): SignedInServices {
        val userSettings = RemoteUserSettings(backend.api)
        val access = StreamAccess(backend.instance.guestAllowed, userSettings::allowListOnly)
        return SignedInServices(
            repository(backend, profile, userSettings, access),
            playback(backend, access),
        )
    }

    private fun repository(
        backend: Backend,
        profile: UserProfileDto,
        userSettings: RemoteUserSettings,
        access: StreamAccess,
    ): ContentRepository = RemoteContentRepository(
        api = backend.api,
        library = backend.library,
        apiBase = backend.apiBase,
        settingsSource = RemoteSettings(
            instance = backend.instance,
            apiBase = backend.apiBase,
            isGuest = profile.isGuest,
            appVersion = appVersion,
            pinnedCertificate = session.trustedCertificate()?.takeIf { it.host.equals(backend.apiBase.host, true) }?.sha256,
            texts = texts,
        ),
        texts = texts,
        presence = RemotePresence(
            api = backend.presence,
            device = deviceProfile.profile(),
            enabled = !profile.isGuest,
        ).also { it.report(PresenceReport.Online) },
        watch = backend.watch,
        userSettings = userSettings,
        access = access,
        deviceSections = listOf(performance, interfaceSettings, screensaver, remoteIdentity, reach.standby, updateSettings, codecSettings, accountSettings),
        recommenderOffered = backend.instance.recommender.let { it.installed && it.enabled },
        twitch = RemoteTwitchRepository(backend.api.twitch, backend.apiBase, backend.instance.twitch.enabled),
    )

    private val codecs: CodecSupport by lazy { deviceCodecs() }

    @OptIn(UnstableApi::class)
    @androidx.annotation.OptIn(UnstableApi::class)
    private fun playback(backend: Backend, access: StreamAccess): PlaybackProvider =
        RoutingPlaybackProvider(
            backend,
            codecs,
            access,
            decoderFailures,
            preference = { codecSettings.current.value.mimeType() },
            online = { connectivity.online.value },
            speed = bandwidth,
            screen = screenHeight,
        )

    private val bandwidth: MeasuredSpeed by lazy { MediaBandwidth(appContext) }

    private val screenHeight: ScreenHeight by lazy { deviceScreenHeight() }

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun deviceScreenHeight(): ScreenHeight = DeviceScreenHeight(appContext)

    @OptIn(UnstableApi::class)
    @androidx.annotation.OptIn(UnstableApi::class)
    private fun deviceCodecs(): CodecSupport = LearnedCodecSupport(DeviceCodecSupport(appContext), decoderFailures)

    val updates by lazy {
        val info = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        val http = HttpClients.updates()
        val feed = ReleaseFeed(http)
        UpdateController(
            releases = feed,
            download = UpdateDownloader(http),
            installer = SessionUpdateInstaller(appContext),
            settings = updateSettings,
            installed = InstalledApp(appContext.packageName, info.versionName.orEmpty(), PackageInfoCompat.getLongVersionCode(info)),
            apkFile = File(appContext.cacheDir, "update/TypeType-TV.apk"),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            automatic = appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0,
        )
    }

    val decoderFailures by lazy { DecoderFailures(PreferencesDeviceStore(appContext, PreferencesDeviceStore.DECODERS)) }
}

class SignedInServices(val repository: ContentRepository, val playback: PlaybackProvider)
