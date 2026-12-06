package com.messenger.prime

/**
 * Capability negotiation and backward-compatibility helper for Prime chat wire formats.
 * Guarantees older Android versions (< 64, < 65) and PrimeDesktop continue communicating
 * reliably without raw tag leakage or broken layouts.
 */
object ChatProtocolCompat {

    const val FEATURE_VIDEO_NOTES = "vn"
    const val FEATURE_MULTI_MEDIA = "multi"
    const val FEATURE_ADAPTIVE_GRID = "grid"
    const val FEATURE_ATTACHMENT_REPLY = "reply_att"
    const val FEATURE_EDIT_ATTACHMENTS = "edit_att"

    const val HANDSHAKE_FEATURES = "vn,multi,grid,reply_att,edit_att"

    @JvmStatic
    fun parseFeatures(featuresRaw: String?): Set<String> {
        if (featuresRaw.isNullOrBlank()) return emptySet()
        val set = LinkedHashSet<String>()
        for (token in featuresRaw.split(",")) {
            val clean = token.trim().lowercase()
            if (clean.isNotEmpty()) {
                set.add(clean)
            }
        }
        return set
    }

    @JvmStatic
    fun supportsVideoNotes(
        remoteVersionCode: Int,
        isDesktop: Boolean,
        remoteFeatures: Set<String>?
    ): Boolean {
        if (isDesktop) return true
        if (remoteFeatures != null && FEATURE_VIDEO_NOTES in remoteFeatures) return true
        return remoteVersionCode == -1 || remoteVersionCode >= 64
    }

    @JvmStatic
    fun supportsAttachmentReply(
        remoteVersionCode: Int,
        isDesktop: Boolean,
        remoteFeatures: Set<String>?
    ): Boolean {
        if (isDesktop) return true
        if (remoteFeatures != null && FEATURE_ATTACHMENT_REPLY in remoteFeatures) return true
        return remoteVersionCode == -1 || remoteVersionCode >= 65
    }

    @JvmStatic
    fun supportsAdaptiveGridLayout(
        remoteVersionCode: Int,
        isDesktop: Boolean,
        remoteFeatures: Set<String>?
    ): Boolean {
        if (isDesktop) return true
        if (remoteFeatures != null && FEATURE_ADAPTIVE_GRID in remoteFeatures) return true
        return remoteVersionCode == -1 || remoteVersionCode >= 65
    }

    @JvmStatic
    fun supportsEditAttachments(
        remoteVersionCode: Int,
        isDesktop: Boolean,
        remoteFeatures: Set<String>?
    ): Boolean {
        if (remoteFeatures != null && FEATURE_EDIT_ATTACHMENTS in remoteFeatures) return true
        return false
    }

    @JvmStatic
    fun sanitizeReplyAttachmentIndex(index: Int, supportsAttachmentReply: Boolean): Int {
        return if (supportsAttachmentReply && index >= 0) index else -1
    }
}
