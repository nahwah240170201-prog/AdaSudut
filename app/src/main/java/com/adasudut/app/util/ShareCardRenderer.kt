package com.adasudut.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.adasudut.app.R
import com.adasudut.app.data.model.Topic
import java.io.File
import java.io.FileOutputStream

/** Menggambar kartu topik rasio 9:16 untuk dibagikan sebagai gambar (Story Instagram, status WhatsApp). */
object ShareCardRenderer {

    private const val WIDTH = 1080
    private const val HEIGHT = 1920
    private const val MARGIN = 72f
    private const val PADDING = 64f

    // Palet tetap supaya kartu terlihat sama di mode terang maupun gelap
    private val HEADER_START = Color.parseColor("#1B3A85")
    private val HEADER_END = Color.parseColor("#2A7FC4")
    private val ACCENT = Color.parseColor("#2E9AA6")
    private val WHITE = Color.WHITE
    private val WHITE_SOFT = Color.parseColor("#D9FFFFFF")
    private val TEXT = Color.parseColor("#111827")
    private val TEXT_MUTED = Color.parseColor("#55627C")
    private val PRIMARY = Color.parseColor("#2457A6")
    private val BADGE_BG = Color.parseColor("#DCE6FA")
    private val PRO = Color.parseColor("#1F7A4D")
    private val KONTRA = Color.parseColor("#B8470F")
    private val TRACK = Color.parseColor("#C9D3E8")

    fun render(context: Context, topic: Topic): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = WIDTH.toFloat()
        val h = HEIGHT.toFloat()

        // Latar gradasi dan lingkaran dekoratif
        paint.shader = LinearGradient(0f, 0f, w, h, HEADER_START, HEADER_END, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        paint.color = ACCENT
        canvas.drawCircle(w - 40f, 20f, 360f, paint)

        // Nama aplikasi
        canvas.drawText(context.getString(R.string.app_name), MARGIN, 190f, textPaint(WHITE, 88f, bold = true))
        canvas.drawText(context.getString(R.string.share_card_tagline), MARGIN, 252f, textPaint(WHITE_SOFT, 42f))

        // Ukuran isi kartu dihitung dulu supaya kartu bisa diletakkan di tengah
        val cardLeft = MARGIN
        val cardRight = w - MARGIN
        val contentWidth = (cardRight - cardLeft - 2 * PADDING).toInt()
        val title = topic.judul
        val titlePaint = textPaint(TEXT, 66f, bold = true)
        val titleLayout = StaticLayout.Builder
            .obtain(title, 0, title.length, titlePaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.1f)
            .setMaxLines(6)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

        val pillHeight = 64f
        val barHeight = 40f
        val cardHeight = PADDING + pillHeight + 40f + titleLayout.height + 56f + barHeight + 68f + 64f + PADDING
        val cardTop = 330f + ((h - 660f) - cardHeight) / 2f
        val cardBottom = cardTop + cardHeight

        // Kartu putih
        paint.color = WHITE
        canvas.drawRoundRect(RectF(cardLeft, cardTop, cardRight, cardBottom), 64f, 64f, paint)

        val x0 = cardLeft + PADDING

        // Kategori (dan lencana "Dari AdaSudut" untuk topik resmi)
        var pillX = x0
        pillX = drawPill(canvas, paint, topic.kategori, pillX, cardTop + PADDING, PRIMARY, BADGE_BG) + 16f
        if (topic.isOfficial) {
            drawPill(
                canvas, paint, context.getString(R.string.topic_official_badge),
                pillX, cardTop + PADDING, PRIMARY, BADGE_BG
            )
        }

        // Judul
        val titleTop = cardTop + PADDING + pillHeight + 40f
        canvas.save()
        canvas.translate(x0, titleTop)
        titleLayout.draw(canvas)
        canvas.restore()

        // Bilah rasio Pro dan Kontra
        val barTop = titleTop + titleLayout.height + 56f
        drawRatioBar(canvas, paint, x0, barTop, contentWidth.toFloat(), barHeight, topic.jumlahPro, topic.jumlahKontra)

        val total = topic.totalVotes
        val proPercent = if (total == 0L) 0 else Math.round(topic.jumlahPro * 100f / total)
        val kontraPercent = if (total == 0L) 0 else 100 - proPercent
        val percentBaseline = barTop + barHeight + 68f
        canvas.drawText(
            context.getString(R.string.percent_pro, proPercent),
            x0, percentBaseline, textPaint(PRO, 46f, bold = true)
        )
        canvas.drawText(
            context.getString(R.string.percent_kontra, kontraPercent),
            x0 + contentWidth, percentBaseline, textPaint(KONTRA, 46f, bold = true, align = Paint.Align.RIGHT)
        )

        // Jumlah suara dan status ruang
        val status = if (topic.isOpen) {
            context.getString(
                R.string.share_card_open,
                TimeFormat.remaining(context, topic.tanggalTutup - System.currentTimeMillis())
            )
        } else {
            context.getString(R.string.share_card_closed)
        }
        val info = "${context.getString(R.string.share_card_votes, total)} · $status"
        canvas.drawText(
            info,
            x0 + contentWidth / 2f, percentBaseline + 64f,
            textPaint(TEXT_MUTED, 38f, align = Paint.Align.CENTER)
        )

        // Ajakan di bagian bawah
        canvas.drawText(
            context.getString(R.string.share_card_cta),
            w / 2f, h - 220f,
            textPaint(WHITE, 56f, bold = true, align = Paint.Align.CENTER)
        )

        return bitmap
    }

    /** Menyimpan gambar ke cache, dan menghapus gambar bagikan sebelumnya supaya cache tidak menumpuk. */
    fun saveToCache(context: Context, bitmap: Bitmap): File {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "adasudut_topik_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return file
    }

    private fun textPaint(
        color: Int,
        size: Float,
        bold: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT
    ) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        textAlign = align
    }

    /** Menggambar lencana membulat dan mengembalikan posisi tepi kanannya. */
    private fun drawPill(
        canvas: Canvas,
        paint: Paint,
        text: String,
        x: Float,
        y: Float,
        textColor: Int,
        background: Int
    ): Float {
        val tp = textPaint(textColor, 36f, bold = true)
        val padX = 28f
        val height = 64f
        val width = tp.measureText(text) + 2 * padX
        paint.color = background
        canvas.drawRoundRect(RectF(x, y, x + width, y + height), height / 2f, height / 2f, paint)
        val baseline = y + height / 2f - (tp.descent() + tp.ascent()) / 2f
        canvas.drawText(text, x + padX, baseline, tp)
        return x + width
    }

    private fun drawRatioBar(
        canvas: Canvas,
        paint: Paint,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        pro: Long,
        kontra: Long
    ) {
        val rect = RectF(left, top, left + width, top + height)
        val clip = Path().apply { addRoundRect(rect, height / 2f, height / 2f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clip)

        val total = pro + kontra
        if (total == 0L) {
            paint.color = TRACK
            canvas.drawRect(rect, paint)
        } else {
            val split = left + width * pro / total
            paint.color = PRO
            canvas.drawRect(left, top, maxOf(left, split - 3f), top + height, paint)
            paint.color = KONTRA
            canvas.drawRect(minOf(left + width, split + 3f), top, left + width, top + height, paint)
        }
        canvas.restore()
    }
}