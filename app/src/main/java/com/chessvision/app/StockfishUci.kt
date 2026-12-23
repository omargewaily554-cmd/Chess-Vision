package com.chessvision.app

import android.content.Context
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.TimeUnit

/** Runs the arm64 Stockfish executable extracted by Android into nativeLibraryDir. */
class StockfishUci(private val context: Context) {
    data class Result(val bestMove: String?, val evaluation: String?, val depth: Int?)

    private fun executable() = File(context.applicationInfo.nativeLibraryDir, "libstockfish.so")
    fun isInstalled(): Boolean = executable().let { it.exists() && it.canExecute() }

    fun analyse(fen: String, moveTimeMs: Int = 1200): Result {
        val binary = executable()
        check(binary.exists() && binary.canExecute()) { "محرك Stockfish غير موجود في هذه النسخة" }
        val process = ProcessBuilder(binary.absolutePath).redirectErrorStream(true).start()
        val writer = OutputStreamWriter(process.outputStream)
        val reader = BufferedReader(InputStreamReader(process.inputStream))
        fun send(command: String) { writer.write(command + "\n"); writer.flush() }
        try {
            send("uci")
            readUntil(reader, "uciok", 5000)
            send("isready")
            readUntil(reader, "readyok", 5000)
            send("setoption name Threads value 2")
            send("setoption name Hash value 96")
            send("position fen $fen")
            send("go movetime ${moveTimeMs.coerceIn(100, 2500)}")
            var best: String? = null
            var score: String? = null
            var depth: Int? = null
            val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(moveTimeMs + 5000L)
            while (System.nanoTime() < deadline) {
                val line = reader.readLine() ?: break
                if (line.startsWith("info ")) {
                    Regex("""\bdepth (\d+)""").find(line)?.groupValues?.get(1)?.toIntOrNull()?.let { depth = it }
                    val cp = Regex("""\bscore cp (-?\d+)""").find(line)?.groupValues?.get(1)
                    val mate = Regex("""\bscore mate (-?\d+)""").find(line)?.groupValues?.get(1)
                    if (cp != null) score = "تقييم المحرك: ${cp.toInt() / 100.0}"
                    if (mate != null) score = "كش مات خلال ${mate} نقلة"
                }
                if (line.startsWith("bestmove ")) {
                    best = line.split(Regex("\\s+")).getOrNull(1)?.takeUnless { it == "(none)" }
                    break
                }
            }
            return Result(best, score, depth)
        } finally {
            runCatching { send("quit") }
            runCatching { process.destroy() }
            runCatching { process.waitFor(500, TimeUnit.MILLISECONDS) }
            if (process.isAlive) process.destroyForcibly()
        }
    }

    private fun readUntil(reader: BufferedReader, token: String, timeoutMs: Long) {
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        while (System.nanoTime() < deadline) {
            if (reader.ready()) {
                if (reader.readLine()?.contains(token) == true) return
            } else Thread.sleep(10)
        }
        error("انتهت مهلة تهيئة Stockfish")
    }
}
