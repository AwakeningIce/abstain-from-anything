package com.sunff.nosemorehealth.domain

import com.sunff.nosemorehealth.data.Outcome

/**
 * 「到没到目标」只该有一处实现。
 *
 * 语义刻意定得很窄：
 * - 只比较**当前周期**天数和开档时设定的目标 —— 破戒本来就把周期归零，
 *   所以它天然等于「连续 N 天没破」，不需要另造一套算法。
 * - 达成过（`outcome = achieved`）就不再提示。之后再破戒、天数回落，也不会重来一次，
 *   否则「达标」会变成可以反复刷的仪式。
 * - 目标天数为 0 或负数视为未设目标，永不触发。
 */
object GoalRule {

    fun reached(outcome: String, currentDays: Int, goalDays: Int): Boolean =
        outcome == Outcome.ACTIVE && goalDays > 0 && currentDays >= goalDays
}
