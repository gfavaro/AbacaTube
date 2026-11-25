package io.github.degipe.youtubewhitelist.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController

/** Store builds ship without the Xtream series source. */
const val XTREAM_AVAILABLE = false

@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.xtreamDestinations(navController: NavHostController) = Unit
