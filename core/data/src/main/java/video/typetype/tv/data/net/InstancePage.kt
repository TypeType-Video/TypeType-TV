package video.typetype.tv.data.net

import okhttp3.HttpUrl

// The instance's website, where the API lives under /api: a page the viewer opens on their phone.
fun instancePage(apiBase: HttpUrl, page: String): HttpUrl {
    val segments = apiBase.pathSegments.filter(String::isNotEmpty).let { if (it.lastOrNull() == "api") it.dropLast(1) else it }
    val builder = HttpUrl.Builder().scheme(apiBase.scheme).host(apiBase.host).port(apiBase.port)
    segments.forEach(builder::addPathSegment)
    return builder.addPathSegment(page).build()
}
