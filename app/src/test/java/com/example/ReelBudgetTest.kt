package com.example

import com.example.data.*
import org.junit.Assert.*
import org.junit.Test

class ReelBudgetTest {
    @Test fun thresholdBoundaries() {
        assertEquals(VesperMood.CALM, ReelBudget(47,60).mood(true))
        assertEquals(VesperMood.NEAR, ReelBudget(48,60).mood(true))
        assertEquals(VesperMood.LAST, ReelBudget(55,60).mood(true))
        assertEquals(VesperMood.LIMIT, ReelBudget(60,60).mood(true))
        assertEquals(VesperMood.LIMIT, ReelBudget(70,60).mood(true))
        assertEquals(VesperMood.PAUSED, ReelBudget(60,60).mood(false))
        assertEquals(VesperMood.PAUSED, ReelBudget(60,60,false).mood(true))
    }
    @Test fun remainingAndFractionClamped() {
        assertEquals(0,ReelBudget(61,60).remaining)
        assertEquals(1f,ReelBudget(61,60).fraction,0.00001f)
        assertEquals(0f,ReelBudget(0,0).fraction,0.00001f)
        assertEquals(.5f,ReelBudget(30,60).fraction,0.00001f)
        assertEquals(30,ReelBudget(30,60).remaining)
    }
}
