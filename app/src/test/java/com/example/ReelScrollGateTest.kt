package com.example

import com.example.service.ReelScrollGate
import org.junit.Assert.*
import org.junit.Test

class ReelScrollGateTest {
    private fun sample(t: Long, index: Int = -1, dy: Int = -1, dx: Int = -1,
        id: String = "clips_viewer_view_pager", cls: String = "androidx.recyclerview.widget.RecyclerView",
        full: Boolean = true, key: String = "instagram:1:pager") =
        ReelScrollGate.Sample(t, key, id, cls, full, 1000, index, dx, dy)

    @Test fun commentsAndReturnDoNotCount() {
        val gate = ReelScrollGate()
        assertTrue(gate.accept(sample(1000, 3, 900)))
        gate.navigation(2100)
        assertFalse(gate.accept(sample(2300, 4, 900, id = "comment_list")))
        assertFalse(gate.accept(sample(4000, 8, 900, id = "comment_list")))
        gate.navigation(5000)
        assertFalse(gate.accept(sample(5100, 3, 900)))
        assertFalse(gate.accept(sample(6000, 3, 0)))
        assertFalse(gate.accept(sample(7100, 2, -900)))
        assertTrue(gate.accept(sample(8500, 3, 900)))
    }

    @Test fun forwardAndDuplicates() {
        val gate = ReelScrollGate()
        assertFalse(gate.accept(sample(1000, 0)))
        assertTrue(gate.accept(sample(2000, 1)))
        assertFalse(gate.accept(sample(2200, 1, 900)))
        assertFalse(gate.accept(sample(3200, 1, 900))) // restoration of the same visible index
        assertTrue(gate.accept(sample(4400, 2)))
    }

    @Test fun unknownAndWrongDirectionIgnored() {
        val gate = ReelScrollGate()
        assertFalse(gate.accept(sample(1000, dy=900, id="home_feed")))
        assertFalse(gate.accept(sample(2000, dy=900, full=false)))
        assertFalse(gate.accept(sample(3000, dy=-500)))
        assertFalse(gate.accept(sample(4000, dy=80, dx=900)))
        assertFalse(gate.accept(sample(5000, dy=0)))
        assertTrue(gate.accept(sample(6000, dy=900)))
    }

    @Test fun resetAndSourceChange() {
        val gate = ReelScrollGate()
        assertTrue(gate.accept(sample(1000, 3, 900)))
        assertFalse(gate.accept(sample(3000, 0, key="other-pager")))
        gate.reset()
        assertFalse(gate.accept(sample(4000, 0)))
        assertTrue(gate.accept(sample(5000, 1)))
    }
}
