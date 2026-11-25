package io.github.degipe.youtubewhitelist.core.xtream

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * Read-only client for the Xtream Codes `player_api.php` series endpoints.
 * Xtream servers are loose with types (numbers as strings, `[]` instead of `{}`),
 * so responses are mapped by hand instead of with strict DTOs.
 */
class XtreamApiService(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {

    suspend fun getSeriesCategories(creds: XtreamCredentials): List<XtreamSeriesCategory> =
        fetchArray(creds.apiUrl("get_series_categories")).mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val id = o.str("category_id")
            if (id.isEmpty()) null else XtreamSeriesCategory(id, o.str("category_name"))
        }

    suspend fun getSeries(creds: XtreamCredentials, categoryId: String): List<XtreamSeries> =
        fetchArray(creds.apiUrl("get_series", "category_id" to categoryId)).mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val id = o.str("series_id")
            if (id.isEmpty()) null
            else XtreamSeries(
                seriesId = id,
                name = o.str("name"),
                coverUrl = o.str("cover"),
                plot = o.str("plot"),
                genre = o.str("genre"),
                categoryId = o.str("category_id")
            )
        }

    suspend fun getSeriesInfo(creds: XtreamCredentials, seriesId: String): XtreamSeriesDetail {
        val root = fetchElement(creds.apiUrl("get_series_info", "series_id" to seriesId)) as? JsonObject
            ?: throw IOException("Unexpected Xtream response")
        val info = root["info"] as? JsonObject
        // Empty series come back as `"episodes": []` rather than `{}`.
        val episodes = root["episodes"] as? JsonObject ?: JsonObject(emptyMap())
        val seasons = episodes.entries
            .mapNotNull { (key, value) ->
                val number = key.toIntOrNull() ?: return@mapNotNull null
                val list = (value as? JsonArray).orEmpty().mapNotNull { mapEpisode(it) }
                XtreamSeason(number, list.sortedBy { it.number })
            }
            .sortedBy { it.number }
        return XtreamSeriesDetail(
            title = info?.str("name").orEmpty(),
            coverUrl = info?.str("cover").orEmpty(),
            plot = info?.str("plot").orEmpty(),
            seasons = seasons
        )
    }

    private fun mapEpisode(el: JsonElement): XtreamEpisode? {
        val o = el as? JsonObject ?: return null
        val id = o.str("id")
        if (id.isEmpty()) return null
        val info = o["info"] as? JsonObject // `[]` when the server has no metadata
        return XtreamEpisode(
            id = id,
            number = o.str("episode_num").toIntOrNull() ?: 0,
            title = o.str("title"),
            container = o.str("container_extension").ifEmpty { "mp4" },
            thumbnailUrl = info?.str("movie_image").orEmpty(),
            durationSecs = info?.str("duration_secs")?.toIntOrNull() ?: 0
        )
    }

    private suspend fun fetchArray(url: String): JsonArray =
        fetchElement(url) as? JsonArray ?: throw IOException("Unexpected Xtream response (check login)")

    private suspend fun fetchElement(url: String): JsonElement = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).build()
        okHttpClient.newCall(request).execute().use { response ->
            // Never include the URL in errors: it carries the password.
            if (!response.isSuccessful) throw IOException("Xtream API error: ${response.code}")
            val body = response.body?.string() ?: throw IOException("Empty response body")
            try {
                json.parseToJsonElement(body)
            } catch (e: SerializationException) {
                throw IOException("Invalid Xtream response", e)
            }
        }
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
}
