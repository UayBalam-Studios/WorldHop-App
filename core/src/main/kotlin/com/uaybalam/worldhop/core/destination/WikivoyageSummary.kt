package com.uaybalam.worldhop.core.destination

import com.uaybalam.worldhop.core.config.DestinationConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.net.URLEncoder

data class About(
    val title: String,
    val extract: String,
    val lat: Double?,
    val lon: Double?,
    val pageUrl: String?,
    val attribution: String? = null,
)

object WikivoyageSummary {
    private val json = Json { ignoreUnknownKeys = true }

    fun language(language: String): String =
        language.takeIf { it in DestinationConfig.WIKIVOYAGE_LANGUAGES } ?: DestinationConfig.WIKIVOYAGE_FALLBACK

    fun host(language: String): String = language + DestinationConfig.WIKIVOYAGE_HOST_SUFFIX

    fun url(language: String, title: String): String =
        "https://" + host(language) + DestinationConfig.WIKIVOYAGE_SUMMARY_PATH +
            URLEncoder.encode(title.trim().replace(' ', '_'), Charsets.UTF_8)

    fun parse(body: String): About? {
        val root =
            runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
                ?: throw IllegalArgumentException("not a JSON object")
        if (root.string("type") != STANDARD) return null
        val title = root.string("title")?.takeIf { it.isNotBlank() } ?: return null
        val extract = root.string("extract")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val coordinates = root.obj("coordinates")
        return About(
            title = title,
            extract = extract,
            lat = coordinates?.double("lat"),
            lon = coordinates?.double("lon"),
            pageUrl = root.obj("content_urls")?.obj("desktop")?.string("page"),
        )
    }

    private const val STANDARD = "standard"
}
