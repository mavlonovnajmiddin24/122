package com.example

import com.example.util.QrCodeEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeEncoderTest {

    @Test
    fun encodesOfflineWorkshopCardIntoValidIsoQrMatrix() {
        val payload = "USTATOP|ID:UST-QMQ-101|NOM:Qamchiq Avto|TEL:+998904122407|GPS:41.09120,70.52650"
        val matrix = QrCodeEncoder.encode(payload)

        assertTrue("Expected matrix >= 33, got ${matrix.size}", matrix.size >= 33)
        assertEquals(matrix.size, matrix.modules.size)

        // Verify top-left 7x7 finder outer border & 3x3 dark core
        for (i in 0..6) {
            assertTrue(matrix.modules[0][i])
            assertTrue(matrix.modules[6][i])
            assertTrue(matrix.modules[i][0])
            assertTrue(matrix.modules[i][6])
        }
        assertFalse(matrix.modules[1][1])
        assertTrue(matrix.modules[3][3])

        // Verify mandatory dark module at (size - 8, 8)
        assertTrue(matrix.modules[matrix.size - 8][8])
    }

    @Test
    fun encodesLongApkUrlUpToVersion9() {
        val longUrl = "https://github.com/example-org/ustatop-android/releases/download/v1.0.0/UstaTop-release-signed-universal.apk?ref=offline_highway_distribution_uzbekistan"
        val matrix = QrCodeEncoder.encode(longUrl)
        assertTrue("Expected version 7..9 matrix (45..53), got ${matrix.size}", matrix.size in 45..53)
        assertTrue(matrix.modules[matrix.size - 8][8])
    }
}
