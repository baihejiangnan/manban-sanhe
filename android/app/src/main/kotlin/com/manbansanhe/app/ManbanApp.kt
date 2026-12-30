package com.manbansanhe.app

import android.app.Application
import android.content.ComponentCallbacks2
import com.manbansanhe.app.data.prefs.BookshelfSortStore
import com.manbansanhe.app.di.AppGraph
import com.manbansanhe.app.ui.designsystem.motion.SplashPanelAssetCache

class ManbanApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        SplashPanelAssetCache.preloadAsync(this)
        BookshelfSortStore.init(this)
        graph = AppGraph(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::graph.isInitialized) {
            graph.trimMemory(level)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onLowMemory() {
        @Suppress("DEPRECATION")
        super.onLowMemory()
        if (::graph.isInitialized) {
            graph.trimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
        }
    }
}
