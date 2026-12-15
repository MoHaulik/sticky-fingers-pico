package com.nxtwebxr.stickyfingers.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.nxtwebxr.stickyfingers.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
