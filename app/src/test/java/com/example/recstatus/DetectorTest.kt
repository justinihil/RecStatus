package com.example.recstatus

import android.media.MediaRecorder.AudioSource
import org.junit.Assert.assertEquals
import org.junit.Test

class DetectorTest {
    private val camera = setOf("0")
    private val camcorder = AudioClient(AudioSource.CAMCORDER, silenced = false)

    @Test fun recNeedsCameraAndCamcorder() =
        assertEquals(RecStatus.REC, decide(camera, listOf(camcorder)))

    @Test fun idleIsNotRec() = assertEquals(RecStatus.NOT_REC, decide(emptySet(), emptyList()))

    @Test fun previewWithoutAudioIsNotRec() =
        assertEquals(RecStatus.NOT_REC, decide(camera, emptyList()))

    @Test fun unknownBeforeCameraStateArrives() =
        assertEquals(RecStatus.UNKNOWN, decide(null, listOf(camcorder)))

    @Test fun camcorderWithoutCameraIsUnknown() =
        assertEquals(RecStatus.UNKNOWN, decide(emptySet(), listOf(camcorder)))

    @Test fun silencedCamcorderIsUnknown() =
        assertEquals(RecStatus.UNKNOWN, decide(camera, listOf(camcorder.copy(silenced = true))))

    @Test fun cameraWithOtherAudioIsUnknown() = assertEquals(
        RecStatus.UNKNOWN,
        decide(camera, listOf(AudioClient(AudioSource.MIC, silenced = false))),
    )

    @Test fun otherAudioWithoutCameraIsNotRec() = assertEquals(
        RecStatus.NOT_REC,
        decide(emptySet(), listOf(AudioClient(AudioSource.MIC, silenced = false))),
    )
}
