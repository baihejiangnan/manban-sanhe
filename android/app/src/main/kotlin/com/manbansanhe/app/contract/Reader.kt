package com.manbansanhe.app.contract

import android.graphics.Bitmap
import android.view.KeyEvent
import java.io.Closeable
import java.io.File
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

@Serializable enum class ReadingMode { WEBTOON, MANGA_RTL, MANGA_LTR }

@Serializable enum class ReaderLoadStyle { LEVEL_BARS, TREFOIL, BOOK, ORBIT, PANELS, DROPS, RANDOM }

enum class LoadScene { SPLASH, SEARCH, DETAIL, LIST, REFRESH, READER }

data class ReaderPrefs(val mode: ReadingMode, val style: ReaderLoadStyle, val dim: Float,
    val oled: Boolean, val keepOn: Boolean, val volumeKeys: Boolean)

data class TileSpec(val page: PageRef, val left: Int, val top: Int, val right: Int,
                    val bottom: Int, val sample: Int)

data class Tile(val spec: TileSpec, val bitmap: Bitmap, val generation: Long)

interface LongImageTileDecoder : Closeable {
    val width: Int
    val height: Int
    suspend fun decode(spec: TileSpec): Bitmap
}

fun interface DecoderFactory { suspend fun open(file: File): LongImageTileDecoder }

data class Viewport(val visible: List<TileSpec>, val ahead: List<TileSpec>, val generation: Long)

interface ReaderEngine : Closeable {
    val tiles: StateFlow<List<Tile>>
    fun viewport(value: Viewport)
    suspend fun resolve(anchor: ReadingAnchor): List<PageRef>
    fun cancel()
}

enum class Turn { PREVIOUS, NEXT }

data class VolumeState(val resumed: Boolean, val unlocked: Boolean, val readerVisible: Boolean,
    val dialogOpen: Boolean, val enabled: Boolean)

interface VolumeInterceptor {
    fun update(state: VolumeState)
    fun dispatch(event: KeyEvent, turn: (Turn) -> Unit): Boolean
}
