package com.adasudut.app.ui.main

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.adasudut.app.R
import com.adasudut.app.data.model.Rebuttal
import com.adasudut.app.data.model.VoteSide
import com.adasudut.app.databinding.ItemRebuttalBinding
import com.adasudut.app.util.displayHandle

/** Daftar sanggahan beserta balasannya, dengan aksi Balas dan Laporkan. */
class RebuttalAdapter(
    private val onReply: (Rebuttal) -> Unit,
    private val onReport: (Rebuttal) -> Unit
) : ListAdapter<RebuttalUi, RebuttalAdapter.RebuttalViewHolder>(DiffCallback) {

    class RebuttalViewHolder(val binding: ItemRebuttalBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RebuttalViewHolder {
        val binding = ItemRebuttalBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return RebuttalViewHolder(binding)
    }

    override fun onBindViewHolder(holder: RebuttalViewHolder, position: Int) {
        val ui = getItem(position)
        val item = ui.rebuttal
        val b = holder.binding
        val context = b.root.context

        val side = VoteSide.fromValue(item.sisi)
        val colorRes = if (side == VoteSide.KONTRA) R.color.topic_kontra else R.color.topic_pro
        b.viewAccent.setBackgroundColor(ContextCompat.getColor(context, colorRes))

        b.tvText.text = item.isi
        val sideLabel = side?.let { context.getString(it.labelRes) }.orEmpty()
        val author = item.penulisNama.ifBlank { context.getString(R.string.topic_creator_unknown) }
        b.tvMeta.text = context.getString(R.string.rebuttal_meta, sideLabel, author)

        // Balasan ditambahkan sebagai baris teks kecil di bawah sanggahan
        b.layoutReplies.removeAllViews()
        b.layoutReplies.isVisible = ui.replies.isNotEmpty()
        val horizontal = (12 * context.resources.displayMetrics.density).toInt()
        val vertical = (4 * context.resources.displayMetrics.density).toInt()
        ui.replies.forEach { reply ->
            val who = displayHandle(reply.penulisNama)
                .ifBlank { context.getString(R.string.topic_creator_unknown) }
            val row = TextView(context).apply {
                text = context.getString(R.string.reply_line, who, reply.isi)
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                setPadding(horizontal, vertical, 0, vertical)
            }
            b.layoutReplies.addView(row)
        }

        b.tvReply.isVisible = ui.canReply
        b.tvReport.isVisible = ui.canReport
        b.layoutActions.isVisible = ui.canReply || ui.canReport
        b.tvReply.setOnClickListener { onReply(item) }
        b.tvReport.setOnClickListener { onReport(item) }
    }

    private object DiffCallback : DiffUtil.ItemCallback<RebuttalUi>() {
        override fun areItemsTheSame(oldItem: RebuttalUi, newItem: RebuttalUi) =
            oldItem.rebuttal.id == newItem.rebuttal.id

        override fun areContentsTheSame(oldItem: RebuttalUi, newItem: RebuttalUi) =
            oldItem == newItem
    }
}