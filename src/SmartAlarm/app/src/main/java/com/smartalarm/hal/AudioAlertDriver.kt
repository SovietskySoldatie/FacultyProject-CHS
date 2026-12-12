package com.smartalarm.hal

import com.smartalarm.domain.model.AudioHapticProfile

interface AudioAlertDriver {
    fun startAlert(profile: AudioHapticProfile)
    fun stopAlert()
}
