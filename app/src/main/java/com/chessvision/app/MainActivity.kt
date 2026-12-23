package com.chessvision.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val dark = Color.rgb(13, 18, 22)
    private val paper = Color.rgb(230, 224, 205)
    private val green = Color.rgb(104, 151, 119)
    private val pale = Color.rgb(225, 228, 218)
    private lateinit var boardHost: LinearLayout
    private lateinit var fenInput: EditText
    private lateinit var status: TextView
    private lateinit var sideButton: Button
    private lateinit var engineButton: Button
    private var position = ChessPosition.parse(ChessPosition.START_FEN)
    private var blackAtBottom = false
    private var importedImage: Uri? = null
    private val executor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = dark
        window.navigationBarColor = dark
        val scroll = ScrollView(this).apply { setBackgroundColor(dark) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(18, 22, 18, 26)
            setBackgroundColor(dark)
        }
        fun label(value: String, size: Float, color: Int = pale, bold: Boolean = false) =
            TextView(this).apply {
                text = value; textSize = size; setTextColor(color)
                gravity = Gravity.CENTER; setPadding(4, 7, 4, 7)
                if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
        fun button(value: String, action: () -> Unit) = Button(this).apply {
            text = value; isAllCaps = false; setOnClickListener { action() }
        }

        root.addView(label("CHESSVISION", 26f, Color.WHITE, true))
        root.addView(label("CHESS BOARD INTELLIGENCE  /  FIELD NOTES", 10f, green))
        root.addView(label("تحليل وضعيات الشطرنج", 16f, pale, true))
        status = label("الرقعة جاهزة • لم يتم فحص صورة بعد", 12f, green)
        root.addView(status)

        boardHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 8, 0, 8)
        }
        root.addView(boardHost)
        renderBoard()

        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        controls.addView(button("استيراد صورة رقعة") { chooseImage() })
        sideButton = button("اتجاه الأبيض") {
            blackAtBottom = !blackAtBottom
            sideButton.text = if (blackAtBottom) "اتجاه الأسود" else "اتجاه الأبيض"
            renderBoard()
        }
        controls.addView(sideButton)
        root.addView(controls)

        root.addView(label("FEN — وضعية الرقعة", 13f, green, true))
        fenInput = EditText(this).apply {
            setText(position.toFen()); setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            setHint("أدخل FEN"); textSize = 12f; setSingleLine(false); minLines = 2
            setPadding(12, 10, 12, 10); setBackgroundColor(Color.rgb(29, 37, 41))
        }
        root.addView(fenInput, LinearLayout.LayoutParams(-1, -2))
        val fenActions = LinearLayout(this).apply { gravity = Gravity.CENTER }
        fenActions.addView(button("فحص وتحديث الرقعة") { loadFen() })
        fenActions.addView(button("نسخ FEN") {
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("FEN", position.toFen()))
            status.text = "تم نسخ FEN"
        })
        root.addView(fenActions)

        engineButton = button("تحليل Stockfish") { runAnalysis() }
        root.addView(engineButton, LinearLayout.LayoutParams(-1, -2))
        root.addView(label("محرك Stockfish يحتاج ملفًا تنفيذيًا متوافقًا مع Android داخل assets.", 11f, Color.LTGRAY))
        root.addView(label("استيراد الصورة لا يعني أن القطع تم التعرف عليها؛ قارئ الصور الآلي لم يكتمل بعد.", 11f, Color.LTGRAY))
        root.addView(label("التحليل العائم والعمل فوق تطبيقات الشطرنج لم يُفعّلا بعد.", 11f, Color.LTGRAY))
        root.addView(label("لا تُستخدم هذه النسخة لمخالفة قواعد اللعب أو شروط المنصات.", 10f, Color.GRAY))
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun renderBoard() {
        if (!::boardHost.isInitialized) return
        boardHost.removeAllViews()
        val width = (resources.displayMetrics.widthPixels - 36 - 36).coerceAtLeast(240)
        val cellSize = width / 8
        for (displayRow in 0..7) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            for (displayCol in 0..7) {
                val boardRow = if (blackAtBottom) 7 - displayRow else displayRow
                val boardCol = if (blackAtBottom) 7 - displayCol else displayCol
                val piece = position.pieceAt(boardRow, boardCol)
                val light = (boardRow + boardCol) % 2 == 0
                val cell = TextView(this).apply {
                    text = glyph(piece); textSize = 27f; gravity = Gravity.CENTER
                    setTextColor(if (piece.isUpperCase()) Color.WHITE else Color.rgb(24, 29, 30))
                    setBackgroundColor(if (light) paper else green)
                }
                row.addView(cell, LinearLayout.LayoutParams(cellSize, cellSize))
            }
            boardHost.addView(row)
        }
        fenInputSafeUpdate()
    }

    private fun fenInputSafeUpdate() {
        if (::fenInput.isInitialized && fenInput.text.toString() != position.toFen()) fenInput.setText(position.toFen())
    }

    private fun glyph(piece: Char): String = when (piece) {
        'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
        'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
        else -> ""
    }

    private fun loadFen() {
        try {
            position = ChessPosition.parse(fenInput.text.toString())
            renderBoard()
            status.text = "تم الفحص • FEN صحيح • الدور على \${if (position.whiteToMove) "الأبيض" else "الأسود"}"
        } catch (e: Exception) {
            status.text = "خطأ في الوضعية: \${e.message ?: "FEN غير صالح"}"
        }
    }

    private fun chooseImage() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
        }
        startActivityForResult(intent, 410)
    }

    @Deprecated("Legacy activity result API retained for compatibility with the minimal Android module")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 410 && resultCode == RESULT_OK) {
            importedImage = data?.data
            status.text = "تم استيراد الصورة • التعرف التلقائي على القطع لم يُفعّل بعد"
        }
    }

    private fun runAnalysis() {
        loadFen()
        val snapshot = runCatching { ChessPosition.parse(fenInput.text.toString()) }.getOrNull() ?: return
        engineButton.isEnabled = false
        status.text = "جارٍ التحقق من وجود Stockfish..."
        executor.execute {
            try {
                val engine = StockfishUci(this)
                engine.installBundledEngine()
                val result = engine.analyse(snapshot.toFen(), 1200)
                runOnUiThread {
                    status.text = "أفضل نقلة: \${result.bestMove ?: "غير متاحة"} • \${result.evaluation ?: ""} • عمق \${result.depth ?: "—"}"
                    engineButton.isEnabled = true
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = e.message ?: "تعذر تشغيل Stockfish"
                    engineButton.isEnabled = true
                }
            }
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
