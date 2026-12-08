package com.example

import com.example.data.SamplePrograms
import com.example.engine.Assembler8051
import com.example.engine.Cpu8051
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Cpu8051Test {

  @Test
  fun allSampleProgramsAssembleWithoutErrors() {
    assertTrue("Expected at least 12 experiments", SamplePrograms.all.size >= 12)
    for (sample in SamplePrograms.all) {
      val result = Assembler8051.assemble(sample.code)
      assertTrue(
        "Sample ${sample.id} failed: ${result.errors.joinToString()}",
        result.success,
      )
      assertTrue("Sample ${sample.id} produced empty ROM", result.programSizeBytes > 0)
    }
  }

  @Test
  fun ex01To04ArithmeticExperimentsExecuteAccurately() {
    // Ex.No.1: 16-bit Addition (2AB5H + 3874H = 6329H, CY=0)
    runSample("ex01_16bit_add", 50).also { snap ->
      assertTrue(snap.halted)
      assertEquals(0x63, snap.internalRam[0x34])
      assertEquals(0x29, snap.internalRam[0x35])
      assertEquals(0x00, snap.internalRam[0x36])
    }

    // Ex.No.2: 16-bit Subtraction (5420H - 1875H = 3BABH, Borrow=0)
    runSample("ex02_16bit_sub", 50).also { snap ->
      assertTrue(snap.halted)
      assertEquals(0x3B, snap.internalRam[0x34])
      assertEquals(0xAB, snap.internalRam[0x35])
      assertEquals(0x00, snap.internalRam[0x36])
    }

    // Ex.No.3: 8-bit Multiplication (37 * 20 = 740 = 02E4H)
    runSample("ex03_8bit_mul", 50).also { snap ->
      assertTrue(snap.halted)
      assertEquals(0x02, snap.internalRam[0x32])
      assertEquals(0xE4, snap.internalRam[0x33])
    }

    // Ex.No.4: 8-bit Division (100 / 9 = 11 rem 1)
    runSample("ex04_8bit_div", 50).also { snap ->
      assertTrue(snap.halted)
      assertEquals(0x0B, snap.internalRam[0x32])
      assertEquals(0x01, snap.internalRam[0x33])
    }
  }

  @Test
  fun ex07KeypadDetectsHeldKeyAndDrivesSevenSeg() {
    val sample = SamplePrograms.all.first { it.id == "ex07_keypad" }
    val asm = Assembler8051.assemble(sample.code)
    assertTrue(asm.success)

    val cpu = Cpu8051()
    cpu.loadRom(asm.rom, asm.maxLoadedAddress, preserveUserMemory = false)
    // Hold key 'A' at Row 2, Col 2 -> key code 0x0A, 7-seg 0x77
    cpu.setKeypadKey(2, 2)
    repeat(80) { cpu.step() }

    val snap = cpu.snapshot()
    assertEquals(0x0A, snap.internalRam[0x30])
    assertEquals(0x77, snap.p2)
  }

  @Test
  fun ex09StepperAndEx11AdcAndEx12PwmWork() {
    // Ex.No.9: Stepper Motor
    val stepperSnap = runSample("ex09_stepper_motor", 30)
    assertTrue("Expected stepper steps > 0", stepperSnap.stepperSteps > 0)

    // Ex.No.11: ADC
    val adcSample = SamplePrograms.all.first { it.id == "ex11_adc" }
    val adcAsm = Assembler8051.assemble(adcSample.code)
    val cpu = Cpu8051()
    cpu.loadRom(adcAsm.rom, adcAsm.maxLoadedAddress, preserveUserMemory = false)
    cpu.setAdcInput(0xA5)
    repeat(20) { cpu.step() }
    assertEquals(0xA5, cpu.snapshot().internalRam[0x30])
    assertEquals(0xA5, cpu.snapshot().p1)

    // Ex.No.12: PWM Waveform
    val pwmSnap = runSample("ex12_pwm", 40)
    assertTrue(pwmSnap.pwmWaveform.any { it })
    assertTrue(pwmSnap.pwmWaveform.any { !it })
  }

  @Test
  fun uartHelloAndExternalMemoryLabsWork() {
    val uartSnap = runSample("uart_hello", 300)
    assertTrue(uartSnap.halted)
    val text = uartSnap.serialOutput.map { it.value.toChar() }.joinToString("")
    assertEquals("HELLO 8051!\r\n", text)

    val sample = SamplePrograms.all.first { it.id == "ext_mem_lab" }
    val asm = Assembler8051.assemble(sample.code)
    val cpu = Cpu8051()
    cpu.loadRom(asm.rom, asm.maxLoadedAddress, preserveUserMemory = false)
    cpu.writeInternalRamManual(0x30, 0x05)
    repeat(200) { if (!cpu.snapshot().halted) cpu.step() }
    assertTrue(cpu.snapshot().halted)
    assertEquals(0x15, cpu.readExternalRamByte(0x1000))
    assertEquals(0x84, cpu.readExternalRamByte(0x1005))
  }

  private fun runSample(id: String, steps: Int) = SamplePrograms.all.first { it.id == id }.let { sample ->
    val asm = Assembler8051.assemble(sample.code)
    assertTrue("Assemble failed for $id", asm.success)
    val cpu = Cpu8051()
    cpu.loadRom(asm.rom, asm.maxLoadedAddress, preserveUserMemory = false)
    repeat(steps) {
      if (!cpu.snapshot().halted) cpu.step()
    }
    cpu.snapshot()
  }
}
