package de.yukigasai.obsidiantodowidget.ui

import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import de.yukigasai.obsidiantodowidget.R
import kotlinx.coroutines.flow.drop
import java.time.LocalTime

// Time picker dialog used across the app: a clock with a keyboard toggle for typing the time, and a
// haptic tick as the hour or minute changes, like Android's own clock pickers
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(title: String, initial: LocalTime, onPicked: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    )
    var typing by remember { mutableStateOf(false) }
    val view = LocalView.current
    LaunchedEffect(state) {
        snapshotFlow { state.hour to state.minute }
            .drop(1) // not for the initial value
            .collect { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
    }

    TimePickerDialog(
        onDismissRequest = onDismiss,
        // Material's small label style for the dialog title, with room above the time
        title = { Text(title, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 16.dp)) },
        confirmButton = { TextButton(onClick = { onPicked(LocalTime.of(state.hour, state.minute)) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        modeToggleButton = {
            IconButton(onClick = { typing = !typing }) {
                Icon(
                    painterResource(if (typing) R.drawable.schedule else R.drawable.keyboard),
                    contentDescription = if (typing) "Pick on a clock" else "Type the time"
                )
            }
        }
    ) {
        if (typing) TimeInput(state = state) else TimePicker(state = state)
    }
}
