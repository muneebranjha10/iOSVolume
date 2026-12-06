package com.s23hype.iosvolume

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.Log

/** GlassBoard v1.1-beta6 soft-backdrop helper, supplied source. */
internal class SoftBackdropBlur {
    private var blurScratchA: IntArray = IntArray(0)
    private var blurScratchB: IntArray = IntArray(0)
    private val blurScalePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val blurSrcRect = Rect()
    private val blurDstRect = Rect()

    fun computeLiquidBodySoftness(blurRadiusPx: Int): Float {
        if (blurRadiusPx <= 2) return 0f

        return ((blurRadiusPx - 2) / 12f).coerceIn(0f, 1f)
    }

    fun computeBitmapFingerprint(bmp: Bitmap): Long {
        val w = bmp.width
        val h = bmp.height
        if (w < 16 || h < 24) return 0L
        var hash = (w.toLong() shl 32) xor h.toLong()

        val ys = intArrayOf(
            1,
            (h / 24).coerceIn(2, h - 1),
            (h / 10).coerceIn(3, h - 1),
            (h * 2) / 9,
            (h * 4) / 9,
            (h * 5) / 9,
            (h * 7) / 9,
            (h - (h / 10).coerceAtLeast(3)).coerceAtLeast(0),
            (h - (h / 24).coerceAtLeast(2)).coerceAtLeast(0),
            h - 2
        )
        for (py in ys) {
            for (gx in 1..8) {
                val px = (w * gx) / 9
                val c = bmp.getPixel(px, py)
                val q = (c and 0x00FCFCFC).toLong()
                hash = hash * 1315423911L xor q
            }
        }
        return hash
    }

    fun createFastSoftBackdrop(sharp: Bitmap, blurRadiusPx: Int, boardWidthPx: Int): Bitmap? {
        return try {

            val targetW = when {
                blurRadiusPx <= 28 -> 240
                blurRadiusPx <= 75 -> 192
                else -> 152
            }
            val sw = targetW.coerceAtMost(sharp.width).coerceAtLeast(24)
            val sh = ((sharp.height.toFloat() * sw.toFloat()) / sharp.width.coerceAtLeast(1).toFloat())
                .toInt().coerceIn(24, sharp.height.coerceAtLeast(24))
            val small = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(small)
            blurSrcRect.set(0, 0, sharp.width, sharp.height)
            blurDstRect.set(0, 0, sw, sh)
            // ScreenCapture.asBitmap() can be GPU-backed; a software Canvas cannot draw it.
            val readable=if(sharp.config==Bitmap.Config.HARDWARE)sharp.copy(Bitmap.Config.ARGB_8888,false)
                ?: error("Cannot read captured backdrop") else sharp
            try{canvas.drawBitmap(readable, blurSrcRect, blurDstRect, blurScalePaint)}
            finally{if(readable!==sharp)readable.recycle()}

            val effDiv = (boardWidthPx.coerceAtLeast(sw).toFloat() / sw.toFloat()).coerceAtLeast(2f)
            val targetSigmaFull = blurRadiusPx * 0.56
            val sigmaSmall = targetSigmaFull / effDiv.toDouble()

            val rIdeal = ((-1.0 + kotlin.math.sqrt(1.0 + 4.0 * sigmaSmall * sigmaSmall)) * 0.5).coerceAtLeast(0.0)
            val rFloor = kotlin.math.floor(rIdeal).toInt()
            val frac = rIdeal - rFloor
            val r1 = (rFloor + if (frac >= 0.67) 1 else 0).coerceIn(0, 14)
            var r2 = (rFloor + if (frac >= 0.33) 1 else 0).coerceIn(0, 14)
            val r3 = (rFloor + if (frac >= 0.85) 1 else 0).coerceIn(0, 14)
            if (blurRadiusPx >= 3 && r1 == 0 && r2 == 0 && r3 == 0) {
                r2 = 1
            }

            val count = sw * sh
            if (blurScratchA.size < count) {
                blurScratchA = IntArray(count)
                blurScratchB = IntArray(count)
            }
            val pixels = blurScratchA
            val temp = blurScratchB
            small.getPixels(pixels, 0, sw, 0, 0, sw, sh)

            val passes = intArrayOf(r1, r2, r3)
            for (r in passes) {
                if (r > 0) {
                    boxBlurHorizontal(pixels, temp, sw, sh, r)
                    boxBlurVertical(temp, pixels, sw, sh, r)
                }
            }

            small.setPixels(pixels, 0, sw, 0, 0, sw, sh)
            small
        } catch (t: Throwable) {
            Log.e("LiquidGlass", "Soft backdrop blur error: ${t.message}")
            null
        }
    }

    private fun boxBlurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
        val win = radius * 2 + 1
        for (y in 0 until h) {
            val rowOff = y * w
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (k in -radius..radius) {
                val c = src[rowOff + k.coerceIn(0, w - 1)]
                sumR += (c ushr 16) and 0xFF
                sumG += (c ushr 8) and 0xFF
                sumB += c and 0xFF
            }
            for (x in 0 until w) {
                dst[rowOff + x] = (0xFF shl 24) or ((sumR / win) shl 16) or ((sumG / win) shl 8) or (sumB / win)
                val addIdx = (x + radius + 1).coerceAtMost(w - 1)
                val subIdx = (x - radius).coerceAtLeast(0)
                val cAdd = src[rowOff + addIdx]
                val cSub = src[rowOff + subIdx]
                sumR += ((cAdd ushr 16) and 0xFF) - ((cSub ushr 16) and 0xFF)
                sumG += ((cAdd ushr 8) and 0xFF) - ((cSub ushr 8) and 0xFF)
                sumB += (cAdd and 0xFF) - (cSub and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
        val win = radius * 2 + 1
        for (x in 0 until w) {
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (k in -radius..radius) {
                val c = src[k.coerceIn(0, h - 1) * w + x]
                sumR += (c ushr 16) and 0xFF
                sumG += (c ushr 8) and 0xFF
                sumB += c and 0xFF
            }
            for (y in 0 until h) {
                dst[y * w + x] = (0xFF shl 24) or ((sumR / win) shl 16) or ((sumG / win) shl 8) or (sumB / win)
                val addRow = (y + radius + 1).coerceAtMost(h - 1)
                val subRow = (y - radius).coerceAtLeast(0)
                val cAdd = src[addRow * w + x]
                val cSub = src[subRow * w + x]
                sumR += ((cAdd ushr 16) and 0xFF) - ((cSub ushr 16) and 0xFF)
                sumG += ((cAdd ushr 8) and 0xFF) - ((cSub ushr 8) and 0xFF)
                sumB += (cAdd and 0xFF) - (cSub and 0xFF)
            }
        }
    }
}