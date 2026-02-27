package com.example.focusbubble

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun SessionRunningScreen(
    fishStyle: FishStyle,
    durationMinutes: Int,
    onSessionFinished: (completed: Boolean) -> Unit
) {
    var remainingSeconds by remember { mutableStateOf(durationMinutes * 60) }
    var isRunning by remember { mutableStateOf(true) }

    // Prevents calling onSessionFinished twice (e.g., timer reaches 0 while user taps stop).
    var hasReportedResult by remember { mutableStateOf(false) }

    /**
     * Countdown timer runs while the session is active.
     * LaunchedEffect is used so the coroutine is tied to the composable lifecycle.
     */
    LaunchedEffect(isRunning) {
        while (isRunning && remainingSeconds > 0) {
            delay(1000)
            remainingSeconds--
        }

        // If the timer reaches 0 naturally, report a successful completion once.
        if (isRunning && remainingSeconds <= 0 && !hasReportedResult) {
            hasReportedResult = true
            onSessionFinished(true)
        }
    }

    val minutes = remainingSeconds / 60
    val seconds = remainingSeconds % 60

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        FishInBag(
            fishStyle = fishStyle,
            modifier = Modifier.size(360.dp)
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 60.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "%02d:%02d".format(minutes, seconds),
                style = MaterialTheme.typography.displayLarge.copy(
                    color = MaterialTheme.colorScheme.onPrimary
                )
            )

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = {
                    // Stop early: pause the timer and report the session as incomplete.
                    if (!hasReportedResult) {
                        isRunning = false
                        hasReportedResult = true
                        onSessionFinished(false)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 40.dp)
                    .height(60.dp),
                shape = RoundedCornerShape(30.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            ) {
                Text(
                    text = "STOP SESSION",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Stopping early will lose 2 coins.",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
    }
}
