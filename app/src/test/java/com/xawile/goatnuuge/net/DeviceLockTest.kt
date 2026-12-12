package com.xawile.goatnuuge.net

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceLockTest {
    private fun answer(body: String) = Supabase.Response(200, body)

    @Test fun otherDevice_isRecognised() {
        assertTrue(DeviceLock.isOtherDevice(answer("\"other_device\"")))
        assertTrue(DeviceLock.isOtherDevice(answer(" \"other_device\"\n")))
    }

    @Test fun thisDevice_isNotRefused() {
        assertFalse(DeviceLock.isOtherDevice(answer("\"ok\"")))
        assertFalse(DeviceLock.isOtherDevice(answer("")))
    }
}
