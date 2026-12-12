package com.smartalarm.hal

import kotlinx.coroutines.flow.Flow

/**
 * Future HAL contracts aligned with reqs/reqs.md Platform Domain.
 * Implement these in Phase 2+ to connect CameraX (VLM + QR/Barcode) and SensorManager (IMU).
 */
data class CameraFramePacket(
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val timestampNanos: Long,
    val frameBytes: ByteArray
)

data class InertialSample(
    val ax: Float,
    val ay: Float,
    val az: Float,
    val gx: Float,
    val gy: Float,
    val gz: Float,
    val timestampNanos: Long
)

interface CameraFrameProvider {
    fun startFrames(): Flow<CameraFramePacket>
    fun stop()
}

interface InertialSensorProvider {
    fun startSampling(rateHz: Int = 50): Flow<InertialSample>
    fun stop()
}
