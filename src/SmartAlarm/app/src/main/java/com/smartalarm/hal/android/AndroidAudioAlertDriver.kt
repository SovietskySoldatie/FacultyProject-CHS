package com.smartalarm.hal.android

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import com.smartalarm.domain.model.AudioHapticProfile
import com.smartalarm.hal.AudioAlertDriver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AndroidAudioAlertDriver(
    private val context: Context
) : AudioAlertDriver {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var crescendoJob: Job? = null

    override fun startAlert(profile: AudioHapticProfile) {
        stopAlert()
        val uri: Uri = profile.ringtoneUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: Settings.System.DEFAULT_ALARM_ALERT_URI
            ?: return

        val targetVolume = (profile.volumePercent.coerceIn(5, 100)) / 100f
        val startVolume = if (profile.crescendoEnabled) {
            (targetVolume * 0.2f).coerceAtLeast(0.05f)
        } else {
            targetVolume
        }

        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, uri)
                isLooping = true
                prepare()
                setVolume(startVolume, startVolume)
                start()
            }
            mediaPlayer = player

            if (profile.crescendoEnabled) {
                crescendoJob = scope.launch {
                    val steps = 15
                    for (step in 1..steps) {
                        delay(1000L)
                        if (!isActive) break
                        val fraction = step.toFloat() / steps.toFloat()
                        val v = startVolume + (targetVolume - startVolume) * fraction
                        runCatching { player.setVolume(v, v) }
                    }
                }
            }
        }
    }

    override fun stopAlert() {
        crescendoJob?.cancel()
        crescendoJob = null
        mediaPlayer?.let { player ->
            runCatching { if (player.isPlaying) player.stop() }
            runCatching { player.release() }
        }
        mediaPlayer = null
    }
}
