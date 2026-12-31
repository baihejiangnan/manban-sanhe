package com.manbansanhe.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.manbansanhe.app.contract.Disguise
import com.manbansanhe.app.contract.Grid
import com.manbansanhe.app.contract.GridPrefs
import com.manbansanhe.app.contract.Icons
import com.manbansanhe.app.contract.Palette
import com.manbansanhe.app.contract.PortablePrefs
import com.manbansanhe.app.contract.Privacy
import com.manbansanhe.app.contract.ProxyPolicy
import com.manbansanhe.app.contract.Quality
import com.manbansanhe.app.contract.ReaderLoadStyle
import com.manbansanhe.app.contract.ReaderPrefs
import com.manbansanhe.app.contract.ReadingMode
import com.manbansanhe.app.contract.Realm
import com.manbansanhe.app.contract.Settings
import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.contract.SourcePrefs
import com.manbansanhe.app.contract.Theme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsCorruptionException(message: String, cause: Throwable? = null) :
    IllegalStateException(message, cause)

/**
 * Owner of the singleton `settings.preferences_pb` store.
 *
 * [update] never changes [Settings.disguise]; only [setDisguise] may write it.
 */
class SettingsStore internal constructor(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.settingsDataStore)

    val settings: Flow<Settings> = store.data
        .map { decodeSettings(it) }
        .distinctUntilChanged()

    suspend fun update(transform: (Settings) -> Settings) {
        store.edit { prefs ->
            val current = decodeSettings(prefs)
            val requested = transform(current)
            val resolved = resolveUpdate(current, requested)
            writeSettings(prefs, resolved)
        }
    }

    internal suspend fun setDisguise(value: Disguise) {
        store.edit { prefs ->
            val current = decodeSettings(prefs)
            writeSettings(prefs, current.copy(disguise = value))
        }
    }
}

internal class SourceKeys(source: Source) {
    private val prefix = "source.${source.keyName()}"

    val included = booleanPreferencesKey("$prefix.included")
    val original = booleanPreferencesKey("$prefix.original")
    val apiRoute = stringPreferencesKey("$prefix.api_route")
    val imageRoute = stringPreferencesKey("$prefix.image_route")
    val quality = stringPreferencesKey("$prefix.quality")
    val parallel = intPreferencesKey("$prefix.parallel")
    val proxyMode = stringPreferencesKey("$prefix.proxy.mode")
    val proxyHost = stringPreferencesKey("$prefix.proxy.host")
    val proxyPort = intPreferencesKey("$prefix.proxy.port")
    val realm: Preferences.Key<String>? =
        if (source == Source.EH) stringPreferencesKey("source.eh.realm") else null
}

internal object SettingsKeys {
    val uiTheme = stringPreferencesKey("ui.theme")
    val uiPalette = stringPreferencesKey("ui.palette")
    val uiIcons = stringPreferencesKey("ui.icons")
    val uiSplash = booleanPreferencesKey("ui.splash")
    val uiLightFrost = booleanPreferencesKey("ui.light_frost")

    val gridColumns: Map<Grid, Preferences.Key<Int>> = Grid.entries.associateWith {
        intPreferencesKey("grid.${it.keyName()}.columns")
    }
    val gridLimit: Map<Grid, Preferences.Key<Int>> = Grid.entries.associateWith {
        intPreferencesKey("grid.${it.keyName()}.limit")
    }

    val readerMode = stringPreferencesKey("reader.mode")
    val readerStyle = stringPreferencesKey("reader.style")
    val readerDim = floatPreferencesKey("reader.dim")
    val readerOled = booleanPreferencesKey("reader.oled")
    val readerKeepOn = booleanPreferencesKey("reader.keep_on")
    val readerVolumeKeys = booleanPreferencesKey("reader.volume_keys")

    val searchClipboard = booleanPreferencesKey("search.clipboard")
    val shelfGrouped = booleanPreferencesKey("shelf.grouped")

    val sources: Map<Source, SourceKeys> = Source.entries.associateWith { SourceKeys(it) }

    val privacyPreventScreenshots = booleanPreferencesKey("privacy.prevent_screenshots")
    val privacyHideRecents = booleanPreferencesKey("privacy.hide_recents")
    val privacyCoverVeil = booleanPreferencesKey("privacy.cover_veil")
    val launcherDesired = stringPreferencesKey("launcher.desired")
}

private fun Source.keyName(): String = when (this) {
    Source.JM -> "jm"
    Source.PICA -> "pica"
    Source.EH -> "eh"
}

private fun Grid.keyName(): String = when (this) {
    Grid.EXPLORE -> "explore"
    Grid.FAVORITES -> "favorites"
    Grid.DOWNLOADED -> "downloaded"
    Grid.HISTORY -> "history"
    Grid.SEARCH -> "search"
}

private fun Grid.defaultLimit(): Int = when (this) {
    Grid.EXPLORE, Grid.SEARCH -> 40
    Grid.FAVORITES, Grid.DOWNLOADED, Grid.HISTORY -> 24
}

private val ALLOWED_GRID_LIMITS = setOf(12, 24, 36, 40)

/** Cycles the direct grid-column presets: Auto -> 2 -> 3 -> 4 -> Auto. */
fun nextGridColumns(current: Int): Int = when (current) {
    0 -> 2
    2 -> 3
    3 -> 4
    else -> 0
}
private const val MAX_PARALLEL = 4

internal fun decodeSettings(prefs: Preferences): Settings {
    val portable = PortablePrefs(
        theme = prefs.decodeEnum(SettingsKeys.uiTheme, Theme.LIGHT),
        palette = prefs.decodeEnum(SettingsKeys.uiPalette, Palette.INK),
        icons = prefs.decodeEnum(SettingsKeys.uiIcons, Icons.FROST),
        splash = prefs.decodeBoolean(SettingsKeys.uiSplash, true),
        style = prefs.decodeEnum(SettingsKeys.readerStyle, ReaderLoadStyle.LEVEL_BARS),
        grids = Grid.entries.associateWith { grid ->
            GridPrefs(
                columns = prefs.decodeInt(SettingsKeys.gridColumns.getValue(grid), 0),
                limit = prefs.decodeInt(SettingsKeys.gridLimit.getValue(grid), grid.defaultLimit()),
            )
        },
    )

    val reader = ReaderPrefs(
        mode = prefs.decodeEnum(SettingsKeys.readerMode, ReadingMode.WEBTOON),
        style = portable.style,
        dim = prefs.decodeFloat(SettingsKeys.readerDim, 0f),
        oled = prefs.decodeBoolean(SettingsKeys.readerOled, false),
        keepOn = prefs.decodeBoolean(SettingsKeys.readerKeepOn, false),
        volumeKeys = prefs.decodeBoolean(SettingsKeys.readerVolumeKeys, true),
    )

    val sources = Source.entries.associateWith { source ->
        decodeSourcePrefs(prefs, source, SettingsKeys.sources.getValue(source))
    }

    val settings = Settings(
        portable = portable,
        reader = reader,
        lightFrost = prefs.decodeBoolean(SettingsKeys.uiLightFrost, false),
        clipboard = prefs.decodeBoolean(SettingsKeys.searchClipboard, false),
        grouped = prefs.decodeBoolean(SettingsKeys.shelfGrouped, false),
        sources = sources,
        realm = prefs.decodeEnum(SettingsKeys.sources.getValue(Source.EH).realm!!, Realm.STANDARD),
        privacy = Privacy(
            preventScreenshots = prefs.decodeBoolean(SettingsKeys.privacyPreventScreenshots, false),
            hideRecents = prefs.decodeBoolean(SettingsKeys.privacyHideRecents, true),
            coverVeil = prefs.decodeBoolean(SettingsKeys.privacyCoverVeil, false),
        ),
        disguise = prefs.decodeEnum(SettingsKeys.launcherDesired, Disguise.DEFAULT),
    )

    try {
        validateSettings(settings)
    } catch (error: IllegalArgumentException) {
        throw SettingsCorruptionException(error.message ?: "Invalid persisted settings", error)
    }
    return settings
}

private fun decodeSourcePrefs(
    prefs: Preferences,
    source: Source,
    keys: SourceKeys,
): SourcePrefs {
    val proxy = when (val mode = prefs.decodeString(keys.proxyMode, "SYSTEM")) {
        "SYSTEM" -> ProxyPolicy.FollowSystem
        "DIRECT" -> ProxyPolicy.Direct
        "HTTP" -> {
            val host = prefs.decodeRequiredString(keys.proxyHost)
            val port = prefs.decodeRequiredInt(keys.proxyPort)
            ProxyPolicy.Http(host, port)
        }
        else -> throw SettingsCorruptionException(
            "Invalid proxy mode '$mode' for ${source.name}",
        )
    }

    return SourcePrefs(
        // 哔咔与 E 站在未登录时默认不参与三源聚合，避免无账号/无代理用户反复触发超时与登录报错；登录后自动开启
        included = prefs.decodeBoolean(keys.included, source == Source.JM),
        apiRoute = prefs.decodeString(keys.apiRoute, "AUTO"),
        imageRoute = prefs.decodeString(keys.imageRoute, "AUTO"),
        quality = prefs.decodeEnum(keys.quality, Quality.HIGH),
        original = prefs.decodeBoolean(keys.original, false),
        parallel = prefs.decodeInt(
            keys.parallel,
            if (source == Source.EH) 2 else 4,
        ),
        proxy = proxy,
    )
}

private fun Preferences.raw(key: Preferences.Key<*>): Any? = asMap()[key]

private fun Preferences.decodeBoolean(key: Preferences.Key<Boolean>, default: Boolean): Boolean {
    val value = raw(key) ?: return default
    return value as? Boolean ?: throw SettingsCorruptionException(
        "Expected Boolean for key '${key.name}', found ${value.javaClass.simpleName}",
    )
}

private fun Preferences.decodeInt(key: Preferences.Key<Int>, default: Int): Int {
    val value = raw(key) ?: return default
    return value as? Int ?: throw SettingsCorruptionException(
        "Expected Int for key '${key.name}', found ${value.javaClass.simpleName}",
    )
}

private fun Preferences.decodeRequiredInt(key: Preferences.Key<Int>): Int =
    raw(key)?.let { value ->
        value as? Int ?: throw SettingsCorruptionException(
            "Expected Int for key '${key.name}', found ${value.javaClass.simpleName}",
        )
    } ?: throw SettingsCorruptionException("Missing required key '${key.name}'")

private fun Preferences.decodeFloat(key: Preferences.Key<Float>, default: Float): Float {
    val value = raw(key) ?: return default
    return value as? Float ?: throw SettingsCorruptionException(
        "Expected Float for key '${key.name}', found ${value.javaClass.simpleName}",
    )
}

private fun Preferences.decodeString(key: Preferences.Key<String>, default: String): String {
    val value = raw(key) ?: return default
    return value as? String ?: throw SettingsCorruptionException(
        "Expected String for key '${key.name}', found ${value.javaClass.simpleName}",
    )
}

private fun Preferences.decodeRequiredString(key: Preferences.Key<String>): String =
    raw(key)?.let { value ->
        value as? String ?: throw SettingsCorruptionException(
            "Expected String for key '${key.name}', found ${value.javaClass.simpleName}",
        )
    } ?: throw SettingsCorruptionException("Missing required key '${key.name}'")

private inline fun <reified E : Enum<E>> Preferences.decodeEnum(
    key: Preferences.Key<String>,
    default: E,
): E {
    val value = raw(key) ?: return default
    val name = value as? String ?: throw SettingsCorruptionException(
        "Expected enum name String for key '${key.name}', found ${value.javaClass.simpleName}",
    )
    return enumValues<E>().firstOrNull { it.name == name }
        ?: throw SettingsCorruptionException("Unknown enum value '$name' for '${key.name}'")
}

/**
 * Applies an [update] transform on top of a valid persisted snapshot and validates
 * the complete result. Disguise is owned by [SettingsStore.setDisguise].
 */
internal fun resolveUpdate(current: Settings, requested: Settings): Settings {
    require(requested.disguise == current.disguise) {
        "disguise can only be changed via SettingsStore.setDisguise"
    }

    val oldStyle = current.portable.style
    val requestedPortableStyle = requested.portable.style
    val requestedReaderStyle = requested.reader.style
    val style = when {
        requestedPortableStyle == requestedReaderStyle -> requestedPortableStyle
        requestedPortableStyle != oldStyle && requestedReaderStyle == current.reader.style ->
            requestedPortableStyle
        requestedReaderStyle != oldStyle && requestedPortableStyle == current.portable.style ->
            requestedReaderStyle
        else -> throw IllegalArgumentException(
            "portable.style and reader.style must refer to the same shared value",
        )
    }

    val resolved = requested.copy(
        portable = requested.portable.copy(style = style),
        reader = requested.reader.copy(style = style),
    )
    validateSettings(resolved)
    return resolved
}

internal fun writeSettings(prefs: MutablePreferences, settings: Settings) {
    prefs.clear()

    prefs[SettingsKeys.uiTheme] = settings.portable.theme.name
    prefs[SettingsKeys.uiPalette] = settings.portable.palette.name
    prefs[SettingsKeys.uiIcons] = settings.portable.icons.name
    prefs[SettingsKeys.uiSplash] = settings.portable.splash
    prefs[SettingsKeys.uiLightFrost] = settings.lightFrost

    Grid.entries.forEach { grid ->
        val value = settings.portable.grids.getValue(grid)
        prefs[SettingsKeys.gridColumns.getValue(grid)] = value.columns
        prefs[SettingsKeys.gridLimit.getValue(grid)] = value.limit
    }

    prefs[SettingsKeys.readerMode] = settings.reader.mode.name
    prefs[SettingsKeys.readerStyle] = settings.reader.style.name
    prefs[SettingsKeys.readerDim] = settings.reader.dim
    prefs[SettingsKeys.readerOled] = settings.reader.oled
    prefs[SettingsKeys.readerKeepOn] = settings.reader.keepOn
    prefs[SettingsKeys.readerVolumeKeys] = settings.reader.volumeKeys

    prefs[SettingsKeys.searchClipboard] = settings.clipboard
    prefs[SettingsKeys.shelfGrouped] = settings.grouped

    Source.entries.forEach { source ->
        val value = settings.sources.getValue(source)
        val keys = SettingsKeys.sources.getValue(source)
        prefs[keys.included] = value.included
        prefs[keys.original] = value.original
        prefs[keys.apiRoute] = value.apiRoute
        prefs[keys.imageRoute] = value.imageRoute
        prefs[keys.quality] = value.quality.name
        prefs[keys.parallel] = value.parallel
        when (val proxy = value.proxy) {
            ProxyPolicy.FollowSystem -> prefs[keys.proxyMode] = "SYSTEM"
            ProxyPolicy.Direct -> prefs[keys.proxyMode] = "DIRECT"
            is ProxyPolicy.Http -> {
                prefs[keys.proxyMode] = "HTTP"
                prefs[keys.proxyHost] = proxy.host
                prefs[keys.proxyPort] = proxy.port
            }
        }
    }
    SettingsKeys.sources.getValue(Source.EH).realm?.let { key ->
        prefs[key] = settings.realm.name
    }

    prefs[SettingsKeys.privacyPreventScreenshots] = settings.privacy.preventScreenshots
    prefs[SettingsKeys.privacyHideRecents] = settings.privacy.hideRecents
    prefs[SettingsKeys.privacyCoverVeil] = settings.privacy.coverVeil
    prefs[SettingsKeys.launcherDesired] = settings.disguise.name
}

internal fun validateSettings(settings: Settings) {
    require(settings.portable.style == settings.reader.style) {
        "portable.style and reader.style must match"
    }
    require(settings.reader.dim.isFinite() && settings.reader.dim in 0f..1f) {
        "reader.dim must be finite and in [0, 1]"
    }
    require(settings.portable.grids.keys == Grid.entries.toSet()) {
        "portable.grids must contain every Grid"
    }
    settings.portable.grids.forEach { (grid, prefs) ->
        require(prefs.columns in 0..6) {
            "grid.${grid.name.lowercase()}.columns must be 0 or 1..6"
        }
        require(prefs.limit in ALLOWED_GRID_LIMITS) {
            "grid.${grid.name.lowercase()}.limit must be one of $ALLOWED_GRID_LIMITS"
        }
    }
    require(settings.sources.keys == Source.entries.toSet()) {
        "sources must contain every Source"
    }
    Source.entries.forEach { source ->
        validateSourcePrefs(source, settings.sources.getValue(source))
    }
    require(settings.sources.values.any { it.included }) {
        "at least one source must be included"
    }
}

/**
 * Shared validation for persisted settings and [SourceNetworkRegistry] configuration.
 * Strings are opaque route ids, never URLs/hosts/paths/credentials; HTTP proxy hosts
 * must be bare host names and ports must be in 1..65535.
 */
fun validateSourcePrefs(source: Source, prefs: SourcePrefs) {
    val maxParallel = if (source == Source.EH) 2 else MAX_PARALLEL
    require(prefs.parallel in 1..maxParallel) {
        "${source.name} parallel must be in 1..$maxParallel"
    }
    require(isSafeRouteId(prefs.apiRoute)) {
        "${source.name} apiRoute must be a safe route id"
    }
    require(isSafeRouteId(prefs.imageRoute)) {
        "${source.name} imageRoute must be a safe route id"
    }
    when (val proxy = prefs.proxy) {
        ProxyPolicy.FollowSystem, ProxyPolicy.Direct -> Unit
        is ProxyPolicy.Http -> {
            require(isSafeProxyHost(proxy.host)) {
                "${source.name} proxy host must be a bare host without credentials or path"
            }
            require(proxy.port in 1..65535) {
                "${source.name} proxy port must be in 1..65535"
            }
        }
    }
}

private val ROUTE_ID = Regex("[A-Za-z][A-Za-z0-9_-]{0,31}")

private fun isSafeRouteId(value: String): Boolean = ROUTE_ID.matches(value)

private fun isSafeProxyHost(host: String): Boolean {
    if (host.isEmpty() || host.length > 253) return false
    if (host.any { it.code < 0x21 || it.code > 0x7e }) return false
    if (host.any { it == '/' || it == '\\' || it == '?' || it == '#' || it == '@' || it == ':' }) {
        return false
    }
    val labels = host.split('.')
    if (labels.any { label ->
            label.isEmpty() || label.length > 63 ||
                !label.first().isAsciiLetterOrDigit() ||
                !label.last().isAsciiLetterOrDigit() ||
                label.any { !it.isAsciiLetterOrDigit() && it != '-' }
        }
    ) {
        return false
    }
    if (labels.all { label -> label.all { it.isAsciiDigit() } }) {
        return labels.size == 4 && labels.all { label -> label.toIntOrNull() in 0..255 }
    }
    return true
}

private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'
private fun Char.isAsciiLetterOrDigit(): Boolean =
    this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'
