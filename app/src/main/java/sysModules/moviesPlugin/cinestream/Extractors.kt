package sysModules.moviesPlugin.cinestream

// Cloudstream Core, Network, Utils, & Logging
import com.nextgen.movieplugin.Log
import com.nextgen.movieplugin.*
import com.nextgen.movieplugin.utils.*
import com.nextgen.movieplugin.network.WebViewResolver
import com.nextgen.movieplugin.utils.*
import com.nextgen.movieplugin.utils.getAndUnpack
import com.nextgen.movieplugin.utils.M3u8Helper.Companion.generateM3u8
import com.nextgen.movieplugin.utils.AppUtils.toJson
import com.nextgen.movieplugin.utils.AppUtils.parseJson

import com.nextgen.movieplugin.extractors.VidHidePro
import com.nextgen.movieplugin.extractors.DoodLaExtractor
import com.nextgen.movieplugin.extractors.VidStack
import com.nextgen.movieplugin.extractors.ByseSX

import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType

// Network (OkHttp & Java Net)
import java.net.URI

// JSON Parsing (Jackson, Org)
import com.fasterxml.jackson.annotation.JsonProperty
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

// Java IO
import java.io.IOException

import java.security.MessageDigest
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import java.security.SecureRandom
import javax.crypto.Cipher



import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class Streameeeeee : Videostr() {
    override var name = "Streameeeeee"
    override var mainUrl = "https://streameeeeee.site"
}

open class Videostr : ExtractorApi() {
    override val name = "Videostr"
    override val mainUrl = "https://videostr.net"
    override val requiresReferer = false

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val mainHeaders = mapOf(
            "User-Agent" to USER_AGENT,
            "Accept" to "*/*",
            "Accept-Language" to "en-US,en;q=0.5",
            "Accept-Encoding" to "gzip, deflate, br, zstd",
            "Origin" to mainUrl,
            "Referer" to "$mainUrl/",
            "Connection" to "keep-alive",
            "Pragma" to "no-cache",
            "Cache-Control" to "no-cache"
        )

        val headers = mapOf(
            "Accept" to "*/*",
            "X-Requested-With" to "XMLHttpRequest",
            "Referer" to "$mainUrl/",
            "User-Agent" to USER_AGENT
        )

        val response = app.get(url, headers = headers)
        val document = response.document
        val htmlResponse = response.text

        val videoTag = document.selectFirst("[id$=\"-player\"]") ?: return
        val fileId = videoTag.attr("data-id")
        if (fileId.isEmpty()) return

        val tripleRegex = Regex("""\b([a-zA-Z0-9]{16})\b.*?\b([a-zA-Z0-9]{16})\b.*?\b([a-zA-Z0-9]{16})\b""", RegexOption.DOT_MATCHES_ALL)
        val singleRegex = Regex("""\b[a-zA-Z0-9]{48}\b""")

        val tripleMatch = tripleRegex.find(htmlResponse)
        val singleMatch = singleRegex.find(htmlResponse)

        val nonce = if (tripleMatch != null) {
            tripleMatch.groupValues[1] + tripleMatch.groupValues[2] + tripleMatch.groupValues[3]
        } else {
            singleMatch?.value ?: return
        }

        val apiUrl = "$mainUrl/embed-1/v3/e-1/getSources?id=$fileId&_k=$nonce"
        val jsonResponse = app.get(apiUrl, headers = headers).text

        val rootObj = JSONObject(jsonResponse)
        val sourcesArray = rootObj.optJSONArray("sources") ?: return

        if (sourcesArray.length() == 0) return

        val m3u8 =  sourcesArray.optJSONObject(0)?.optString("file") ?: return

        M3u8Helper.generateM3u8(name, m3u8, mainUrl, headers = mainHeaders)
            .forEach(callback)
    }
}

class Gofile : ExtractorApi() {
    override val name = "Gofile"
    override val mainUrl = "https://gofile.io"
    override val requiresReferer = false
    private val mainApi = "https://api.gofile.io"
    private val browserLanguage = "en-GB"
    private val secret = "12af056dacea0b"
    private val userAgent = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Safari/537.36"

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        Log.d(name, "url: $url")

        val id = Regex("/(?:\\?c=|d/)([\\da-zA-Z-]+)").find(url)?.groupValues?.get(1) ?: return

        val defaultHeaders = mapOf(
            "User-Agent" to userAgent,
            "Referer" to "$mainUrl/",
            "Origin" to mainUrl

        )

        val token = app.post("$mainApi/accounts", headers = defaultHeaders)
            .parsedSafe<AccountResponse>()?.data?.token ?: return

        Log.d(name, "token: ***")

        val hashedToken = generateWebsiteToken(userAgent, token)

        Log.d(name, "hashedToken: $hashedToken")

        val headers = mapOf(
            "Referer" to "$mainUrl/",
            "User-Agent" to userAgent,
            "Authorization" to "Bearer $token",
            "X-BL" to browserLanguage,
            "X-Website-Token" to hashedToken
        )

        val parsedResponse = app.get(
            "$mainApi/contents/$id?page=1&pageSize=100&sortField=name&sortDirection=1",
            headers = headers
        ).parsedSafe<GofileResponse>()

        Log.d(name, "parsedResponse: $parsedResponse")

        val childrenMap = parsedResponse?.data?.children ?: return
        for ((_, file) in childrenMap) {
            if (file.link.isNullOrEmpty() || file.type != "file") continue
            val fileName = file.name ?: ""
            val size = file.size ?: 0L
            val formattedSize = formatBytes(size)
            callback.invoke(
                newExtractorLink(
                    "Gofile",
                    "[Gofile] $fileName [$formattedSize]",
                    file.link,
                    ExtractorLinkType.VIDEO
                ) {
                    this.quality = getQuality(fileName)
                    this.headers = mapOf("Cookie" to "accountToken=$token")
                }
            )
        }
    }

    private fun generateWebsiteToken(userAgent: String, accountToken: String): String {
        val timeSlot = System.currentTimeMillis() / 1000 / 14400
        val raw = "$userAgent::$browserLanguage::$accountToken::$timeSlot::$secret"
        return sha256(raw)
    }

    private fun getQuality(str: String?): Int {
        return Regex("(\\d{3,4})[pP]").find(str ?: "")?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: Qualities.Unknown.value
    }

    private fun sha256(input: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024L * 1024 * 1024 -> "%.2f MB".format(bytes.toDouble() / (1024 * 1024))
            else -> "%.2f GB".format(bytes.toDouble() / (1024 * 1024 * 1024))
        }
    }

    data class AccountResponse(
        @param:JsonProperty("data") val data: AccountData? = null
    )
    data class AccountData(
        @param:JsonProperty("token") val token: String? = null
    )
    data class GofileResponse(
        @param:JsonProperty("data") val data: GofileData? = null
    )
    data class GofileData(
        @param:JsonProperty("children") val children: Map<String, GofileFile>? = null
    )
    data class GofileFile(
        @param:JsonProperty("type") val type: String? = null,
        @param:JsonProperty("name") val name: String? = null,
        @param:JsonProperty("link") val link: String? = null,
        @param:JsonProperty("size") val size: Long? = 0L
    )
}

class Wootly : ExtractorApi() {
    override var name = "Wootly"
    override var mainUrl = "https://www.wootly.ch"
    override val requiresReferer = true

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val iframe = app.get(url).document.selectFirst("iframe")?.attr("src") ?: return

        val iframeHtml = app.post(
            iframe,
            headers = mapOf("Referer" to url),
            data = mapOf("qdfx" to "1")
        ).text

        val vdRegex = Regex("""var\s+vd\s*=\s*["']([^"']+)["']""")
        val tkRegex = Regex("""tk\s*=\s*["']([^"']+)["']""")

        val vd = vdRegex.find(iframeHtml)?.groupValues?.get(1)
        val tk = tkRegex.find(iframeHtml)?.groupValues?.get(1)

        if (vd.isNullOrBlank() || tk.isNullOrBlank()) {
            return
        }

        val streamUrl = app.get(
            "https://web.wootly.ch/grabm?t=$tk&id=$vd",
            headers = mapOf("Referer" to iframe)
        ).text.trim()

        if (streamUrl.isBlank() || !streamUrl.startsWith("http")) return

        callback.invoke(
            newExtractorLink(
                this.name,
                this.name,
                url = streamUrl,
                type = ExtractorLinkType.VIDEO,
            ) {
                this.referer = referer ?: ""
            }
        )
    }
}

class GDLink : GDFlix() {
    override var mainUrl = "https://gdlink.*"
}

class GDFlixApp: GDFlix() {
    override var mainUrl = "https://new.gdflix.*"
}

class GdFlix1: GDFlix() {
    override var mainUrl = "https://new1.gdflix.*"
}

class GdFlix2: GDFlix() {
    override var mainUrl = "https://*.gdflix.*"
}

class GDFlixNet : GDFlix() {
    override var mainUrl = "https://new18.gdflix.*"
}

open class GDFlix : ExtractorApi() {
    override val name = "GDFlix"
    override val mainUrl = "https://gdflix.*"
    override val requiresReferer = false

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        var baseUrl = getBaseUrl(url)
        val latestBaseUrl = getLatestBaseUrl(baseUrl, "gdflix")

        var newUrl = url

        if(baseUrl != latestBaseUrl) {
            newUrl = url.replace(baseUrl, latestBaseUrl)
            baseUrl = latestBaseUrl
        }

        val document = app.get(newUrl).document
        val fileName = document.select("ul > li.list-group-item:contains(Name)").text()
            .substringAfter("Name : ").orEmpty()
        val fileSize = document.select("ul > li.list-group-item:contains(Size)").text()
            .substringAfter("Size : ").orEmpty()
        val quality = getIndexQuality(fileName)

        suspend fun myCallback(link: String, server: String = "") {
            callback.invoke(
                newExtractorLink(
                    "${name}${server}",
                    "${name}${server} ${fileName}[${fileSize}]",
                    link,
                    ExtractorLinkType.VIDEO
                ) {
                    this.quality = quality
                }
            )
        }


        document.select("div.text-center a").safeAmap { anchor ->
            val text = anchor.select("a").text()
            val link = anchor.attr("href")

            when {
                text.contains("FSL V2") -> { myCallback(link, "[FSL V2]") }

                text.contains("DIRECT DL") -> { myCallback(link, "[Direct]") }

                text.contains("DIRECT SERVER") -> { myCallback(link, "[Direct]") }

                text.contains("CLOUD DOWNLOAD [R2]") -> { myCallback(link, "[Cloud]") }

                text.contains("GD Index") -> {
                    val cfLink = baseUrl + link
                    val cfTypes = listOf(1, 2)

                    cfTypes.safeAmap { cfType ->
                        app.get(cfLink + "?type=$cfType")
                        .document
                        .select("a.btn-success")
                        .safeAmap {
                            val source = it.attr("href")
                            myCallback(source, "[CF]")
                        }
                    }
                }

                text.contains("FAST CLOUD") -> {

                    val dlink = app.get(baseUrl + link)
                        .document
                        .select("div.card-body a")
                        .attr("href")
                    if(dlink == "") return@safeAmap
                    myCallback(dlink, "[FAST CLOUD]")
                }

                link.contains("pixeldra") -> {
                    val baseUrlLink = getBaseUrl(link)
                    val finalURL = if (link.contains("download", true)) link
                    else "$baseUrlLink/api/file/${link.substringAfterLast("/")}?download"
                    myCallback(finalURL, "[Pixeldrain]")
                }

                Settings.allowDownloadLinks && text.contains("Instant DL") -> {
                    try {
                        val instantLink = app.get(link, allowRedirects = false)
                            .headers["location"]?.substringAfter("url=").orEmpty()
                        myCallback(instantLink, "[Instant Download]")

                    } catch (e: Exception) {
                        Log.d("Instant DL", e.toString())
                    }
                }

                text.contains("GoFile") -> {
                    try {
                        app.get(link).document
                            .select(".row .row a").safeAmap { gofileAnchor ->
                                val link = gofileAnchor.attr("href")
                                if (link.contains("gofile")) {
                                    loadExtractor(link, "", subtitleCallback, callback)
                                }
                            }
                    } catch (e: Exception) {
                        Log.d("Gofile", e.toString())
                    }
                }

                else -> {
                    Log.d("Error", "No Server matched")
                }
            }
        }
    }
}

open class fastdlserver : ExtractorApi() {
    override val name = "fastdlserver"
    override var mainUrl = "https://fastdlserver.*"
    override val requiresReferer = false

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val location = app.get(url, allowRedirects = false).headers["location"]
        if (location != null) {
            loadExtractor(location, "", subtitleCallback, callback)
        }
    }
}

class Linksmod : ExtractorApi() {
    override val name = "Linksmod"
    override var mainUrl = "https://linksmod.*"
    override val requiresReferer = false

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val document = app.get(url).document

        document.select("div .view-well > a").safeAmap {
            val link = it.attr("href")
            loadExtractor(link, "", subtitleCallback, callback)
        }
    }
}

open class Hubdrive : ExtractorApi() {
    override val name = "Hubdrive"
    override val mainUrl = "https://hubdrive.*"
    override val requiresReferer = false

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val href = app.get(url).document.select(".btn.btn-primary.btn-user.btn-success1.m-1").attr("href")
        loadExtractor(href, "", subtitleCallback, callback)
    }
}

class Driveseed : Driveleech() {
    override val name: String = "Driveseed"
    override val mainUrl: String = "https://driveseed.*"
}

open class Driveleech : ExtractorApi() {
    override val name: String = "Driveleech"
    override val mainUrl: String = "https://driveleech.*"
    override val requiresReferer = false

    private suspend fun CFType(url: String): List<String> {
        val types = listOf("1", "2")
        val downloadLinks = mutableListOf<String>()

        types.map { t ->
            val document = app.get(url + "?type=$t").document
            val links = document.select("a.btn-success").mapNotNull { it.attr("href") }
            downloadLinks.addAll(links)
        }
        return downloadLinks
    }

    private suspend fun resumeCloudLink(baseUrl: String, url: String): String? {
        val resumeCloudUrl = baseUrl + url
        val document = app.get(resumeCloudUrl).document
        val link = document.selectFirst("a.btn-success")?.attr("href")
        return link
    }

    private suspend fun resumeBot(url : String): String {
        val resumeBotResponse = app.get(url)
        val resumeBotDoc = resumeBotResponse.document.toString()
        val ssid = resumeBotResponse.cookies["PHPSESSID"]
        val resumeBotToken = Regex("formData\\.append\\('token', '([a-f0-9]+)'\\)").find(resumeBotDoc)?.groups?.get(1)?.value
        val resumeBotPath = Regex("fetch\\('/download\\?id=([a-zA-Z0-9/+]+)'").find(resumeBotDoc)?.groups?.get(1)?.value
        val resumeBotBaseUrl = url.split("/download")[0]
        val jsonResponse = app.post(
            resumeBotBaseUrl + "/download?id=" + resumeBotPath,
            data = mapOf("token" to "$resumeBotToken"),
            headers = mapOf(
                "Accept" to "*/*",
                "Origin" to resumeBotBaseUrl,
                "Sec-Fetch-Site" to "same-origin"
            ),
            cookies = mapOf("PHPSESSID" to "$ssid"),
            referer = url
        ).text
        val jsonObject = JSONObject(jsonResponse)
        val link = jsonObject.getString("url")
        return link
    }

    private suspend fun instantLink(finallink: String): String? {
        val link = app.get(finallink, allowRedirects = false).headers["location"]
        return link?.substringAfter("?url=")
    }

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val baseUrl = getBaseUrl(url)
        val document = if(url.contains("r?key=")) {
            val temp = app.get(url).document.selectFirst("script")?.data()?.substringAfter("replace(\"")?.substringBefore("\")") ?: ""
            app.get(baseUrl + temp).document
        }
        else {
            app.get(url).document
        }

        val fileName = document.select("ul > li.list-group-item:contains(Name)").text().substringAfter("Name : ")
        val fileSize = document.select("ul > li.list-group-item:contains(Size)").text().substringAfter("Size : ")
        val quality = getIndexQuality(fileName)

        suspend fun myCallback(link: String, server: String = "") {
            callback.invoke(
                newExtractorLink(
                    "${name}${server}",
                    "${name}${server} ${fileName}[${fileSize}]",
                    link,
                    ExtractorLinkType.VIDEO
                ) {
                    this.quality = quality
                }
            )
        }

        document.select("div.text-center > a").safeAmap { element ->
            val text = element.text()
            val href = element.attr("href")

            when {

                text.contains("Cloud Download") -> { myCallback(href, "[Cloud]") }

                Settings.allowDownloadLinks && text.contains("Instant Download") -> {
                    try{
                        val instant = instantLink(href) ?: return@safeAmap
                        myCallback(instant, "[Instant(Download)]")
                    } catch (e: Exception) {
                        Log.d("Error:", e.toString())
                    }
                }

                text.contains("Resume Worker Bot") -> {
                    try{
                        val resumeLink = resumeBot(href)
                        myCallback(resumeLink, "[ResumeBot]")
                    } catch (e: Exception) {
                        Log.d("Error:", e.toString())
                    }

                }

                text.contains("Direct Links") -> {
                    try {
                        val link = baseUrl + href
                        CFType(link).forEach {
                            myCallback(it, "[CF]")
                        }
                    } catch (e: Exception) {
                        Log.d("Error:", e.toString())
                    }
                }

                text.contains("Resume Cloud") -> {
                    try {
                        val resumeCloud = resumeCloudLink(baseUrl, href) ?: return@safeAmap
                        myCallback(resumeCloud, "[ResumeCloud]")
                    } catch (e: Exception) {
                        Log.d("Error:", e.toString())
                    }
                }

                text.contains("gofile") -> {
                    loadExtractor(href, "", subtitleCallback, callback)
                }

                else -> {
                    Log.d("Error", "No Server matched")
                }
            }
        }
    }
}

class Howblogs : ExtractorApi() {
    override val name: String = "Howblogs"
    override val mainUrl: String = "https://howblogs.*"
    override val requiresReferer = false

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        app.get(url).document.select("div.center_it a").safeAmap {
            loadExtractor(it.attr("href"), referer, subtitleCallback, callback)
        }
    }
}

class VCloud : HubCloud() {
    override val name: String = "V-Cloud"
    override val mainUrl: String = "https://vcloud.*"
}

open class HubCloud : ExtractorApi() {
    override val name: String = "Hub-Cloud"
    override val mainUrl: String = "https://hubcloud.*"
    override val requiresReferer = false

    fun extractPxlUrl(html: String): String? {
        val regex = Regex("""var\s+pxl\s*=\s*["']([^"']+)["']""")
        return regex.find(html)?.groupValues?.get(1)
    }

    fun extractDoubleAtob(html: String): String? {
        val regex = Regex("""var\s+url\s*=\s*atob\s*\(\s*atob\s*\(\s*['"]([^'"]+)['"]\s*\)\s*\)""")
        return regex.find(html)?.groupValues?.get(1)?.let { base64Decode(base64Decode(it)) }
    }

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        var baseUrl = getBaseUrl(url)

        val latestBaseUrl = if(url.contains("hubcloud")) {
            getLatestBaseUrl(baseUrl, "hubcloud")
        } else {
            getLatestBaseUrl(baseUrl, "vcloud")
        }

        var newUrl = url

        if(baseUrl != latestBaseUrl) {
            newUrl = url.replace(baseUrl, latestBaseUrl)
            baseUrl = latestBaseUrl
        }

        val doc = app.get(newUrl).document

        var link = if(newUrl.contains("/video/")) {
            doc.selectFirst("div.vd > center > a") ?. attr("href") ?: ""
        }
        else {
            val scriptTag = doc.selectFirst("script:containsData(url)")?.toString() ?: ""

            if(newUrl.contains("vcloud")) {
                extractDoubleAtob(scriptTag) ?: ""
            } else {
                Regex("var url = '([^']*)'").find(scriptTag) ?. groupValues ?. get(1) ?: ""
            }
        }

        if(!link.startsWith("https://")) link = baseUrl + link

        val document = app.get(link).document
        val header = document.select("div.card-header").text()
        val size = document.select("i#size").text()
        val quality = getIndexQuality(header)

        suspend fun myCallback( link: String, server: String = "") {
            callback.invoke(
                newExtractorLink(
                    "${name}${server}",
                    "${name}${server} ${header}[${size}]",
                    link,
                    ExtractorLinkType.VIDEO
                ) {
                    this.quality = quality
                }
            )
        }

        document.select("h2 a.btn").safeAmap {
            val link = it.attr("href")
            val text = it.text()

            if (text.contains("FSL Server")) myCallback(link, "[FSL Server]")
            else if (text.contains("FSLv2")) myCallback(link, "[FSLv2 Server]")
            else if (text.contains("Mega Server")) myCallback(link, "[Mega Server]")
            else if (text.contains("Download File")) myCallback(link)
            else if (link.contains("pixeldra")) {
                val pixelLink = extractPxlUrl(document.toString()) ?: return@safeAmap
                val baseUrlLink = getBaseUrl(pixelLink)
                val finalURL = if (pixelLink.contains("download", true)) pixelLink
                else "$baseUrlLink/api/file/${pixelLink.substringAfterLast("/")}?download"
                myCallback(finalURL, "[Pixeldrain]")
            }
            else if (Settings.allowDownloadLinks && text.contains("Server : 10Gbps")) {
                var redirectUrl = resolveFinalUrl(link) ?: return@safeAmap
                if(redirectUrl.contains("link=")) redirectUrl = redirectUrl.substringAfter("link=")
                myCallback(redirectUrl, "[Download]")
            }
            else if (text.contains("Buzz Server")) {
                val baseBuzzUrl = getBaseUrl(link)
                val redirectUrl = app.get(link).document.selectFirst(".download-btn")?.attr("href") ?: return@safeAmap
                myCallback(baseBuzzUrl + redirectUrl, "[Buzz Server]")
            }
            else if (text.contains("Gofile")) loadExtractor(link, "", subtitleCallback, callback)
            else { Log.d("Error", "No Server matched") }
        }
    }
}

class FlixCloud : ExtractorApi() {
    override val name = "FlixCloud"
    override val mainUrl = "https://flixcloud.cc"
    override val requiresReferer = false

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit,
    ) {
        val headers = mapOf("Referer" to "$mainUrl/")
        val res = app.get(url, headers = headers).document

        val script = res.selectFirst("script:containsData(video_id)")
            ?.data()
            ?: return

        val start = script.indexOf("data:{")
        if (start == -1) return

        val from = script.indexOf('{', start)

        var depth = 0
        var end = -1

        for (i in from until script.length) {
            when (script[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) {
                        end = i
                        break
                    }
                }
            }
        }

        if (end == -1) return

        val rawData = script.substring(from, end + 1).toJson()
        val data = JSONObject(
            rawData.replace(
                Regex("""([{,]\s*)([A-Za-z0-9_]+)(\s*:)"""),
                "$1\"$2\"$3"
            )
        )

        data.optJSONArray("subtitles")?.let { subtitles ->
            for (i in 0 until subtitles.length()) {
                subtitles.optJSONObject(i)?.run {
                    subtitleCallback.invoke(
                        newSubtitleFile(
                            getLanguage(optString("language")) ?: optString("language"),
                            optString("url")
                        )
                    )
                }
            }
        }

        data.remove("subtitles")

        Log.d("FlixCloud", "Data to decrypt: $data")

        val resolvedRes = app.post(
            "$multiDecryptAPI/dec-flixcloud?type=token",
            requestBody = JSONObject().put("data", data)
                .toString()
                .toRequestBody("application/json".toMediaType()),
            timeout = 10000L
        )

        val resolvedJson = JSONObject(resolvedRes.text)

        Log.d("FlixCloud", "resolved json: $resolvedJson")

        val resolved = resolvedRes
            .parsedSafe<ResolvedReAnime>()
            ?.result ?: return

        val tokenResponse = app.get(
            "$mainUrl/api/m3u8/${resolved.token}",
            headers = mapOf(
                "User-Agent" to USER_AGENT,
                "Referer" to "$mainUrl/"
            )
        )

        Log.d("FlixCloud", "Token response: ${tokenResponse.text}")

        val decryptBody = JSONObject()
            .put(
                "data", JSONObject()
                    .put("context", resolvedJson.getJSONObject("result").getJSONObject("context"))
                    .put("stream_response", JSONObject(tokenResponse.text))
            ).toString()

        val decrypted = app.post(
            "$multiDecryptAPI/dec-flixcloud?type=stream",
            requestBody = decryptBody.toRequestBody("application/json".toMediaType()),
            timeout = 10000L
        ).parsedSafe<ReAnimeStream>()?.result ?: return

        val videoHeaders = mapOf(
            "accept" to "*/*",
            "accept-language" to "en-GB,en-US;q=0.9,en;q=0.8",
            "dnt" to "1",
            "origin" to mainUrl,
            "priority" to "u=1, i",
            "referer" to "$mainUrl/",
            "sec-ch-ua" to "\"Not)A;Brand\";v=\"8\", \"Chromium\";v=\"138\"",
            "sec-ch-ua-mobile" to "?0",
            "sec-ch-ua-platform" to "\"Linux\"",
            "sec-fetch-dest" to "empty",
            "sec-fetch-mode" to "cors",
            "sec-fetch-site" to "same-site",
            "sec-gpc" to "1",
            "user-agent" to "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Safari/537.36"
        )

        Log.d("FlixCloud", "Decrypted: ${decrypted}")

        val stream = decrypted.stream

        val wPayload = decrypted.context.wPayload

        val parseManifest = "$multiDecryptAPI/parse-flixcloud?url=$stream&w_payload=$wPayload"

        Log.d("FlixCloud", "parseManifest: ${parseManifest}")

        // val manifestResponse = app.get(
        //     parseManifest,
        //     referer = "$mainUrl/"
        // ).text


        callback.invoke(
            newExtractorLink(
                name,
                name,
                parseManifest,
                ExtractorLinkType.M3U8
            ) {
                this.headers = videoHeaders
                this.quality = Qualities.P1080.value
            }
        )

    }
}

class Embedload : Asianload() {
    override val name = "Embedload"
    override val mainUrl = "https://embedload.cfd"
    override val requiresReferer = false
}

open class Asianload : ExtractorApi() {
    override val name = "Asianload"
    override val mainUrl = "https://asianload.cfd"
    override val requiresReferer = false

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val document = app.get(url).document
        val script = document.selectFirst("div#player + script")?.html() ?: return
        val unpacked = JsUnpacker(script).unpack() ?: return

        val allBase64Links = mutableListOf<String>()

        val base64Regex = Regex("""window\.atob\("([^"]+)"\)""")

        base64Regex.findAll(unpacked).forEach { match ->
            val base64EncodedUrl = match.groupValues[1]
            allBase64Links.add(base64EncodedUrl)
        }


        for (base64EncodedUrl in allBase64Links) {
            val decodedLink = base64Decode(base64EncodedUrl)

            if (decodedLink.contains(".mp4")) {
                callback(
                    newExtractorLink(
                        name = "AsianLoad (mp4)",
                        source = "AsianLoad",
                        url = decodedLink,
                        type = ExtractorLinkType.VIDEO
                    ){
                        this.referer = url
                        this.quality = Qualities.Unknown.value
                    }
                )
            } else if (decodedLink.contains(".m3u8")) {
                callback(
                    newExtractorLink(
                        name = "AsianLoad (m3u8)",
                        source = "AsianLoad",
                        url = decodedLink,
                        type = ExtractorLinkType.M3U8
                    ){
                        this.referer = url
                        this.quality = Qualities.Unknown.value
                    }
                )
            }
            else {
                Log.d("AsianLoad", "Decoded link is not a valid video URL: $decodedLink")
            }
        }
    }
}

//Animedao

class Vivibebe: VibePlayer() {
    override val mainUrl = "https://vivibebe.site"
}

class Bibiemb: VibePlayer() {
    override val mainUrl = "https://bibiemb.xyz"
}

open class VibePlayer : ExtractorApi() {
    override val name = "VibePlayer"
    override val mainUrl = "https://vibeplayer.site"
    override val requiresReferer = true

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val response = app.get(url, referer = referer).text

        val videoUrl = Regex("""const\s+src\s*=\s*["']([^"']+)["']""")
            .find(response)
            ?.groups
            ?.get(1)
            ?.value
            ?: return

        M3u8Helper.generateM3u8(
            name,
            videoUrl,
            "$mainUrl/",
        ).forEach(callback)
    }
}

class Playmogo: DoodLaExtractor() {
    override var mainUrl = "https://playmogo.com"
}

class Otakuvid: VidHidePro() {
    override var mainUrl = "https://otakuvid.online"
}

class Otakuhg: VidHidePro() {
    override var mainUrl = "https://otakuhg.site"
}

open class PpzjYoutube : ExtractorApi() {
    override val name = "PpzjYoutube"
    override val mainUrl = "https://if9.ppzj-youtube.cfd"
    override val requiresReferer = true
    private val apiUrl = "https://api-play-270325.ppzj-youtube.cfd/api/tp1rd/playiframe"

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        val TAG = "PpzjYoutube"
        try {
            val domain = URI(url).let { "${it.scheme}://${it.host}" }
            val headers = mapOf(
                "User-Agent"       to USER_AGENT,
                "Referer"          to domain,
                "X-Requested-With" to "XMLHttpRequest",
                "Content-Type"     to "application/x-www-form-urlencoded"
            )

            val html = app.get(url, headers = headers).text
            val matches = Regex("""const\s*id(?:User|file)_enc\s*=\s*"([^"]+)"""").findAll(html).map { it.groupValues[1] }.toList()
            val encryptedFileId = matches[0]
            val encryptedUserId = matches[1]
            val fileId = decryptHexAES(encryptedFileId, "jcLycoRJT6OWjoWspgLMOZwS3aSS0lEn")
            val userId = decryptHexAES(encryptedUserId, "PZZ3J3LDbLT0GY7qSA5wW5vchqgpO36O")
            val payload = buildPayloadJson(fileId, userId, referer ?: "https://m4uhd.vip")

            val encryptedPayload = encryptHexAES(
                payload,
                "vlVbUQhkOhoSfyteyzGeeDzU0BHoeTyZ"
            )

            val signatureInput = encryptedPayload + "KRWN3AdgmxEMcd2vLN1ju9qKe8Feco5h"
            val signature = md5(signatureInput)
            val response = app.post(
                apiUrl,
                headers = headers,
                data = mapOf("data" to "$encryptedPayload|$signature")
            ).parsedSafe<Map<String, Any>>() ?: return

            val encryptedVideo = (response["data"] as? String)?.substringBefore("|")

            if (encryptedVideo == null) {
                Log.e(TAG, "ERROR: No 'data' field in response or data is null")
                Log.d(TAG, "Response keys: ${response.keys}")
                return
            }

            val videoUrl = decryptHexAES(
                encryptedVideo,
                "oJwmvmVBajMaRCTklxbfjavpQO7SZpsL"
            )

            generateM3u8(
                name,
                videoUrl,
                domain,
                Qualities.P1080.value
            ).forEach(callback)

        } catch (e: Exception) {
            Log.e(TAG, "==================== ERROR ====================")
            Log.e(TAG, "Exception occurred: ${e.message}")
            Log.e(TAG, "Exception: ${e.stackTraceToString()}")
        }
    }

    private fun buildPayloadJson(
        fileId: String,
        userId: String,
        domain: String
    ): String {

        val payload =
            """
        {
          "idfile":"$fileId",
          "iduser":"$userId",
          "domain_play":"$domain",
          "platform":"Linux armv81",
          "hlsSupport":true,
          "jwplayer":{
            "Browser":{
              "androidNative":false,
              "chrome":true,
              "edge":false,
              "facebook":false,
              "firefox":false,
              "ie":false,
              "msie":false,
              "safari":false,
              "version":{
                "version":"137.0.0.0",
                "major":137,
                "minor":0
              }
            },
            "OS":{
              "android":true,
              "iOS":false,
              "mobile":true,
              "mac":false,
              "iPad":false,
              "iPhone":false,
              "windows":false,
              "tizen":false,
              "tizenApp":false,
              "version":{
                "version":"10",
                "major":10,
                "minor":null
              }
            },
            "Features":{
              "iframe":false,
              "passiveEvents":true,
              "backgroundLoading":true
            }
          }
        }
        """.trimIndent()
                .replace("\n", "")
                .replace("  ", "")


        return payload
    }

    private fun encryptHexAES(plaintext: String, password: String): String {
        val salt = ByteArray(8).apply { SecureRandom().nextBytes(this) }
        val keyIv = deriveKeyIv(password.toByteArray(), salt)

        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding").also {
            it.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(keyIv.first, "AES"),
                IvParameterSpec(keyIv.second)
            )
        }

        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val result = "Salted__".toByteArray() + salt + encrypted
        return result.toHex()
    }

    private fun decryptHexAES(hex: String, password: String): String {
        val bytes = hex.hexToBytes()
        val salt = bytes.copyOfRange(8, 16)
        val ciphertext = bytes.copyOfRange(16, bytes.size)
        val keyIv = deriveKeyIv(password.toByteArray(), salt)

        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding").also {
            it.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(keyIv.first, "AES"),
                IvParameterSpec(keyIv.second)
            )
        }

        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    private fun deriveKeyIv(password: ByteArray, salt: ByteArray): Pair<ByteArray, ByteArray> {
        val md5 = MessageDigest.getInstance("MD5")
        val keyIv = ByteArray(48)
        var prev = ByteArray(0)
        var generated = 0

        while (generated < 48) {
            md5.reset()
            md5.update(prev)
            md5.update(password)
            md5.update(salt)
            prev = md5.digest()
            System.arraycopy(prev, 0, keyIv, generated, prev.size)
            generated += prev.size
        }

        return Pair(
            keyIv.copyOfRange(0, 32),
            keyIv.copyOfRange(32, 48)
        )
    }

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02x".format(it) }

    private fun String.hexToBytes(): ByteArray =
        chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun md5(input: String): String =
        MessageDigest.getInstance("MD5")
            .digest(input.toByteArray())
            .joinToString("") { "%02x".format(it) }
}


class Vidwish : MegaPlay() {
    override val name = "Vidwish"
    override val mainUrl = "https://vidwish.live"
}

class Vidtube : MegaPlay() {
    override val name = "Vidtube"
    override val mainUrl = "https://vidtube.site"
}

open class MegaPlay : ExtractorApi() {
    override val name = "MegaPlay"
    override val mainUrl = "https://megaplay.buzz"
    override val requiresReferer = true

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        extractMegaPlayUrl(url, referer, mainUrl, name, subtitleCallback, callback)
    }

    companion object {
        suspend fun extractMegaPlayUrl(
            url: String,
            referer: String?,
            host: String,
            serverName: String,
            subtitleCallback: (SubtitleFile) -> Unit,
            callback: (ExtractorLink) -> Unit
        ) {
            val playbackHeaders = mapOf(
                "User-Agent" to USER_AGENT,
                "Accept" to "*/*",
                "Origin" to host,
                "Referer" to "$host/",
            )

            val pageHeaders = mapOf(
                "User-Agent" to USER_AGENT,
                "Referer" to (referer ?: "https://anikototv.to/")
            )

            val doc = app.get(url, headers = pageHeaders).document
            val playerEl = doc.selectFirst("#megaplay-player")
            val streamId = playerEl?.attr("data-id")
                ?: playerEl?.attr("data-realid")
                ?: Regex("""/stream/s-\d+/(\d+)/""").find(url)?.groupValues?.get(1)
                ?: return

            val type = if (url.contains("/dub", ignoreCase = true)) "dub" else "sub"

            val ajaxHeaders = mapOf(

                "Referer" to url,
            )

            val jsonText = try {
                app.get(
                    "$host/stream/getSources?id=$streamId&type=$type",
                    headers = ajaxHeaders,
                    referer = url
                ).text
            } catch (e: Exception) {
                Log.e("MegaPlay", "getSources failed: ${e.message}")
                return
            }

            val root = try {
                parseJson<MegaPlayResponse>(jsonText)
            } catch (e: Exception) {
                null
            } ?: return
            val m3u8 = root.sources?.file
            if (m3u8.isNullOrBlank()) {
                Log.e("MegaPlay", "No m3u8 in response for id=$streamId")
                return
            }

            val generated = M3u8Helper.generateM3u8(serverName, m3u8, host, headers = playbackHeaders)
            if (generated.isNotEmpty()) {
                generated.forEach(callback)
            } else {
                callback(
                    newExtractorLink(serverName, serverName, m3u8, ExtractorLinkType.M3U8) {
                        this.referer = "$host/"
                        this.headers = playbackHeaders
                    }
                )
            }

            try {
                root.tracks.forEach { track ->
                    val kind = track.kind ?: return@forEach
                    if (kind != "captions" && kind != "subtitles") return@forEach
                    val file = track.file ?: return@forEach
                    val label = track.label ?: "Unknown"
                    subtitleCallback(
                        newSubtitleFile(label, file) {
                            this.headers = playbackHeaders
                        }
                    )
                }
            } catch (e: Exception) {
                // ignore
            }
        }
    }

    data class MegaPlayResponse(
        val sources: Sources? = null,
        val tracks: List<Track> = emptyList()
    )

    data class Sources(
        val file: String? = null
    )

    data class Track(
        val file: String? = null,
        val label: String? = null,
        val kind: String? = null
    )
}
