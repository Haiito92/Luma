package com.example.luma.data.remote.messaging

import com.example.luma.data.LumaApplication
import com.google.firebase.messaging.FirebaseMessagingService
import kotlinx.coroutines.launch

class LumaMessagingService: FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        super.onNewToken(token)

        val app = application as LumaApplication
        val container = app.container

        container.appScope.launch {
            container.fcmRepository.registerToken(token)
        }
    }
}