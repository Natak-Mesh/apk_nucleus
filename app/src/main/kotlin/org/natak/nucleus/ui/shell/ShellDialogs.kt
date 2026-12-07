package org.natak.nucleus.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** web: confirm() / prompt(). */
@Composable
internal fun ShellDialog(d: Dialog) {
  when (d) {
    is Dialog.Confirm ->
      AlertDialog(
        onDismissRequest = { d.result.complete(false) },
        text = { Text(d.text, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = { Button(onClick = { d.result.complete(true) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = { d.result.complete(false) }) { Text("Cancel") } },
      )
    is Dialog.Prompt -> {
      var text by rememberSaveable(d) { mutableStateOf(d.initial) }
      AlertDialog(
        onDismissRequest = { d.result.complete(null) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(d.text, style = MaterialTheme.typography.bodyLarge)
            OutlinedTextField(
              value = text,
              onValueChange = { text = it },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        },
        confirmButton = { Button(onClick = { d.result.complete(text) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = { d.result.complete(null) }) { Text("Cancel") } },
      )
    }
  }
}