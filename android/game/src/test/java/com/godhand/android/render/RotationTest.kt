package com.godhand.android.render

import com.godhand.android.ui.contentRotation
import org.junit.Test
import org.junit.Assert.assertEquals

class RotationTest {
    // Surface.ROTATION_0..270 = 0..3
    @Test fun landscapeIsNotRotated() {
        assertEquals(0, contentRotation(2400, 1080, 1))
        assertEquals(0, contentRotation(2400, 1080, 3))
    }
    @Test fun portraitIsRotated() {
        assertEquals(90, contentRotation(1080, 2400, 0))
        assertEquals(270, contentRotation(1080, 2400, 2))
    }
}
