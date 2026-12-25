package com.chessvision

import android.os.Bundle
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.SystemClock
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF171717)
private val Paper = Color(0xFFF1EEE5)
private val Muted = Color(0xFF77736B)

private data class ScanOutcome(val preview: Bitmap, val elapsedMs: Double, val report: String, val placement: String? = null)

class MainActivity : ComponentActivity() {
    private val resultReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AnalysisService.ACTION_RESULT) {
                latestAnalysisResult.value = intent.getStringExtra(AnalysisService.EXTRA_RESULT) ?: "انتهى التحليل دون نتيجة."
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ChessVisionScreen() }
    }

    @Suppress("DEPRECATION")
    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(AnalysisService.ACTION_RESULT)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(resultReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(resultReceiver, filter)
    }

    override fun onStop() {
        try { unregisterReceiver(resultReceiver) } catch (_: IllegalArgumentException) { }
        super.onStop()
    }

    companion object {
        val latestAnalysisResult = mutableStateOf<String?>(null)
    }
}

@Composable
private fun ChessVisionScreen() {
    var fen by remember {
        mutableStateOf("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
    }
    var result by remember { mutableStateOf("أدخل وضعية FEN ثم ابدأ التحليل.") }
    var detectedPreview by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var captureReport by remember { mutableStateOf("لم يتم فحص صورة بعد.") }
    var detectedPlacement by remember { mutableStateOf<String?>(null) }
    var scanning by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scanning = true
            captureReport = "جارٍ فحص الصورة..."
            scope.launch {
                val outcome = withContext(Dispatchers.IO) {
                    val started = SystemClock.elapsedRealtimeNanos()
                    val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    if (bitmap == null) null else {
                        val detection = ChessboardImageDetector.detect(bitmap)
                        if (detection == null) {
                            val elapsed = (SystemClock.elapsedRealtimeNanos() - started) / 1_000_000.0
                            ScanOutcome(bitmap, elapsed, "لم يتم العثور على رقعة واضحة.")
                        } else {
                            val crop = Bitmap.createBitmap(bitmap, detection.left, detection.top, detection.width, detection.height)
                            val recognition = FenshotTileClassifier(context).use { it.classify(crop) }
                            val elapsed = (SystemClock.elapsedRealtimeNanos() - started) / 1_000_000.0
                            val whiteKings = recognition.placement.count { it == 'K' }
                            val blackKings = recognition.placement.count { it == 'k' }
                            val plausible = whiteKings == 1 && blackKings == 1
                            val reliable = recognition.minConfidence >= 0.70f && plausible
                            val report = buildString {
                                append("تم تحديد شبكة 8×8 ثم تصنيف الخانات محليًا. الزمن الكلي: ")
                                append(String.format(java.util.Locale.US, "%.1f", elapsed))
                                append(" ms. أقل ثقة: ")
                                append(String.format(java.util.Locale.US, "%.2f", recognition.minConfidence))
                                append(" · متوسط الثقة: ")
                                append(String.format(java.util.Locale.US, "%.2f", recognition.meanConfidence))
                                append(if (reliable) " · القراءة اجتازت فحص الثقة الأولي." else " · القراءة غير موثوقة؛ راجع الخانات يدويًا.")
                                append("\\nترميز القطع: ")
                                append(recognition.placement)
                                append("\\nاتجاه الرقعة وصاحب الدور لم يتم تأكيدهما بعد.")
                            }
                            ScanOutcome(crop, elapsed, report, recognition.placement)
                        }
                    }
                }
                if (outcome == null) {
                    captureReport = "تعذر فتح الصورة."
                    detectedPlacement = null
                } else {
                    detectedPreview = outcome.preview.asImageBitmap()
                    captureReport = outcome.report
                    detectedPlacement = outcome.placement
                }
                scanning = false
            }
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        MainActivity.latestAnalysisResult.value = null
        result = if (granted) {
            "بدأ التحليل في الخلفية. يمكنك مغادرة التطبيق، وستظهر حالة التحليل في إشعار Chess Vision."
        } else {
            "بدأ التحليل رغم رفض إذن الإشعارات. قد لا يظهر إشعار Chess Vision في درج الإشعارات، لكن يمكنك العودة للتطبيق لمتابعة النتيجة."
        }
        AnalysisService.start(context, fen)
    }

    LaunchedEffect(MainActivity.latestAnalysisResult.value) {
        MainActivity.latestAnalysisResult.value?.let { result = it }
    }

    MaterialTheme(colorScheme = lightColorScheme(
        primary = Ink, onPrimary = Paper, background = Paper, surface = Paper,
        onSurface = Ink, secondary = Muted
    )) {
        Surface(Modifier.fillMaxSize(), color = Paper) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("CHESS VISION", fontSize = 13.sp, letterSpacing = 4.sp,
                    fontWeight = FontWeight.Bold, color = Muted)
                Text("تحليل الشطرنج", fontSize = 30.sp, fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif, color = Ink)
                Text("نسخة أولية · تحليل وضعيات التدريب والمراجعة", color = Muted, fontSize = 14.sp)
                HorizontalDivider(color = Color(0xFFCBC6BA))
                Text("الرقعة والتحليل", fontWeight = FontWeight.SemiBold, color = Ink)
                val bestMove = remember(result) {
                    Regex("أفضل نقلة:\\s*([a-h][1-8][a-h][1-8][qrbn]?)").find(result)?.groupValues?.get(1)
                }
                ChessBoard(fen = fen, bestMove = bestMove)
                if (bestMove != null) {
                    Text("السهم يوضح النقلة المقترحة: ${bestMove.take(2)} ← ${bestMove.substring(2, 4)}",
                        color = Muted, fontSize = 12.sp)
                }
                Text("فحص لقطة شاشة", fontWeight = FontWeight.SemiBold, color = Ink)
                OutlinedButton(onClick = { imagePicker.launch("image/*") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(6.dp)) { Text("اختيار لقطة شاشة للشطرنج") }
                if (scanning) LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(captureReport, color = Muted, fontSize = 13.sp)
                detectedPlacement?.let { Text("FEN placement المكتشف: $it", color = Ink, fontSize = 12.sp, fontFamily = FontFamily.Monospace) }
                detectedPreview?.let { Image(bitmap = it, contentDescription = "الجزء المكتشف من الرقعة", modifier = Modifier.fillMaxWidth().aspectRatio(1f)) }
                Text("وضعية الرقعة (FEN)", fontWeight = FontWeight.SemiBold, color = Ink)
                OutlinedTextField(
                    value = fen, onValueChange = { fen = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    placeholder = { Text("الصق FEN هنا") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Ink, unfocusedBorderColor = Color(0xFFB8B2A6)
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= 33 &&
                                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                MainActivity.latestAnalysisResult.value = null
                                result = "بدأ التحليل في الخلفية. يمكنك مغادرة التطبيق، وستظهر حالة التحليل في إشعار Chess Vision."
                                AnalysisService.start(context, fen)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper),
                        shape = RoundedCornerShape(6.dp)
                    ) { Text("تحليل في الخلفية") }
                    OutlinedButton(
                        onClick = {
                            AnalysisService.stop(context)
                            result = "تم طلب إيقاف التحليل."
                        },
                        shape = RoundedCornerShape(6.dp)
                    ) { Text("إيقاف") }
                }
                OutlinedButton(
                    onClick = {
                        (MainActivity.latestAnalysisResult.value ?: context.getSharedPreferences("analysis", Context.MODE_PRIVATE).getString("last_result", null))?.let { result = it }
                            ?: run { result = "لا توجد نتيجة جديدة بعد. انتظر إشعار اكتمال التحليل ثم افتح التطبيق." }
                    },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(6.dp)
                ) { Text("تحديث النتيجة") }
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE5E0D5)),
                    shape = RoundedCornerShape(8.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("نتيجة التحليل", fontWeight = FontWeight.Bold, color = Ink)
                        Text(result, color = Ink, fontSize = 14.sp)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("ملاحظة تقنية", fontWeight = FontWeight.Bold, color = Ink)
                Text(
                    "يعمل التحليل كخدمة أمامية بإشعار واضح بعد أن تبدأه بنفسك. يمكنك مغادرة التطبيق أثناء التحليل أو إيقافه من زر الإيقاف داخل التطبيق أو من الإشعار. تُحفظ آخر نتيجة على الجهاز لتستطيع الرجوع إليها. هذه النسخة مخصصة لوضعيات التدريب ومراجعة المباريات، وليست أداة تلميحات أثناء مباريات تنافسية.",
                    color = Muted, fontSize = 13.sp, lineHeight = 19.sp
                )
                Text("VERSION 0.6.0 · RESTORED", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
            }
        }
    }
}

@Composable
private fun ChessBoard(fen: String, bestMove: String?) {
    val boardText = remember(fen) {
        val placement = fen.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
        val rows = placement.split("/")
        if (rows.size != 8) emptyList() else rows.map { row ->
            buildList {
                row.forEach { ch ->
                    if (ch.isDigit()) repeat(ch.digitToInt()) { add(' ') } else add(ch)
                }
            }.take(8).let { cells -> cells + List((8 - cells.size).coerceAtLeast(0)) { ' ' } }
        }
    }
    val glyphs = mapOf(
        'K' to "♔", 'Q' to "♕", 'R' to "♖", 'B' to "♗", 'N' to "♘", 'P' to "♙",
        'k' to "♚", 'q' to "♛", 'r' to "♜", 'b' to "♝", 'n' to "♞", 'p' to "♟"
    )
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f)) {
        val cell = maxWidth / 8
        Column(Modifier.fillMaxSize()) {
            for (rank in 0 until 8) {
                Row(Modifier.weight(1f)) {
                    for (file in 0 until 8) {
                        val piece = boardText.getOrNull(rank)?.getOrNull(file) ?: ' '
                        Box(
                            Modifier.weight(1f).fillMaxHeight()
                                .background(if ((rank + file) % 2 == 0) Color(0xFFE9E2D2) else Color(0xFF77736B)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(glyphs[piece].orEmpty(), fontSize = (cell.value * 0.68f).sp,
                                color = if (piece.isUpperCase()) Color(0xFF171717) else Color(0xFFFAF8F2))
                        }
                    }
                }
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            if (bestMove != null && bestMove.length >= 4) {
                val fromFile = bestMove[0] - 'a'
                val fromRank = 8 - bestMove[1].digitToInt()
                val toFile = bestMove[2] - 'a'
                val toRank = 8 - bestMove[3].digitToInt()
                if (fromFile in 0..7 && toFile in 0..7 && fromRank in 0..7 && toRank in 0..7) {
                    val unit = size.width / 8f
                    val start = Offset((fromFile + 0.5f) * unit, (fromRank + 0.5f) * unit)
                    val end = Offset((toFile + 0.5f) * unit, (toRank + 0.5f) * unit)
                    val dx = end.x - start.x
                    val dy = end.y - start.y
                    val length = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                    val ux = dx / length
                    val uy = dy / length
                    val tip = Offset(end.x - ux * unit * 0.20f, end.y - uy * unit * 0.20f)
                    drawLine(Color(0xFFB3261E), start, tip, strokeWidth = unit * 0.12f, cap = StrokeCap.Round)
                    val back = Offset(tip.x - ux * unit * 0.28f, tip.y - uy * unit * 0.28f)
                    val px = -uy * unit * 0.16f
                    val py = ux * unit * 0.16f
                    val head = Path().apply {
                        moveTo(tip.x, tip.y)
                        lineTo(back.x + px, back.y + py)
                        lineTo(back.x - px, back.y - py)
                        close()
                    }
                    drawPath(head, Color(0xFFB3261E))
                }
            }
        }
    }
}