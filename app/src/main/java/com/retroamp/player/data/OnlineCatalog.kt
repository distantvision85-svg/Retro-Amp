package com.retroamp.player.data

import android.util.Xml
import com.retroamp.player.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class CatalogItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val streamUrl: String,
    val isLiveRadio: Boolean,
    val isVideo: Boolean = false,
    val badge: String = ""
)

data class CatalogCollection(
    val id: String,
    val title: String,
    val subtitle: String,
    val sourceType: String, // "archive" or "podcast"
    val feedOrArchiveId: String
)

object OnlineCatalog {

    private val USER_AGENT = "Retro-Amp/${BuildConfig.VERSION_NAME} (Android)"
    private const val MAX_HTTP_BYTES = 4 * 1024 * 1024 // 4 MB safety cap

    private val radioMirrors = listOf(
        "https://de1.api.radio-browser.info",
        "https://at1.api.radio-browser.info",
        "https://nl1.api.radio-browser.info"
    )

    val featuredRadioStations: List<CatalogItem> = listOf(
        CatalogItem(
            id = "radio:npr-news-live",
            title = "NPR Program Stream (News)",
            subtitle = "Public Radio / World News • MP3",
            streamUrl = "https://npr-ice.streamguys1.com/live.mp3",
            isLiveRadio = true,
            badge = "NEWS"
        ),
        CatalogItem(
            id = "radio:somafm-groovesalad",
            title = "SomaFM Groove Salad",
            subtitle = "Ambient / Downtempo • 128k MP3",
            streamUrl = "https://ice1.somafm.com/groovesalad-128-mp3",
            isLiveRadio = true,
            badge = "128k"
        ),
        CatalogItem(
            id = "radio:somafm-defcon",
            title = "SomaFM DEF CON Radio",
            subtitle = "Electronic / Hacker • 128k MP3",
            streamUrl = "https://ice1.somafm.com/defcon-128-mp3",
            isLiveRadio = true,
            badge = "128k"
        ),
        CatalogItem(
            id = "radio:somafm-indiepop",
            title = "SomaFM Indie Pop Rocks!",
            subtitle = "Indie / Alternative • 128k MP3",
            streamUrl = "https://ice1.somafm.com/indiepop-128-mp3",
            isLiveRadio = true,
            badge = "128k"
        ),
        CatalogItem(
            id = "radio:somafm-metal",
            title = "SomaFM Metal Detector",
            subtitle = "Heavy Metal • 128k MP3",
            streamUrl = "https://ice1.somafm.com/metal-128-mp3",
            isLiveRadio = true,
            badge = "128k"
        ),
        CatalogItem(
            id = "radio:somafm-secretagent",
            title = "SomaFM Secret Agent",
            subtitle = "Lounge / Spy Jazz • 128k MP3",
            streamUrl = "https://ice1.somafm.com/secretagent-128-mp3",
            isLiveRadio = true,
            badge = "128k"
        ),
        CatalogItem(
            id = "radio:somafm-spacestation",
            title = "SomaFM Space Station Soma",
            subtitle = "Space Ambient • 128k MP3",
            streamUrl = "https://ice1.somafm.com/spacestation-128-mp3",
            isLiveRadio = true,
            badge = "128k"
        ),
        CatalogItem(
            id = "radio:somafm-lush",
            title = "SomaFM Lush",
            subtitle = "Chill / Vocals • 128k MP3",
            streamUrl = "https://ice1.somafm.com/lush-128-mp3",
            isLiveRadio = true,
            badge = "128k"
        )
    )

    fun searchRadio(query: String, tag: String = "", countryCode: String = ""): List<CatalogItem> {
        val cleanQuery = query.trim()
        val cleanTag = tag.trim()
        val cleanCountry = countryCode.trim()

        if (cleanQuery.isBlank() && cleanTag.isBlank() && cleanCountry.isBlank()) {
            return featuredRadioStations
        }

        val params = buildList {
            add("limit=35")
            add("hidebroken=true")
            add("order=clickcount")
            add("reverse=true")
            if (cleanQuery.isNotBlank()) add("name=${enc(cleanQuery)}")
            if (cleanTag.isNotBlank()) add("tag=${enc(cleanTag)}")
            if (cleanCountry.isNotBlank()) add("countrycode=${enc(cleanCountry)}")
        }.joinToString("&")

        var rawJson: String? = null
        for (mirror in radioMirrors) {
            rawJson = httpGet("$mirror/json/stations/search?$params")
            if (!rawJson.isNullOrBlank()) break
        }
        if (rawJson.isNullOrBlank()) return emptyList()

        return try {
            val arr = JSONArray(rawJson)
            val seen = HashSet<String>()
            val out = mutableListOf<CatalogItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val url = obj.optString("url_resolved").ifBlank { obj.optString("url") }.trim()
                if (!url.startsWith("https://") && !url.startsWith("http://")) continue
                if (!seen.add(url)) continue

                val name = obj.optString("name").trim().ifBlank { "Unnamed Station" }
                val codec = obj.optString("codec").trim().uppercase().ifBlank { "MP3" }
                val bitrate = obj.optInt("bitrate", 0)
                val country = obj.optString("countrycode").trim().uppercase()
                val tags = obj.optString("tags").split(",").take(2).joinToString(" / ") { it.trim() }.trim()

                val badge = if (bitrate > 0) "${bitrate}k" else codec
                val subParts = listOfNotNull(
                    tags.takeIf { it.isNotBlank() },
                    country.takeIf { it.isNotBlank() },
                    if (bitrate > 0) "${bitrate}k $codec" else codec
                )
                out.add(
                    CatalogItem(
                        id = "radio:$url",
                        title = name,
                        subtitle = subParts.joinToString(" • "),
                        streamUrl = url,
                        isLiveRadio = true,
                        badge = badge
                    )
                )
                if (out.size >= 25) break
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun searchArchive(query: String, presetFilter: String = "collection:etree"): List<CatalogCollection> {
        val cleanQuery = query.trim().replace("\"", "")
        val lucene = when {
            cleanQuery.isNotBlank() && presetFilter.isNotBlank() ->
                "($presetFilter) AND ($cleanQuery)"
            cleanQuery.isNotBlank() ->
                "(mediatype:audio OR mediatype:movies) AND ($cleanQuery)"
            presetFilter.isNotBlank() -> presetFilter
            else -> "collection:etree"
        }

        val url = "https://archive.org/advancedsearch.php?q=${enc(lucene)}" +
            "&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=mediatype" +
            "&sort[]=downloads+desc&rows=25&page=1&output=json"
        val raw = httpGet(url) ?: return emptyList()

        return try {
            val docs = JSONObject(raw).optJSONObject("response")?.optJSONArray("docs") ?: return emptyList()
            val out = mutableListOf<CatalogCollection>()
            for (i in 0 until docs.length()) {
                val doc = docs.optJSONObject(i) ?: continue
                val id = doc.optString("identifier").trim()
                if (id.isBlank()) continue
                val title = doc.optString("title").trim().ifBlank { id }
                val creator = doc.optString("creator").trim().ifBlank { "Internet Archive" }
                val mediaType = doc.optString("mediatype").trim().uppercase()
                out.add(
                    CatalogCollection(
                        id = "archive:$id",
                        title = title,
                        subtitle = "$creator • $mediaType",
                        sourceType = "archive",
                        feedOrArchiveId = id
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun fetchArchiveTracks(identifier: String): List<CatalogItem> {
        val raw = httpGet("https://archive.org/metadata/${enc(identifier)}") ?: return emptyList()
        return try {
            val root = JSONObject(raw)
            val meta = root.optJSONObject("metadata")
            val creator = meta?.optString("creator")?.trim().orEmpty().ifBlank { identifier }
            val files = root.optJSONArray("files") ?: return emptyList()

            val out = mutableListOf<CatalogItem>()
            for (i in 0 until files.length()) {
                val f = files.optJSONObject(i) ?: continue
                val name = f.optString("name").trim()
                if (name.isBlank()) continue
                val lower = name.lowercase()
                val isAudio = lower.endsWith(".mp3") || lower.endsWith(".m4a") ||
                    lower.endsWith(".ogg") || lower.endsWith(".flac")
                val isVideo = lower.endsWith(".mp4")
                if (!isAudio && !isVideo) continue
                if (lower.contains("_64kb") || lower.contains(".ia.mp4")) continue

                val trackTitle = f.optString("title").trim()
                    .ifBlank { name.substringAfterLast("/").substringBeforeLast(".") }
                val lengthRaw = f.optString("length").trim()
                val formatLabel = name.substringAfterLast(".").uppercase()
                val encodedPath = name.split("/").joinToString("/") { seg ->
                    URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
                }
                val directUrl = "https://archive.org/download/$identifier/$encodedPath"
                val sub = buildList {
                    add(creator)
                    if (lengthRaw.isNotBlank()) add(formatDurationLabel(lengthRaw))
                    add(formatLabel)
                }.joinToString(" • ")

                out.add(
                    CatalogItem(
                        id = "archive_file:$directUrl",
                        title = trackTitle,
                        subtitle = sub,
                        streamUrl = directUrl,
                        isLiveRadio = false,
                        isVideo = isVideo,
                        badge = if (isVideo) "MP4" else formatLabel
                    )
                )
                if (out.size >= 40) break
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun searchPodcasts(query: String): List<CatalogCollection> {
        val term = query.trim().ifBlank { "music history" }
        val url = "https://itunes.apple.com/search?media=podcast&limit=25&term=${enc(term)}"
        val raw = httpGet(url) ?: return emptyList()

        return try {
            val results = JSONObject(raw).optJSONArray("results") ?: return emptyList()
            val out = mutableListOf<CatalogCollection>()
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val feedUrl = obj.optString("feedUrl").trim()
                if (!feedUrl.startsWith("http://") && !feedUrl.startsWith("https://")) continue
                val title = obj.optString("collectionName").trim().ifBlank { "Podcast" }
                val artist = obj.optString("artistName").trim().ifBlank { "Podcast" }
                val genre = obj.optString("primaryGenreName").trim()
                val sub = listOf(artist, genre).filter { it.isNotBlank() }.joinToString(" • ")
                out.add(
                    CatalogCollection(
                        id = "podcast:$feedUrl",
                        title = title,
                        subtitle = sub,
                        sourceType = "podcast",
                        feedOrArchiveId = feedUrl
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    private class CappedInputStream(
        input: InputStream,
        private val maxBytes: Int
    ) : FilterInputStream(input) {
        private var readSoFar = 0
        override fun read(): Int {
            if (readSoFar >= maxBytes) return -1
            val b = super.read()
            if (b >= 0) readSoFar++
            return b
        }
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val rem = maxBytes - readSoFar
            if (rem <= 0) return -1
            val n = super.read(b, off, len.coerceAtMost(rem))
            if (n > 0) readSoFar += n
            return n
        }
    }

    private fun openHttpConnection(urlString: String): HttpURLConnection? {
        var currentUrl = urlString
        for (hop in 0 until 5) {
            var conn: HttpURLConnection? = null
            try {
                val parsed = URL(currentUrl)
                if (parsed.protocol != "http" && parsed.protocol != "https") return null
                conn = (parsed.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 15000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", USER_AGENT)
                }
                val code = conn.responseCode
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    val loc = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (loc == null) return null
                    val nextUrl = URL(parsed, loc)
                    if (nextUrl.protocol != "http" && nextUrl.protocol != "https") return null
                    currentUrl = nextUrl.toString()
                    continue
                }
                if (code !in 200..299) {
                    conn.disconnect()
                    return null
                }
                return conn
            } catch (_: Exception) {
                conn?.disconnect()
                return null
            }
        }
        return null
    }

    fun fetchPodcastEpisodes(feedUrl: String, showTitle: String): List<CatalogItem> {
        val conn = openHttpConnection(feedUrl) ?: return emptyList()
        return try {
            conn.inputStream.use { rawIn ->
                val parser = Xml.newPullParser()
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                parser.setInput(CappedInputStream(rawIn, MAX_HTTP_BYTES), "UTF-8")

            val out = mutableListOf<CatalogItem>()
            var inItem = false
            var title = ""
            var enclosureUrl = ""
            var enclosureType = ""
            var duration = ""
            var currentTag = ""
            val titleBuf = StringBuilder()
            val durationBuf = StringBuilder()

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT && out.size < 30) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name.lowercase()
                        currentTag = tag
                        if (tag == "item") {
                            inItem = true
                            title = ""
                            enclosureUrl = ""
                            enclosureType = ""
                            duration = ""
                            titleBuf.setLength(0)
                            durationBuf.setLength(0)
                        } else if (inItem && tag == "title" && title.isBlank()) {
                            titleBuf.setLength(0)
                        } else if (inItem && (tag == "itunes:duration" || tag == "duration") && duration.isBlank()) {
                            durationBuf.setLength(0)
                        } else if (inItem && tag == "enclosure") {
                            val u = parser.getAttributeValue(null, "url")?.trim().orEmpty()
                            val t = parser.getAttributeValue(null, "type")?.trim().orEmpty()
                            if (u.startsWith("http://") || u.startsWith("https://")) {
                                enclosureUrl = u
                                enclosureType = t
                            }
                        }
                    }
                    XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                        if (inItem) {
                            val text = parser.text.orEmpty()
                            when (currentTag) {
                                "title" -> if (title.isBlank()) titleBuf.append(text)
                                "itunes:duration", "duration" -> if (duration.isBlank()) durationBuf.append(text)
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val tag = parser.name.lowercase()
                        if (inItem && tag == "title" && title.isBlank()) {
                            title = titleBuf.toString().trim()
                        } else if (inItem && (tag == "itunes:duration" || tag == "duration") && duration.isBlank()) {
                            duration = durationBuf.toString().trim()
                        } else if (tag == "item" && inItem) {
                            if (enclosureUrl.isNotBlank()) {
                                val epTitle = title.ifBlank { "Episode ${out.size + 1}" }
                                val isVid = enclosureType.startsWith("video/") ||
                                    enclosureUrl.substringBefore("?").lowercase().endsWith(".mp4")
                                val durText = if (duration.isNotBlank()) formatDurationLabel(duration) else ""
                                val sub = listOf(showTitle, durText).filter { it.isNotBlank() }.joinToString(" • ")
                                out.add(
                                    CatalogItem(
                                        id = "pod_ep:$enclosureUrl",
                                        title = epTitle,
                                        subtitle = sub,
                                        streamUrl = enclosureUrl,
                                        isLiveRadio = false,
                                        isVideo = isVid,
                                        badge = if (isVid) "MP4" else "POD"
                                    )
                                )
                            }
                            inItem = false
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
            out
            }
        } catch (_: Exception) {
            emptyList()
        } finally {
            conn.disconnect()
        }
    }

    private fun formatDurationLabel(raw: String): String {
        if (raw.contains(":")) return raw
        val secs = raw.toDoubleOrNull()?.toInt() ?: return raw
        val m = secs / 60
        val s = secs % 60
        return "%d:%02d".format(m, s)
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun httpGet(urlString: String): String? {
        val conn = openHttpConnection(urlString) ?: return null
        return try {
            conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val r = input.read(buf)
                    if (r <= 0) break
                    total += r
                    if (total > MAX_HTTP_BYTES) break
                    out.write(buf, 0, r)
                }
                out.toString("UTF-8")
            }
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }
}
