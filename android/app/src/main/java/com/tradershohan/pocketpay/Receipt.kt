package com.tradershohan.pocketpay
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import java.io.File
import java.io.OutputStream

/** Draws one payment record as a receipt and saves or shares it. Bookkeeping only, not proof of settlement. */
object Receipts {
    private const val W = 1080
    private const val H = 1500
    fun title(order: Order) = if (order.direction == "send") "Sent" else "Received"
    fun statusLabel(order: Order) = when (order.status) {
        "PAID" -> "Paid"; "PENDING" -> "Pending"; "FAILED" -> "Failed"; "INITIAL" -> "Processing"
        else -> order.status.lowercase().replaceFirstChar { it.uppercase() }
    }
    fun time(order: Order) = order.created.take(19).replace("T", " ") + " UTC"
    private fun fileName(order: Order, extension: String) = "pocketpay_${order.id.take(8)}.$extension"
    private fun draw(context: Context, canvas: Canvas, order: Order) {
        val face = ResourcesCompat.getFont(context, R.font.manrope)
        fun paint(size: Float, color: Int, weight: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = face; textSize = size; this.color = color; fontVariationSettings = "'wght' $weight"
        }
        canvas.drawColor(0xFF0D1017.toInt())
        val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF141821.toInt() }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF262C39.toInt(); strokeWidth = 2f; style = Paint.Style.STROKE }
        val box = RectF(60f, 60f, W - 60f, H - 60f)
        canvas.drawRoundRect(box, 36f, 36f, card); canvas.drawRoundRect(box, 36f, 36f, line)
        ContextCompat.getDrawable(context, R.drawable.ic_mark)?.apply { setBounds(120, 130, 120 + 62, 130 + 80); draw(canvas) }
        canvas.drawText("PocketPay", 204f, 190f, paint(52f, 0xFFF9F9F7.toInt(), 700))
        val center = W / 2f
        val muted = 0xFF8F98A8.toInt()
        canvas.drawText(title(order), center, 380f, paint(40f, muted, 600).apply { textAlign = Paint.Align.CENTER })
        canvas.drawText("${order.amount} USDT", center, 500f, paint(96f, 0xFFF9F9F7.toInt(), 800).apply { textAlign = Paint.Align.CENTER })
        val statusColor = when (order.status) { "PAID" -> 0xFF2EBD85.toInt(); "PENDING", "INITIAL" -> 0xFFFFBF19.toInt(); else -> 0xFFF2616B.toInt() }
        canvas.drawText(statusLabel(order), center, 580f, paint(40f, statusColor, 700).apply { textAlign = Paint.Align.CENTER })
        canvas.drawLine(120f, 660f, W - 120f, 660f, line)
        var y = 750f
        fun row(label: String, value: String) {
            if (value.isBlank()) return
            canvas.drawText(label, 120f, y, paint(34f, muted, 500))
            val p = paint(34f, 0xFFF9F9F7.toInt(), 600).apply { textAlign = Paint.Align.RIGHT }
            var text = value
            while (text.length > 4 && p.measureText(text) > 560f) text = text.dropLast(2)
            canvas.drawText(if (text == value) value else "$text…", W - 120f, y, p)
            y += 92f
        }
        row(if (order.direction == "send") "Receiver" else "Requested by", if (order.direction == "send") order.receiver else "")
        row("Note", order.description)
        row("Binance payment ID", order.payOrderId)
        row("Date", time(order))
        row("Record", order.id.take(8))
        canvas.drawText("Record from PocketPay history", center, H - 130f, paint(28f, muted, 500).apply { textAlign = Paint.Align.CENTER })
    }
    private fun png(context: Context, order: Order, output: OutputStream) {
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        try { draw(context, Canvas(bitmap), order); bitmap.compress(Bitmap.CompressFormat.PNG, 100, output) }
        finally { bitmap.recycle() }
    }
    private fun pdf(context: Context, order: Order, output: OutputStream) {
        val document = PdfDocument()
        try {
            val page = document.startPage(PdfDocument.PageInfo.Builder(W, H, 1).create())
            draw(context, page.canvas, order); document.finishPage(page); document.writeTo(output)
        } finally { document.close() }
    }
    /** Saves into the phone's Downloads and returns where it went, in words. */
    fun save(context: Context, order: Order, asPdf: Boolean): String {
        val name = fileName(order, if (asPdf) "pdf" else "png")
        val write: (OutputStream) -> Unit = { if (asPdf) pdf(context, order, it) else png(context, order, it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, if (asPdf) "application/pdf" else "image/png")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/PocketPay")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("Could not create the file in Downloads.")
            try { (resolver.openOutputStream(uri) ?: error("Could not write to Downloads.")).use(write) }
            catch (e: Exception) { resolver.delete(uri, null, null); throw e }
            return "Saved to Downloads/PocketPay/$name"
        }
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: error("Storage is not available.")
        val file = File(dir, name); file.outputStream().use(write)
        return "Saved to ${file.path}"
    }
    fun shareIntent(context: Context, order: Order): Intent {
        val dir = File(context.cacheDir, "share").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val file = File(dir, fileName(order, "png")); file.outputStream().use { png(context, order, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        return Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share receipt").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
