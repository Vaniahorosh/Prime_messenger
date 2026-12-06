package com.messenger.prime

import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.messenger.prime.databinding.ItemMusicTrackBinding

class MusicTrackAdapter @JvmOverloads constructor(
    private var tracks: List<TrackItem>,
    private val onTrackClick: (TrackItem) -> Unit,
    private val onSelectionChanged: (Int) -> Unit,
    private val isQueueMode: Boolean = false
) : RecyclerView.Adapter<MusicTrackAdapter.TrackViewHolder>() {

    private var activeTrackId: String? = null
    private var isPlaying: Boolean = false
    private val selectedTracks = mutableSetOf<String>()
    var onItemLongClick: ((Int) -> Unit)? = null

    fun getSelectedItems(): List<TrackItem> = tracks.filter { selectedTracks.contains(it.path) }

    fun isPositionSelected(position: Int): Boolean {
        val track = tracks.getOrNull(position) ?: return false
        return selectedTracks.contains(track.path)
    }

    fun setPositionSelected(position: Int, selected: Boolean): Boolean {
        if (isQueueMode) return false
        val track = tracks.getOrNull(position) ?: return false
        val changed = if (selected) {
            if (selectedTracks.size >= 20 && !selectedTracks.contains(track.path)) return false
            selectedTracks.add(track.path)
        } else {
            selectedTracks.remove(track.path)
        }
        if (changed) {
            notifyItemChanged(position)
            onSelectionChanged(selectedTracks.size)
        }
        return true
    }

    fun attachDragSelect(recyclerView: RecyclerView): DragSelectRecyclerTouchHelper {
        val helper = DragSelectRecyclerTouchHelper(
            recyclerView.context,
            recyclerView,
            object : DragSelectRecyclerTouchHelper.Callback {
                override fun getItemCount(): Int = tracks.size
                override fun isSelected(position: Int): Boolean = isPositionSelected(position)
                override fun setSelected(position: Int, selected: Boolean): Boolean =
                    setPositionSelected(position, selected)
            }
        )
        recyclerView.addOnItemTouchListener(helper)
        onItemLongClick = { pos -> helper.startDragSelection(pos) }
        return helper
    }

    fun clearSelection() {
        selectedTracks.clear()
        notifyDataSetChanged()
        onSelectionChanged(0)
    }

    fun setActiveTrack(trackId: String?, playing: Boolean) {
        activeTrackId = trackId
        isPlaying = playing
        notifyDataSetChanged()
    }

    fun updateTracks(newTracks: List<TrackItem>) {
        tracks = newTracks
        notifyDataSetChanged()
    }

    class TrackViewHolder(val binding: ItemMusicTrackBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TrackViewHolder {
        val binding = ItemMusicTrackBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TrackViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TrackViewHolder, position: Int) {
        val track = tracks[position]
        val binding = holder.binding
        val context = holder.itemView.context
        val density = context.resources.displayMetrics.density
        val accentColor = ColorAccentManager.getCurrentAccentColor(context)

        binding.tvTrackTitle.text = track.title
        binding.tvTrackArtist.text = track.artist
        binding.tvTrackDuration.text = track.durationStr

        val isActive = track.id == activeTrackId || track.path == activeTrackId

        if (isActive) {
            binding.ivTrackPlayBadge.visibility = View.VISIBLE
            binding.ivTrackPlayBadge.setImageResource(if (isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play)
            binding.ivTrackPlayBadge.backgroundTintList = ColorStateList.valueOf(accentColor)
            binding.tvTrackTitle.setTextColor(accentColor)
        } else {
            binding.ivTrackPlayBadge.visibility = View.GONE
            binding.tvTrackTitle.setTextColor(ContextCompat.getColor(context, R.color.prime_text_primary))
        }

        if (!track.coverPath.isNullOrEmpty()) {
            binding.ivTrackCover.scaleType = ImageView.ScaleType.CENTER_CROP
            binding.ivTrackCover.imageTintList = null
            Glide.with(context)
                .load(track.coverPath)
                .placeholder(R.drawable.ic_music)
                .error(R.drawable.ic_music)
                .into(binding.ivTrackCover)
        } else {
            Glide.with(context).clear(binding.ivTrackCover)
            binding.ivTrackCover.scaleType = ImageView.ScaleType.CENTER_INSIDE
            binding.ivTrackCover.setImageResource(R.drawable.ic_music)
            binding.ivTrackCover.imageTintList = ColorStateList.valueOf(accentColor)
        }

        val isSelected = !isQueueMode && selectedTracks.contains(track.path)

        if (isQueueMode) {
            binding.ivTrackAction.visibility = View.GONE
            if (isActive) {
                holder.itemView.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 14f * density
                    setColor(ColorUtils.setAlphaComponent(accentColor, 26))
                }
            } else {
                holder.itemView.setBackgroundResource(R.drawable.bg_chat_item_light)
            }
        } else {
            binding.ivTrackAction.visibility = View.VISIBLE
            if (isSelected) {
                binding.ivTrackAction.setImageResource(R.drawable.ic_done)
                binding.ivTrackAction.imageTintList = ColorStateList.valueOf(accentColor)
                holder.itemView.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 14f * density
                    setColor(ColorUtils.setAlphaComponent(accentColor, 28))
                }
            } else {
                binding.ivTrackAction.setImageResource(R.drawable.ic_add)
                binding.ivTrackAction.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.prime_text_secondary))
                holder.itemView.setBackgroundResource(R.drawable.bg_chat_item_light)
            }
        }

        val toggleSelection = {
            if (isSelected) {
                selectedTracks.remove(track.path)
            } else {
                selectedTracks.add(track.path)
            }
            val adapterPos = holder.bindingAdapterPosition
            if (adapterPos != RecyclerView.NO_POSITION) {
                notifyItemChanged(adapterPos)
            }
            onSelectionChanged(selectedTracks.size)
        }

        binding.flCoverContainer.setOnClickListener {
            if (isActive) {
                PrimeMusicManager.togglePlayPause(context)
            } else {
                onTrackClick(track)
            }
        }

        binding.ivTrackAction.setOnClickListener {
            if (!isQueueMode) {
                toggleSelection()
            }
        }

        holder.itemView.setOnClickListener {
            if (isQueueMode) {
                if (isActive) {
                    PrimeMusicManager.togglePlayPause(context)
                } else {
                    onTrackClick(track)
                }
            } else {
                toggleSelection()
            }
        }

        if (!isQueueMode && onItemLongClick != null) {
            holder.itemView.setOnLongClickListener {
                val adapterPos = holder.bindingAdapterPosition
                if (adapterPos != RecyclerView.NO_POSITION) {
                    onItemLongClick?.invoke(adapterPos)
                    true
                } else {
                    false
                }
            }
        } else {
            holder.itemView.setOnLongClickListener(null)
        }
    }

    override fun getItemCount(): Int = tracks.size
}
