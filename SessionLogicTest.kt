package com.example.focusbubble

import org.junit.Assert.*
import org.junit.Test

class SessionLogicTest {

    // Reward calculation tests
    @Test fun reward_minimumOneBlock_evenIfLessThan5Minutes() {
        assertEquals(2, calculateCoinsReward(4, 1f))
    }

    @Test fun reward_exactly5Minutes_isOneBlock() {
        assertEquals(2, calculateCoinsReward(5, 1f))
    }

    @Test fun reward_25Minutes_isFiveBlocks() {
        assertEquals(10, calculateCoinsReward(25, 1f))
    }

    @Test fun reward_focusScoreScalesDown_andRoundsDown() {
        assertEquals(5, calculateCoinsReward(25, 0.5f))
    }

    @Test fun reward_focusScoreZero_givesZero() {
        assertEquals(0, calculateCoinsReward(25, 0f))
    }

    @Test fun reward_negativeFocusScore_isClampedToZero() {
        assertEquals(0, calculateCoinsReward(25, -1f))
    }

    // Session completion tests
    @Test fun completedSession_incrementsSessions_addsCoins_addsFish() {
        val start = UserState(username = "Sena", coins = 10, todaySessions = 2, todayFish = emptyList())
        val fishResId = 123

        val (newState, summary) = applySessionCompleted(start, 25, 1f, fishResId)

        assertEquals(20, newState.coins)
        assertEquals(3, newState.todaySessions)
        assertEquals(listOf(fishResId), newState.todayFish)

        assertTrue(summary.completed)
        assertEquals(25, summary.durationMinutes)
        assertEquals(10, summary.coinsDelta)
    }

    @Test fun completedSession_appendsFish_doesNotReplaceList() {
        val start = UserState(coins = 0, todaySessions = 0, todayFish = listOf(1, 2))
        val (newState, _) = applySessionCompleted(start, 5, 1f, fishResId = 3)
        assertEquals(listOf(1, 2, 3), newState.todayFish)
    }

    // Early stop tests
    @Test fun earlyStop_deductsTwoCoins() {
        val start = UserState(coins = 10)
        val (newState, summary) = applySessionStoppedEarly(start)

        assertEquals(8, newState.coins)
        assertFalse(summary.completed)
        assertEquals(-EARLY_STOP_PENALTY, summary.coinsDelta)
    }

    @Test fun earlyStop_neverMakesCoinsNegative() {
        val start = UserState(coins = 1)
        val (newState, _) = applySessionStoppedEarly(start)
        assertEquals(0, newState.coins)
    }
}
