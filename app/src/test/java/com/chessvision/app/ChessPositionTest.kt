package com.chessvision.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ChessPositionTest {
    @Test fun parsesStartingPosition() {
        val position = ChessPosition.parse(ChessPosition.START_FEN)
        assertEquals(64, position.board.size)
        assertEquals(true, position.whiteToMove)
        assertEquals(ChessPosition.START_FEN, position.toFen())
    }

    @Test fun parsesBlackToMove() {
        val fen = "8/8/8/8/8/8/4k3/4K3 b - - 0 1"
        assertEquals(false, ChessPosition.parse(fen).whiteToMove)
    }

    @Test fun rejectsMalformedRank() {
        assertThrows(IllegalArgumentException::class.java) {
            ChessPosition.parse("8/8/8/8/8/8/8/9 w - - 0 1")
        }
    }
}
