package com.chessvision.engine

import android.content.Context
import java.io.File
import java.util.concurrent.TimeUnit

/** Stockfish UCI bridge. The executable is packaged in jniLibs/arm64-v8a/libstockfish.so. */
object StockfishEngine {
    fun analyze(context: Context, fen: String): String {
        val validationError = validateFen(fen)
        if (validationError != null) return validationError

        val engineDir = File(context.filesDir, "engine")
        val engine = File(context.applicationInfo.nativeLibraryDir, "libstockfish.so")
        if (!engine.exists() || !engine.canExecute()) return "ملف Stockfish غير موجود في هذه النسخة."
        engineDir.mkdirs()
        try {
            val children = context.assets.list("engine") ?: emptyArray()
            if (children.none { it.endsWith(".nnue", ignoreCase = true) }) {
                return "ملفات شبكة Stockfish غير موجودة داخل التطبيق."
            }
            for (child in children) {
                val target = File(engineDir, child)
                context.assets.open("engine/$child").use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            }
        } catch (_: Exception) {
            return "تعذر تجهيز ملفات شبكة Stockfish."
        }

        var process: Process? = null
        return try {
            val activeProcess = ProcessBuilder(engine.absolutePath)
                .directory(engineDir)
                .redirectErrorStream(true)
                .start()
            process = activeProcess
            val writer = activeProcess.outputStream.bufferedWriter()
            val reader = activeProcess.inputStream.bufferedReader()

            fun send(command: String) {
                writer.write(command)
                writer.newLine()
                writer.flush()
            }

            fun readUntil(token: String, timeoutMs: Long): List<String> {
                val lines = mutableListOf<String>()
                val deadline = System.currentTimeMillis() + timeoutMs
                while (System.currentTimeMillis() < deadline && !Thread.currentThread().isInterrupted) {
                    if (reader.ready()) {
                        val line = reader.readLine() ?: break
                        lines += line
                        if (line.startsWith(token)) break
                    } else {
                        Thread.sleep(10)
                    }
                }
                return lines
            }

            send("uci")
            val uciHandshake = readUntil("uciok", 15000)
            if (uciHandshake.none { it.trim() == "uciok" }) {
                return "محرك Stockfish لم يكمل تهيئة UCI."
            }
            send("isready")
            val initialReady = readUntil("readyok", 10000)
            if (initialReady.none { it.trim() == "readyok" }) {
                return "محرك Stockfish لم يصبح جاهزًا للتحليل."
            }
            send("setoption name Threads value 2")
            send("setoption name Hash value 96")
            send("isready")
            val optionsReady = readUntil("readyok", 5000)
            if (optionsReady.none { it.trim() == "readyok" }) {
                return "محرك Stockfish لم يستجب لإعدادات التحليل."
            }
            send("position fen ${fen.trim()}")
            send("go movetime 1800")
            val output = readUntil("bestmove", 9000)
            send("quit")
            activeProcess.waitFor(2, TimeUnit.SECONDS)
            if (activeProcess.isAlive) activeProcess.destroyForcibly()

            val best = output.lastOrNull { it.startsWith("bestmove ") }
                ?: return "انتهت مهلة التحليل أو لم يستجب المحرك."
            val info = output.lastOrNull { it.startsWith("info ") && it.contains(" score ") }
            val score = info?.let { line ->
                val parts = line.trim().split(Regex("\\s+"))
                val i = parts.indexOf("score")
                if (i >= 0 && i + 2 < parts.size) {
                    when (parts[i + 1]) {
                        "cp" -> {
                            val raw = parts[i + 2].toIntOrNull()
                            raw?.let { String.format(java.util.Locale.US, "%.2f", it / 100.0) + " بيدق" } ?: "غير متاح"
                        }
                        "mate" -> "مات في ${parts[i + 2]} نقلة"
                        else -> "غير متاح"
                    }
                } else null
            } ?: "غير متاح"
            val depth = info?.let { Regex("""\bdepth (\d+)""").find(it)?.groupValues?.get(1) }
                ?: "غير معروف"
            "أفضل نقلة: ${best.split(" ").getOrNull(1) ?: "غير متاحة"}\nالتقييم: $score\nعمق التحليل: $depth"
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            "تم إيقاف التحليل."
        } catch (e: Exception) {
            "تعذر تشغيل Stockfish: ${e.message ?: "خطأ غير معروف"}"
        } finally {
            process?.destroyForcibly()
        }
    }

    private fun validateFen(fen: String): String? {
        val fields = fen.trim().split(Regex("\\s+"))
        if (fields.size != 6) return "صيغة FEN يجب أن تحتوي على 6 أجزاء."
        val ranks = fields[0].split("/")
        if (ranks.size != 8) return "صيغة FEN غير صالحة: يجب أن تحتوي الرقعة على 8 صفوف."
        var whiteKings = 0
        var blackKings = 0
        for (rank in ranks) {
            var files = 0
            for (piece in rank) {
                if (piece in '1'..'8') files += piece.digitToInt()
                else if (piece in "prnbqkPRNBQK") {
                    files++
                    if (piece == 'K') whiteKings++
                    if (piece == 'k') blackKings++
                } else return "صيغة FEN غير صالحة: رمز قطعة غير معروف."
            }
            if (files != 8) return "صيغة FEN غير صالحة: كل صف يجب أن يحتوي 8 خانات."
        }
        if (whiteKings != 1 || blackKings != 1) return "صيغة FEN غير صالحة: يجب وجود ملك واحد لكل لون."
        if (fields[1] !in setOf("w", "b")) return "حدد صاحب الدور بالحرف w أو b."
        if (fields[2] != "-" && (fields[2].any { it !in "KQkq" } || fields[2].toSet().size != fields[2].length))
            return "حقوق التبييت في FEN غير صالحة."
        if (fields[3] != "-" && !Regex("[a-h][36]").matches(fields[3])) return "مربع الأخذ بالتجاوز في FEN غير صالح."
        if (fields[4].toIntOrNull()?.let { it >= 0 } != true) return "عداد نصف النقلات في FEN غير صالح."
        if (fields[5].toIntOrNull()?.let { it >= 1 } != true) return "رقم النقلة في FEN غير صالح."
        return null
    }
}