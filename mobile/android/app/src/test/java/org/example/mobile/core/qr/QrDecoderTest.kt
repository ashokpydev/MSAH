package org.example.mobile.core.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrDecoderTest {
    private val upi = "upi://pay?pa=merchant@example&pn=Test Shop&am=10"

    @Test
    fun decodesACameraFrameWithPaddedRows() {
        val matrix = encode(upi)
        val stride = matrix.width + 32 // camera planes are often wider than the image
        assertEquals(upi, QrDecoder.decodeLuminance(luminance(matrix, stride), matrix.width, matrix.height, stride))
    }

    @Test
    fun decodesUnicodeAndLightOnDarkCodes() {
        val text = "https://example.com/?q=తెలుగు"
        val matrix = encode(text)
        val inverted = luminance(matrix, matrix.width).map { (255 - (it.toInt() and 0xFF)).toByte() }.toByteArray()
        assertEquals(text, QrDecoder.decodeLuminance(inverted, matrix.width, matrix.height))
    }

    @Test
    fun decodesPickedImagePixels() {
        val matrix = encode(upi)
        val pixels = IntArray(matrix.width * matrix.height) { i ->
            if (matrix[i % matrix.width, i / matrix.width]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
        assertEquals(upi, QrDecoder.decodePixels(pixels, matrix.width, matrix.height))
    }

    @Test
    fun blankOrInvalidInputIsNull() {
        assertNull(QrDecoder.decodeLuminance(ByteArray(200 * 200) { 255.toByte() }, 200, 200))
        assertNull(QrDecoder.decodeLuminance(ByteArray(10), 0, 10))
        assertNull(QrDecoder.decodeLuminance(ByteArray(100), 10, 10, rowStride = 5))
        assertNull(QrDecoder.decodePixels(IntArray(4), 10, 10))
    }

    private fun encode(text: String): BitMatrix =
        QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 240, 240, mapOf(EncodeHintType.CHARACTER_SET to "UTF-8"))

    private fun luminance(matrix: BitMatrix, stride: Int): ByteArray {
        val bytes = ByteArray(stride * matrix.height) { 255.toByte() }
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            if (matrix[x, y]) bytes[y * stride + x] = 0
        }
        return bytes
    }
}
