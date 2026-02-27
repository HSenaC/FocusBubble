package com.example.focusbubble

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase

/**
 * UI state representing the currently authenticated user's data.
 *
 * This state object is observed by UI components and updates reactively
 * when user data changes. All fields are initialized with safe default
 * values to prevent null pointer exceptions.
 *
 * @property username The user's display name, empty string if not set
 * @property coins Total coins earned from completed study sessions
 * @property todaySessions Number of study sessions completed today
 * @property todayFish List of fish resource IDs earned today, resets daily
 */
data class UserState(
    val username: String = "",
    val coins: Int = 0,
    val todaySessions: Int = 0,
    val todayFish: List<Int> = emptyList(),
    val unlockedFish: List<Int> = listOf(1)
)

/**
 * Summary of a recently completed or stopped study session.
 *
 * This summary is displayed to the user immediately after a session ends,
 * providing feedback on their performance and coin changes.
 *
 * @property completed True if session finished normally, false if stopped early
 * @property durationMinutes Intended session duration (may differ from actual if stopped early)
 * @property coinsDelta Change in coins: positive for rewards, negative for penalties
 */
data class SessionSummary(
    val completed: Boolean,
    val durationMinutes: Int,
    val coinsDelta: Int
)

/**
 * ViewModel managing user state and session-related operations.
 *
 * This ViewModel follows the MVVM architecture pattern and serves as the
 * single source of truth for user data in the application. It handles:
 * - User authentication state
 * - Session completion and early stopping
 * - Coin rewards and penalties
 * - Daily fish tracking
 * - Firebase Firestore persistence
 *
 * State is exposed through mutableState properties that automatically
 * trigger UI recomposition when changed.
 */
class UserViewModel : ViewModel() {

    /**
     * Main user state observed by UI screens.
     *
     * This state contains coins, sessions, and daily fish list.
     * Use the copy() method to update state immutably.
     */
    var state by mutableStateOf(UserState())
        private set

    /**
     * Summary of the most recent session, displayed on the Home screen.
     *
     * This is used to show a one-time "session complete" or "stopped early"
     * card after finishing a study session. Set to null after user dismisses.
     */
    var lastSessionSummary by mutableStateOf<SessionSummary?>(null)
        private set

    private val auth = FirebaseAuth.getInstance()
    private val db = Firebase.firestore

    /**
     * Loads the authenticated user's data from Firestore and updates local state.
     *
     * This method retrieves username, coins, session counts, and daily fish
     * from the Firestore "users" collection. If no user is authenticated,
     * the method returns early without making database calls.
     *
     * Firestore operations are asynchronous. The local state is updated
     * immediately upon successful data retrieval.
     *
     * Note: Firestore stores numbers as Long, so type conversion to Int
     * is performed for UI state compatibility.
     *
     * @see UserState for the data structure being populated
     */
    fun loadCurrentUserFromFirestore() {
        val uid = auth.currentUser?.uid ?: return

        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                if (doc != null && doc.exists()) {
                    val username = doc.getString("username") ?: ""
                    val coins = (doc.getLong("coins") ?: 0L).toInt()
                    val todaySessions = (doc.getLong("todaySessions") ?: 0L).toInt()

                    // Firestore stores numbers as Long, convert to Int for UI
                    val fishRaw = doc.get("todayFish") as? List<*> ?: emptyList<Any>()
                    val todayFish = fishRaw.mapNotNull {
                        when (it) {
                            is Long -> it.toInt()
                            is Int -> it
                            else -> null
                        }
                    }

                    state = UserState(
                        username = username,
                        coins = coins,
                        todaySessions = todaySessions,
                        todayFish = todayFish
                    )
                }
            }
    }

    /**
     * Sets the username locally after registration.
     *
     * This method is called immediately after successful user registration
     * to update the UI with the chosen username before Firestore data
     * has been fully synchronized.
     *
     * @param username The username chosen during registration
     */
    fun setInitialUsername(username: String) {
        state = state.copy(username = username)
    }

    /**
     * Signs out the current user and resets all local state.
     *
     * This method performs cleanup to prevent the next user on a shared
     * device from seeing the previous user's data. It:
     * - Signs out from Firebase Authentication
     * - Resets user state to default values
     * - Clears any pending session summaries
     *
     * After logout, the app should navigate back to the login screen.
     */
    fun logout() {
        auth.signOut()
        state = UserState()
        lastSessionSummary = null
    }

    /**
     * Clears the last session summary, removing it from the UI.
     *
     * This method is called when the user dismisses the session summary
     * card on the Home screen. It simply sets the summary to null,
     * triggering a UI update that hides the card.
     */
    fun clearLastSessionSummary() {
        lastSessionSummary = null
    }

    /**
     * Calculates the coin reward for a given session duration and focus score.
     *
     * This is a preview method that shows users how many coins they would
     * earn for a session of a given length before starting. It uses the
     * same calculation logic as actual session completion.
     *
     * @param durationMinutes Intended session duration in minutes
     * @param focusScore Expected focus score from 0.0 (poor) to 1.0 (excellent)
     * @return Number of coins that would be earned
     *
     * @see calculateCoinsReward for the actual reward calculation logic
     */
    fun previewReward(durationMinutes: Int, focusScore: Float = 1f): Int {
        return calculateCoinsReward(durationMinutes, focusScore)
    }

    /**
     * Processes a successfully completed study session.
     *
     * This method is called when a session timer reaches zero naturally
     * (not stopped early). It:
     * 1. Calculates coin reward based on duration and focus score
     * 2. Updates local state (coins, sessions, fish)
     * 3. Creates a session summary for UI feedback
     * 4. Persists changes to Firestore asynchronously
     *
     * The local state is updated immediately for responsive UI, while
     * Firestore updates happen in the background. If Firestore update
     * fails, the local state remains changed (optimistic update).
     *
     * @param durationMinutes Session duration in minutes
     * @param focusScore Focus score from 0.0 to 1.0 calculated from sensors
     * @param fishResId Drawable resource ID of the fish earned this session
     *
     * @see applySessionCompleted for the pure state transformation logic
     */
    fun onSessionCompleted(durationMinutes: Int, focusScore: Float = 1f, fishResId: Int) {
        val uid = auth.currentUser?.uid ?: return

        val (newState, summary) = applySessionCompleted(
            current = state,
            durationMinutes = durationMinutes,
            focusScore = focusScore,
            fishResId = fishResId
        )

        state = newState
        lastSessionSummary = summary

        val update = mapOf(
            "coins" to newState.coins,
            "todaySessions" to newState.todaySessions,
            "todayFish" to newState.todayFish
        )

        db.collection("users").document(uid)
            .update(update)
            .addOnFailureListener {
                // In a future improvement, this could show a message or retry the update.
            }
    }

    /**
     * Processes a session that was stopped early by the user.
     *
     * This method is called when the user taps the "Stop Session" button
     * before the timer reaches zero. It applies a penalty by:
     * 1. Deducting a fixed number of coins (clamped at 0)
     * 2. Creating a session summary showing the penalty
     * 3. Persisting the new coin balance to Firestore
     *
     * Unlike completed sessions, no fish is added and the session count
     * is not incremented, as the session was not fully completed.
     *
     * @param durationMinutes The intended session duration (for summary display)
     * @param focusScore Focus score up to the point of stopping (currently unused)
     *
     * @see applySessionStoppedEarly for the pure state transformation logic
     */
    fun onSessionStoppedEarly(durationMinutes: Int, focusScore: Float = 1f) {
        val uid = auth.currentUser?.uid ?: return

        val (newState, summary) = applySessionStoppedEarly(state)

        state = newState
        // Override duration in summary to show user's intended duration
        lastSessionSummary = summary.copy(durationMinutes = durationMinutes)

        db.collection("users").document(uid)
            .update(mapOf("coins" to newState.coins))
            .addOnFailureListener {
                // In a future improvement, this could show a message or retry the update.
            }
    }
}