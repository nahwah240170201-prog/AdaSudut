package com.adasudut.app.ui.main

import android.content.Context
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.adasudut.app.R
import com.adasudut.app.data.model.Topic
import com.adasudut.app.databinding.ItemTopicBinding
import com.adasudut.app.util.TimeFormat
import com.google.android.material.color.MaterialColors

class TopicAdapter(
    private val onClick: (Topic) -> Unit
) : ListAdapter<Topic, TopicAdapter.TopicViewHolder>(DiffCallback) {

    class TopicViewHolder(val binding: ItemTopicBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TopicViewHolder {
        val binding = ItemTopicBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TopicViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TopicViewHolder, position: Int) {
        val topic = getItem(position)
        val b = holder.binding
        val context = b.root.context

        val creator = if (topic.isOfficial) {
            context.getString(R.string.app_name)
        } else {
            topic.pembuatNama.ifBlank { context.getString(R.string.topic_creator_unknown) }
        }

        b.tvAvatar.text = if (topic.isOfficial) {
            context.getString(R.string.avatar_official)
        } else {
            creator.take(1).uppercase()
        }
        b.tvOfficial.isVisible = topic.isOfficial
        b.tvMeta.text = buildMeta(context, b.tvMeta, creator, topic)
        b.tvTitle.text = topic.judul
        b.ratioBar.setVotes(topic.jumlahPro, topic.jumlahKontra)
        b.tvPro.text = context.getString(R.string.chip_pro_count, topic.jumlahPro)
        b.tvKontra.text = context.getString(R.string.chip_kontra_count, topic.jumlahKontra)

        val open = topic.isOpen
        b.tvStatus.setText(
            if (open) R.string.filter_status_active else R.string.topic_status_closed
        )
        val colorAttr = if (open) {
            com.google.android.material.R.attr.colorPrimary
        } else {
            com.google.android.material.R.attr.colorOnSurfaceVariant
        }
        b.tvStatus.setTextColor(MaterialColors.getColor(b.tvStatus, colorAttr))

        b.root.setOnClickListener { onClick(topic) }
    }

    /** "dina_k · Teknologi · 2 jam lalu": nama tebal, kategori berwarna, waktu redup. */
    private fun buildMeta(context: Context, anchor: View, creator: String, topic: Topic): CharSequence {
        val strong = MaterialColors.getColor(anchor, com.google.android.material.R.attr.colorOnSurface)
        val primary = MaterialColors.getColor(anchor, com.google.android.material.R.attr.colorPrimary)

        val sb = SpannableStringBuilder()
        sb.append(creator)
        sb.setSpan(StyleSpan(Typeface.BOLD), 0, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(ForegroundColorSpan(strong), 0, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)

        val categoryStart = sb.length
        sb.append(" · ").append(topic.kategori)
        sb.setSpan(
            ForegroundColorSpan(primary),
            categoryStart,
            sb.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )

        if (!topic.isOfficial && topic.dibuat > 0L) {
            sb.append(" · ").append(TimeFormat.ago(context, topic.dibuat))
        }
        return sb
    }

    private object DiffCallback : DiffUtil.ItemCallback<Topic>() {
        override fun areItemsTheSame(oldItem: Topic, newItem: Topic) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Topic, newItem: Topic) = oldItem == newItem
    }
}