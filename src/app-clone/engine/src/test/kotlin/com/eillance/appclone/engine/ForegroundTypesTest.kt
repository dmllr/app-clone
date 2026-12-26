package com.eillance.appclone.engine

import android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
import android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
import android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
import android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST
import android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
import android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
import com.eillance.appclone.engine.guest.ForegroundTypes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ForegroundTypesTest {
    private val some = FOREGROUND_SERVICE_TYPE_DATA_SYNC or FOREGROUND_SERVICE_TYPE_MICROPHONE
    private val all = some or FOREGROUND_SERVICE_TYPE_CAMERA or FOREGROUND_SERVICE_TYPE_LOCATION or FOREGROUND_SERVICE_TYPE_SPECIAL_USE

    @Test
    fun `the type the guest asks for comes before the one in its manifest`() {
        assertEquals(FOREGROUND_SERVICE_TYPE_LOCATION, ForegroundTypes.choose(FOREGROUND_SERVICE_TYPE_LOCATION, FOREGROUND_SERVICE_TYPE_CAMERA, all, 34))
        for (unspecified in listOf(0, FOREGROUND_SERVICE_TYPE_MANIFEST)) {
            assertEquals(FOREGROUND_SERVICE_TYPE_CAMERA, ForegroundTypes.choose(unspecified, FOREGROUND_SERVICE_TYPE_CAMERA, all, 34))
        }
    }

    @Test
    fun `a guest without any type gets the special one where Android wants a type`() {
        assertEquals(FOREGROUND_SERVICE_TYPE_SPECIAL_USE, ForegroundTypes.choose(0, 0, all, 34))
        assertEquals(0, ForegroundTypes.choose(0, 0, all, 33))
    }

    @Test
    fun `of several types those that the host has remain`() {
        val call = FOREGROUND_SERVICE_TYPE_CAMERA or FOREGROUND_SERVICE_TYPE_MICROPHONE
        assertEquals(FOREGROUND_SERVICE_TYPE_MICROPHONE, ForegroundTypes.choose(call, 0, some, 34))
    }

    @Test
    fun `without a common type there is no foreground where Android wants a type`() {
        assertNull(ForegroundTypes.choose(FOREGROUND_SERVICE_TYPE_LOCATION, 0, some, 34))
        assertNull(ForegroundTypes.choose(0, 0, some, 34))
        assertEquals(0, ForegroundTypes.choose(FOREGROUND_SERVICE_TYPE_LOCATION, 0, some, 33))
    }
}
