package com.example.recstatus

import android.media.MediaRecorder.AudioSource

enum class RecStatus { REC, NOT_REC, UNKNOWN }

data class AudioClient(val source: Int, val silenced: Boolean)

/**
 * Pure decision logic. A false REC is the worst failure, so REC needs both signals,
 * and any contradictory or ambiguous combination is UNKNOWN.
 *
 * @param camerasInUse null until the initial state of every camera has been reported.
 */
fun decide(camerasInUse: Set<String>?, audio: List<AudioClient>): RecStatus {
    if (camerasInUse == null) return RecStatus.UNKNOWN
    val cameraActive = camerasInUse.isNotEmpty()
    val camcorder = audio.filter { it.source == AudioSource.CAMCORDER }
    return when {
        cameraActive && camcorder.any { !it.silenced } -> RecStatus.REC
        // Camcorder audio that is silenced, or that has no camera behind it.
        camcorder.isNotEmpty() -> RecStatus.UNKNOWN
        // Some other app, or the camera using an unexpected source.
        cameraActive && audio.isNotEmpty() -> RecStatus.UNKNOWN
        else -> RecStatus.NOT_REC
    }
}

fun sourceName(source: Int): String = when (source) {
    AudioSource.DEFAULT -> "DEFAULT"
    AudioSource.MIC -> "MIC"
    AudioSource.VOICE_UPLINK -> "VOICE_UPLINK"
    AudioSource.VOICE_DOWNLINK -> "VOICE_DOWNLINK"
    AudioSource.VOICE_CALL -> "VOICE_CALL"
    AudioSource.CAMCORDER -> "CAMCORDER"
    AudioSource.VOICE_RECOGNITION -> "VOICE_RECOGNITION"
    AudioSource.VOICE_COMMUNICATION -> "VOICE_COMMUNICATION"
    AudioSource.UNPROCESSED -> "UNPROCESSED"
    AudioSource.VOICE_PERFORMANCE -> "VOICE_PERFORMANCE"
    else -> "SOURCE_$source"
}
