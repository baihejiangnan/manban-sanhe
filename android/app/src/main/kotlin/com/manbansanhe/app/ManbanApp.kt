package com.manbansanhe.app

import android.app.Application
import com.manbansanhe.app.data.prefs.BookshelfSortStore
import com.manbansanhe.app.di.AppGraph

class ManbanApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        BookshelfSortStore.init(this)
        graph = AppGraph(this)
    }
}
