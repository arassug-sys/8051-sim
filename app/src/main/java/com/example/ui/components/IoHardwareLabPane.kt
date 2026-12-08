package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.SimulatorUiState
import kotlin.math.cos
import kotlin.math.sin

private val hexToSevenSeg = intArrayOf(
  0x3F, 0x06, 0x5B, 0x4F, 0x66, 0x6D, 0x7D, 0x07,
  0x7F, 0x6F, 0x77, 0x7C, 0x39, 0x5E, 0x79, 0x71,
)

private val keypadLabels = listOf(
  listOf("0", "1", "2", "3"),
  listOf("4", "5", "6", "7"),
  listOf("8", "9", "A", "B"),
  listOf("C", "D", "E", "F"),
)

@Composable
fun IoHardwareLabPane(
  uiState: SimulatorUiState,
  onToggleExternalPin: (port: Int, pin: Int) -> Unit,
  onToggleSevenSegMode: () -> Unit,
  onToggleKeypadKey: (row: Int, col: Int) -> Unit,
  onSetAdcInput: (Int) -> Unit,
  onClearPwmWaveform: () -> Unit,
  onClearSerial: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val cpu = uiState.cpu
  val scrollState = rememberScrollState()

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(scrollState),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // 1. Port 1 8-Bit LED Array
    SectionHeader(
      title = "Port 1 (P1) — 8-Bit LED Array",
      trailing = "${cpu.p1.toString(16).uppercase().padStart(2, '0')}H (${cpu.p1.toString(2).padStart(8, '0')}B)",
    )

    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 10.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val activeColor = MaterialTheme.colorScheme.primary
        val offColor = MaterialTheme.colorScheme.surfaceVariant
        for (bit in 7 downTo 0) {
          val isOn = (cpu.p1 and (1 shl bit)) != 0
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Canvas(modifier = Modifier.size(26.dp)) {
              val radius = size.minDimension / 2f
              if (isOn) {
                drawCircle(
                  brush = Brush.radialGradient(
                    colors = listOf(activeColor.copy(alpha = 0.75f), Color.Transparent),
                    center = center,
                    radius = radius * 1.45f,
                  ),
                  radius = radius * 1.35f,
                )
              }
              drawCircle(
                color = if (isOn) activeColor else offColor,
                radius = radius * 0.78f,
              )
              if (isOn) {
                drawCircle(
                  color = Color.White.copy(alpha = 0.65f),
                  radius = radius * 0.25f,
                  center = Offset(center.x - radius * 0.2f, center.y - radius * 0.2f),
                )
              }
            }
            Text(
              text = "P1.$bit",
              style = MaterialTheme.typography.labelSmall,
              fontFamily = JetBrainsMonoFontFamily,
              color = if (isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              fontWeight = if (isOn) FontWeight.Bold else FontWeight.Normal,
            )
          }
        }
      }
    }

    // 2. Port 2 7-Segment LED Display
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "Port 2 (P2) — 7-Segment Display",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
          .testTag("seven_seg_mode_toggle")
          .clip(RoundedCornerShape(8.dp))
          .clickable(onClick = onToggleSevenSegMode),
      ) {
        Text(
          text = if (uiState.sevenSegRawMode) "Raw Segs" else "Hex Byte",
          style = MaterialTheme.typography.labelSmall,
          fontFamily = JetBrainsMonoFontFamily,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
        )
      }
    }

    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (uiState.sevenSegRawMode) {
            SevenSegmentDigit(
              segmentMask = cpu.p2,
              litColor = MaterialTheme.colorScheme.tertiary,
              unlitColor = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.size(width = 58.dp, height = 92.dp),
            )
          } else {
            val hi = (cpu.p2 shr 4) and 0x0F
            val lo = cpu.p2 and 0x0F
            SevenSegmentDigit(
              segmentMask = hexToSevenSeg[hi],
              litColor = MaterialTheme.colorScheme.tertiary,
              unlitColor = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.size(width = 52.dp, height = 84.dp),
            )
            SevenSegmentDigit(
              segmentMask = hexToSevenSeg[lo],
              litColor = MaterialTheme.colorScheme.tertiary,
              unlitColor = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.size(width = 52.dp, height = 84.dp),
            )
          }
        }

        Column(
          horizontalAlignment = Alignment.End,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "P2 = ${cpu.p2.toString(16).uppercase().padStart(2, '0')}H",
            style = MaterialTheme.typography.titleMedium,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.tertiary,
          )
          Text(
            text = if (uiState.sevenSegRawMode) "Bit0=a .. Bit6=g, Bit7=dp" else "Decoding P2 nibbles as hex",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "P0 = ${cpu.p0.toString(16).uppercase().padStart(2, '0')}H  •  P3 = ${cpu.p3.toString(16).uppercase().padStart(2, '0')}H",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFontFamily,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // 3. PWM Oscilloscope (P1.0)
    val highCount = cpu.pwmWaveform.count { it }
    val dutyPct = if (cpu.pwmWaveform.isNotEmpty()) (highCount * 100) / cpu.pwmWaveform.size else 0
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "PWM Oscilloscope (P1.0)",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "Duty: $dutyPct%",
          style = MaterialTheme.typography.labelSmall,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        IconButton(
          onClick = onClearPwmWaveform,
          modifier = Modifier.size(28.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.DeleteSweep,
            contentDescription = "Clear PWM waveform",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      val waveColor = MaterialTheme.colorScheme.primary
      val gridColor = MaterialTheme.colorScheme.outlineVariant
      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .height(74.dp)
          .padding(10.dp),
      ) {
        // Horizontal reference lines
        drawLine(gridColor, Offset(0f, size.height * 0.15f), Offset(size.width, size.height * 0.15f), 1f)
        drawLine(gridColor, Offset(0f, size.height * 0.85f), Offset(size.width, size.height * 0.85f), 1f)
        val samples = cpu.pwmWaveform
        if (samples.size >= 2) {
          val stepW = size.width / (samples.size - 1).coerceAtLeast(1)
          val highY = size.height * 0.15f
          val lowY = size.height * 0.85f
          val path = Path().apply {
            moveTo(0f, if (samples[0]) highY else lowY)
            for (i in 1 until samples.size) {
              val prevY = if (samples[i - 1]) highY else lowY
              val curY = if (samples[i]) highY else lowY
              val x = i * stepW
              lineTo(x, prevY)
              if (curY != prevY) {
                lineTo(x, curY)
              }
            }
          }
          drawPath(path, waveColor, style = Stroke(width = 3.5f))
        }
      }
    }

    // 4. Stepper Motor (P1.0-P1.3) & DC Motor (P1.0/P1.1)
    SectionHeader(
      title = "Motors (Stepper P1.0–P1.3 • DC P1.0–P1.1)",
      trailing = "${cpu.stepperSteps} steps",
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      StepperMotorCard(
        p1Nibble = cpu.p1 and 0x0F,
        angleDeg = cpu.stepperAngleDeg,
        steps = cpu.stepperSteps,
        modifier = Modifier.weight(1f),
      )
      DcMotorCard(
        in1 = (cpu.p1 and 0x01) != 0,
        in2 = (cpu.p1 and 0x02) != 0,
        modifier = Modifier.weight(1f),
      )
    }

    // 5. 4x4 Matrix Keypad (P1.0-P1.3 Rows, P1.4-P1.7 Cols)
    val heldLabel = cpu.activeKeypadKey?.let { (r, c) -> keypadLabels[r][c] }
    SectionHeader(
      title = "4×4 Matrix Keypad (P1)",
      trailing = if (heldLabel != null) "Held: [$heldLabel] (tap to release)" else "Tap key to hold",
    )

    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        for (row in 0..3) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            for (col in 0..3) {
              val isHeld = cpu.activeKeypadKey?.let { it.first == row && it.second == col } == true
              val keyChar = keypadLabels[row][col]
              Surface(
                color = if (isHeld) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                  1.dp,
                  if (isHeld) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("keypad_key_$keyChar")
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { onToggleKeypadKey(row, col) },
              ) {
                Box(
                  modifier = Modifier.padding(vertical = 10.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = keyChar,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = if (isHeld) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }
        }
      }
    }

    // 6. ADC0804 Analog Input (Port 0)
    val voltage = (cpu.adcInputByte / 255f) * 5.0f
    SectionHeader(
      title = "ADC0804 Analog Input (P0)",
      trailing = "${"%.2f".format(voltage)}V -> ${cpu.adcInputByte.toString(16).uppercase().padStart(2, '0')}H",
    )

    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Slider(
          value = cpu.adcInputByte.toFloat(),
          onValueChange = { onSetAdcInput(it.toInt()) },
          valueRange = 0f..255f,
          modifier = Modifier.testTag("adc_voltage_slider"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "0.00V (00H)",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFontFamily,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "DEC ${cpu.adcInputByte}",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFontFamily,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "5.00V (FFH)",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFontFamily,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // 7. Interactive Port 3 (P3) Input Dip Switches
    SectionHeader(
      title = "Port 3 (P3) — Input Dip Switches",
      trailing = "Pin=${cpu.externalP3Input.toString(2).padStart(8, '0')}B",
    )

    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "Tap switches to pull P3 pins LOW (0) or HIGH (1) for live input polling.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          for (bit in 7 downTo 0) {
            val isHigh = (cpu.externalP3Input and (1 shl bit)) != 0
            Surface(
              color = if (isHigh) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.secondaryContainer,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(
                1.dp,
                if (isHigh) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.secondary,
              ),
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("p3_switch_$bit")
                .clip(RoundedCornerShape(8.dp))
                .clickable { onToggleExternalPin(3, bit) },
            ) {
              Column(
                modifier = Modifier.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = ".$bit",
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = JetBrainsMonoFontFamily,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(
                  modifier = Modifier
                    .width(18.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                      if (isHigh) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.secondary,
                    ),
                  contentAlignment = if (isHigh) Alignment.TopCenter else Alignment.BottomCenter,
                ) {
                  Box(
                    modifier = Modifier
                      .padding(2.dp)
                      .size(12.dp, 8.dp)
                      .clip(RoundedCornerShape(2.dp))
                      .background(
                        if (isHigh) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSecondary,
                      ),
                  )
                }
                Text(
                  text = if (isHigh) "1" else "0",
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = JetBrainsMonoFontFamily,
                  fontWeight = FontWeight.Bold,
                  color = if (isHigh) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.secondary,
                )
              }
            }
          }
        }
      }
    }

    // 8. UART Serial Console (SBUF)
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "UART Serial Terminal (SBUF)",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
      )
      IconButton(
        onClick = onClearSerial,
        modifier = Modifier.testTag("clear_serial_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.DeleteSweep,
          contentDescription = stringResource(R.string.cd_clear_serial),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (cpu.serialOutput.isEmpty()) {
          Text(
            text = "No bytes transmitted yet. Write to SBUF (e.g. MOV SBUF, #'A') to stream serial output.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          val asciiText = buildString {
            cpu.serialOutput.forEach { sb ->
              if (sb.value in 32..126) append(sb.value.toChar())
              else if (sb.value == 10) append('\n')
            }
          }
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = asciiText.ifBlank { "(binary data)" },
              style = MaterialTheme.typography.bodyMedium,
              fontFamily = JetBrainsMonoFontFamily,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(10.dp),
            )
          }
          Text(
            text = "HEX: " + cpu.serialOutput.joinToString(" ") {
              it.value.toString(16).uppercase().padStart(2, '0')
            },
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFontFamily,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // 9. Timers 0 & 1 Status
    SectionHeader(
      title = "Timers (T0 / T1) & SFR",
      trailing = "TMOD=${cpu.tmod.toString(16).uppercase().padStart(2, '0')}H",
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      TimerCard(
        label = "Timer 0",
        high = cpu.th0,
        low = cpu.tl0,
        running = (cpu.tcon and 0x10) != 0,
        overflow = (cpu.tcon and 0x20) != 0,
        modifier = Modifier.weight(1f),
      )
      TimerCard(
        label = "Timer 1",
        high = cpu.th1,
        low = cpu.tl1,
        running = (cpu.tcon and 0x40) != 0,
        overflow = (cpu.tcon and 0x80) != 0,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun StepperMotorCard(
  p1Nibble: Int,
  angleDeg: Float,
  steps: Int,
  modifier: Modifier = Modifier,
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val surfaceVar = MaterialTheme.colorScheme.surfaceVariant
  val outline = MaterialTheme.colorScheme.outline

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = "Stepper Motor",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
      )
      Canvas(modifier = Modifier.size(72.dp)) {
        val r = size.minDimension / 2f
        drawCircle(color = surfaceVar, radius = r * 0.78f)
        drawCircle(color = outline, radius = r * 0.78f, style = Stroke(width = 2f))

        // 4 Stator coils at 0, 90, 180, 270 deg
        val coilBits = listOf(0, 1, 2, 3)
        coilBits.forEach { bit ->
          val rad = Math.toRadians((bit * 90.0) - 90.0)
          val cx = center.x + (r * 0.86f * cos(rad)).toFloat()
          val cy = center.y + (r * 0.86f * sin(rad)).toFloat()
          val energized = (p1Nibble and (1 shl bit)) != 0
          drawCircle(
            color = if (energized) primary else outline,
            radius = 5.5f,
            center = Offset(cx, cy),
          )
        }

        // Rotor pointer needle
        val needleRad = Math.toRadians(angleDeg.toDouble() - 90.0)
        val nx = center.x + (r * 0.62f * cos(needleRad)).toFloat()
        val ny = center.y + (r * 0.62f * sin(needleRad)).toFloat()
        drawLine(
          color = secondary,
          start = center,
          end = Offset(nx, ny),
          strokeWidth = 5f,
        )
        drawCircle(color = secondary, radius = 6f)
      }
      Text(
        text = "${angleDeg.toInt()}° • $steps steps",
        style = MaterialTheme.typography.labelSmall,
        fontFamily = JetBrainsMonoFontFamily,
        color = MaterialTheme.colorScheme.secondary,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun DcMotorCard(
  in1: Boolean,
  in2: Boolean,
  modifier: Modifier = Modifier,
) {
  val dir = when {
    in1 && !in2 -> 1
    !in1 && in2 -> -1
    else -> 0
  }
  val stateLabel = when (dir) {
    1 -> "FWD (CW)"
    -1 -> "REV (CCW)"
    else -> "STOP"
  }

  val infinite = rememberInfiniteTransition(label = "dcMotorSpin")
  val spinAngle by infinite.animateFloat(
    initialValue = 0f,
    targetValue = if (dir == -1) -360f else 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 900, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "dcSpin",
  )
  val effectiveAngle = if (dir == 0) 0f else spinAngle
  val activeColor = when (dir) {
    1 -> MaterialTheme.colorScheme.primary
    -1 -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.outline
  }
  val surfaceVar = MaterialTheme.colorScheme.surfaceVariant

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = "DC Motor (H-Bridge)",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
      )
      Canvas(modifier = Modifier.size(72.dp)) {
        val r = size.minDimension / 2f
        drawCircle(color = surfaceVar, radius = r * 0.78f)
        drawCircle(color = activeColor, radius = r * 0.78f, style = Stroke(width = 3f))
        for (blade in 0..2) {
          val rad = Math.toRadians((effectiveAngle + blade * 120f).toDouble())
          val bx = center.x + (r * 0.62f * cos(rad)).toFloat()
          val by = center.y + (r * 0.62f * sin(rad)).toFloat()
          drawLine(
            color = activeColor,
            start = center,
            end = Offset(bx, by),
            strokeWidth = 6f,
          )
        }
        drawCircle(color = activeColor, radius = 6f)
      }
      Text(
        text = "$stateLabel • IN1=${if (in1) 1 else 0} IN2=${if (in2) 1 else 0}",
        style = MaterialTheme.typography.labelSmall,
        fontFamily = JetBrainsMonoFontFamily,
        color = activeColor,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun TimerCard(
  label: String,
  high: Int,
  low: Int,
  running: Boolean,
  overflow: Boolean,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = if (running) "RUN" else "STOP",
          style = MaterialTheme.typography.labelSmall,
          fontFamily = JetBrainsMonoFontFamily,
          color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          fontWeight = FontWeight.Bold,
        )
      }
      Text(
        text = "${high.toString(16).uppercase().padStart(2, '0')}:${low.toString(16).uppercase().padStart(2, '0')}H",
        style = MaterialTheme.typography.titleMedium,
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.secondary,
      )
      Text(
        text = if (overflow) "Overflow TF=1" else "TF=0",
        style = MaterialTheme.typography.labelSmall,
        fontFamily = JetBrainsMonoFontFamily,
        color = if (overflow) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun SevenSegmentDigit(
  segmentMask: Int,
  litColor: Color,
  unlitColor: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val t = w * 0.16f // segment thickness
    val pad = t * 0.4f

    fun segColor(bit: Int): Color = if ((segmentMask and (1 shl bit)) != 0) litColor else unlitColor

    fun drawHorizSeg(y: Float, color: Color) {
      val left = pad + t * 0.5f
      val right = w - pad - t * 0.5f - t * 0.35f
      val path = Path().apply {
        moveTo(left + t * 0.4f, y - t * 0.45f)
        lineTo(right - t * 0.4f, y - t * 0.45f)
        lineTo(right, y)
        lineTo(right - t * 0.4f, y + t * 0.45f)
        lineTo(left + t * 0.4f, y + t * 0.45f)
        lineTo(left, y)
        close()
      }
      drawPath(path, color)
    }

    fun drawVertSeg(x: Float, top: Float, bottom: Float, color: Color) {
      val path = Path().apply {
        moveTo(x, top)
        lineTo(x + t * 0.45f, top + t * 0.4f)
        lineTo(x + t * 0.45f, bottom - t * 0.4f)
        lineTo(x, bottom)
        lineTo(x - t * 0.45f, bottom - t * 0.4f)
        lineTo(x - t * 0.45f, top + t * 0.4f)
        close()
      }
      drawPath(path, color)
    }

    val leftX = pad + t * 0.45f
    val rightX = w - pad - t * 0.85f
    val topY = pad + t * 0.5f
    val midY = h * 0.5f
    val botY = h - pad - t * 0.5f

    // a (bit 0)
    drawHorizSeg(topY, segColor(0))
    // b (bit 1)
    drawVertSeg(rightX, topY + 2f, midY - 2f, segColor(1))
    // c (bit 2)
    drawVertSeg(rightX, midY + 2f, botY - 2f, segColor(2))
    // d (bit 3)
    drawHorizSeg(botY, segColor(3))
    // e (bit 4)
    drawVertSeg(leftX, midY + 2f, botY - 2f, segColor(4))
    // f (bit 5)
    drawVertSeg(leftX, topY + 2f, midY - 2f, segColor(5))
    // g (bit 6)
    drawHorizSeg(midY, segColor(6))
    // dp (bit 7)
    drawRoundRect(
      color = segColor(7),
      topLeft = Offset(w - t * 0.7f, botY - t * 0.25f),
      size = Size(t * 0.55f, t * 0.55f),
      cornerRadius = CornerRadius(4f, 4f),
    )
  }
}
