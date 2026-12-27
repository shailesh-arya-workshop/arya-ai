package com.shailesh.aryaai.news

import android.util.Xml
import com.shailesh.aryaai.core.AryaError
import com.shailesh.aryaai.core.AryaResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Serializable
data class WeatherReport(
    val locationName: String,
    val temperatureC: Double,
    val rainProbabilityPercent: Int,
    val windSpeedKmh: Double,
    val summary: String,
    val sourceUrl: String = "https://open-meteo.com/",
    val fetchedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class NewsItem(
    val title: String,
    val category: String,
    val sourceName: String,
    val sourceUrl: String,
    val publishedDate: String
)

@Serializable
data class MorningBriefingData(
    val greeting: String,
    val dateText: String,
    val dayText: String,
    val timeText: String,
    val weather: WeatherReport?,
    val newsByCategory: Map<String, List<NewsItem>>,
    val upcomingReminders: List<String>,
    val dailyTasks: List<String>,
    val narrationScript: String
)

class WeatherRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Fetches real live weather from Open-Meteo (default: Patna, Bihar coordinates, configurable). */
    suspend fun fetchWeather(
        latitude: Double = 25.5941,
        longitude: Double = 85.1376,
        locationName: String = "Patna, Bihar"
    ): AryaResult<WeatherReport> = withContext(Dispatchers.IO) {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude" +
            "&current=temperature_2m,wind_speed_10m,weather_code&hourly=precipitation_probability&forecast_days=1"
        runCatching {
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext AryaResult.Failure(AryaError.Network("Weather HTTP ${resp.code}"))
                }
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val current = root["current"]?.jsonObject
                val temp = current?.get("temperature_2m")?.jsonPrimitive?.doubleOrNull ?: 0.0
                val wind = current?.get("wind_speed_10m")?.jsonPrimitive?.doubleOrNull ?: 0.0
                val code = current?.get("weather_code")?.jsonPrimitive?.intOrNull ?: 0
                val rainArr = root["hourly"]?.jsonObject?.get("precipitation_probability")?.jsonArray
                val maxRain = rainArr?.mapNotNull { it.jsonPrimitive.intOrNull }?.maxOrNull() ?: 0
                AryaResult.Success(
                    WeatherReport(
                        locationName = locationName,
                        temperatureC = temp,
                        rainProbabilityPercent = maxRain,
                        windSpeedKmh = wind,
                        summary = describeWmoCode(code)
                    )
                )
            }
        }.getOrElse { AryaResult.Failure(AryaError.Network("Weather unavailable: ${it.message}", it)) }
    }

    private fun describeWmoCode(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2, 3 -> "Partly cloudy"
        45, 48 -> "Foggy"
        51, 53, 55, 61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Rain showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Moderate conditions"
    }
}

class NewsRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    /** Public Google News RSS feeds carrying real publication dates & source links. */
    private val feedUrls = mapOf(
        "bihar" to "https://news.google.com/rss/search?q=Bihar+news&hl=en-IN&gl=IN&ceid=IN:en",
        "india" to "https://news.google.com/rss?hl=en-IN&gl=IN&ceid=IN:en",
        "international" to "https://news.google.com/rss/headlines/section/topic/WORLD?hl=en-IN&gl=IN&ceid=IN:en",
        "technology" to "https://news.google.com/rss/headlines/section/topic/TECHNOLOGY?hl=en-IN&gl=IN&ceid=IN:en",
        "education" to "https://news.google.com/rss/search?q=India+education+exam+news&hl=en-IN&gl=IN&ceid=IN:en",
        "sports" to "https://news.google.com/rss/headlines/section/topic/SPORTS?hl=en-IN&gl=IN&ceid=IN:en",
        "government" to "https://news.google.com/rss/search?q=Government+of+India+announcement&hl=en-IN&gl=IN&ceid=IN:en"
    )

    suspend fun fetchCategory(category: String, maxItems: Int = 5): AryaResult<List<NewsItem>> = withContext(Dispatchers.IO) {
        val url = feedUrls[category.lowercase()] ?: feedUrls.getValue("india")
        runCatching {
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext AryaResult.Failure(AryaError.Network("News HTTP ${resp.code}"))
                }
                val xml = resp.body?.string().orEmpty()
                AryaResult.Success(parseRss(xml, category, maxItems))
            }
        }.getOrElse { AryaResult.Failure(AryaError.Network("News fetch failed: ${it.message}", it)) }
    }

    private fun parseRss(xml: String, category: String, maxItems: Int): List<NewsItem> {
        val items = mutableListOf<NewsItem>()
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        var event = parser.eventType
        var insideItem = false
        var title = ""
        var link = ""
        var pubDate = ""
        var source = "News RSS"
        while (event != XmlPullParser.END_DOCUMENT && items.size < maxItems) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "item" -> { insideItem = true; title = ""; link = ""; pubDate = ""; source = "News RSS" }
                    "title" -> if (insideItem) title = parser.nextText().trim()
                    "link" -> if (insideItem) link = parser.nextText().trim()
                    "pubDate" -> if (insideItem) pubDate = parser.nextText().trim()
                    "source" -> if (insideItem) source = parser.nextText().trim()
                }
                XmlPullParser.END_TAG -> if (parser.name == "item" && insideItem) {
                    if (title.isNotBlank() && link.isNotBlank()) {
                        items.add(NewsItem(title, category, source, link, pubDate))
                    }
                    insideItem = false
                }
            }
            event = parser.next()
        }
        return items
    }
}

class ResearchRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun searchWikipedia(topic: String): AryaResult<String> = withContext(Dispatchers.IO) {
        val slug = java.net.URLEncoder.encode(topic.trim().replace(" ", "_"), "UTF-8")
        val url = "https://en.wikipedia.org/api/rest_v1/page/summary/$slug"
        runCatching {
            client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext AryaResult.Failure(AryaError.NotFound("Wikipedia article not found for '$topic'"))
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val extract = root["extract"]?.jsonPrimitive?.content.orEmpty()
                val pageUrl = root["content_urls"]?.jsonObject?.get("desktop")?.jsonObject?.get("page")?.jsonPrimitive?.content.orEmpty()
                AryaResult.Success("$extract\nSource: $pageUrl")
            }
        }.getOrElse { AryaResult.Failure(AryaError.Network("Wikipedia error: ${it.message}", it)) }
    }

    suspend fun lookupDictionary(word: String): AryaResult<String> = withContext(Dispatchers.IO) {
        val w = java.net.URLEncoder.encode(word.trim().lowercase(), "UTF-8")
        val url = "https://api.dictionaryapi.dev/api/v2/entries/en/$w"
        runCatching {
            client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext AryaResult.Failure(AryaError.NotFound("Word '$word' not found."))
                val arr = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonArray
                val first = arr.firstOrNull()?.jsonObject ?: return@withContext AryaResult.Failure(AryaError.NotFound("No entry"))
                val def = first["meanings"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("definitions")?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("definition")?.jsonPrimitive?.content.orEmpty()
                AryaResult.Success("$word: $def")
            }
        }.getOrElse { AryaResult.Failure(AryaError.Network("Dictionary error: ${it.message}", it)) }
    }
}

class MorningBriefingGenerator(
    private val weatherRepo: WeatherRepository,
    private val newsRepo: NewsRepository
) {
    suspend fun generate(
        userName: String = "Shailesh",
        categories: List<String> = listOf("bihar", "india", "technology", "education", "sports"),
        reminders: List<String> = emptyList(),
        tasks: List<String> = emptyList()
    ): MorningBriefingData {
        val now = Date()
        val dateText = SimpleDateFormat("dd MMMM yyyy", Locale.ENGLISH).format(now)
        val dayText = SimpleDateFormat("EEEE", Locale.ENGLISH).format(now)
        val timeText = SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(now)
        val greeting = "Suprabhat $userName ji! Aaj $dayText, $dateText hai, aur samay $timeText ho raha hai."

        val weather = weatherRepo.fetchWeather().getOrNull()
        val newsMap = linkedMapOf<String, List<NewsItem>>()
        for (cat in categories) {
            val items = newsRepo.fetchCategory(cat, 3).getOrNull().orEmpty()
            if (items.isNotEmpty()) newsMap[cat] = items
        }

        val script = buildString {
            append(greeting).append(" ")
            if (weather != null) {
                append("${weather.locationName} mein abhi ${weather.temperatureC} degree Celsius hai, ${weather.summary}, aur barish ki sambhavna ${weather.rainProbabilityPercent}% hai. ")
            }
            if (reminders.isNotEmpty()) {
                append("Aapke ${reminders.size} reminders hain: ${reminders.take(3).joinToString(", ")}. ")
            }
            if (tasks.isNotEmpty()) {
                append("Aaj ke tasks: ${tasks.take(3).joinToString(", ")}. ")
            }
            newsMap.entries.take(3).forEach { (cat, list) ->
                append("${cat.replaceFirstChar { it.uppercase() }} news: ${list.first().title}. ")
            }
        }
        return MorningBriefingData(greeting, dateText, dayText, timeText, weather, newsMap, reminders, tasks, script.trim())
    }
}
