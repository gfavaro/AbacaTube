package io.github.degipe.youtubewhitelist.core.common.model

/**
 * Xtream items share the whitelist table (and its unique per-profile `youtubeId` index)
 * with YouTube items, so their ids are namespaced to avoid collisions.
 */
object XtreamWhitelistIds {
    private const val SERIES_PREFIX = "xtream:series:"

    fun series(seriesId: String): String = SERIES_PREFIX + seriesId

    fun seriesIdOrNull(whitelistId: String): String? =
        whitelistId.removePrefix(SERIES_PREFIX).takeIf { whitelistId.startsWith(SERIES_PREFIX) && it.isNotEmpty() }
}
