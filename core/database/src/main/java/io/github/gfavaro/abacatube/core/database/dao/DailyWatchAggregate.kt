package io.github.gfavaro.abacatube.core.database.dao

data class DailyWatchAggregate(
    val dayTimestamp: Long,
    val totalSeconds: Int
)
