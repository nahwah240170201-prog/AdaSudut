package com.adasudut.app.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.adasudut.app.R
import com.google.android.material.color.MaterialColors

/** Bilah horizontal dua warna: hijau untuk Pro, oranye bata untuk Kontra, abu-abu jika belum ada suara. */
class RatioBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clipPath = Path()
    private val bounds = RectF()
    private val gap = 2f * resources.displayMetrics.density

    private var pro = 0L
    private var kontra = 0L
    private var onDark = false

    fun setVotes(pro: Long, kontra: Long) {
        this.pro = pro
        this.kontra = kontra
        contentDescription = context.getString(R.string.topic_votes, pro, kontra)
        invalidate()
    }

    /** Pakai warna yang lebih terang saat bilah berada di atas latar gradasi gelap. */
    fun setOnDark(value: Boolean) {
        onDark = value
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        clipPath.reset()
        bounds.set(0f, 0f, w, h)
        clipPath.addRoundRect(bounds, h / 2f, h / 2f, Path.Direction.CW)

        canvas.save()
        canvas.clipPath(clipPath)

        val total = pro + kontra
        if (total == 0L) {
            paint.color = if (onDark) {
                Color.argb(77, 255, 255, 255)
            } else {
                MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutlineVariant)
            }
            canvas.drawRect(0f, 0f, w, h, paint)
        } else {
            val split = w * pro / total
            paint.color = if (onDark) {
                Color.parseColor("#3DDC97")
            } else {
                ContextCompat.getColor(context, R.color.topic_pro)
            }
            canvas.drawRect(0f, 0f, maxOf(0f, split - gap / 2f), h, paint)
            paint.color = if (onDark) {
                Color.parseColor("#FF9F43")
            } else {
                ContextCompat.getColor(context, R.color.topic_kontra)
            }
            canvas.drawRect(minOf(w, split + gap / 2f), 0f, w, h, paint)
        }
        canvas.restore()
    }
}