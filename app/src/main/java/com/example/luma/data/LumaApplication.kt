package com.example.luma.data

import android.app.Application

class LumaApplication: Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        container.initialize()
    }
}