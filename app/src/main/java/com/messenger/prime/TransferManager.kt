package com.messenger.prime

import android.os.Handler
import android.os.Looper
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

data class ActiveTransfer(
    val id: String,
    val fileName: String,
    val filePath: String,
    val fileSize: Long,
    var progress: Int,
    val isSending: Boolean,
    val sourceName: String,
    val sourceType: DownloadSourceType,
    val userLogin: String,
    val cancelAction: Runnable? = null
)

interface TransferListener {
    fun onTransferUpdated(transfers: List<ActiveTransfer>)
}

object DownloadsIconAnimator {
    private val animatingViews = java.util.WeakHashMap<android.view.View, android.animation.ObjectAnimator>()

    @JvmStatic
    fun updateAnimationState(view: android.view.View?, isDownloading: Boolean) {
        if (view == null) return
        if (isDownloading) {
            if (animatingViews.containsKey(view)) return
            val animator = android.animation.ObjectAnimator.ofPropertyValuesHolder(
                view,
                android.animation.PropertyValuesHolder.ofFloat(android.view.View.SCALE_X, 1.0f, 1.18f),
                android.animation.PropertyValuesHolder.ofFloat(android.view.View.SCALE_Y, 1.0f, 1.18f),
                android.animation.PropertyValuesHolder.ofFloat(android.view.View.TRANSLATION_Y, 0f, -3f)
            ).apply {
                duration = 550
                repeatCount = android.animation.ValueAnimator.INFINITE
                repeatMode = android.animation.ValueAnimator.REVERSE
                interpolator = android.view.animation.AccelerateDecelerateInterpolator()
            }
            animatingViews[view] = animator
            animator.start()
        } else {
            val animator = animatingViews.remove(view) ?: return
            animator.cancel()
            view.animate().cancel()
            view.scaleX = 1.0f
            view.scaleY = 1.0f
            view.translationY = 0f
        }
    }
}

object TransferManager {
    private val activeTransfersMap = ConcurrentHashMap<String, ActiveTransfer>()
    private val listeners = CopyOnWriteArrayList<WeakReference<TransferListener>>()
    private val handler = Handler(Looper.getMainLooper())

    @JvmStatic
    fun registerListener(listener: TransferListener) {
        listeners.removeAll { it.get() == null || it.get() === listener }
        listeners.add(WeakReference(listener))
        listener.onTransferUpdated(getActiveTransfers())
    }

    @JvmStatic
    fun unregisterListener(listener: TransferListener) {
        listeners.removeAll { it.get() == null || it.get() === listener }
    }

    @JvmStatic
    @JvmOverloads
    fun updateTransferProgress(
        id: String,
        fileName: String,
        filePath: String,
        fileSize: Long,
        progress: Int,
        isSending: Boolean,
        sourceName: String,
        sourceType: DownloadSourceType,
        userLogin: String,
        cancelAction: Runnable? = null
    ) {
        if (progress >= 100) {
            removeTransfer(id)
            return
        }

        val existing = activeTransfersMap[id]
        if (existing != null) {
            existing.progress = progress
        } else {
            val transfer = ActiveTransfer(
                id = id,
                fileName = fileName,
                filePath = filePath,
                fileSize = fileSize,
                progress = progress.coerceIn(0, 99),
                isSending = isSending,
                sourceName = sourceName,
                sourceType = sourceType,
                userLogin = userLogin,
                cancelAction = cancelAction
            )
            activeTransfersMap[id] = transfer
        }
        notifyListeners()
    }

    @JvmStatic
    fun removeTransfer(id: String) {
        if (activeTransfersMap.remove(id) != null) {
            notifyListeners()
        }
    }

    @JvmStatic
    fun cancelTransfer(id: String) {
        val transfer = activeTransfersMap.remove(id)
        if (transfer != null) {
            try {
                transfer.cancelAction?.run()
            } catch (e: Exception) {
                e.printStackTrace()
            }
            notifyListeners()
        }
    }

    @JvmStatic
    fun getActiveTransfers(userLogin: String? = null): List<ActiveTransfer> {
        val list = activeTransfersMap.values.toList()
        return if (userLogin.isNullOrEmpty()) list else list.filter { it.userLogin == userLogin }
    }

    private fun notifyListeners() {
        val list = activeTransfersMap.values.toList()
        handler.post {
            val toRemove = mutableListOf<WeakReference<TransferListener>>()
            for (ref in listeners) {
                val listener = ref.get()
                if (listener != null) {
                    try {
                        listener.onTransferUpdated(list)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                } else {
                    toRemove.add(ref)
                }
            }
            if (toRemove.isNotEmpty()) {
                listeners.removeAll(toRemove)
            }
        }
    }
}
