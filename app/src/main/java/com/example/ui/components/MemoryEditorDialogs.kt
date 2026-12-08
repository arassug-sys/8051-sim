package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.MemorySpace
import com.example.ui.theme.JetBrainsMonoFontFamily

private enum class ByteInputMode(val label: String) {
  HEX("HEX"),
  DEC("DEC"),
  ASCII("ASCII"),
}

@Composable
fun MemoryByteEditorDialog(
  space: MemorySpace,
  initialAddress: Int,
  readByte: (MemorySpace, Int) -> Int,
  onWriteByte: (MemorySpace, Int, Int) -> Unit,
  onDismiss: () -> Unit,
) {
  var currentAddress by remember(initialAddress) { mutableIntStateOf(initialAddress) }
  var mode by remember { mutableStateOf(ByteInputMode.HEX) }

  fun formatForMode(byteVal: Int, m: ByteInputMode): String {
    val v = byteVal and 0xFF
    return when (m) {
      ByteInputMode.HEX -> v.toString(16).uppercase().padStart(2, '0')
      ByteInputMode.DEC -> v.toString(10)
      ByteInputMode.ASCII -> if (v in 32..126) v.toChar().toString() else ""
    }
  }

  val currentStoredValue = readByte(space, currentAddress)
  var inputText by remember(currentAddress, mode) {
    mutableStateOf(formatForMode(readByte(space, currentAddress), mode))
  }

  val parsedValue: Int? = remember(inputText, mode) {
    val trimmed = inputText.trim()
    when (mode) {
      ByteInputMode.HEX -> {
        val clean = trimmed.removePrefix("0x").removePrefix("0X").removeSuffix("H").removeSuffix("h")
        clean.toIntOrNull(16)?.takeIf { it in 0..255 }
      }
      ByteInputMode.DEC -> trimmed.toIntOrNull(10)?.takeIf { it in 0..255 }
      ByteInputMode.ASCII -> if (inputText.isNotEmpty()) inputText[0].code and 0xFF else null
    }
  }

  val addrLabel = if (space.is16BitAddress) {
    (currentAddress and 0xFFFF).toString(16).uppercase().padStart(4, '0') + "H"
  } else {
    (currentAddress and 0xFF).toString(16).uppercase().padStart(2, '0') + "H"
  }

  val maxAddr = if (space == MemorySpace.INT_RAM) 0x7F else 0xFFFF

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Edit ${space.label} Byte",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "Address: $addrLabel",
          style = MaterialTheme.typography.labelLarge,
          fontFamily = JetBrainsMonoFontFamily,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ByteInputMode.entries.forEach { m ->
            val selected = m == mode
            Surface(
              color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
              ),
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable { mode = m },
            ) {
              Text(
                text = m.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp).let { mod ->
                  mod
                },
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
              )
            }
          }
        }

        OutlinedTextField(
          value = inputText,
          onValueChange = { inputText = it },
          label = {
            Text(
              when (mode) {
                ByteInputMode.HEX -> "Hex Byte (00–FF)"
                ByteInputMode.DEC -> "Decimal (0–255)"
                ByteInputMode.ASCII -> "Single ASCII Character"
              },
            )
          },
          singleLine = true,
          isError = parsedValue == null,
          textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("memory_byte_input"),
        )

        val previewVal = parsedValue ?: currentStoredValue
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "HEX: ${previewVal.toString(16).uppercase().padStart(2, '0')}H",
              style = MaterialTheme.typography.labelSmall,
              fontFamily = JetBrainsMonoFontFamily,
            )
            Text(
              text = "DEC: $previewVal",
              style = MaterialTheme.typography.labelSmall,
              fontFamily = JetBrainsMonoFontFamily,
            )
            Text(
              text = "BIN: ${previewVal.toString(2).padStart(8, '0')}",
              style = MaterialTheme.typography.labelSmall,
              fontFamily = JetBrainsMonoFontFamily,
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              onWriteByte(space, currentAddress, 0)
              inputText = formatForMode(0, mode)
            },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Text("Zero (00H)", style = MaterialTheme.typography.labelMedium)
          }
          Spacer(modifier = Modifier.weight(1f))
          FilledTonalButton(
            onClick = {
              val v = parsedValue ?: return@FilledTonalButton
              onWriteByte(space, currentAddress, v)
              if (currentAddress < maxAddr) {
                currentAddress += 1
              }
            },
            enabled = parsedValue != null && currentAddress < maxAddr,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.testTag("memory_write_next_button"),
          ) {
            Text("Write & +1", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val v = parsedValue ?: return@Button
          onWriteByte(space, currentAddress, v)
          onDismiss()
        },
        enabled = parsedValue != null,
        modifier = Modifier.testTag("memory_write_confirm_button"),
      ) {
        Text("Write")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Composable
fun BatchMemoryWriteDialog(
  space: MemorySpace,
  defaultStartAddress: Int,
  onWriteBatch: (MemorySpace, Int, List<Int>) -> Unit,
  onDismiss: () -> Unit,
) {
  var addrInput by remember {
    mutableStateOf(
      if (space.is16BitAddress) {
        defaultStartAddress.toString(16).uppercase().padStart(4, '0')
      } else {
        "30"
      },
    )
  }
  var isAscii by remember { mutableStateOf(false) }
  var dataInput by remember { mutableStateOf("10 20 30 40") }

  val parsedAddr = remember(addrInput, space) {
    val clean = addrInput.trim().removePrefix("0x").removePrefix("0X").removeSuffix("H").removeSuffix("h")
    val v = clean.toIntOrNull(16) ?: return@remember null
    val max = if (space == MemorySpace.INT_RAM) 0xFF else 0xFFFF
    if (v in 0..max) v else null
  }

  val parsedBytes = remember(dataInput, isAscii) {
    if (isAscii) {
      dataInput.map { it.code and 0xFF }
    } else {
      val tokens = dataInput.trim().split(Regex("[\\s,]+")).filter { it.isNotBlank() }
      val out = mutableListOf<Int>()
      for (tok in tokens) {
        val clean = tok.removePrefix("0x").removePrefix("0X").removeSuffix("H").removeSuffix("h")
        val v = clean.toIntOrNull(16) ?: return@remember null
        if (v !in 0..255) return@remember null
        out.add(v)
      }
      out
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = "Batch Write to ${space.label}",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = addrInput,
          onValueChange = { addrInput = it },
          label = { Text("Start Address (Hex)") },
          singleLine = true,
          isError = parsedAddr == null,
          textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("batch_start_addr_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            color = if (!isAscii) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(8.dp))
              .clickable { isAscii = false },
          ) {
            Text(
              text = "Hex Bytes",
              style = MaterialTheme.typography.labelLarge,
              color = if (!isAscii) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 8.dp),
              textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
          }
          Surface(
            color = if (isAscii) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(8.dp))
              .clickable { isAscii = true },
          ) {
            Text(
              text = "ASCII String",
              style = MaterialTheme.typography.labelLarge,
              color = if (isAscii) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 8.dp),
              textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
          }
        }

        OutlinedTextField(
          value = dataInput,
          onValueChange = { dataInput = it },
          label = {
            Text(if (isAscii) "Text (e.g. HELLO)" else "Hex Bytes (e.g. 1A 2B FF)")
          },
          minLines = 2,
          maxLines = 4,
          isError = parsedBytes == null,
          textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("batch_data_input"),
        )

        Text(
          text = if (parsedBytes != null) {
            "${parsedBytes.size} byte(s) ready to write"
          } else {
            "Invalid hex byte sequence (use 00–FF separated by spaces or commas)"
          },
          style = MaterialTheme.typography.labelSmall,
          color = if (parsedBytes != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val addr = parsedAddr ?: return@Button
          val bytes = parsedBytes ?: return@Button
          onWriteBatch(space, addr, bytes)
          onDismiss()
        },
        enabled = parsedAddr != null && !parsedBytes.isNullOrEmpty(),
        modifier = Modifier.testTag("batch_write_confirm_button"),
      ) {
        Text("Write Block")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Composable
fun JumpAddressDialog(
  space: MemorySpace,
  currentBase: Int,
  onJump: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  var addrInput by remember {
    mutableStateOf(currentBase.toString(16).uppercase().padStart(4, '0'))
  }
  val maxAddr = if (space == MemorySpace.INT_ROM) 0x0FFF else 0xFFFF
  val parsed = remember(addrInput) {
    val clean = addrInput.trim().removePrefix("0x").removePrefix("0X").removeSuffix("H").removeSuffix("h")
    clean.toIntOrNull(16)?.takeIf { it in 0..maxAddr }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text("Jump ${space.label} Page", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = addrInput,
          onValueChange = { addrInput = it },
          label = { Text("Hex Address (0000–${maxAddr.toString(16).uppercase().padStart(4, '0')})") },
          singleLine = true,
          isError = parsed == null,
          textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
          modifier = Modifier.fillMaxWidth(),
        )
        Text(
          text = "View aligns to 128-byte page boundary containing the target address.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          parsed?.let {
            onJump(it)
            onDismiss()
          }
        },
        enabled = parsed != null,
      ) {
        Text("Go")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}
