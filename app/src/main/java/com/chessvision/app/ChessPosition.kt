package com.chessvision.app

data class ChessPosition(
    val board: List<Char>,
    val whiteToMove: Boolean,
    val castling: String,
    val enPassant: String,
    val halfMove: Int,
    val fullMove: Int
) {
    companion object {
        const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        private val pieces = "pnbrqkPNBRQK"

        fun parse(fen: String): ChessPosition {
            val fields = fen.trim().split(Regex("\\s+"))
            require(fields.size == 6) { "صيغة FEN يجب أن تحتوي على 6 أجزاء" }
            val ranks = fields[0].split("/")
            require(ranks.size == 8) { "الرقعة يجب أن تحتوي على 8 صفوف" }
            val board = mutableListOf<Char>()
            for (rank in ranks) {
                var count = 0
                for (ch in rank) {
                    if (ch in '1'..'8') {
                        val empty = ch.digitToInt()
                        repeat(empty) { board.add('.') }
                        count += empty
                    } else {
                        require(ch in pieces) { "رمز قطعة غير معروف: $ch" }
                        board.add(ch)
                        count++
                    }
                }
                require(count == 8) { "كل صف يجب أن يحتوي على 8 مربعات" }
            }
            require(board.size == 64)
            require(board.count { it == 'K' } == 1 && board.count { it == 'k' } == 1) {
                "يجب وجود ملك أبيض واحد وملك أسود واحد"
            }
            require(fields[1] == "w" || fields[1] == "b") { "الدور يجب أن يكون w أو b" }
            require(fields[2] == "-" || (fields[2].all { it in "KQkq" } && fields[2].toSet().size == fields[2].length)) {
                "حقوق التبييت غير صحيحة"
            }
            require(fields[3] == "-" || Regex("^[a-h][36]$").matches(fields[3])) { "مربع الأخذ بالتجاوز غير صحيح" }
            val half = fields[4].toIntOrNull()
            val full = fields[5].toIntOrNull()
            require(half != null && half >= 0) { "عداد نصف النقلة غير صحيح" }
            require(full != null && full >= 1) { "رقم النقلة غير صحيح" }
            return ChessPosition(board, fields[1] == "w", fields[2], fields[3], half, full)
        }
    }

    fun toFen(): String {
        val ranks = (0..7).map { row ->
            val out = StringBuilder()
            var empty = 0
            for (col in 0..7) {
                val piece = board[row * 8 + col]
                if (piece == '.') empty++ else {
                    if (empty > 0) { out.append(empty); empty = 0 }
                    out.append(piece)
                }
            }
            if (empty > 0) out.append(empty)
            out.toString()
        }
        return ranks.joinToString("/") + " " + (if (whiteToMove) "w" else "b") +
            " $castling $enPassant $halfMove $fullMove"
    }

    fun pieceAt(row: Int, col: Int): Char = board[row * 8 + col]
}
