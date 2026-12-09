package com.sunff.nosemorehealth.domain

import com.sunff.nosemorehealth.data.Outcome
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalRuleTest {

    @Test
    fun `不到目标天数不提示`() {
        assertFalse(GoalRule.reached(Outcome.ACTIVE, currentDays = 89, goalDays = 90))
    }

    @Test
    fun `刚好到目标天数就提示`() {
        assertTrue(GoalRule.reached(Outcome.ACTIVE, currentDays = 90, goalDays = 90))
    }

    @Test
    fun `超过目标天数仍然提示 直到用户作出选择`() {
        assertTrue(GoalRule.reached(Outcome.ACTIVE, currentDays = 137, goalDays = 90))
    }

    @Test
    fun `已经达成过就不再提示 破戒回落也不重来`() {
        assertFalse(GoalRule.reached(Outcome.ACHIEVED, currentDays = 200, goalDays = 90))
        assertFalse(GoalRule.reached(Outcome.ACHIEVED, currentDays = 3, goalDays = 90))
    }

    @Test
    fun `已结束的档案不提示`() {
        assertFalse(GoalRule.reached(Outcome.ENDED, currentDays = 120, goalDays = 90))
    }

    @Test
    fun `目标天数为零或负数视为没设目标`() {
        assertFalse(GoalRule.reached(Outcome.ACTIVE, currentDays = 999, goalDays = 0))
        assertFalse(GoalRule.reached(Outcome.ACTIVE, currentDays = 999, goalDays = -30))
    }

    @Test
    fun `开档当天不算超标`() {
        assertFalse(GoalRule.reached(Outcome.ACTIVE, currentDays = 0, goalDays = 30))
        assertFalse(GoalRule.reached(Outcome.ACTIVE, currentDays = 29, goalDays = 30))
    }
}
