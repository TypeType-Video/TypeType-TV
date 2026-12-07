package video.typetype.tv

import coil3.map.Mapper
import coil3.request.Options
import okhttp3.HttpUrl
import video.typetype.tv.data.InstanceUrls

// Plugin images come as paths the server signed under its API, such as /plugins/media/...: they load from the
// instance the app is connected to.
class InstancePathMapper(private val apiBase: () -> HttpUrl?) : Mapper<String, String> {
    override fun map(data: String, options: Options): String? =
        if (data.startsWith("/")) apiBase()?.let { InstanceUrls.resolve(it, data) } else null
}
