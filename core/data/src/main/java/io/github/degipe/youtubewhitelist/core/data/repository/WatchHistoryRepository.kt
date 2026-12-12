package io.github.degipe.youtubewhitelist.core.data.repository

import io.github.degipe.youtubewhitelist.core.data.model.WatchHistory
import io.github.degipe.youtubewhitelist.core.data.model.WatchStats
import kotlinx.coroutines.flow.Flow

interface WatchHistoryRepository {
    suspend fun recordWatch(profileId: String, videoId: String, videoTitle: String, watchedSeconds: Int)
    suspend fun recordPlaybackChunk(sessionId: String, profileId: String, videoId: String, videoTitle: String, watchedSeconds: Int)
    fun getRecentHistory(profileId: String, limit: Int = 50): Flow<List<WatchHistory>>
    suspend fun getWatchStats(profileId: String, sinceTimestamp: Long): WatchStats
    suspend fun getTotalWatchedSecondsToday(profileId: String): Int
    fun getTotalWatchedSecondsTodayFlow(profileId: String): Flow<Int>

    /** Distinct videos watched for at least [minSeconds] (default 10s — ignores accidental taps). */
    fun getWatchedVideoIds(profileId: String, minSeconds: Int = 10): Flow<Set<String>>

    /** Most recently watched videos first (YouTube ids only) for "continue watching". */
    fun getRecentlyWatched(profileId: String, limit: Int = 12): Flow<List<WatchHistory>>
}
