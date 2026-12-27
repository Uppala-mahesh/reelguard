package com.example.service

/**
 * Conservative filter for accessibility scroll estimates. Only a large vertical
 * video pager can count; comment lists, horizontal moves, backwards moves and
 * layout restoration events cannot. Identifiers are hints, not stable app APIs.
 */
internal class ReelScrollGate {
    private var blockedUntil = 0L
    private var lastCount: Long? = null
    private var lastIndex: Int? = null
    private var sourceKey: String? = null

    fun navigation(now: Long) {
        blockedUntil = maxOf(blockedUntil, now + 600)
    }

    fun reset() {
        blockedUntil = 0L
        lastCount = null
        lastIndex = null
        sourceKey = null
    }

    fun accept(sample: Sample): Boolean {
        if (!isPager(sample.id, sample.className, sample.fullSize)) return false
        if (sourceKey != sample.key) {
            sourceKey = sample.key
            lastIndex = null
        }
        val previous = lastIndex
        val index = sample.index.takeIf { it >= 0 }
        if (index != null) lastIndex = index
        if (sample.time < blockedUntil) return false
        // -1 is the Android undefined delta sentinel, not a reverse swipe.
        if (sample.deltaY < -1 || (previous != null && index != null && index < previous)) return false
        if (sample.deltaX != -1 && kotlin.math.abs(sample.deltaX.toLong()) >
            kotlin.math.abs(sample.deltaY.toLong())) return false
        val advanced = index != null && previous != null && index > previous
        val substantialMove = sample.deltaY >= maxOf(24, sample.height / 5)
        if (!advanced && !substantialMove) return false
        if (previous != null && index == previous && !substantialMove) return false
        if (lastCount?.let { sample.time - it < 800 } == true) return false
        lastCount = sample.time
        return true
    }

    data class Sample(val time: Long, val key: String, val id: String, val className: String,
        val fullSize: Boolean, val height: Int, val index: Int, val deltaX: Int, val deltaY: Int)

    companion object {
        fun isCommentOrPanel(id: String, className: String): Boolean {
            val name = (id + " " + className).lowercase(java.util.Locale.ROOT)
            return listOf("comment", "reply", "replies", "bottom_sheet", "bottomsheet", "dialog",
                "share_sheet", "search", "keyboard", "caption", "description", "chat", "message").any { it in name }
        }
        fun isPager(id: String, className: String, fullSize: Boolean): Boolean {
            if (!fullSize || isCommentOrPanel(id, className)) return false
            val name = id.lowercase(java.util.Locale.ROOT)
            val cls = className.lowercase(java.util.Locale.ROOT)
            return "viewpager" in cls || "view_pager" in name ||
                ((listOf("clips_viewer", "reel", "shorts", "spotlight").any { it in name }) &&
                    listOf("pager", "recycler", "feed", "container", "list", "viewer").any { it in name })
        }
    }
}
