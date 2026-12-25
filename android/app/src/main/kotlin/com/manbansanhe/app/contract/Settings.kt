package com.manbansanhe.app.contract

import kotlinx.serialization.Serializable

@Serializable enum class Theme { LIGHT, DARK, SYSTEM }

@Serializable enum class Palette { INK, ROSE, PINE, AMBER, WISTERIA }

@Serializable enum class Icons { FROST, TRI_COLOR, BASALT }

@Serializable enum class Grid { EXPLORE, FAVORITES, DOWNLOADED, HISTORY, SEARCH }

@Serializable data class GridPrefs(val columns: Int, val limit: Int)

data class Settings(val portable: PortablePrefs, val reader: ReaderPrefs,
    val lightFrost: Boolean, val clipboard: Boolean, val grouped: Boolean,
    val sources: Map<Source, SourcePrefs>, val realm: Realm, val privacy: Privacy,
    val disguise: Disguise)
