package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.SimulatorUiState

private val quickTokens = listOf(
  "MOV ",
  "ADD ",
  "SUBB ",
  "INC ",
  "DJNZ ",
  "CJNE ",
  "SJMP ",
  "SETB ",
  "CLR ",
  "CPL ",
  "P1",
  "P2",
  "DPTR",
  "#0",
  "H",
  ", ",
  "ORG 0000H",
  "END",
)

@Composable
fun CodeEditorPane(
  uiState: SimulatorUiState,
  onCodeChange: (TextFieldValue) -> Unit,
  onInsertSnippet: (String) -> Unit,
  onToggleHexListing: () -> Unit,
  onRequestNewProgram: () -> Unit,
  onRequestSaveProgram: () -> Unit,
  onRequestDeleteProgram: () -> Unit,
  onDismissProgramError: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val lines = remember(uiState.codeValue.text) {
    uiState.codeValue.text.split("\n")
  }
  val errorLines = remember(uiState.assemblyResult.errors) {
    uiState.assemblyResult.errors.associateBy { it.lineNumber }
  }
  val activeLine = uiState.activeLineNumber
  val isSavedInCloud = uiState.activeSavedProgramId != null

  Column(
    modifier = modifier.fillMaxSize(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Program File Bar: Active Program + New / Save / Delete actions
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      shape = RoundedCornerShape(10.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = if (isSavedInCloud) Icons.Filled.CloudDone else Icons.Filled.Description,
              contentDescription = null,
              tint = if (isSavedInCloud) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = buildString {
                append(uiState.activeProgramTitle)
                if (uiState.hasUnsavedChanges) append(" *")
              },
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            Surface(
              color = if (isSavedInCloud) {
                MaterialTheme.colorScheme.primaryContainer
              } else {
                MaterialTheme.colorScheme.secondaryContainer
              },
              shape = RoundedCornerShape(6.dp),
            ) {
              Text(
                text = when {
                  isSavedInCloud && uiState.hasUnsavedChanges -> "Modified"
                  isSavedInCloud -> "Saved"
                  uiState.selectedSampleId != "custom" -> "Sample"
                  else -> "Draft"
                },
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = if (isSavedInCloud) {
                  MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                  MaterialTheme.colorScheme.onSecondaryContainer
                },
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }

          if (uiState.programActionBusy) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
            )
          }
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedButton(
            onClick = onRequestNewProgram,
            enabled = !uiState.programActionBusy,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.testTag("program_new_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.NoteAdd,
              contentDescription = stringResource(R.string.cd_new_program),
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
              text = stringResource(R.string.action_new),
              style = MaterialTheme.typography.labelLarge,
            )
          }

          androidx.compose.material3.FilledTonalButton(
            onClick = onRequestSaveProgram,
            enabled = !uiState.programActionBusy,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.testTag("program_save_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Save,
              contentDescription = stringResource(R.string.cd_save_program),
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
              text = stringResource(R.string.action_save),
              style = MaterialTheme.typography.labelLarge,
            )
          }

          OutlinedButton(
            onClick = onRequestDeleteProgram,
            enabled = isSavedInCloud && !uiState.programActionBusy,
            colors = ButtonDefaults.outlinedButtonColors(
              contentColor = MaterialTheme.colorScheme.error,
            ),
            border = BorderStroke(
              1.dp,
              if (isSavedInCloud) MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
              else MaterialTheme.colorScheme.outlineVariant,
            ),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.testTag("program_delete_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = stringResource(R.string.cd_delete_program),
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
              text = stringResource(R.string.action_delete),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
    }

    if (uiState.programErrorMessage != null) {
      Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = uiState.programErrorMessage,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.weight(1f),
          )
          TextButton(onClick = onDismissProgramError) {
            Text("Dismiss")
          }
        }
      }
    }

    // Editor toolbar: ASM / ROM Hex toggle + program stats
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ModePillButton(
          label = stringResource(R.string.editor_mode_asm),
          icon = Icons.Filled.Code,
          selected = !uiState.showHexListing,
          onClick = { if (uiState.showHexListing) onToggleHexListing() },
          tag = "mode_asm_button",
        )
        ModePillButton(
          label = stringResource(R.string.editor_mode_hex),
          icon = Icons.Filled.Hexagon,
          selected = uiState.showHexListing,
          onClick = { if (!uiState.showHexListing) onToggleHexListing() },
          tag = "mode_hex_button",
        )
      }

      if (uiState.assemblyResult.success) {
        Text(
          text = "${uiState.assemblyResult.programSizeBytes} B ROM • ${lines.size} lines",
          style = MaterialTheme.typography.labelSmall,
          fontFamily = JetBrainsMonoFontFamily,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Error Banner if Assembly failed
    if (uiState.assemblyResult.errors.isNotEmpty()) {
      Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(10.dp),
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.ErrorOutline,
            contentDescription = stringResource(R.string.cd_assembler_error),
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            uiState.assemblyResult.errors.take(3).forEach { err ->
              Text(
                text = "Line ${err.lineNumber}: ${err.message}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }
      }
    }

    if (uiState.showHexListing) {
      // Assembled ROM Hex & Opcode Listing
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
      ) {
        if (!uiState.assemblyResult.success || uiState.assemblyResult.hexListing.isEmpty()) {
          Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "Assemble valid 8051 code to inspect machine opcodes.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier
              .fillMaxSize()
              .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            items(uiState.assemblyResult.hexListing) { item ->
              val isCurrentPc = item.address == uiState.cpu.pc
              Surface(
                color = if (isCurrentPc) {
                  MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                } else {
                  MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                },
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Text(
                    text = item.address.toString(16).uppercase().padStart(4, '0') + "H",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = if (isCurrentPc) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = item.bytes.joinToString(" ") {
                      it.toString(16).uppercase().padStart(2, '0')
                    }.padEnd(9),
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.tertiary,
                  )
                  Text(
                    text = item.sourceText,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                  )
                }
              }
            }
          }
        }
      }
    } else {
      // Main Code Editor Surface with synchronized Line Gutter & Active PC Marker
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
      ) {
        val verticalScroll = rememberScrollState()
        val horizontalScroll = rememberScrollState()
        val lineHeight = 20.sp

        Row(
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(verticalScroll)
            .padding(vertical = 10.dp),
        ) {
          // Gutter column: Line numbers + PC active indicator
          Column(
            modifier = Modifier
              .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
              .padding(horizontal = 6.dp),
          ) {
            for (idx in lines.indices) {
              val lineNum = idx + 1
              val isActive = lineNum == activeLine
              val hasError = errorLines.containsKey(lineNum)
              Box(
                modifier = Modifier
                  .width(42.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(
                    when {
                      hasError -> MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
                      isActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                      else -> MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                    },
                  )
                  .padding(horizontal = 4.dp),
                contentAlignment = Alignment.CenterEnd,
              ) {
                Text(
                  text = if (isActive) "▶$lineNum" else "$lineNum",
                  style = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    lineHeight = lineHeight,
                    fontWeight = if (isActive || hasError) FontWeight.Bold else FontWeight.Normal,
                    color = when {
                      hasError -> MaterialTheme.colorScheme.error
                      isActive -> MaterialTheme.colorScheme.primary
                      else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.End,
                  ),
                )
              }
            }
          }

          Spacer(modifier = Modifier.width(8.dp))

          // Editable ASM Text Field
          BasicTextField(
            value = uiState.codeValue,
            onValueChange = onCodeChange,
            textStyle = TextStyle(
              fontFamily = JetBrainsMonoFontFamily,
              fontSize = 13.sp,
              lineHeight = lineHeight,
              color = MaterialTheme.colorScheme.onSurface,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
              .weight(1f)
              .horizontalScroll(horizontalScroll)
              .padding(end = 12.dp)
              .testTag("asm_code_editor"),
          )
        }
      }

      // Quick-Insert 8051 Mnemonic Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        quickTokens.forEach { token ->
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable { onInsertSnippet(token) },
          ) {
            Text(
              text = token.trim(),
              style = MaterialTheme.typography.labelMedium,
              fontFamily = JetBrainsMonoFontFamily,
              color = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ModePillButton(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  tag: String,
) {
  Surface(
    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(
      1.dp,
      if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
    ),
    modifier = Modifier
      .testTag(tag)
      .clip(RoundedCornerShape(8.dp))
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(15.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
