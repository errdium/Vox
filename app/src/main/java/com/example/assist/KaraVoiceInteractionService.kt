package com.example.assist

import android.service.voice.VoiceInteractionService

/**
 * Registers Kara as an Android system VoiceInteractionService (Digital Assistant)
 * so it can be launched from the power button long-press or system assistant gesture.
 */
class KaraVoiceInteractionService : VoiceInteractionService() {
    override fun onReady() {
        super.onReady()
    }
}
