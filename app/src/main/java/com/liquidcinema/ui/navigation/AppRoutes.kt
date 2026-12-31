package com.liquidcinema.ui.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation-Compose routes for LiquidCinema's single-Activity architecture.
 */
@Serializable
data object HomeRoute

@Serializable
data class SearchRoute(val autoFocus: Boolean = true)

@Serializable
data object ProfileRoute

@Serializable
data class DetailRoute(
    val sourceId: String,
    val vodId: String,
    val videoKey: String,
    val title: String,
    val posterUrl: String? = null
)

@Serializable
data class PlayerRoute(
    val sourceId: String,
    val vodId: String,
    val videoKey: String,
    val routeIndex: Int = 0,
    val episodeIndex: Int = 0
)

@Serializable
data object SourcesRoute

@Serializable
data object QrScanRoute

@Serializable
data object SettingsRoute

@Serializable
data object GlassDemoRoute
