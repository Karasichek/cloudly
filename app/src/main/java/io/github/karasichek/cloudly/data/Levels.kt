package io.github.karasichek.cloudly.data

import io.github.karasichek.cloudly.api.ModelInfo

/**
 * Reasoning levels: the names the app knows how to describe. Which levels a model offers comes from
 * OpenCode's model data ([ModelInfo.variantNames]); nothing is guessed or patched into the config.
 */
object Levels {
    class Level(val id: String, val title: String, val sub: String, val bars: Int)

    val ALL = listOf(
        Level("none", "None", "Answers at once, without thinking", 0),
        Level("minimal", "Minimal", "Barely thinks, answers fast", 1),
        Level("low", "Low", "Quick and light on tokens", 1),
        Level("medium", "Medium", "A balance of speed and depth", 2),
        Level("high", "High", "Deep analysis and hard code", 3),
        Level("xhigh", "Extra High", "The most depth for hard tasks", 4),
        Level("max", "Max", "The largest thinking budget", 4),
    )

    fun of(id: String) = ALL.firstOrNull { it.id == id } ?: Level(id, id.replaceFirstChar { it.uppercase() }, "", 2)
    fun title(id: String) = if (id.isBlank()) "Auto" else of(id).title

    /** The model's levels, weakest first. */
    fun ordered(m: ModelInfo?): List<String> =
        m?.variantNames.orEmpty().sortedBy { n -> ALL.indexOfFirst { it.id == n }.let { if (it < 0) 99 else it } }
}
