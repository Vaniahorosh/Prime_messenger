package com.messenger.prime

import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import kotlin.math.abs

/**
 * Interactive collage-style pager adapter for avatar history cards.
 * Supports smooth horizontal dragging inside NestedScrollView without forcing MediaPlayerActivity.
 */
class AvatarCollageAdapter(
    private val onItemClick: (index: Int, uri: String) -> Unit,
    private val onItemLongClick: ((index: Int, uri: String) -> Boolean)? = null
) : RecyclerView.Adapter<AvatarCollageAdapter.AvatarPageViewHolder>() {

    private val items = mutableListOf<String>()
    private var fallbackName: String = "Prime"
    private var avatarSizePx: Int = 480

    fun currentItems(): List<String> = items.toList()

    fun updateItems(
        newItems: List<String>,
        fallbackName: String,
        avatarSizePx: Int
    ) {
        val safeName = fallbackName.ifBlank { "Prime" }
        val safeSize = avatarSizePx.coerceAtLeast(120)
        if (items == newItems && this.fallbackName == safeName && this.avatarSizePx == safeSize) {
            return
        }

        val oldItems = items.toList()
        val oldName = this.fallbackName
        val oldSize = this.avatarSizePx

        this.fallbackName = safeName
        this.avatarSizePx = safeSize

        if (oldName != safeName || oldSize != safeSize) {
            items.clear()
            items.addAll(newItems)
            notifyDataSetChanged()
            return
        }

        val diffResult = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize(): Int = oldItems.size
            override fun getNewListSize(): Int = newItems.size
            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean =
                oldItems[oldItemPosition] == newItems[newItemPosition]

            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean =
                oldItems[oldItemPosition] == newItems[newItemPosition]
        })
        items.clear()
        items.addAll(newItems)
        diffResult.dispatchUpdatesTo(this)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AvatarPageViewHolder {
        val imageView = ImageView(parent.context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
            isClickable = true
            isFocusable = true
            contentDescription = parent.context.getString(R.string.settings_avatar_title)
        }
        return AvatarPageViewHolder(imageView)
    }

    override fun onBindViewHolder(holder: AvatarPageViewHolder, position: Int) {
        val uri = items.getOrNull(position)
        AvatarFrameHelper.loadFullBleedAvatar(
            context = holder.imageView.context,
            avatarSource = uri,
            imageView = holder.imageView,
            fallbackName = fallbackName,
            sizePx = avatarSizePx
        )
        holder.imageView.setOnClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos in items.indices) {
                onItemClick(pos, items[pos])
            }
        }
        holder.imageView.setOnLongClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos in items.indices) {
                onItemLongClick?.invoke(pos, items[pos]) ?: false
            } else {
                false
            }
        }
    }

    override fun getItemCount(): Int = items.size

    class AvatarPageViewHolder(val imageView: ImageView) : RecyclerView.ViewHolder(imageView)

    companion object {
        /**
         * Ensures smooth collage-style horizontal dragging inside NestedScrollView without
         * losing vertical scrolling when the user drags vertically.
         */
        fun attachHorizontalPagingProtection(viewPager: ViewPager2) {
            if (viewPager.getTag(R.id.tag_slider_touch_listener) != null) return
            val internalRv = viewPager.getChildAt(0) as? RecyclerView ?: return
            internalRv.overScrollMode = RecyclerView.OVER_SCROLL_NEVER
            val touchSlop = ViewConfiguration.get(viewPager.context).scaledTouchSlop
            val downPos = FloatArray(2)

            val listener = object : RecyclerView.OnItemTouchListener {
                override fun onInterceptTouchEvent(rv: RecyclerView, event: MotionEvent): Boolean {
                    val itemCount = viewPager.adapter?.itemCount ?: 0
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downPos[0] = event.rawX
                            downPos[1] = event.rawY
                            if (itemCount > 1) {
                                viewPager.parent?.requestDisallowInterceptTouchEvent(true)
                            }
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (itemCount <= 1) return false
                            val dx = abs(event.rawX - downPos[0])
                            val dy = abs(event.rawY - downPos[1])
                            if (dy > touchSlop && dy > dx * 1.25f) {
                                viewPager.parent?.requestDisallowInterceptTouchEvent(false)
                            } else if (dx > touchSlop) {
                                viewPager.parent?.requestDisallowInterceptTouchEvent(true)
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            viewPager.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                    }
                    return false
                }

                override fun onTouchEvent(rv: RecyclerView, e: MotionEvent) {}
                override fun onRequestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {}
            }

            internalRv.addOnItemTouchListener(listener)
            viewPager.setTag(R.id.tag_slider_touch_listener, listener)
        }
    }
}
