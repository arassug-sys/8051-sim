package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.MemorySpace
import com.example.model.NumberRadix
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.SimulatorUiState

@Composable
fun CpuRamPane(
  uiState: SimulatorUiState,
  formatByte: (Int, NumberRadix) -> String,
  formatHex16: (Int) -> String,
  onSelectMemorySpace: (MemorySpace) -> Unit,
  onStepMemoryPage: (MemorySpace, Int) -> Unit,
  onSetMemoryPageBase: (MemorySpace, Int) -> Unit,
  onToggleEaPin: () -> Unit,
  onReadMemoryByte: (MemorySpace, Int) -> Int,
  onWriteMemoryByte: (MemorySpace, Int, Int) -> Unit,
  onWriteMemoryBatch: (MemorySpace, Int, List<Int>) -> Unit,
  onClearMemorySpace: (MemorySpace) -> Unit,
  modifier: Modifier = Modifier,
) {
  val cpu = uiState.cpu
  val scrollState = rememberScrollState()
  val activeSpace = uiState.activeMemorySpace

  var editingByteAddress by remember { mutableStateOf<Int?>(null) }
  var showBatchDialog by remember { mutableStateOf(false) }
  var showJumpDialog by remember { mutableStateOf(false) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(scrollState),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Core SFR Registers
    SectionHeader(
      title = "Core CPU Registers",
      trailing = "${cpu.cycles} cycles",
    )

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val cols = if (maxWidth >= 420.dp) 3 else 2
      val items = listOf(
        Triple("A (ACC)", formatByte(cpu.acc, uiState.radix), "A"),
        Triple("B", formatByte(cpu.b, uiState.radix), "B"),
        Triple("DPTR", formatHex16(cpu.dptr), "DPTR"),
        Triple("PC", formatHex16(cpu.pc), "PC"),
        Triple("SP", formatByte(cpu.sp, uiState.radix), "SP"),
        Triple("PSW", formatByte(cpu.psw, uiState.radix), "PSW"),
      )
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(cols).forEach { rowItems ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            rowItems.forEach { (name, value, key) ->
              val changed = cpu.lastModifiedRegisters.contains(key)
              RegisterTile(
                name = name,
                value = value,
                highlighted = changed,
                modifier = Modifier.weight(1f),
              )
            }
            repeat(cols - rowItems.size) {
              Spacer(modifier = Modifier.weight(1f))
            }
          }
        }
      }
    }

    // PSW Flags Breakdown
    SectionHeader(
      title = "PSW Flags (D0H)",
      trailing = "Bank ${cpu.activeBankIndex}",
    )

    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      val flags = listOf(
        "CY" to cpu.cy,
        "AC" to cpu.ac,
        "F0" to cpu.f0,
        "RS1" to cpu.rs1,
        "RS0" to cpu.rs0,
        "OV" to cpu.ov,
        "—" to ((cpu.psw and 0x02) != 0),
        "P" to cpu.p,
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        flags.forEach { (label, active) ->
          val bgColor by animateColorAsState(
            targetValue = if (active) {
              MaterialTheme.colorScheme.primaryContainer
            } else {
              MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            },
            label = "flagBg",
          )
          Column(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(8.dp))
              .background(bgColor)
              .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = label,
              style = MaterialTheme.typography.labelSmall,
              color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
              fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = if (active) "1" else "0",
              style = MaterialTheme.typography.labelMedium,
              fontFamily = JetBrainsMonoFontFamily,
              fontWeight = FontWeight.Bold,
              color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    // Working Register Bank R0..R7
    SectionHeader(
      title = "Working Registers (Bank ${cpu.activeBankIndex})",
      trailing = "${(cpu.activeBankIndex * 8).toString(16).uppercase().padStart(2, '0')}H–${(cpu.activeBankIndex * 8 + 7).toString(16).uppercase().padStart(2, '0')}H",
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      (0..7).chunked(4).forEach { rowIndices ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          rowIndices.forEach { r ->
            val regName = "R$r"
            val value = cpu.registerBank.getOrElse(r) { 0 }
            RegisterTile(
              name = regName,
              value = formatByte(value, uiState.radix),
              highlighted = cpu.lastModifiedRegisters.contains(regName),
              compact = true,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }

    // Memory Space Inspector & Manual Editor
    SectionHeader(
      title = "Memory Inspector & Editor",
      trailing = when (activeSpace) {
        MemorySpace.INT_RAM -> "00H–7FH (128B)"
        MemorySpace.EXT_RAM -> "64KB XRAM (MOVX)"
        MemorySpace.INT_ROM -> "4KB Int ROM"
        MemorySpace.EXT_ROM -> "64KB Ext ROM"
      },
    )

    // Memory Space Selector Tabs
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      MemorySpace.entries.forEach { space ->
        val selected = space == activeSpace
        Surface(
          color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(8.dp),
          border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
          ),
          modifier = Modifier
            .testTag("mem_space_${space.name.lowercase()}")
            .clip(RoundedCornerShape(8.dp))
            .clickable { onSelectMemorySpace(space) },
        ) {
          Text(
            text = space.label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
          )
        }
      }
    }

    val currentBase = when (activeSpace) {
      MemorySpace.INT_RAM -> 0x0000
      MemorySpace.EXT_RAM -> cpu.xramPageBase
      MemorySpace.INT_ROM -> cpu.intRomPageBase
      MemorySpace.EXT_ROM -> cpu.extRomPageBase
    }
    val currentBytes = when (activeSpace) {
      MemorySpace.INT_RAM -> cpu.internalRam
      MemorySpace.EXT_RAM -> cpu.xramPageBytes
      MemorySpace.INT_ROM -> cpu.intRomPageBytes
      MemorySpace.EXT_ROM -> cpu.extRomPageBytes
    }
    val isEditable = activeSpace != MemorySpace.INT_ROM

    // Toolbar: Page Navigation, EA Pin, Batch Write, Clear
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          if (activeSpace == MemorySpace.INT_RAM) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = "Tap any cell to edit • SP=${cpu.sp.toString(16).uppercase().padStart(2, '0')}H",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else {
            // Page navigation controls for 16-bit spaces / Int ROM
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              IconButton(
                onClick = { onStepMemoryPage(activeSpace, -1) },
                modifier = Modifier.size(34.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                  contentDescription = "Previous 128-byte page",
                )
              }
              Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                  .testTag("jump_memory_page_button")
                  .clip(RoundedCornerShape(6.dp))
                  .clickable { showJumpDialog = true },
              ) {
                val endAddr = (currentBase + 127) and 0xFFFF
                Text(
                  text = "${formatHex16(currentBase).dropLast(1)}–${formatHex16(endAddr)}",
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = JetBrainsMonoFontFamily,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                )
              }
              IconButton(
                onClick = { onStepMemoryPage(activeSpace, 1) },
                modifier = Modifier.size(34.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                  contentDescription = "Next 128-byte page",
                )
              }
            }
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (activeSpace == MemorySpace.INT_ROM || activeSpace == MemorySpace.EXT_ROM) {
              Surface(
                color = if (cpu.eaPinHigh) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                  .testTag("ea_pin_toggle")
                  .clip(RoundedCornerShape(6.dp))
                  .clickable(onClick = onToggleEaPin),
              ) {
                Text(
                  text = if (cpu.eaPinHigh) "EA=1" else "EA=0",
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = JetBrainsMonoFontFamily,
                  fontWeight = FontWeight.Bold,
                  color = if (cpu.eaPinHigh) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                )
              }
            }

            if (isEditable) {
              OutlinedButton(
                onClick = { showBatchDialog = true },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier
                  .height(30.dp)
                  .testTag("batch_write_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.PlaylistAdd,
                  contentDescription = null,
                  modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Batch", style = MaterialTheme.typography.labelSmall)
              }

              IconButton(
                onClick = { onClearMemorySpace(activeSpace) },
                modifier = Modifier
                  .size(30.dp)
                  .testTag("clear_memory_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.DeleteOutline,
                  contentDescription = "Clear ${activeSpace.label}",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(17.dp),
                )
              }
            }
          }
        }

        // Quick page presets for External RAM & External ROM
        if (activeSpace == MemorySpace.EXT_RAM || activeSpace == MemorySpace.EXT_ROM) {
          val presets = if (activeSpace == MemorySpace.EXT_RAM) {
            listOf(0x0000, 0x0100, 0x1000, 0x2000, 0xFF00)
          } else {
            listOf(0x0000, 0x1000, 0x2000, 0x4000, 0x8000)
          }
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = if (isEditable) "Pages (tap cell to edit):" else "Pages:",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            presets.forEach { preset ->
              val isHere = currentBase == preset
              Surface(
                color = if (isHere) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                  .clip(RoundedCornerShape(6.dp))
                  .clickable { onSetMemoryPageBase(activeSpace, preset) },
              ) {
                Text(
                  text = formatHex16(preset),
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = JetBrainsMonoFontFamily,
                  fontWeight = if (isHere) FontWeight.Bold else FontWeight.Normal,
                  color = if (isHere) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                )
              }
            }
          }
        } else if (activeSpace == MemorySpace.INT_ROM) {
          Text(
            text = if (cpu.eaPinHigh) {
              "EA=1: CPU fetches 0000H–0FFFH from Internal ROM, ≥1000H from External ROM."
            } else {
              "EA=0: Internal ROM bypassed — CPU fetches all code from External ROM."
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        // 16 rows × 8 bytes Hex Memory Grid
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          for (rowOffset in 0 until 128 step 8) {
            val rowAddr = (currentBase + rowOffset) and 0xFFFF
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = if (activeSpace.is16BitAddress) {
                  rowAddr.toString(16).uppercase().padStart(4, '0')
                } else {
                  rowAddr.toString(16).uppercase().padStart(2, '0') + "H"
                },
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(if (activeSpace.is16BitAddress) 38.dp else 30.dp),
              )
              for (col in 0 until 8) {
                val cellAddr = (rowAddr + col) and 0xFFFF
                val byteVal = currentBytes.getOrElse(rowOffset + col) { 0 }
                val isModified = when (activeSpace) {
                  MemorySpace.INT_RAM -> cpu.lastModifiedRamAddresses.contains(cellAddr)
                  MemorySpace.EXT_RAM -> cpu.lastModifiedXramAddresses.contains(cellAddr)
                  else -> false
                }
                val isPointer = when (activeSpace) {
                  MemorySpace.INT_RAM -> cellAddr == cpu.sp
                  MemorySpace.EXT_RAM -> cellAddr == cpu.dptr
                  MemorySpace.INT_ROM -> cellAddr == cpu.pc && cpu.eaPinHigh
                  MemorySpace.EXT_ROM -> cellAddr == cpu.pc || cellAddr == cpu.dptr
                }
                val isNonZero = byteVal != 0

                Box(
                  modifier = Modifier
                    .weight(1f)
                    .testTag("mem_cell_${cellAddr.toString(16).uppercase()}")
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                      when {
                        isModified -> MaterialTheme.colorScheme.tertiaryContainer
                        isPointer -> MaterialTheme.colorScheme.secondaryContainer
                        isNonZero -> MaterialTheme.colorScheme.surfaceVariant
                        else -> MaterialTheme.colorScheme.surface
                      },
                    )
                    .then(
                      if (isEditable) {
                        Modifier.clickable { editingByteAddress = cellAddr }
                      } else {
                        Modifier
                      },
                    )
                    .padding(vertical = 4.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = byteVal.toString(16).uppercase().padStart(2, '0'),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = if (isModified || isPointer || isNonZero) FontWeight.Bold else FontWeight.Normal,
                    color = when {
                      isModified -> MaterialTheme.colorScheme.tertiary
                      isPointer -> MaterialTheme.colorScheme.secondary
                      isNonZero -> MaterialTheme.colorScheme.onSurface
                      else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    },
                    textAlign = TextAlign.Center,
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  editingByteAddress?.let { addr ->
    MemoryByteEditorDialog(
      space = activeSpace,
      initialAddress = addr,
      readByte = onReadMemoryByte,
      onWriteByte = onWriteMemoryByte,
      onDismiss = { editingByteAddress = null },
    )
  }

  if (showBatchDialog) {
    val defaultStart = when (activeSpace) {
      MemorySpace.INT_RAM -> 0x30
      MemorySpace.EXT_RAM -> cpu.xramPageBase
      MemorySpace.EXT_ROM -> cpu.extRomPageBase
      MemorySpace.INT_ROM -> 0x0000
    }
    BatchMemoryWriteDialog(
      space = activeSpace,
      defaultStartAddress = defaultStart,
      onWriteBatch = onWriteMemoryBatch,
      onDismiss = { showBatchDialog = false },
    )
  }

  if (showJumpDialog) {
    val base = when (activeSpace) {
      MemorySpace.INT_RAM -> 0x0000
      MemorySpace.EXT_RAM -> cpu.xramPageBase
      MemorySpace.INT_ROM -> cpu.intRomPageBase
      MemorySpace.EXT_ROM -> cpu.extRomPageBase
    }
    JumpAddressDialog(
      space = activeSpace,
      currentBase = base,
      onJump = { addr -> onSetMemoryPageBase(activeSpace, addr) },
      onDismiss = { showJumpDialog = false },
    )
  }
}

@Composable
fun SectionHeader(
  title: String,
  trailing: String = "",
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onBackground,
    )
    if (trailing.isNotEmpty()) {
      Text(
        text = trailing,
        style = MaterialTheme.typography.labelSmall,
        fontFamily = JetBrainsMonoFontFamily,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun RegisterTile(
  name: String,
  value: String,
  highlighted: Boolean,
  compact: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val borderColor by animateColorAsState(
    targetValue = if (highlighted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant,
    label = "regBorder",
  )
  val bgColor by animateColorAsState(
    targetValue = if (highlighted) {
      MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
    } else {
      MaterialTheme.colorScheme.surface
    },
    label = "regBg",
  )

  Surface(
    color = bgColor,
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, borderColor),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(
        horizontal = if (compact) 8.dp else 12.dp,
        vertical = if (compact) 7.dp else 10.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = name,
        style = MaterialTheme.typography.labelSmall,
        color = if (highlighted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium,
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )
    }
  }
}
