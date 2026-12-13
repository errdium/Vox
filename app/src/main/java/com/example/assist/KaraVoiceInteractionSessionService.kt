package com.example.assist

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import com.example.MainActivity

class KaraVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        return KaraVoiceInteractionSession(this)
    }
}

private class KaraVoiceInteractionSession(
    private val serviceContext: Context
) : VoiceInteractionSession(serviceContext) {

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        val launchIntent = Intent(serviceContext, MainActivity::class.java).apply {
            action = Intent.ACTION_ASSIST
            putExtra(DigitalAssistantHelper.EXTRA_OPEN_ASSIST, true)
            putExtra(DigitalAssistantHelper.EXTRA_START_VOICE_CAPTURE, true)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }
        val launchedViaSession = runCatching {
            startAssistantActivity(launchIntent)
        }.isSuccess
        if (!launchedViaSession) {
            runCatching { serviceContext.startActivity(launchIntent) }
        }
        runCatching { hide() }
    }
}
