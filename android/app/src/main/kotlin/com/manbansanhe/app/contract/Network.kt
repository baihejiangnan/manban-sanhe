package com.manbansanhe.app.contract

import coil3.ImageLoader
import java.io.File
import okhttp3.OkHttpClient

sealed interface ProxyPolicy {
    data object FollowSystem : ProxyPolicy
    data class Http(val host: String, val port: Int) : ProxyPolicy
    data object Direct : ProxyPolicy
}

enum class Realm { STANDARD, EX }

data class ChannelKey(val source: Source, val realm: Realm)

enum class Quality { LOW, STANDARD, HIGH, ORIGINAL }

data class SourcePrefs(val included: Boolean, val apiRoute: String, val imageRoute: String,
    val quality: Quality, val original: Boolean, val parallel: Int, val proxy: ProxyPolicy)

interface ImageTransform {
    val version: String
    suspend fun apply(page: PageRef, input: File, output: File)
}

interface SourceImageLoaderFactory {
    fun create(key: ChannelKey, client: OkHttpClient, directory: File): ImageLoader
}

interface SourceNetworkRegistry {
    fun client(key: ChannelKey): OkHttpClient
    fun loader(key: ChannelKey): ImageLoader
    fun transform(key: ChannelKey): ImageTransform?
    suspend fun <T> limited(key: ChannelKey, block: suspend () -> T): T
    suspend fun configure(key: ChannelKey, prefs: SourcePrefs)
    suspend fun clear(key: ChannelKey)
}
