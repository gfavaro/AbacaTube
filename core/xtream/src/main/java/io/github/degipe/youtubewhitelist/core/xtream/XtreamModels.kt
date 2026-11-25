package io.github.degipe.youtubewhitelist.core.xtream

data class XtreamSeriesCategory(val id: String, val name: String)

data class XtreamSeries(
    val seriesId: String,
    val name: String,
    val coverUrl: String,
    val plot: String,
    val genre: String,
    val categoryId: String
)

data class XtreamEpisode(
    val id: String,
    val number: Int,
    val title: String,
    val container: String,
    val thumbnailUrl: String,
    val durationSecs: Int
)

data class XtreamSeason(val number: Int, val episodes: List<XtreamEpisode>)

data class XtreamSeriesDetail(
    val title: String,
    val coverUrl: String,
    val plot: String,
    val seasons: List<XtreamSeason>
)
