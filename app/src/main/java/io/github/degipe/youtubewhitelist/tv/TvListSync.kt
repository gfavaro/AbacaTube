package io.github.degipe.youtubewhitelist.tv

import io.github.degipe.youtubewhitelist.core.common.model.WhitelistItemType
import io.github.degipe.youtubewhitelist.core.database.dao.KidProfileDao
import io.github.degipe.youtubewhitelist.core.database.dao.ParentAccountDao
import io.github.degipe.youtubewhitelist.core.database.dao.WhitelistItemDao
import io.github.degipe.youtubewhitelist.core.database.entity.KidProfileEntity
import io.github.degipe.youtubewhitelist.core.database.entity.ParentAccountEntity
import io.github.degipe.youtubewhitelist.core.database.entity.WhitelistItemEntity
import io.github.degipe.youtubewhitelist.core.database.dao.CachedChannelVideoDao
import io.github.degipe.youtubewhitelist.core.database.entity.CachedChannelVideoEntity
import io.github.degipe.youtubewhitelist.core.database.YouTubeWhitelistDatabase
import androidx.room.withTransaction
import io.github.degipe.youtubewhitelist.core.export.model.ExportData
import io.github.degipe.youtubewhitelist.core.network.di.PlainOkHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * TV mode: pulls the allowlist JSON (same format as the app's export) from a server on the
 * home network and mirrors it into the local database. Pull only: nothing on the TV listens.
 *
 * Items are updated in place by youtubeId, so ids and watch history survive a sync. Items and
 * profiles that are no longer in the JSON are removed. If the server can't be reached, the
 * cached list is used.
 */
@Singleton
class TvListSync @Inject constructor(
    private val parentAccountDao: ParentAccountDao,
    private val kidProfileDao: KidProfileDao,
    private val whitelistItemDao: WhitelistItemDao,
    private val cachedChannelVideoDao: CachedChannelVideoDao,
    private val database: YouTubeWhitelistDatabase,
    @PlainOkHttp private val client: OkHttpClient
) {

    sealed interface Result {
        /** The list was fetched and applied. */
        data class Synced(val profiles: Int, val items: Int) : Result

        /** The server could not be reached or the JSON was invalid; the cached list is used. */
        data class Cached(val reason: String) : Result

        /** Nothing to show: no server answer and nothing cached. */
        data class Empty(val reason: String) : Result
    }

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun sync(url: String): Result = withContext(Dispatchers.IO) {
        val account = ensureAccount()
        val data = try {
            fetch(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext fallback(account.id, e.message ?: e.javaClass.simpleName)
        }
        if (data.profiles.isEmpty()) {
            return@withContext fallback(account.id, "The list has no profiles")
        }
        try {
            data.profiles.forEach { profile ->
                require(profile.curatedPlaylists.map { it.id }.distinct().size == profile.curatedPlaylists.size)
                require(profile.curatedPlaylists.all { it.id.matches(Regex("[A-Za-z0-9_-]+")) && it.title.isNotBlank() && it.videoIds.isNotEmpty() && it.videoIds.all { id -> id.matches(Regex("[A-Za-z0-9_-]{11}")) } && it.videoIds.distinct().size == it.videoIds.size })
            }
            database.withTransaction { apply(account.id, data) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fallback(account.id, e.message ?: "Invalid playlist")
        }
    }

    private fun fetch(url: String): ExportData {
        val request = Request.Builder().url(url).header("Cache-Control", "no-cache").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body?.string() ?: error("Empty response")
            return json.decodeFromString(ExportData.serializer(), body)
        }
    }

    private suspend fun ensureAccount(): ParentAccountEntity =
        parentAccountDao.getParentAccountOnce() ?: ParentAccountEntity(
            id = LOCAL_ACCOUNT_ID,
            googleAccountId = LOCAL_ACCOUNT_ID,
            email = "",
            pinHash = ""
        ).also { parentAccountDao.insert(it) }

    private suspend fun fallback(accountId: String, reason: String): Result =
        if (kidProfileDao.getProfileCount(accountId) > 0) Result.Cached(reason) else Result.Empty(reason)

    private suspend fun apply(accountId: String, data: ExportData): Result {
        val existing = kidProfileDao.getProfilesByParent(accountId).first().toMutableList()

        // Single-profile setups (e.g. a "kids" profile created locally before the first
        // sync): rename instead of delete+recreate, so items and history survive.
        if (existing.size == 1 && data.profiles.size == 1 && existing[0].name != data.profiles[0].name) {
            val renamed = existing[0].copy(name = data.profiles[0].name)
            kidProfileDao.update(renamed)
            existing[0] = renamed
        }

        val wantedNames = data.profiles.map { it.name }.toSet()

        // Profiles that left the list go away (their items and history cascade).
        existing.filter { it.name !in wantedNames }.forEach { kidProfileDao.delete(it) }

        var itemCount = 0
        for (exported in data.profiles) {
            val profile = existing.firstOrNull { it.name == exported.name }
                ?.copy(
                    avatarUrl = exported.avatarUrl,
                    dailyLimitMinutes = exported.dailyLimitMinutes,
                    sleepPlaylistId = exported.sleepPlaylistId
                )
                ?.also { kidProfileDao.update(it) }
                ?: KidProfileEntity(
                    id = UUID.randomUUID().toString(),
                    parentAccountId = accountId,
                    name = exported.name,
                    avatarUrl = exported.avatarUrl,
                    dailyLimitMinutes = exported.dailyLimitMinutes,
                    sleepPlaylistId = exported.sleepPlaylistId
                ).also { kidProfileDao.insert(it) }

            val curated = exported.curatedPlaylists
            val curatedIds = curated.map { "curated:${profile.id}:${it.id}" }
            val wantedIds = exported.whitelistItems.map { it.youtubeId }.toSet() + curatedIds
            // Xtream series are managed separately (parent mode) — the YouTube list
            // sync must never delete them.
            WhitelistItemType.entries
                .filter { it != WhitelistItemType.XTREAM_SERIES }
                .forEach { type ->
                whitelistItemDao.getYoutubeIdsByType(profile.id, type)
                    .filter { it !in wantedIds }
                    .forEach { gone ->
                        whitelistItemDao.findByYoutubeId(profile.id, gone)?.let { whitelistItemDao.delete(it) }
                    }
            }

            for (item in exported.whitelistItems) {
                val type = WhitelistItemType.entries.firstOrNull { it.name == item.type } ?: continue
                val current = whitelistItemDao.findByYoutubeId(profile.id, item.youtubeId)
                whitelistItemDao.insert(
                    WhitelistItemEntity(
                        id = current?.id ?: UUID.randomUUID().toString(),
                        kidProfileId = profile.id,
                        type = type,
                        youtubeId = item.youtubeId,
                        title = item.title,
                        thumbnailUrl = item.thumbnailUrl,
                        channelTitle = item.channelTitle,
                        addedAt = current?.addedAt ?: System.currentTimeMillis()
                    )
                )
                itemCount++
            }
            for (playlist in curated) {
                val key = "curated:${profile.id}:${playlist.id}"
                // Preserve titles/channel resolved from the API on earlier visits;
                // replaceVideos would otherwise reset every title to the video id.
                val previous = cachedChannelVideoDao.getVideosByChannel(key).first().associateBy { it.videoId }
                cachedChannelVideoDao.replaceVideos(key, playlist.videoIds.mapIndexed { index, id ->
                    val old = previous[id]
                    CachedChannelVideoEntity(
                        channelId = key,
                        videoId = id,
                        title = old?.title ?: id,
                        thumbnailUrl = old?.thumbnailUrl ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                        channelTitle = old?.channelTitle ?: "",
                        position = index
                    )
                })
                val current = whitelistItemDao.findByYoutubeId(profile.id, key)
                whitelistItemDao.insert(WhitelistItemEntity(
                    id = current?.id ?: UUID.randomUUID().toString(), kidProfileId = profile.id,
                    type = WhitelistItemType.PLAYLIST, youtubeId = key, title = playlist.title,
                    thumbnailUrl = "https://i.ytimg.com/vi/${playlist.videoIds.first()}/hqdefault.jpg",
                    channelTitle = null, addedAt = current?.addedAt ?: System.currentTimeMillis()
                ))
                itemCount++
            }
        }
        return Result.Synced(profiles = data.profiles.size, items = itemCount)
    }

    private companion object {
        const val LOCAL_ACCOUNT_ID = "tv-local"
    }
}
