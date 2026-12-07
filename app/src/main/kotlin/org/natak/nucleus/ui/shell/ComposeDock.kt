package org.natak.nucleus.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import org.natak.nucleus.ui.theme.NucleusColors

/**
 * web: #compose-dock — the message box + Send pinned under the page. The typed
 * text lives here (keyed by page), so a dynamic refresh or a pushed message
 * never interrupts typing; the page's draft is kept in sync via onChange.
 */
@Composable
internal fun ComposeDock(pageKey: String, it: Item.Compose, vm: ShellViewModel) {
  var text by rememberSaveable(pageKey) { mutableStateOf(it.value) }
  fun send() {
    val t = text
    text = ""
    vm.submitCompose(it, t)
  }
  Surface(color = NucleusColors.card) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = text,
        onValueChange = { v ->
          text = it.max?.let { m -> v.take(m) } ?: v
          it.onChange(text)
        },
        placeholder = { Text(it.placeholder) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = { send() }),
        modifier = Modifier.weight(1f),
      )
      Button(onClick = { send() }) { Text(it.sendLabel) }
    }
  }
}