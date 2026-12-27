import com.example.data.*
fun main() {
    var n=0
    for(limit in 1..150) for(used in 0..limit+10) {
        val b=ReelBudget(used,limit)
        check(b.remaining==maxOf(0,limit-used))
        check(b.fraction in 0f..1f)
        val expected = when {
            used>=limit -> VesperMood.LIMIT
            limit-used<=5 -> VesperMood.LAST
            (limit-used)*5<=limit -> VesperMood.NEAR
            else -> VesperMood.CALM
        }
        check(b.mood(true)==expected)
        check(b.mood(false)==VesperMood.PAUSED)
        check(b.copy(enabled=false).mood(true)==VesperMood.PAUSED)
        n++
    }
    println("PASS: $n actual Kotlin Vesper budget/mood cases")
}
