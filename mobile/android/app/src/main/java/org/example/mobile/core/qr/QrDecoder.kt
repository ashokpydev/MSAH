package org.example.mobile.core.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

/**
 * QR decoding with ZXing (Apache-2.0). Pure Java/Kotlin, entirely on this phone: no model
 * download, no usage logging and no network access. Frames and images are never stored.
 */
object QrDecoder {
    private val fastHints = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.CHARACTER_SET to "UTF-8",
    )
    private val thoroughHints = fastHints + (DecodeHintType.TRY_HARDER to true)

    /**
     * Decodes a camera frame's luminance (Y) plane. [rowStride] is the plane's bytes per row,
     * which can be wider than [width].
     */
    fun decodeLuminance(luminance: ByteArray, width: Int, height: Int, rowStride: Int = width): String? {
        if (width <= 0 || height <= 0 || rowStride < width) return null
        val source = PlanarYUVLuminanceSource(luminance, rowStride, height, 0, 0, width, height, false)
        return decode(source, thoroughly = false)
    }

    /** Decodes ARGB pixels, for example from an image the user picked. */
    fun decodePixels(pixels: IntArray, width: Int, height: Int): String? {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return null
        return decode(RGBLuminanceSource(width, height, pixels), thoroughly = true)
    }

    private fun decode(source: LuminanceSource, thoroughly: Boolean): String? {
        val hints = if (thoroughly) thoroughHints else fastHints
        // Also try the inverted image: some codes are printed light-on-dark.
        for (candidate in listOf(source, source.invert())) {
            val reader = QRCodeReader()
            try {
                return reader.decode(BinaryBitmap(HybridBinarizer(candidate)), hints).text
                    ?.takeIf { it.isNotBlank() }
            } catch (_: ReaderException) {
                // No code in this candidate; try the next one.
            } catch (_: IllegalArgumentException) {
                return null
            } finally {
                reader.reset()
            }
        }
        return null
    }
}
