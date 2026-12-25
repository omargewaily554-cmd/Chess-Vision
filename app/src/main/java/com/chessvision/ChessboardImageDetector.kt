package com.chessvision

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Fast first-stage locator for a square 8x8 checkerboard in a screenshot.
 * This only finds/crops the board; it deliberately does not guess piece identities.
 */
object ChessboardImageDetector {
    data class Rect(val left: Int, val top: Int, val width: Int, val height: Int)

    fun detect(source: Bitmap): Rect? {
        val scale = min(1.0, 240.0 / max(source.width, source.height))
        val w = max(1, (source.width * scale).toInt())
        val h = max(1, (source.height * scale).toInt())
        val image = if (w != source.width || h != source.height)
            Bitmap.createScaledBitmap(source, w, h, true) else source

        val pixels = IntArray(w * h)
        image.getPixels(pixels, 0, w, 0, 0, w, h)
        val minSquare = max(10, min(w, h) / 30)
        val maxSquare = min(w, h) / 8
        if (maxSquare < minSquare) return null

        var bestScore = 0.0
        var bestX = 0
        var bestY = 0
        var bestSize = 0

        // Sample four off-centre points per square to reduce interference from piece silhouettes.
        for (s in minSquare..maxSquare) {
            val step = max(3, s / 5)
            val xLimit = w - 8 * s
            val yLimit = h - 8 * s
            if (xLimit < 0 || yLimit < 0) continue
            var y = 0
            while (y <= yLimit) {
                var x = 0
                while (x <= xLimit) {
                    var light = 0.0
                    var dark = 0.0
                    var lightN = 0
                    var darkN = 0
                    for (r in 0 until 8) for (c in 0 until 8) {
                        val parity = (r + c) and 1
                        val offsets = intArrayOf(s / 4, 3 * s / 4)
                        var sum = 0.0
                        for (oy in offsets) for (ox in offsets) {
                            val color = pixels[(y + r * s + oy) * w + x + c * s + ox]
                            val rr = (color shr 16) and 255
                            val gg = (color shr 8) and 255
                            val bb = color and 255
                            sum += 0.2126 * rr + 0.7152 * gg + 0.0722 * bb
                        }
                        val value = sum / 4.0
                        if (parity == 0) { light += value; lightN++ }
                        else { dark += value; darkN++ }
                    }
                    val contrast = abs(light / lightN - dark / darkN)
                    // Reject flat image regions and favor board-sized, strongly alternating areas.
                    val score = contrast
                    if (score > bestScore) {
                        bestScore = score
                        bestX = x
                        bestY = y
                        bestSize = s
                    }
                    x += step
                }
                y += step
            }
        }
        if (bestSize == 0 || bestScore < 7.0) return null

        val left = (bestX / scale).toInt().coerceIn(0, source.width - 1)
        val top = (bestY / scale).toInt().coerceIn(0, source.height - 1)
        val width = (8 * bestSize / scale).toInt().coerceAtMost(source.width - left)
        val height = (8 * bestSize / scale).toInt().coerceAtMost(source.height - top)
        if (width <= 0 || height <= 0) return null
        return Rect(left, top, width, height)
    }
}
