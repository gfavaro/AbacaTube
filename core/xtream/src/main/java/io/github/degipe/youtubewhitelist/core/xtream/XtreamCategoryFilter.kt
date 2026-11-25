package io.github.degipe.youtubewhitelist.core.xtream

/**
 * Best-effort hiding of adult categories in the parent catalog browser. This is a convenience,
 * not a safety guarantee: kids only ever see whitelisted items.
 */
object XtreamCategoryFilter {

    private val adultPattern = Regex(
        """(?<![a-z])(adult\w*|xxx|porn\w*|hentai|er[óo]tic\w*|onlyfans|privacy|sexo|sex|playboy|18\s*\+)(?![a-z])|\+\s*18""",
        RegexOption.IGNORE_CASE
    )

    fun isAdult(categoryName: String): Boolean = adultPattern.containsMatchIn(categoryName)

    fun filterSafe(categories: List<XtreamSeriesCategory>): List<XtreamSeriesCategory> =
        categories.filterNot { isAdult(it.name) }
}
