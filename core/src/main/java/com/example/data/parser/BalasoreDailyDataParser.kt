package com.example.data.parser

import com.example.data.local.DailyForecastEntity
import com.example.data.local.DailyNewsWeatherUpdateEntity
import com.example.data.local.NewsArticleEntity
import com.example.data.local.WeatherCacheEntity
import com.example.data.remote.OpenWeatherCurrentResponse
import com.example.data.remote.OpenWeatherForecastResponse
import com.example.data.service.DailyPublicNewsItem
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.w3c.dom.Element
import org.xml.sax.InputSource
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URI
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.roundToInt

/**
 * Frontend-ready local news article produced by [BalasoreDailyDataParser] from RSS/Atom feeds.
 */
data class ParsedLocalNewsItem(
    val id: String,
    val title: String,
    val summary: String,
    val source: String,
    val category: String,
    val regionCode: String,
    val publishedAtLabel: String,
    val publishedAtMs: Long,
    val linkUrl: String,
    val imageUrl: String? = null,
    val isBreaking: Boolean = false
) {
    fun toRoomEntity(): NewsArticleEntity = NewsArticleEntity(
        title = title,
        summary = summary,
        content = "$summary\n\nSource: $source ($linkUrl)",
        category = category,
        source = source,
        publishedAt = publishedAtLabel,
        timestamp = publishedAtMs,
        isBreaking = isBreaking,
        imageUrl = imageUrl,
        isBookmarked = false
    )

    fun toDailyPublicNewsItem(): DailyPublicNewsItem = DailyPublicNewsItem(
        id = id,
        title = title,
        source = source,
        category = category,
        publishedAt = publishedAtLabel,
        url = linkUrl
    )
}

/**
 * Normalized daily weather forecast card item extracted from OpenWeatherMap 5-day / 3-hour data.
 */
data class ParsedDailyForecastDay(
    val dateKey: String,
    val dayOfWeek: String,
    val weatherCode: Int,
    val conditionSummary: String,
    val maxTempC: Double,
    val minTempC: Double,
    val rainProbabilityPct: Int,
    val totalRainMm: Double,
    val avgHumidityPct: Int,
    val maxWindKmh: Double
) {
    fun toRoomEntity(cachedAtMs: Long = System.currentTimeMillis()): DailyForecastEntity =
        DailyForecastEntity(
            date = dateKey,
            dayOfWeek = dayOfWeek,
            weatherCode = weatherCode,
            weatherDescription = conditionSummary,
            maxTemp = maxTempC,
            minTemp = minTempC,
            sunrise = "05:35 AM",
            sunset = "05:55 PM",
            uvIndex = if (rainProbabilityPct >= 60) 4.0 else 7.0,
            cachedAt = cachedAtMs
        )
}

/**
 * Organized current + forecast weather digest parsed from OpenWeatherMap API responses.
 */
data class ParsedWeatherDigest(
    val locationName: String,
    val provider: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val maxTempC: Double,
    val minTempC: Double,
    val humidityPct: Int,
    val pressureHpa: Int,
    val windSpeedKmh: Double,
    val windGustsKmh: Double,
    val rainfallMm: Double,
    val weatherCode: Int,
    val conditionSummary: String,
    val alertLevel: String,
    val alertTitle: String,
    val alertMessage: String,
    val sunriseLabel: String,
    val sunsetLabel: String,
    val dailyForecast: List<ParsedDailyForecastDay>,
    val observedAtMs: Long
) {
    fun toWeatherCacheEntity(): WeatherCacheEntity = WeatherCacheEntity(
        id = 1,
        temperature = temperatureC,
        apparentTemperature = feelsLikeC,
        weatherCode = weatherCode,
        weatherDescription = conditionSummary,
        windSpeed = windSpeedKmh,
        windGusts = windGustsKmh,
        humidity = humidityPct,
        alertLevel = alertLevel,
        alertTitle = alertTitle,
        alertMessage = alertMessage,
        tideState = if (windSpeedKmh >= 45.0) "HIGH_TIDE" else "RECEDING",
        tideDescription = if (windSpeedKmh >= 45.0) {
            "Elevated coastal breeze near Chandipur — check tide timings before walking."
        } else {
            "Normal Bay of Bengal semi-diurnal cycle at Chandipur."
        },
        sunrise = sunriseLabel,
        sunset = sunsetLabel,
        uvIndex = if (temperatureC >= 36.0) 8.5 else 6.0,
        maxTemp = maxTempC,
        minTemp = minTempC,
        lastUpdated = observedAtMs
    )
}

/**
 * Organized news payload grouped by frontend sections with breaking news and counts.
 */
data class OrganizedNewsFeed(
    val totalCount: Int,
    val breakingNews: List<ParsedLocalNewsItem>,
    val articles: List<ParsedLocalNewsItem>,
    val groupedByCategory: Map<String, List<ParsedLocalNewsItem>>,
    val categoryCounts: Map<String, Int>,
    val sourceLabel: String
)

/**
 * Complete frontend-ready daily brief combining parsed OpenWeatherMap telemetry and RSS local news.
 */
data class OrganizedBalasoreDailyBrief(
    val dateKey: String,
    val weather: ParsedWeatherDigest,
    val news: OrganizedNewsFeed,
    val generatedAtMs: Long
) {
    fun toDailyUpdateEntity(): DailyNewsWeatherUpdateEntity {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter<List<DailyPublicNewsItem>>(
            Types.newParameterizedType(List::class.java, DailyPublicNewsItem::class.java)
        )
        val topNewsJson = adapter.toJson(news.articles.take(10).map { it.toDailyPublicNewsItem() })
        return DailyNewsWeatherUpdateEntity(
            dateKey = dateKey,
            regionName = weather.locationName,
            temperatureC = weather.temperatureC,
            feelsLikeC = weather.feelsLikeC,
            maxTempC = weather.maxTempC,
            minTempC = weather.minTempC,
            humidityPct = weather.humidityPct,
            windSpeedKmh = weather.windSpeedKmh,
            precipitationMm = weather.rainfallMm,
            weatherCode = weather.weatherCode,
            weatherSummary = weather.conditionSummary,
            weatherAlertLevel = weather.alertLevel,
            weatherAlertMessage = weather.alertMessage,
            weatherSource = weather.provider,
            headlineCount = news.totalCount,
            topNewsJson = topNewsJson,
            newsSource = news.sourceLabel,
            fetchedAtMs = generatedAtMs
        )
    }
}

/**
 * Dedicated Data Parsing Layer for the Baleshwar 360 backend & offline sync architecture.
 *
 * Responsibilities:
 * 1. Parse and sanitize XML RSS 2.0 / Atom feeds for Balasore & Odisha local news (with XXE guard).
 * 2. Parse OpenWeatherMap Current + 5-Day/3-Hour Forecast responses into normalized daily cards & alerts.
 * 3. Deduplicate, categorize, and organize both streams into clean frontend-ready DTOs and Room entities.
 */
object BalasoreDailyDataParser {

    private val HTML_TAG_REGEX = Regex("<[^>]+>")
    private val SCRIPT_STYLE_REGEX = Regex("<(script|style)[^>]*>[\\s\\S]*?</\\1>", RegexOption.IGNORE_CASE)
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val IMG_SRC_REGEX = Regex("<img[^>]+src=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)

    private val BALASORE_KEYWORDS = listOf(
        "balasore", "baleshwar", "baleswar", "chandipur", "remuna", "nilagiri", "nilgiri",
        "soro", "jaleswar", "bhograi", "talasari", "kuldiha", "panchalingeswar", "basta",
        "simulia", "bahanaga", "balaramgadi", "subarnarekha", "budhabalanga", "odisha"
    )

    private val ALLOWED_RSS_SCHEMES = setOf("http", "https")

    private data class RawRssEntry(
        val title: String,
        val rawDescriptionHtml: String,
        val link: String,
        val sourceName: String,
        val pubDateRaw: String,
        val mediaUrl: String?
    )

    /**
     * Parses RSS 2.0 or Atom XML text safely (rejecting DTD/ENTITY declarations for XXE defense),
     * strips HTML/script tags, validates URLs, detects Balasore sub-regions, categorizes, and deduplicates.
     */
    fun parseRssFeedXml(
        rawXml: String,
        defaultSource: String = "Balasore Local RSS",
        requireBalasoreRelevance: Boolean = false,
        maxItems: Int = 20
    ): List<ParsedLocalNewsItem> {
        if (rawXml.isBlank()) return emptyList()
        if (rawXml.contains("<!DOCTYPE", ignoreCase = true) || rawXml.contains("<!ENTITY", ignoreCase = true)) {
            throw IllegalArgumentException("Rejected unsafe XML containing DTD or ENTITY declarations")
        }

        val maxRawEntries = maxItems * 2
        val pullFactory = runCatching { XmlPullParserFactory.newInstance() }.getOrNull()
        val rawEntries = if (pullFactory != null) {
            extractRawEntriesWithPullParser(pullFactory, rawXml, defaultSource, maxRawEntries)
        } else {
            extractRawEntriesWithDom(rawXml, defaultSource, maxRawEntries)
        }

        val parsedItems = mutableListOf<ParsedLocalNewsItem>()
        for (entry in rawEntries) {
            val cleanTitle = sanitizeText(entry.title, 220)
            val description = sanitizeText(entry.rawDescriptionHtml, 360)
            val safeLink = sanitizeHttpUrl(entry.link)
            var resolvedMediaUrl = entry.mediaUrl
            if (resolvedMediaUrl == null && entry.rawDescriptionHtml.isNotBlank()) {
                val imgMatch = IMG_SRC_REGEX.find(entry.rawDescriptionHtml)
                resolvedMediaUrl = sanitizeHttpUrl(imgMatch?.groupValues?.getOrNull(1))
            }

            if (cleanTitle.length >= 6 && safeLink != null) {
                val combined = "$cleanTitle $description"
                if (!requireBalasoreRelevance || isBalasoreRelevant(combined)) {
                    val cleanSource = sanitizeText(entry.sourceName, 80).ifBlank { defaultSource }
                    val (category, isBreaking) = classifyCategoryAndUrgency(combined)
                    val region = detectBalasoreRegion(combined)
                    val publishedMs = parseTimestampMs(entry.pubDateRaw)
                    val publishedLabel = formatIstTimestampLabel(publishedMs)
                    val id = "rss_${sha256Prefix("${cleanTitle.lowercase(Locale.US)}|$safeLink", 14)}"
                    parsedItems.add(
                        ParsedLocalNewsItem(
                            id = id,
                            title = cleanTitle,
                            summary = description.ifBlank { "$cleanTitle — $cleanSource" },
                            source = cleanSource,
                            category = category,
                            regionCode = region,
                            publishedAtLabel = publishedLabel,
                            publishedAtMs = publishedMs,
                            linkUrl = safeLink,
                            imageUrl = resolvedMediaUrl,
                            isBreaking = isBreaking
                        )
                    )
                }
            }
        }

        return deduplicateNews(parsedItems).take(maxItems)
    }

    private fun extractRawEntriesWithPullParser(
        factory: XmlPullParserFactory,
        rawXml: String,
        defaultSource: String,
        maxRawEntries: Int
    ): List<RawRssEntry> {
        factory.isNamespaceAware = false
        runCatching { factory.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false) }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(rawXml))

        val entries = mutableListOf<RawRssEntry>()
        var inEntry = false
        var title = ""
        var rawDescriptionHtml = ""
        var link = ""
        var sourceName = defaultSource
        var pubDateRaw = ""
        var mediaUrl: String? = null
        var currentTag = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && entries.size < maxRawEntries) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.orEmpty().lowercase(Locale.US)
                    currentTag = tag
                    if (tag == "item" || tag == "entry") {
                        inEntry = true
                        title = ""
                        rawDescriptionHtml = ""
                        link = ""
                        sourceName = defaultSource
                        pubDateRaw = ""
                        mediaUrl = null
                    } else if (inEntry) {
                        if (tag == "link") {
                            val href = parser.getAttributeValue(null, "href")
                            if (!href.isNullOrBlank()) {
                                link = href
                            }
                        } else if (tag == "media:content" || tag == "media:thumbnail" || tag == "enclosure") {
                            val urlAttr = parser.getAttributeValue(null, "url")
                            if (!urlAttr.isNullOrBlank() && mediaUrl == null) {
                                mediaUrl = sanitizeHttpUrl(urlAttr)
                            }
                        }
                    }
                }

                XmlPullParser.TEXT -> {
                    if (inEntry) {
                        val text = parser.text.orEmpty()
                        when (currentTag) {
                            "title" -> title += text
                            "description", "summary", "content:encoded" -> rawDescriptionHtml += text
                            "link" -> if (link.isBlank()) link += text
                            "source" -> sourceName = text
                            "pubdate", "published", "updated" -> pubDateRaw += text
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    val tag = parser.name.orEmpty().lowercase(Locale.US)
                    if ((tag == "item" || tag == "entry") && inEntry) {
                        inEntry = false
                        entries.add(
                            RawRssEntry(
                                title = title,
                                rawDescriptionHtml = rawDescriptionHtml,
                                link = link,
                                sourceName = sourceName,
                                pubDateRaw = pubDateRaw,
                                mediaUrl = mediaUrl
                            )
                        )
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return entries
    }

    private fun extractRawEntriesWithDom(
        rawXml: String,
        defaultSource: String,
        maxRawEntries: Int
    ): List<RawRssEntry> {
        val dbf = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isXIncludeAware = false
            isExpandEntityReferences = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        }
        val doc = dbf.newDocumentBuilder().parse(InputSource(StringReader(rawXml)))
        val allNodes = doc.getElementsByTagName("*")
        val entries = mutableListOf<RawRssEntry>()

        for (i in 0 until allNodes.length) {
            if (entries.size >= maxRawEntries) break
            val node = allNodes.item(i) as? Element ?: continue
            val tagName = node.tagName.lowercase(Locale.US)
            if (tagName != "item" && tagName != "entry") continue

            var title = ""
            var rawDescriptionHtml = ""
            var link = ""
            var sourceName = defaultSource
            var pubDateRaw = ""
            var mediaUrl: String? = null

            val children = node.childNodes
            for (c in 0 until children.length) {
                val child = children.item(c) as? Element ?: continue
                when (child.tagName.lowercase(Locale.US)) {
                    "title" -> title += child.textContent.orEmpty()
                    "description", "summary", "content:encoded" -> rawDescriptionHtml += child.textContent.orEmpty()
                    "link" -> {
                        val href = child.getAttribute("href")
                        if (!href.isNullOrBlank()) {
                            link = href
                        } else if (link.isBlank()) {
                            link += child.textContent.orEmpty()
                        }
                    }
                    "source" -> sourceName = child.textContent.orEmpty()
                    "pubdate", "published", "updated" -> pubDateRaw += child.textContent.orEmpty()
                    "media:content", "media:thumbnail", "enclosure" -> {
                        val urlAttr = child.getAttribute("url")
                        if (!urlAttr.isNullOrBlank() && mediaUrl == null) {
                            mediaUrl = sanitizeHttpUrl(urlAttr)
                        }
                    }
                }
            }

            entries.add(
                RawRssEntry(
                    title = title,
                    rawDescriptionHtml = rawDescriptionHtml,
                    link = link,
                    sourceName = sourceName,
                    pubDateRaw = pubDateRaw,
                    mediaUrl = mediaUrl
                )
            )
        }
        return entries
    }

    /**
     * Parses OpenWeatherMap Current + 5-Day/3-Hour Forecast DTOs into a clean frontend weather digest.
     */
    fun parseOpenWeatherMapResponses(
        current: OpenWeatherCurrentResponse,
        forecast: OpenWeatherForecastResponse? = null,
        nowMs: Long = System.currentTimeMillis()
    ): ParsedWeatherDigest {
        val tempC = round1(current.main?.temp ?: 29.0)
        val feelsLikeC = round1(current.main?.feelsLike ?: tempC)
        val humidity = (current.main?.humidity ?: 74).coerceIn(0, 100)
        val pressure = current.main?.pressure ?: 1012
        val windKmh = round1((current.wind?.speed ?: 3.2) * 3.6)
        val gustsKmh = round1((current.wind?.gust ?: ((current.wind?.speed ?: 3.2) * 1.25)) * 3.6)
        val rainMm = round1(current.rain?.oneHour ?: current.rain?.threeHours ?: 0.0)

        val primaryCondition = current.weather.firstOrNull()
        val owmId = primaryCondition?.id ?: 801
        val wmoCode = mapOwmIdToWmoCode(owmId)
        val conditionSummary = sanitizeText(primaryCondition?.description ?: primaryCondition?.main ?: "Coastal Breeze", 80)
            .split(" ")
            .joinToString(" ") { word ->
                word.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString() }
            }

        val dailyForecast = aggregateForecastDays(forecast, fallbackTempC = tempC, fallbackHumidity = humidity)
        val todayMax = round1(dailyForecast.firstOrNull()?.maxTempC ?: current.main?.tempMax ?: (tempC + 2.5))
        val todayMin = round1(dailyForecast.firstOrNull()?.minTempC ?: current.main?.tempMin ?: (tempC - 4.0))

        val (alertLevel, alertTitle, alertMessage) = evaluateBalasoreWeatherAlert(
            tempC = tempC,
            windKmh = windKmh,
            gustsKmh = gustsKmh,
            rainMm = rainMm,
            owmId = owmId
        )

        val observedMs = current.dt?.let { it * 1000L } ?: nowMs
        val sunriseLabel = current.sys?.sunrise?.let { formatIstTimeOnly(it * 1000L) } ?: "05:35 AM"
        val sunsetLabel = current.sys?.sunset?.let { formatIstTimeOnly(it * 1000L) } ?: "05:55 PM"
        val cityName = sanitizeText(current.name, 60).ifBlank { "Balasore" }

        return ParsedWeatherDigest(
            locationName = "$cityName, Odisha",
            provider = "OpenWeatherMap API",
            temperatureC = tempC,
            feelsLikeC = feelsLikeC,
            maxTempC = todayMax,
            minTempC = todayMin,
            humidityPct = humidity,
            pressureHpa = pressure,
            windSpeedKmh = windKmh,
            windGustsKmh = gustsKmh,
            rainfallMm = rainMm,
            weatherCode = wmoCode,
            conditionSummary = conditionSummary,
            alertLevel = alertLevel,
            alertTitle = alertTitle,
            alertMessage = alertMessage,
            sunriseLabel = sunriseLabel,
            sunsetLabel = sunsetLabel,
            dailyForecast = dailyForecast,
            observedAtMs = observedMs
        )
    }

    /**
     * Organizes parsed weather and multi-source RSS articles into a frontend-ready daily brief.
     */
    fun organizeDailyBrief(
        weather: ParsedWeatherDigest,
        rawArticles: List<ParsedLocalNewsItem>,
        sourceLabel: String = "Balasore Multi-Source RSS",
        dateKey: String = todayIstDateKey(),
        generatedAtMs: Long = System.currentTimeMillis()
    ): OrganizedBalasoreDailyBrief {
        val deduped = deduplicateNews(rawArticles)
        val grouped = deduped.groupBy { it.category }
        val counts = linkedMapOf<String, Int>("ALL" to deduped.size)
        grouped.forEach { (cat, list) -> counts[cat] = list.size }
        val breaking = deduped.filter { it.isBreaking }.take(5)

        val newsFeed = OrganizedNewsFeed(
            totalCount = deduped.size,
            breakingNews = breaking,
            articles = deduped,
            groupedByCategory = grouped,
            categoryCounts = counts,
            sourceLabel = sourceLabel
        )
        return OrganizedBalasoreDailyBrief(
            dateKey = dateKey,
            weather = weather,
            news = newsFeed,
            generatedAtMs = generatedAtMs
        )
    }

    fun deduplicateNews(items: List<ParsedLocalNewsItem>): List<ParsedLocalNewsItem> {
        val seenKeys = LinkedHashSet<String>()
        val result = mutableListOf<ParsedLocalNewsItem>()
        for (item in items.sortedByDescending { it.publishedAtMs }) {
            val key = item.title
                .lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), " ")
                .trim()
                .take(72)
            if (key.isNotEmpty() && seenKeys.add(key)) {
                result.add(item)
            }
        }
        return result
    }

    fun sanitizeText(raw: String?, maxLen: Int): String {
        if (raw.isNullOrBlank()) return ""
        val withoutScripts = SCRIPT_STYLE_REGEX.replace(raw, " ")
        val withoutTags = HTML_TAG_REGEX.replace(withoutScripts, " ")
        val unescaped = withoutTags
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#039;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
        return WHITESPACE_REGEX.replace(unescaped, " ").trim().take(maxLen)
    }

    fun sanitizeHttpUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.length > 1000) return null
        return runCatching {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.US) ?: return null
            if (scheme !in ALLOWED_RSS_SCHEMES) return null
            val host = uri.host?.lowercase(Locale.US).orEmpty()
            if (host.isEmpty() || host == "localhost" || host == "127.0.0.1" || host == "169.254.169.254") {
                return null
            }
            if (host.startsWith("10.") || host.startsWith("192.168.")) return null
            uri.toASCIIString()
        }.getOrNull()
    }

    fun isBalasoreRelevant(text: String): Boolean {
        val lowered = text.lowercase(Locale.US)
        return BALASORE_KEYWORDS.any { lowered.contains(it) }
    }

    fun detectBalasoreRegion(text: String): String {
        val lowered = text.lowercase(Locale.US)
        return when {
            lowered.contains("chandipur") || lowered.contains("drdo") || lowered.contains("itr ") -> "CHANDIPUR"
            lowered.contains("remuna") || lowered.contains("khirachora") -> "REMUNA"
            lowered.contains("nilagiri") || lowered.contains("panchalingeswar") || lowered.contains("kuldiha") -> "NILAGIRI"
            lowered.contains("jaleswar") || lowered.contains("subarnarekha") -> "JALESWAR"
            lowered.contains("talasari") || lowered.contains("bhograi") || lowered.contains("chandaneswar") -> "BHOGRAI"
            lowered.contains("soro") -> "SORO"
            lowered.contains("basta") -> "BASTA"
            else -> "BALASORE_SADAR"
        }
    }

    fun classifyCategoryAndUrgency(text: String): Pair<String, Boolean> {
        val lowered = text.lowercase(Locale.US)
        return when {
            listOf("cyclone", "flood", "red alert", "imd", "thunderstorm", "heatwave", "heavy rain", "tide", "monsoon")
                .any { lowered.contains(it) } -> {
                val breaking = listOf("red alert", "cyclone", "evacuation", "danger level", "flash flood")
                    .any { lowered.contains(it) }
                "Weather" to breaking
            }
            listOf("drdo", "missile", "itr chandipur", "defense", "defence", "test fire")
                .any { lowered.contains(it) } -> {
                "Defense" to (lowered.contains("test") || lowered.contains("alert"))
            }
            listOf("election", "mla", "mp ", "minister", "assembly", "parliament", "bjd", "bjp", "congress", "politics", "political", "cabinet", "panchayat poll")
                .any { lowered.contains(it) } -> "Politics" to false
            listOf("exhibition", "book fair", "trade fair", "job fair", "cultural program", "concert", "seminar", "workshop", "mahotsav", "mela", "ratha yatra", "boita bandana", "raja parba", "utsav", "carnival", "local event")
                .any { lowered.contains(it) } -> "Events" to false
            listOf("community", "blood donation", "health camp", "vaccination", "ngo", "volunteer", "self-help", "farmers meet", "cleanliness drive", "swachh", "awareness camp", "welfare", "plantation", "scholarship")
                .any { lowered.contains(it) } -> "Community" to false
            listOf("chandipur", "temple", "tourism", "kuldiha", "talasari", "panchalingeswar", "festival", "heritage")
                .any { lowered.contains(it) } -> "Tourism" to false
            listOf("pothole", "drainage", "municipality", "road", "water supply", "electricity", "hospital", "railway", "train")
                .any { lowered.contains(it) } -> "Civic" to false
            listOf("cricket", "football", "hockey", "tournament", "stadium", "sports")
                .any { lowered.contains(it) } -> "Sports" to false
            else -> "Local" to false
        }
    }

    fun mapOwmIdToWmoCode(owmId: Int): Int = when {
        owmId in 200..299 -> 95
        owmId in 300..399 -> 53
        owmId in setOf(502, 503, 504, 522, 531) -> 82
        owmId in 500..599 -> 61
        owmId in 700..780 -> 45
        owmId == 781 -> 99
        owmId == 800 -> 0
        else -> 2
    }

    private fun aggregateForecastDays(
        forecast: OpenWeatherForecastResponse?,
        fallbackTempC: Double,
        fallbackHumidity: Int
    ): List<ParsedDailyForecastDay> {
        val slots = forecast?.list.orEmpty()
        if (slots.isEmpty()) return emptyList()

        val istTz = TimeZone.getTimeZone("Asia/Kolkata")
        val dateKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = istTz }
        val dayNameFmt = SimpleDateFormat("EEEE", Locale.US).apply { timeZone = istTz }

        val grouped = LinkedHashMap<String, MutableList<com.example.data.remote.OpenWeatherForecastItem>>()
        for (slot in slots) {
            val epochMs = (slot.dt ?: continue) * 1000L
            val dayKey = dateKeyFmt.format(Date(epochMs))
            grouped.getOrPut(dayKey) { mutableListOf() }.add(slot)
        }

        return grouped.entries.take(5).map { (dayKey, daySlots) ->
            val tempsMax = daySlots.mapNotNull { it.main?.tempMax ?: it.main?.temp }
            val tempsMin = daySlots.mapNotNull { it.main?.tempMin ?: it.main?.temp }
            val humidities = daySlots.mapNotNull { it.main?.humidity }
            val windsKmh = daySlots.map { (it.wind?.speed ?: 3.0) * 3.6 }
            val maxPopPct = daySlots.maxOfOrNull { ((it.pop ?: 0.0) * 100.0).roundToInt() } ?: 15
            val totalRain = daySlots.sumOf { it.rain?.threeHours ?: it.rain?.oneHour ?: 0.0 }

            val midSlot = daySlots[daySlots.size / 2]
            val cond = midSlot.weather.firstOrNull()
            val owmId = cond?.id ?: 801
            val condText = sanitizeText(cond?.description ?: cond?.main ?: "Partly Cloudy", 60)
                .split(" ")
                .joinToString(" ") { w -> w.replaceFirstChar { ch -> ch.titlecase(Locale.US) } }

            val sampleEpochMs = (daySlots.first().dt ?: (System.currentTimeMillis() / 1000L)) * 1000L
            ParsedDailyForecastDay(
                dateKey = dayKey,
                dayOfWeek = dayNameFmt.format(Date(sampleEpochMs)),
                weatherCode = mapOwmIdToWmoCode(owmId),
                conditionSummary = condText,
                maxTempC = round1(tempsMax.maxOrNull() ?: (fallbackTempC + 2.0)),
                minTempC = round1(tempsMin.minOrNull() ?: (fallbackTempC - 4.0)),
                rainProbabilityPct = maxPopPct.coerceIn(0, 100),
                totalRainMm = round1(totalRain),
                avgHumidityPct = if (humidities.isNotEmpty()) humidities.average().roundToInt() else fallbackHumidity,
                maxWindKmh = round1(windsKmh.maxOrNull() ?: 12.0)
            )
        }
    }

    private fun evaluateBalasoreWeatherAlert(
        tempC: Double,
        windKmh: Double,
        gustsKmh: Double,
        rainMm: Double,
        owmId: Int
    ): Triple<String, String, String> = when {
        windKmh >= 60.0 || gustsKmh >= 75.0 || owmId == 781 -> Triple(
            "CYCLONE_ALERT",
            "Coastal Gale & Squall Alert",
            "High coastal winds (${windKmh.roundToInt()} km/h) around Chandipur & Balasore coast. Avoid beach entry and fishing."
        )
        owmId in 200..299 || rainMm >= 25.0 || owmId in setOf(502, 503, 504) -> Triple(
            "WARNING",
            "Heavy Rain & Thunderstorm Watch",
            "Active convective rain (${rainMm} mm) over Balasore. Monitor low-lying wards and Subarnarekha/Budhabalanga levels."
        )
        tempC >= 40.0 -> Triple(
            "ADVISORY",
            "Balasore Heatwave Advisory",
            "High temperature (${tempC}°C) recorded. Stay hydrated and limit midday outdoor travel."
        )
        else -> Triple(
            "NORMAL",
            "Normal Coastal Conditions",
            "Favorable weather across Balasore district and Chandipur coastline."
        )
    }

    private fun parseTimestampMs(raw: String): Long {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return System.currentTimeMillis()
        val formats = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z" to false,
            "EEE, dd MMM yyyy HH:mm:ss zzz" to false,
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'" to true,
            "yyyy-MM-dd'T'HH:mm:ss'Z'" to true,
            "yyyy-MM-dd'T'HH:mm:ssXXX" to true
        )
        val utcTz = TimeZone.getTimeZone("UTC")
        for ((pattern, useUtc) in formats) {
            runCatching {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    if (useUtc) timeZone = utcTz
                }
                val dt = sdf.parse(cleaned)
                if (dt != null) return dt.time
            }
        }
        return System.currentTimeMillis()
    }

    fun todayIstDateKey(nowMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
        return sdf.format(Date(nowMs))
    }

    private fun formatIstTimestampLabel(epochMs: Long): String {
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
        return sdf.format(Date(epochMs))
    }

    private fun formatIstTimeOnly(epochMs: Long): String {
        val sdf = SimpleDateFormat("hh:mm a", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
        return sdf.format(Date(epochMs))
    }

    private fun round1(value: Double): Double = (value * 10.0).roundToInt() / 10.0

    private fun sha256Prefix(input: String, length: Int): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(length)
    }
}
