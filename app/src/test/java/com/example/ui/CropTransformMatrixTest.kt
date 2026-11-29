package com.example.ui

import com.example.data.ImageUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CropTransformMatrixTest {

    @Test
    fun computeConsistentOutputSize_returnsDeterministicEvenDimensions() {
        val (sqW, sqH) = ImageUtils.computeConsistentOutputSize(1f, 1440)
        assertEquals(1440, sqW)
        assertEquals(1440, sqH)

        val (portW, portH) = ImageUtils.computeConsistentOutputSize(4f / 5f, 1440)
        assertEquals(1152, portW)
        assertEquals(1440, portH)

        val (reelW, reelH) = ImageUtils.computeConsistentOutputSize(9f / 16f, 1440)
        assertEquals(810, reelW)
        assertEquals(1440, reelH)

        val (wideW, wideH) = ImageUtils.computeConsistentOutputSize(16f / 9f, 1440)
        assertEquals(1440, wideW)
        assertEquals(810, wideH)

        assertEquals(0, sqW % 2)
        assertEquals(0, portW % 2)
        assertEquals(0, reelW % 2)
        assertEquals(0, wideH % 2)
    }

    @Test
    fun computeConsistentOutputSize_clampsExtremeInputsSafely() {
        val (tinyW, tinyH) = ImageUtils.computeConsistentOutputSize(1f, 10)
        assertTrue(tinyW >= 64 && tinyH >= 64)

        val (hugeW, hugeH) = ImageUtils.computeConsistentOutputSize(1f, 9999)
        assertEquals(2048, hugeW)
        assertEquals(2048, hugeH)
    }
}
