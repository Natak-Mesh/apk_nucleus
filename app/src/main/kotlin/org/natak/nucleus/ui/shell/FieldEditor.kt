package org.natak.nucleus.ui.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.natak.nucleus.ui.theme.NucleusColors

/**
 * Field editors (web: edit mode on fselect/fnum/ftext). Touch-only: a dialog
 * per field; OK commits (web: commitEdit), Cancel/Back leaves the value.
 */
@Composable
internal fun FieldEditor(it: Item, vm: ShellViewModel) {
  when (it) {
    is Item.Select -> SelectEditor(it, vm)
    is Item.Num -> NumEditor(it, vm)
    is Item.Text -> TextEditor(it, vm)
    else -> vm.cancelEdit()
  }
}

@Composable
private fun SelectEditor(it: Item.Select, vm: ShellViewModel) {
  AlertDialog(
    onDismissRequest = vm::cancelEdit,
    title = { Text(it.label) },
    text = {
      LazyColumn(Modifier.heightIn(max = 420.dp)) {
        items(it.options) { o ->
          Row(
            Modifier.fillMaxWidth().clickable { vm.commitSelect(it, o) }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(selected = o == it.value, onClick = { vm.commitSelect(it, o) })
            Text(o, style = MaterialTheme.typography.bodyLarge)
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = { TextButton(onClick = vm::cancelEdit) { Text("Cancel") } },
  )
}

@Composable
private fun NumEditor(it: Item.Num, vm: ShellViewModel) {
  var text by remember(it) { mutableStateOf(it.value?.toString() ?: "") }
  val range = listOfNotNull(it.min?.let { m -> "min $m" }, it.max?.let { m -> "max $m" }).joinToString(" · ")
  fun step(d: Int) {
    var v = text.toIntOrNull() ?: it.min ?: 0
    v += d
    it.min?.let { m -> v = maxOf(m, v) }
    it.max?.let { m -> v = minOf(m, v) }
    text = v.toString()
  }
  fun commit() {
    val v = text.trim().toIntOrNull()
    if (v == null) vm.cancelEdit() else vm.commitNum(it, v)
  }
  AlertDialog(
    onDismissRequest = vm::cancelEdit,
    title = { Text(it.label) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = { step(-1) }) { Text("−") }
          OutlinedTextField(
            value = text,
            onValueChange = { v -> text = v.filter { c -> c.isDigit() || c == '-' } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { commit() }),
            modifier = Modifier.weight(1f),
          )
          OutlinedButton(onClick = { step(1) }) { Text("+") }
        }
        if (range.isNotEmpty()) Text(range, color = NucleusColors.textDim, style = MaterialTheme.typography.bodySmall)
      }
    },
    confirmButton = { Button(onClick = { commit() }) { Text("OK") } },
    dismissButton = { TextButton(onClick = vm::cancelEdit) { Text("Cancel") } },
  )
}

@Composable
private fun TextEditor(it: Item.Text, vm: ShellViewModel) {
  var text by remember(it) { mutableStateOf(it.value) }
  val ph = it.placeholder
  val max = it.max
  AlertDialog(
    onDismissRequest = vm::cancelEdit,
    title = { Text(it.label) },
    text = {
      OutlinedTextField(
        value = text,
        onValueChange = { v -> text = if (max != null) v.take(max) else v },
        placeholder = if (ph != null) { { Text(ph) } } else null,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { vm.commitText(it, text) }),
        supportingText = if (max != null) { { Text("${text.length}/$max") } } else null,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = { Button(onClick = { vm.commitText(it, text) }) { Text("OK") } },
    dismissButton = { TextButton(onClick = vm::cancelEdit) { Text("Cancel") } },
  )
}