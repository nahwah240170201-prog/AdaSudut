package com.adasudut.app.ui.main

import android.content.Context
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.adasudut.app.R
import com.adasudut.app.data.model.Argument
import com.adasudut.app.data.model.VoteSide
import com.adasudut.app.databinding.ItemArgumentBinding
import com.adasudut.app.util.displayHandle
import com.adasudut.app.util.initialOf
import com.google.android.material.color.MaterialColors

/** Kartu argumen untuk tab Pro dan Kontra, lengkap dengan cuplikan sanggahan terakhir. */
class ArgumentAdapter(
    private val onClick: (Argument) -> Unit,
    private val onRebut: (Argument) -> Unit
) : ListAdapter<ArgumentUi, ArgumentAdapter.ArgumentViewHolder>(DiffCallback) {

    class ArgumentViewHolder(val binding: ItemArgumentBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ArgumentViewHolder {
        val binding = ItemArgumentBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ArgumentViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ArgumentViewHolder, position: Int) {
        val item = getItem(position)
        val argument = item.argument
        val b = holder.binding
        val context = b.root.context

        val strong = MaterialColors.getColor(
            b.root,
            com.google.android.material.R.attr.colorOnSurface
        )
        val side = VoteSide.fromValue(argument.sisi)
        val sideColor = sideColor(context, side)

        b.tvAvatar.text = initialOf(argument.penulisNama)
        b.tvAuthor.text = nameWithSide(context, argument.penulisNama, side, sideColor, strong, " · ")
        b.tvClaim.text = argument.klaim
        b.tvReason.text = argument.alasan
        b.tvSource.isVisible = argument.sumber.isNotBlank()
        b.tvSource.text = context.getString(R.string.argument_source, argument.sumber)

        b.tvConvincing.text = context.getString(R.string.chip_convincing, argument.jumlahMeyakinkan)
        val rebuttalCount = item.rebuttalCount
        b.tvRebuttalChip.text = if (rebuttalCount != null && rebuttalCount > 0) {
            context.getString(R.string.chip_rebut_count, rebuttalCount)
        } else {
            context.getString(R.string.chip_rebut)
        }

        val latest = item.latestRebuttal
        b.layoutRebuttal.isVisible = latest != null
        if (latest != null) {
            val rebuttalSide = VoteSide.fromValue(latest.sisi)
            b.tvRebuttalAvatar.text = initialOf(latest.penulisNama)
            b.tvRebuttalAuthor.text = nameWithSide(
                context,
                latest.penulisNama,
                rebuttalSide,
                sideColor(context, rebuttalSide),
                strong,
                " "
            )
            b.tvRebuttalText.text = latest.isi
        }

        b.btnRebut.isVisible = item.canRebut
        b.btnRebut.setOnClickListener { onRebut(argument) }

        b.root.setOnClickListener { onClick(argument) }
    }

    private fun sideColor(context: Context, side: VoteSide?): Int = ContextCompat.getColor(
        context,
        if (side == VoteSide.KONTRA) R.color.topic_kontra else R.color.topic_pro
    )

    /** "@dina_k · Pro": nama tebal, sisi berwarna. */
    private fun nameWithSide(
        context: Context,
        name: String,
        side: VoteSide?,
        sideColor: Int,
        strongColor: Int,
        separator: String
    ): CharSequence {
        val handle = displayHandle(name).ifBlank { context.getString(R.string.topic_creator_unknown) }
        val sb = SpannableStringBuilder(handle)
        sb.setSpan(StyleSpan(Typeface.BOLD), 0, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(ForegroundColorSpan(strongColor), 0, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (side != null) {
            sb.append(separator)
            val start = sb.length
            sb.append(context.getString(side.labelRes))
            sb.setSpan(StyleSpan(Typeface.BOLD), start, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(ForegroundColorSpan(sideColor), start, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return sb
    }

    private object DiffCallback : DiffUtil.ItemCallback<ArgumentUi>() {
        override fun areItemsTheSame(oldItem: ArgumentUi, newItem: ArgumentUi) =
            oldItem.argument.id == newItem.argument.id

        override fun areContentsTheSame(oldItem: ArgumentUi, newItem: ArgumentUi) =
            oldItem == newItem
    }
}