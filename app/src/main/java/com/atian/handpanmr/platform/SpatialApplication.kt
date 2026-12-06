package com.atian.handpanmr.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.atian.handpanmr.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
