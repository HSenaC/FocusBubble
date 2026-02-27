package com.example.focusbubble

import kotlin.math.max

// Reward rules used across the app.
// Kept as constants so the numbers are easy to change in one place.
const val COINS_PER_5_MIN = 2
const val EARLY_STOP_PENALTY = 2

/**
 * Calculates the number of coins earned from a focus session.
 *
 * The reward is based on 5-minute blocks. A minimum of 1 block is used so that
 * short sessions still give some feedback/reward (this supports the gamification idea).
 *
 * The result is scaled by focusScore (e.g. 0.5 gives roughly half reward) and then
 * clamped so it never returns a negative number.
 */
fun calculateCoinsReward(durationMinutes: Int, focusScore: Float = 1f): Int {
    val blocksOf5 = max(1, durationMinutes / 5)
    val base = blocksOf5 * COINS_PER_5_MIN
    val scaled = (base * focusScore).toInt()
    return max(0, scaled)
}

/**
 * Applies the effects of a completed session to the user's state.
 *
 * This is a pure function (no Firebase / no Android). It makes unit testing easier
 * because it always produces the same output for the same input.
 *
 * Returns:
 * - Updated UserState
 * - A SessionSummary used by the UI to show quick feedback after the session ends
 */
fun applySessionCompleted(
    current: UserState,
    durationMinutes: Int,
    focusScore: Float,
    fishResId: Int
): Pair<UserState, SessionSummary> {
    val reward = calculateCoinsReward(durationMinutes, focusScore)

    val newState = current.copy(
        coins = current.coins + reward,
        todaySessions = current.todaySessions + 1,
        // Add the fish used in this session to the "todayFish" list for daily stats.
        todayFish = current.todayFish + fishResId
    )

    val summary = SessionSummary(
        completed = true,
        durationMinutes = durationMinutes,
        coinsDelta = reward
    )

    return newState to summary
}

/**
 * Applies the effects of stopping a session early.
 *
 * Coins are reduced by a fixed penalty, but the balance is clamped at 0 so it
 * cannot go negative.
 *
 * Returns updated UserState + a SessionSummary for UI feedback.
 */
fun applySessionStoppedEarly(
    current: UserState
): Pair<UserState, SessionSummary> {
    val newCoins = max(0, current.coins - EARLY_STOP_PENALTY)

    val newState = current.copy(coins = newCoins)

    val summary = SessionSummary(
        completed = false,
        // Duration is set by the caller if needed (e.g., ViewModel can override it).
        durationMinutes = 0,
        coinsDelta = -EARLY_STOP_PENALTY
    )

    return newState to summary
}
