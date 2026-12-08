package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ProgramRepository
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun SaveProgramDialog(
  initialTitle: String,
  isUpdatingExisting: Boolean,
  onSave: (title: String, saveAsNew: Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  var title by remember(initialTitle) {
    mutableStateOf(
      if (initialTitle == "Untitled.asm") "" else initialTitle.take(ProgramRepository.MAX_TITLE_LENGTH),
    )
  }
  val trimmed = title.trim()
  val isValid = trimmed.isNotEmpty() && trimmed.length <= ProgramRepository.MAX_TITLE_LENGTH

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (isUpdatingExisting) "Save / Rename Program" else "Save 8051 Program",
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Enter a name for your assembly program (max ${ProgramRepository.MAX_TITLE_LENGTH} chars).",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = title,
          onValueChange = { if (it.length <= ProgramRepository.MAX_TITLE_LENGTH) title = it },
          label = { Text("Program Name") },
          placeholder = { Text("e.g. Lab01_16BitAdd.asm") },
          singleLine = true,
          supportingText = {
            Text(
              text = "${trimmed.length}/${ProgramRepository.MAX_TITLE_LENGTH}",
              fontFamily = JetBrainsMonoFontFamily,
            )
          },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("save_program_title_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(trimmed, false) },
        enabled = isValid,
        modifier = Modifier.testTag("confirm_save_program_button"),
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("cancel_save_program_button"),
      ) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
fun DeleteProgramDialog(
  programTitle: String,
  onConfirmDelete: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = "Delete Program?",
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Text(
        text = "Permanently delete \"$programTitle\" from your saved cloud programs? This cannot be undone.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    },
    confirmButton = {
      Button(
        onClick = onConfirmDelete,
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.error,
          contentColor = MaterialTheme.colorScheme.onError,
        ),
        modifier = Modifier.testTag("confirm_delete_program_button"),
      ) {
        Text(stringResource(R.string.action_delete))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("cancel_delete_program_button"),
      ) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
fun UnsavedChangesDialog(
  onDiscardAndCreateNew: () -> Unit,
  onSaveFirst: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = "Create New Program?",
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Text(
        text = "You have unsaved changes in the editor. Save your current program before starting a new blank file, or discard changes.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    },
    confirmButton = {
      Button(
        onClick = onSaveFirst,
        modifier = Modifier.testTag("unsaved_save_first_button"),
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDiscardAndCreateNew,
        colors = ButtonDefaults.textButtonColors(
          contentColor = MaterialTheme.colorScheme.error,
        ),
        modifier = Modifier.testTag("confirm_discard_new_button"),
      ) {
        Text(stringResource(R.string.action_discard))
      }
    },
  )
}
