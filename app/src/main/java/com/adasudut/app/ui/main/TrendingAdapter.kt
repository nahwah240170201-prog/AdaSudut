package com.adasudut.app.ui.main

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.adasudut.app.R
import com.adasudut.app.data.model.Topic
import com.adasudut.app.databinding.ItemTrendingBinding

/** Daftar pendek "Sedang ramai" (maksimal 3 topik), bernomor sesuai urutan. */
class TrendingAdapter(
    private val onClick: (Topic) -> Unit
) : RecyclerView.Adapter<TrendingAdapter.TrendingViewHolder>() {

    class TrendingViewHolder(val binding: ItemTrendingBinding) : RecyclerView.ViewHolder(binding.root)

    private var items: List<Topic> = emptyList()

    fun submit(list: List<Topic>) {
        items = list
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TrendingViewHolder {
        val binding = ItemTrendingBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TrendingViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TrendingViewHolder, position: Int) {
        val topic = items[position]
        val b = holder.binding
        b.tvRank.text = (position + 1).toString()
        b.tvTitle.text = topic.judul
        b.tvSubtitle.text = b.root.context.getString(R.string.trending_subtitle, topic.totalVotes)
        b.root.setOnClickListener { onClick(topic) }
    }
}