package com.cleangoal.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.cleangoal.app.core.di.CoreContainer
import com.cleangoal.app.data.di.DataContainer

class CleanGoalApp : Application(), ImageLoaderFactory {

    lateinit var coreContainer: CoreContainer
        private set

    val dataContainer: DataContainer by lazy {
        DataContainer(coreContainer)
    }

    override fun onCreate() {
        super.onCreate()
        coreContainer = CoreContainer(applicationContext)
    }

    override fun newImageLoader(): ImageLoader = coreContainer.imageLoader
}
