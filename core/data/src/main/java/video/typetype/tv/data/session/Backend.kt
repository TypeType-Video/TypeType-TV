package video.typetype.tv.data.session

import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import video.typetype.tv.data.api.AuthApi
import video.typetype.tv.data.api.LibraryWriteApi
import video.typetype.tv.data.api.PresenceApi
import video.typetype.tv.data.api.SabrApi
import video.typetype.tv.data.api.TypeTypeApi
import video.typetype.tv.data.dto.InstanceDto
import video.typetype.tv.data.net.ApiClient
import video.typetype.tv.data.net.HttpClients
import video.typetype.tv.data.net.ServerWatch
import video.typetype.tv.data.net.tls.PinTrust

class Backend(
    val apiBase: HttpUrl,
    val instance: InstanceDto,
    val auth: AuthApi,
    val api: TypeTypeApi,
    val library: LibraryWriteApi,
    val presence: PresenceApi,
    val sabr: SabrApi,
    val mediaHttp: OkHttpClient,
    val watch: ServerWatch,
) {
    companion object {
        fun of(apiBase: HttpUrl, instance: InstanceDto, account: AccountCredentials, pinTrust: PinTrust): Backend {
            val authed = ApiClient(apiBase, HttpClients.authenticated(apiBase.host, account.cookieJar, account, account, pinTrust))
            return Backend(
                apiBase = apiBase,
                instance = instance,
                auth = AuthApi(ApiClient(apiBase, account.plainHttp)),
                api = TypeTypeApi(authed),
                library = LibraryWriteApi(authed),
                presence = PresenceApi(authed),
                sabr = SabrApi(authed),
                mediaHttp = HttpClients.media(apiBase.host, account, account, pinTrust),
                watch = ServerWatch.health(apiBase, account.plainHttp),
            )
        }
    }
}
