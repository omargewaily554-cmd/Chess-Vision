package com.chessvision.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(12, 17, 22)
        window.navigationBarColor = Color.rgb(12, 17, 22)
        window.decorView.systemUiVisibility = 0

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(20, 36, 20, 24)
            setBackgroundColor(Color.rgb(12, 17, 22))
        }
        fun text(value: String, size: Float, color: Int, bold: Boolean = false): TextView =
            TextView(this).apply {
                text = value
                textSize = size
                setTextColor(color)
                if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(8, 10, 8, 10)
            }
        root.addView(text("CHESSVISION", 25f, Color.WHITE, true))
        root.addView(text("BOARD RECOGNITION  •  ANALYSIS", 11f, Color.rgb(112, 190, 150)))
        root.addView(text("نسخة تأسيسية — محرك التحليل والتعرّف قيد الدمج", 14f, Color.LTGRAY))

        val board = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val pieces = arrayOf(
            "♜♞♝♛♚♝♞♜", "♟♟♟♟♟♟♟♟", "········", "········",
            "········", "········", "♙♙♙♙♙♙♙♙", "♖♘♗♕♔♗♘♖"
        )
        for (r in 0..7) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (c in 0..7) {
                val light = (r + c) % 2 == 0
                val cell = TextView(this).apply {
                    text = pieces[r][c].toString()
                    textSize = 27f
                    gravity = Gravity.CENTER
                    setTextColor(if (r < 2) Color.rgb(28, 32, 35) else Color.rgb(238, 239, 230))
                    setBackgroundColor(if (light) Color.rgb(224, 218, 198) else Color.rgb(91, 125, 105))
                }
                row.addView(cell, LinearLayout.LayoutParams(0, 0, 1f).apply { height = (resources.displayMetrics.widthPixels - 40) / 8 })
            }
            board.addView(row)
        }
        root.addView(board)
        root.addView(text("جاهز لإضافة قارئ الرقعة وStockfish", 15f, Color.WHITE, true))
        root.addView(text("لا تعرض هذه النسخة نقلات تحليلية قبل توصيل المحرك والتحقق من الوضعية.", 12f, Color.GRAY))
        setContentView(root)
    }
}
