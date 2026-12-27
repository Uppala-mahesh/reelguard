package com.example.data

enum class GuardAppearance { TRACERY, NOCTURNE }
enum class VesperMood { CALM, NEAR, LAST, LIMIT, PAUSED }

data class ReelBudget(val used: Int, val limit: Int, val enabled: Boolean = true) {
    val remaining: Int get() = (limit - used).coerceAtLeast(0)
    val fraction: Float get() = if (limit <= 0) 0f else (used.toFloat() / limit).coerceIn(0f, 1f)
    fun mood(tracking: Boolean): VesperMood = when {
        !tracking || !enabled -> VesperMood.PAUSED
        remaining == 0 -> VesperMood.LIMIT
        remaining <= 5 -> VesperMood.LAST
        remaining * 5L <= limit -> VesperMood.NEAR
        else -> VesperMood.CALM
    }
}
