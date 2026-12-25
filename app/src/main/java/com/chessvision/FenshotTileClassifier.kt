package com.chessvision

import android.content.Context
import android.graphics.Bitmap
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer
import kotlin.math.exp

/**
 * Local 13-class tile classifiers based on the MIT-licensed fenshot CNNs.
 * Input is a rectified, axis-aligned 8x8 board. This class does not locate
 * board corners and must not be used as a substitute for board detection.
 * The digital and print models are averaged to improve coverage of both domains.
 */
class FenshotTileClassifier(context: Context) : AutoCloseable {
    data class Result(
        val placement: String,
        val meanConfidence: Float,
        val minConfidence: Float
    )

    private val environment = OrtEnvironment.getEnvironment()
    private val sessions: List<OrtSession>

    init {
        val digitalModel = context.assets.open("models/chess-tiles-v2.onnx").use { it.readBytes() }
        val printModel = context.assets.open("models/chess-tiles-print-v1.onnx").use { it.readBytes() }
        val options = OrtSession.SessionOptions()
        sessions = try {
            listOf(
                environment.createSession(digitalModel, options),
                environment.createSession(printModel, options)
            )
        } finally {
            options.close()
        }
    }

    fun classify(board: Bitmap): Result {
        val side = 256
        val tileSide = 32
        val scaled = if (board.width != side || board.height != side)
            Bitmap.createScaledBitmap(board, side, side, true) else board
        val pixels = IntArray(side * side)
        scaled.getPixels(pixels, 0, side, 0, 0, side, side)

        // Model input order is A1..H8; each tile is a row-major 32x32 grayscale block.
        val input = FloatArray(64 * tileSide * tileSide)
        for (rank in 0 until 8) {
            for (file in 0 until 8) {
                val tile = rank * 8 + file
                val sourceY = (7 - rank) * tileSide
                val sourceX = file * tileSide
                val targetOffset = tile * tileSide * tileSide
                for (y in 0 until tileSide) {
                    for (x in 0 until tileSide) {
                        val color = pixels[(sourceY + y) * side + sourceX + x]
                        val red = (color shr 16) and 255
                        val green = (color shr 8) and 255
                        val blue = color and 255
                        input[targetOffset + y * tileSide + x] =
                            (0.299f * red + 0.587f * green + 0.114f * blue) / 255f
                    }
                }
            }
        }

        val tensor = OnnxTensor.createTensor(
            environment,
            FloatBuffer.wrap(input),
            longArrayOf(64, 1024)
        )
        tensor.use { inputTensor ->
            val predictions = sessions.map { session ->
                session.run(mapOf(session.inputNames.first() to inputTensor)).use { outputs ->
                    val output = outputs.iterator().next().value as OnnxTensor
                    FloatArray(64 * 13).also { output.floatBuffer.get(it) }
                }
            }
            val averaged = FloatArray(64 * 13) { index ->
                predictions.sumOf { it[index].toDouble() }.div(predictions.size).toFloat()
            }
            return decode(averaged)
        }
    }

    private fun decode(values: FloatArray): Result {
        val labels = "1KQRBNPkqrbnp"
        val tiles = CharArray(64)
        val confidences = FloatArray(64)

        for (tile in 0 until 64) {
            val offset = tile * 13
            var sum = 0.0
            for (c in 0 until 13) sum += values[offset + c].toDouble()

            var bestClass = 0
            var bestProbability = Float.NEGATIVE_INFINITY
            if (sum in 0.98..1.02 && (0 until 13).all { values[offset + it] >= 0f }) {
                for (c in 0 until 13) {
                    if (values[offset + c] > bestProbability) {
                        bestProbability = values[offset + c]
                        bestClass = c
                    }
                }
            } else {
                val maxLogit = (0 until 13).maxOf { values[offset + it] }
                var denominator = 0.0
                for (c in 0 until 13) denominator += exp((values[offset + c] - maxLogit).toDouble())
                for (c in 0 until 13) {
                    val probability = (exp((values[offset + c] - maxLogit).toDouble()) / denominator).toFloat()
                    if (probability > bestProbability) {
                        bestProbability = probability
                        bestClass = c
                    }
                }
            }
            tiles[tile] = labels[bestClass]
            confidences[tile] = bestProbability
        }

        val ranks = (7 downTo 0).map { rank ->
            val row = (0 until 8).map { file -> tiles[rank * 8 + file] }
            val out = StringBuilder()
            var empty = 0
            for (piece in row) {
                if (piece == '1') empty++ else {
                    if (empty > 0) { out.append(empty); empty = 0 }
                    out.append(piece)
                }
            }
            if (empty > 0) out.append(empty)
            out.toString()
        }
        return Result(
            placement = ranks.joinToString("/"),
            meanConfidence = confidences.average().toFloat(),
            minConfidence = confidences.minOrNull() ?: 0f
        )
    }

    override fun close() {
        sessions.forEach { it.close() }
    }
}
