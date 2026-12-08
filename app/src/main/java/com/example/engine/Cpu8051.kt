package com.example.engine

import com.example.model.CpuSnapshot
import com.example.model.SerialByte

/**
 * Cycle-accurate 8051 CPU Virtual Machine with 4KB Code ROM, 256B Internal RAM,
 * Special Function Registers (SFR), Bit-Addressable memory, Timers 0/1,
 * UART Serial transmission capture, and interactive Port Input pins.
 */
class Cpu8051 {
  private val intRom = ByteArray(4096) // 0x0000..0x0FFF Internal Code ROM (when EA=1)
  private val extRom = ByteArray(65536) // 0x0000..0xFFFF External Code ROM
  private val xram = IntArray(65536) // 0x0000..0xFFFF External Data RAM (MOVX)
  private val ram = IntArray(256) // 0x00..0x7F direct/indirect; 0x80..0xFF indirect only
  private val sfr = IntArray(128) // 0x80..0xFF mapped to index 0..127

  private var pc = 0x0000
  private var cycles = 0L
  private var halted = false
  private var faultMessage: String? = null
  private var maxProgramAddr = 0
  private var eaPinHigh = true

  private var externalP0Input = 0xFF
  private var externalP3Input = 0xFF
  private var activeKeypadKey: Pair<Int, Int>? = null
  private var adcInputByte = 0x80
  private var stepperAngleDeg = 0f
  private var stepperSteps = 0
  private var lastStepperNibble = -1
  private val pwmHistory = ArrayDeque<Boolean>(64)
  private val serialLog = mutableListOf<SerialByte>()

  private val modifiedRegisters = mutableSetOf<String>()
  private val modifiedRam = mutableSetOf<Int>()
  private val modifiedXram = mutableSetOf<Int>()

  companion object {
    const val SFR_P0 = 0x80
    const val SFR_SP = 0x81
    const val SFR_DPL = 0x82
    const val SFR_DPH = 0x83
    const val SFR_TCON = 0x88
    const val SFR_TMOD = 0x89
    const val SFR_TL0 = 0x8A
    const val SFR_TL1 = 0x8B
    const val SFR_TH0 = 0x8C
    const val SFR_TH1 = 0x8D
    const val SFR_P1 = 0x90
    const val SFR_SCON = 0x98
    const val SFR_SBUF = 0x99
    const val SFR_P2 = 0xA0
    const val SFR_IE = 0xA8
    const val SFR_P3 = 0xB0
    const val SFR_IP = 0xB8
    const val SFR_PSW = 0xD0
    const val SFR_ACC = 0xE0
    const val SFR_B = 0xF0
  }

  init {
    reset(clearMemory = true)
  }

  fun loadRom(newRom: ByteArray, maxAddress: Int, preserveUserMemory: Boolean = true) {
    intRom.fill(0)
    val copyLimit = minOf(newRom.size, 65536)
    for (i in 0 until minOf(4096, copyLimit)) {
      intRom[i] = newRom[i]
    }
    if (!preserveUserMemory) {
      extRom.fill(0)
    }
    for (i in 0 until copyLimit) {
      val b = newRom[i]
      if (!preserveUserMemory || i < maxAddress || b.toInt() != 0) {
        if (i >= 4096 || !eaPinHigh) {
          extRom[i] = b
        } else if (!preserveUserMemory) {
          extRom[i] = 0
        }
      }
    }
    maxProgramAddr = maxAddress
    reset(clearMemory = !preserveUserMemory)
  }

  fun reset(clearMemory: Boolean = false) {
    if (clearMemory) {
      ram.fill(0)
      xram.fill(0)
      modifiedRam.clear()
      modifiedXram.clear()
    }
    sfr.fill(0)
    pc = 0x0000
    cycles = 0L
    halted = false
    faultMessage = null
    serialLog.clear()
    modifiedRegisters.clear()
    pwmHistory.clear()
    stepperAngleDeg = 0f
    stepperSteps = 0
    lastStepperNibble = -1

    // 8051 hardware reset defaults
    writeSfrRaw(SFR_SP, 0x07)
    writeSfrRaw(SFR_P0, 0xFF)
    writeSfrRaw(SFR_P1, 0xFF)
    writeSfrRaw(SFR_P2, 0xFF)
    writeSfrRaw(SFR_P3, 0xFF)
  }

  fun setEaPin(high: Boolean) {
    eaPinHigh = high
  }

  fun writeInternalRamManual(addr: Int, value: Int) {
    val a = addr and 0xFF
    ram[a] = value and 0xFF
    if (a < 128) modifiedRam.add(a)
  }

  fun writeExternalRamManual(addr: Int, value: Int) {
    val a = addr and 0xFFFF
    xram[a] = value and 0xFF
    modifiedXram.add(a)
  }

  fun writeExternalRomManual(addr: Int, value: Int) {
    val a = addr and 0xFFFF
    extRom[a] = (value and 0xFF).toByte()
  }

  fun clearInternalRam() {
    ram.fill(0)
    modifiedRam.clear()
  }

  fun clearExternalRam() {
    xram.fill(0)
    modifiedXram.clear()
  }

  fun clearExternalRom() {
    extRom.fill(0)
  }

  fun readExternalRamByte(addr: Int): Int = xram[addr and 0xFFFF] and 0xFF

  fun readExternalRomByte(addr: Int): Int = extRom[addr and 0xFFFF].toInt() and 0xFF

  fun readInternalRomByte(addr: Int): Int = intRom[addr and 0x0FFF].toInt() and 0xFF

  fun setExternalPinInput(port: Int, pin: Int, high: Boolean) {
    val mask = 1 shl pin
    if (port == 0) {
      externalP0Input = if (high) externalP0Input or mask else externalP0Input and mask.inv()
    } else if (port == 3) {
      externalP3Input = if (high) externalP3Input or mask else externalP3Input and mask.inv()
    }
  }

  fun setKeypadKey(row: Int?, col: Int?) {
    activeKeypadKey = if (row != null && col != null) {
      Pair(row.coerceIn(0, 3), col.coerceIn(0, 3))
    } else {
      null
    }
  }

  fun setAdcInput(value: Int) {
    val v = value and 0xFF
    adcInputByte = v
    externalP0Input = v
  }

  fun clearPwmHistory() {
    pwmHistory.clear()
  }

  fun clearSerialLog() {
    serialLog.clear()
  }

  private fun readP1Pins(): Int {
    var pins = readSfrRaw(SFR_P1)
    val key = activeKeypadKey ?: return pins
    val (row, col) = key
    if ((pins and (1 shl row)) == 0) {
      pins = pins and (1 shl (4 + col)).inv()
    }
    return pins
  }

  fun snapshot(
    xramBase: Int = 0x0000,
    intRomBase: Int = 0x0000,
    extRomBase: Int = 0x1000,
  ): CpuSnapshot {
    val psw = readSfrRaw(SFR_PSW)
    val bankIdx = (psw shr 3) and 0x03
    val bankBase = bankIdx * 8
    val bankRegs = (0..7).map { ram[bankBase + it] and 0xFF }
    val safeXramBase = xramBase and 0xFF80
    val safeIntRomBase = intRomBase and 0x0F80
    val safeExtRomBase = extRomBase and 0xFF80
    return CpuSnapshot(
      pc = pc and 0xFFFF,
      sp = readSfrRaw(SFR_SP),
      acc = readSfrRaw(SFR_ACC),
      b = readSfrRaw(SFR_B),
      dptr = ((readSfrRaw(SFR_DPH) shl 8) or readSfrRaw(SFR_DPL)) and 0xFFFF,
      psw = psw,
      cycles = cycles,
      p0 = readSfrRaw(SFR_P0) and externalP0Input,
      p1 = readP1Pins(),
      p2 = readSfrRaw(SFR_P2),
      p3 = readSfrRaw(SFR_P3) and externalP3Input,
      tcon = readSfrRaw(SFR_TCON),
      tmod = readSfrRaw(SFR_TMOD),
      tl0 = readSfrRaw(SFR_TL0),
      th0 = readSfrRaw(SFR_TH0),
      tl1 = readSfrRaw(SFR_TL1),
      th1 = readSfrRaw(SFR_TH1),
      scon = readSfrRaw(SFR_SCON),
      sbuf = readSfrRaw(SFR_SBUF),
      ie = readSfrRaw(SFR_IE),
      internalRam = (0 until 128).map { ram[it] and 0xFF },
      xramPageBase = safeXramBase,
      xramPageBytes = (0 until 128).map { xram[(safeXramBase + it) and 0xFFFF] and 0xFF },
      intRomPageBase = safeIntRomBase,
      intRomPageBytes = (0 until 128).map { intRom[(safeIntRomBase + it) and 0x0FFF].toInt() and 0xFF },
      extRomPageBase = safeExtRomBase,
      extRomPageBytes = (0 until 128).map { extRom[(safeExtRomBase + it) and 0xFFFF].toInt() and 0xFF },
      eaPinHigh = eaPinHigh,
      activeBankIndex = bankIdx,
      registerBank = bankRegs,
      halted = halted,
      faultMessage = faultMessage,
      serialOutput = serialLog.toList(),
      lastModifiedRegisters = modifiedRegisters.toSet(),
      lastModifiedRamAddresses = modifiedRam.toSet(),
      lastModifiedXramAddresses = modifiedXram.toSet(),
      externalP0Input = externalP0Input,
      externalP3Input = externalP3Input,
      activeKeypadKey = activeKeypadKey,
      pwmWaveform = pwmHistory.toList(),
      stepperAngleDeg = stepperAngleDeg,
      stepperSteps = stepperSteps,
      adcInputByte = adcInputByte,
    )
  }

  fun step(): Boolean {
    if (halted) return false
    modifiedRegisters.clear()
    modifiedRam.clear()
    modifiedXram.clear()

    if (pc !in 0..0xFFFF) {
      halted = true
      faultMessage = "PC out of 64KB ROM bounds (0x${pc.toString(16).uppercase()})"
      return false
    }

    if (maxProgramAddr > 0 && pc >= maxProgramAddr) {
      halted = true
      return false
    }

    val startPc = pc
    val opcode = fetchByte()
    var instrCycles = 1

    when (opcode) {
      0x00 -> { /* NOP */ }
      // AJMP
      0x01, 0x21, 0x41, 0x61, 0x81, 0xA1, 0xC1, 0xE1 -> {
        val low = fetchByte()
        val high = (opcode shr 5) and 0x07
        pc = (pc and 0xF800) or (high shl 8) or low
        instrCycles = 2
      }
      // LJMP
      0x02 -> {
        val hi = fetchByte()
        val lo = fetchByte()
        pc = (hi shl 8) or lo
        instrCycles = 2
      }
      // RR A
      0x03 -> {
        val a = readAcc()
        writeAcc(((a shr 1) or ((a and 0x01) shl 7)) and 0xFF)
      }
      // INC A
      0x04 -> writeAcc((readAcc() + 1) and 0xFF)
      // INC direct
      0x05 -> {
        val dir = fetchByte()
        writeDirect(dir, (readDirect(dir, readLatch = true) + 1) and 0xFF)
      }
      // INC @Ri
      0x06, 0x07 -> {
        val addr = readReg(opcode and 0x01)
        writeRam(addr, (ram[addr] + 1) and 0xFF)
      }
      // INC Rn
      in 0x08..0x0F -> {
        val r = opcode and 0x07
        writeReg(r, (readReg(r) + 1) and 0xFF)
      }
      // JBC bit, rel
      0x10 -> {
        val bit = fetchByte()
        val rel = fetchSignedByte()
        if (readBit(bit, readLatch = true)) {
          writeBit(bit, false)
          pc = (pc + rel) and 0xFFFF
        }
        instrCycles = 2
      }
      // ACALL
      0x11, 0x31, 0x51, 0x71, 0x91, 0xB1, 0xD1, 0xF1 -> {
        val low = fetchByte()
        val high = (opcode shr 5) and 0x07
        push16(pc)
        pc = (pc and 0xF800) or (high shl 8) or low
        instrCycles = 2
      }
      // LCALL
      0x12 -> {
        val hi = fetchByte()
        val lo = fetchByte()
        push16(pc)
        pc = (hi shl 8) or lo
        instrCycles = 2
      }
      // RRC A
      0x13 -> {
        val a = readAcc()
        val c = if (getCarry()) 0x80 else 0
        setCarry((a and 0x01) != 0)
        writeAcc(((a shr 1) or c) and 0xFF)
      }
      // DEC A
      0x14 -> writeAcc((readAcc() - 1) and 0xFF)
      // DEC direct
      0x15 -> {
        val dir = fetchByte()
        writeDirect(dir, (readDirect(dir, readLatch = true) - 1) and 0xFF)
      }
      // DEC @Ri
      0x16, 0x17 -> {
        val addr = readReg(opcode and 0x01)
        writeRam(addr, (ram[addr] - 1) and 0xFF)
      }
      // DEC Rn
      in 0x18..0x1F -> {
        val r = opcode and 0x07
        writeReg(r, (readReg(r) - 1) and 0xFF)
      }
      // JB bit, rel
      0x20 -> {
        val bit = fetchByte()
        val rel = fetchSignedByte()
        if (readBit(bit)) pc = (pc + rel) and 0xFFFF
        instrCycles = 2
      }
      // RET
      0x22 -> {
        pc = pop16()
        instrCycles = 2
      }
      // RL A
      0x23 -> {
        val a = readAcc()
        writeAcc(((a shl 1) or (a shr 7)) and 0xFF)
      }
      // ADD A, ...
      0x24 -> addAcc(fetchByte(), withCarry = false)
      0x25 -> addAcc(readDirect(fetchByte()), withCarry = false)
      0x26, 0x27 -> addAcc(ram[readReg(opcode and 0x01)], withCarry = false)
      in 0x28..0x2F -> addAcc(readReg(opcode and 0x07), withCarry = false)
      // JNB bit, rel
      0x30 -> {
        val bit = fetchByte()
        val rel = fetchSignedByte()
        if (!readBit(bit)) pc = (pc + rel) and 0xFFFF
        instrCycles = 2
      }
      // RETI
      0x32 -> {
        pc = pop16()
        instrCycles = 2
      }
      // RLC A
      0x33 -> {
        val a = readAcc()
        val c = if (getCarry()) 1 else 0
        setCarry((a and 0x80) != 0)
        writeAcc(((a shl 1) or c) and 0xFF)
      }
      // ADDC A, ...
      0x34 -> addAcc(fetchByte(), withCarry = true)
      0x35 -> addAcc(readDirect(fetchByte()), withCarry = true)
      0x36, 0x37 -> addAcc(ram[readReg(opcode and 0x01)], withCarry = true)
      in 0x38..0x3F -> addAcc(readReg(opcode and 0x07), withCarry = true)
      // JC rel
      0x40 -> {
        val rel = fetchSignedByte()
        if (getCarry()) pc = (pc + rel) and 0xFFFF
        instrCycles = 2
      }
      // ORL direct, A / #data
      0x42 -> {
        val dir = fetchByte()
        writeDirect(dir, readDirect(dir, readLatch = true) or readAcc())
      }
      0x43 -> {
        val dir = fetchByte()
        val imm = fetchByte()
        writeDirect(dir, readDirect(dir, readLatch = true) or imm)
        instrCycles = 2
      }
      // ORL A, ...
      0x44 -> writeAcc(readAcc() or fetchByte())
      0x45 -> writeAcc(readAcc() or readDirect(fetchByte()))
      0x46, 0x47 -> writeAcc(readAcc() or ram[readReg(opcode and 0x01)])
      in 0x48..0x4F -> writeAcc(readAcc() or readReg(opcode and 0x07))
      // JNC rel
      0x50 -> {
        val rel = fetchSignedByte()
        if (!getCarry()) pc = (pc + rel) and 0xFFFF
        instrCycles = 2
      }
      // ANL direct, A / #data
      0x52 -> {
        val dir = fetchByte()
        writeDirect(dir, readDirect(dir, readLatch = true) and readAcc())
      }
      0x53 -> {
        val dir = fetchByte()
        val imm = fetchByte()
        writeDirect(dir, readDirect(dir, readLatch = true) and imm)
        instrCycles = 2
      }
      // ANL A, ...
      0x54 -> writeAcc(readAcc() and fetchByte())
      0x55 -> writeAcc(readAcc() and readDirect(fetchByte()))
      0x56, 0x57 -> writeAcc(readAcc() and ram[readReg(opcode and 0x01)])
      in 0x58..0x5F -> writeAcc(readAcc() and readReg(opcode and 0x07))
      // JZ rel
      0x60 -> {
        val rel = fetchSignedByte()
        if (readAcc() == 0) pc = (pc + rel) and 0xFFFF
        instrCycles = 2
      }
      // XRL direct, A / #data
      0x62 -> {
        val dir = fetchByte()
        writeDirect(dir, readDirect(dir, readLatch = true) xor readAcc())
      }
      0x63 -> {
        val dir = fetchByte()
        val imm = fetchByte()
        writeDirect(dir, readDirect(dir, readLatch = true) xor imm)
        instrCycles = 2
      }
      // XRL A, ...
      0x64 -> writeAcc(readAcc() xor fetchByte())
      0x65 -> writeAcc(readAcc() xor readDirect(fetchByte()))
      0x66, 0x67 -> writeAcc(readAcc() xor ram[readReg(opcode and 0x01)])
      in 0x68..0x6F -> writeAcc(readAcc() xor readReg(opcode and 0x07))
      // JNZ rel
      0x70 -> {
        val rel = fetchSignedByte()
        if (readAcc() != 0) pc = (pc + rel) and 0xFFFF
        instrCycles = 2
      }
      // ORL C, bit
      0x72 -> {
        val bit = fetchByte()
        setCarry(getCarry() || readBit(bit))
        instrCycles = 2
      }
      // JMP @A+DPTR
      0x73 -> {
        val dptr = (readSfrRaw(SFR_DPH) shl 8) or readSfrRaw(SFR_DPL)
        pc = (readAcc() + dptr) and 0xFFFF
        instrCycles = 2
      }
      // MOV A, #data
      0x74 -> writeAcc(fetchByte())
      // MOV direct, #data
      0x75 -> {
        val dir = fetchByte()
        val imm = fetchByte()
        writeDirect(dir, imm)
        instrCycles = 2
      }
      // MOV @Ri, #data
      0x76, 0x77 -> writeRam(readReg(opcode and 0x01), fetchByte())
      // MOV Rn, #data
      in 0x78..0x7F -> writeReg(opcode and 0x07, fetchByte())
      // SJMP rel
      0x80 -> {
        val rel = fetchSignedByte()
        val nextPc = (pc + rel) and 0xFFFF
        pc = nextPc
        instrCycles = 2
        if (nextPc == startPc) {
          halted = true
        }
      }
      // ANL C, bit
      0x82 -> {
        val bit = fetchByte()
        setCarry(getCarry() && readBit(bit))
        instrCycles = 2
      }
      // MOVC A, @A+PC
      0x83 -> {
        val addr = (readAcc() + pc) and 0xFFFF
        writeAcc(readCodeByte(addr))
        instrCycles = 2
      }
      // DIV AB
      0x84 -> {
        val a = readAcc()
        val b = readSfrRaw(SFR_B)
        setCarry(false)
        if (b == 0) {
          setOverflow(true)
        } else {
          setOverflow(false)
          writeAcc(a / b)
          writeSfr(SFR_B, a % b)
        }
        instrCycles = 4
      }
      // MOV dst, src (85 src dst)
      0x85 -> {
        val src = fetchByte()
        val dst = fetchByte()
        writeDirect(dst, readDirect(src))
        instrCycles = 2
      }
      // MOV direct, @Ri
      0x86, 0x87 -> {
        val dir = fetchByte()
        writeDirect(dir, ram[readReg(opcode and 0x01)])
        instrCycles = 2
      }
      // MOV direct, Rn
      in 0x88..0x8F -> {
        val dir = fetchByte()
        writeDirect(dir, readReg(opcode and 0x07))
        instrCycles = 2
      }
      // MOV DPTR, #data16
      0x90 -> {
        val hi = fetchByte()
        val lo = fetchByte()
        writeSfr(SFR_DPH, hi)
        writeSfr(SFR_DPL, lo)
        modifiedRegisters.add("DPTR")
        instrCycles = 2
      }
      // MOV bit, C
      0x92 -> {
        val bit = fetchByte()
        writeBit(bit, getCarry())
        instrCycles = 2
      }
      // MOVC A, @A+DPTR
      0x93 -> {
        val dptr = (readSfrRaw(SFR_DPH) shl 8) or readSfrRaw(SFR_DPL)
        val addr = (readAcc() + dptr) and 0xFFFF
        writeAcc(readCodeByte(addr))
        instrCycles = 2
      }
      // SUBB A, ...
      0x94 -> subbAcc(fetchByte())
      0x95 -> subbAcc(readDirect(fetchByte()))
      0x96, 0x97 -> subbAcc(ram[readReg(opcode and 0x01)])
      in 0x98..0x9F -> subbAcc(readReg(opcode and 0x07))
      // ORL C, /bit
      0xA0 -> {
        val bit = fetchByte()
        setCarry(getCarry() || !readBit(bit))
        instrCycles = 2
      }
      // MOV C, bit
      0xA2 -> {
        setCarry(readBit(fetchByte()))
      }
      // INC DPTR
      0xA3 -> {
        val dptr = (((readSfrRaw(SFR_DPH) shl 8) or readSfrRaw(SFR_DPL)) + 1) and 0xFFFF
        writeSfr(SFR_DPH, (dptr shr 8) and 0xFF)
        writeSfr(SFR_DPL, dptr and 0xFF)
        modifiedRegisters.add("DPTR")
        instrCycles = 2
      }
      // MUL AB
      0xA4 -> {
        val prod = readAcc() * readSfrRaw(SFR_B)
        setCarry(false)
        setOverflow(prod > 255)
        writeAcc(prod and 0xFF)
        writeSfr(SFR_B, (prod shr 8) and 0xFF)
        instrCycles = 4
      }
      // MOV @Ri, direct
      0xA6, 0xA7 -> {
        val dir = fetchByte()
        writeRam(readReg(opcode and 0x01), readDirect(dir))
        instrCycles = 2
      }
      // MOV Rn, direct
      in 0xA8..0xAF -> {
        val dir = fetchByte()
        writeReg(opcode and 0x07, readDirect(dir))
        instrCycles = 2
      }
      // ANL C, /bit
      0xB0 -> {
        val bit = fetchByte()
        setCarry(getCarry() && !readBit(bit))
        instrCycles = 2
      }
      // CPL bit
      0xB2 -> {
        val bit = fetchByte()
        writeBit(bit, !readBit(bit, readLatch = true))
      }
      // CPL C
      0xB3 -> setCarry(!getCarry())
      // CJNE A, #data, rel
      0xB4 -> cjne(readAcc(), fetchByte(), fetchSignedByte())
      // CJNE A, direct, rel
      0xB5 -> cjne(readAcc(), readDirect(fetchByte()), fetchSignedByte())
      // CJNE @Ri, #data, rel
      0xB6, 0xB7 -> cjne(ram[readReg(opcode and 0x01)], fetchByte(), fetchSignedByte())
      // CJNE Rn, #data, rel
      in 0xB8..0xBF -> cjne(readReg(opcode and 0x07), fetchByte(), fetchSignedByte())
      // PUSH direct
      0xC0 -> {
        val dir = fetchByte()
        pushByte(readDirect(dir))
        instrCycles = 2
      }
      // CLR bit
      0xC2 -> writeBit(fetchByte(), false)
      // CLR C
      0xC3 -> setCarry(false)
      // SWAP A
      0xC4 -> {
        val a = readAcc()
        writeAcc(((a and 0x0F) shl 4) or ((a shr 4) and 0x0F))
      }
      // XCH A, ...
      0xC5 -> {
        val dir = fetchByte()
        val tmp = readAcc()
        writeAcc(readDirect(dir))
        writeDirect(dir, tmp)
      }
      0xC6, 0xC7 -> {
        val addr = readReg(opcode and 0x01)
        val tmp = readAcc()
        writeAcc(ram[addr])
        writeRam(addr, tmp)
      }
      in 0xC8..0xCF -> {
        val r = opcode and 0x07
        val tmp = readAcc()
        writeAcc(readReg(r))
        writeReg(r, tmp)
      }
      // POP direct
      0xD0 -> {
        val dir = fetchByte()
        writeDirect(dir, popByte())
        instrCycles = 2
      }
      // SETB bit
      0xD2 -> writeBit(fetchByte(), true)
      // SETB C
      0xD3 -> setCarry(true)
      // DA A
      0xD4 -> {
        var a = readAcc()
        if ((a and 0x0F) > 9 || getAuxCarry()) {
          val sum = a + 6
          if (sum > 0xFF) setCarry(true)
          a = sum and 0xFF
        }
        if (((a shr 4) and 0x0F) > 9 || getCarry()) {
          val sum = a + 0x60
          if (sum > 0xFF) setCarry(true)
          a = sum and 0xFF
        }
        writeAcc(a)
      }
      // DJNZ direct, rel
      0xD5 -> {
        val dir = fetchByte()
        val rel = fetchSignedByte()
        val next = (readDirect(dir, readLatch = true) - 1) and 0xFF
        writeDirect(dir, next)
        if (next != 0) pc = (pc + rel) and 0xFFFF
        instrCycles = 2
      }
      // XCHD A, @Ri
      0xD6, 0xD7 -> {
        val addr = readReg(opcode and 0x01)
        val a = readAcc()
        val m = ram[addr]
        writeAcc((a and 0xF0) or (m and 0x0F))
        writeRam(addr, (m and 0xF0) or (a and 0x0F))
      }
      // DJNZ Rn, rel
      in 0xD8..0xDF -> {
        val r = opcode and 0x07
        val rel = fetchSignedByte()
        val next = (readReg(r) - 1) and 0xFF
        writeReg(r, next)
        if (next != 0) pc = (pc + rel) and 0xFFFF
        instrCycles = 2
      }
      // MOVX A, @DPTR
      0xE0 -> {
        val dptr = ((readSfrRaw(SFR_DPH) shl 8) or readSfrRaw(SFR_DPL)) and 0xFFFF
        writeAcc(xram[dptr] and 0xFF)
        instrCycles = 2
      }
      // MOVX A, @Ri (high address on P2)
      0xE2, 0xE3 -> {
        val addr = ((readSfrRaw(SFR_P2) shl 8) or readReg(opcode and 0x01)) and 0xFFFF
        writeAcc(xram[addr] and 0xFF)
        instrCycles = 2
      }
      // CLR A
      0xE4 -> writeAcc(0)
      // MOV A, ...
      0xE5 -> writeAcc(readDirect(fetchByte()))
      0xE6, 0xE7 -> writeAcc(ram[readReg(opcode and 0x01)])
      in 0xE8..0xEF -> writeAcc(readReg(opcode and 0x07))
      // MOVX @DPTR, A
      0xF0 -> {
        val dptr = ((readSfrRaw(SFR_DPH) shl 8) or readSfrRaw(SFR_DPL)) and 0xFFFF
        xram[dptr] = readAcc()
        modifiedXram.add(dptr)
        instrCycles = 2
      }
      // MOVX @Ri, A (high address on P2)
      0xF2, 0xF3 -> {
        val addr = ((readSfrRaw(SFR_P2) shl 8) or readReg(opcode and 0x01)) and 0xFFFF
        xram[addr] = readAcc()
        modifiedXram.add(addr)
        instrCycles = 2
      }
      // CPL A
      0xF4 -> writeAcc(readAcc() xor 0xFF)
      // MOV direct, A
      0xF5 -> writeDirect(fetchByte(), readAcc())
      // MOV @Ri, A
      0xF6, 0xF7 -> writeRam(readReg(opcode and 0x01), readAcc())
      // MOV Rn, A
      in 0xF8..0xFF -> writeReg(opcode and 0x07, readAcc())
      else -> {
        halted = true
        faultMessage = "Unimplemented opcode 0x${opcode.toString(16).uppercase().padStart(2, '0')}"
        return false
      }
    }

    cycles += instrCycles
    tickTimers(instrCycles)
    if (pwmHistory.size >= 64) pwmHistory.removeFirst()
    pwmHistory.addLast((readSfrRaw(SFR_P1) and 0x01) != 0)
    return !halted
  }

  private fun readCodeByte(addr: Int): Int {
    val a = addr and 0xFFFF
    return if (eaPinHigh && a < 0x1000) {
      intRom[a].toInt() and 0xFF
    } else {
      extRom[a].toInt() and 0xFF
    }
  }

  private fun fetchByte(): Int {
    val b = readCodeByte(pc)
    pc = (pc + 1) and 0xFFFF
    return b
  }

  private fun fetchSignedByte(): Int {
    val b = fetchByte()
    return if (b >= 128) b - 256 else b
  }

  private fun readSfrRaw(addr: Int): Int = sfr[(addr - 0x80) and 0x7F] and 0xFF

  private fun writeSfrRaw(addr: Int, value: Int) {
    sfr[(addr - 0x80) and 0x7F] = value and 0xFF
  }

  private fun readAcc(): Int = readSfrRaw(SFR_ACC)

  private fun writeAcc(value: Int) {
    val v = value and 0xFF
    writeSfrRaw(SFR_ACC, v)
    modifiedRegisters.add("A")
    updateParity(v)
  }

  private fun updateParity(accVal: Int) {
    val ones = Integer.bitCount(accVal and 0xFF)
    val psw = readSfrRaw(SFR_PSW)
    val updated = if (ones % 2 != 0) psw or 0x01 else psw and 0xFE
    writeSfrRaw(SFR_PSW, updated)
  }

  private fun getCarry(): Boolean = (readSfrRaw(SFR_PSW) and 0x80) != 0
  private fun getAuxCarry(): Boolean = (readSfrRaw(SFR_PSW) and 0x40) != 0

  private fun setCarry(on: Boolean) {
    val psw = readSfrRaw(SFR_PSW)
    writeSfrRaw(SFR_PSW, if (on) psw or 0x80 else psw and 0x7F)
    modifiedRegisters.add("PSW")
  }

  private fun setAuxCarry(on: Boolean) {
    val psw = readSfrRaw(SFR_PSW)
    writeSfrRaw(SFR_PSW, if (on) psw or 0x40 else psw and 0xBF)
    modifiedRegisters.add("PSW")
  }

  private fun setOverflow(on: Boolean) {
    val psw = readSfrRaw(SFR_PSW)
    writeSfrRaw(SFR_PSW, if (on) psw or 0x04 else psw and 0xFB)
    modifiedRegisters.add("PSW")
  }

  private fun regOffset(): Int = ((readSfrRaw(SFR_PSW) shr 3) and 0x03) * 8

  private fun readReg(r: Int): Int = ram[regOffset() + (r and 0x07)] and 0xFF

  private fun writeReg(r: Int, value: Int) {
    val addr = regOffset() + (r and 0x07)
    writeRam(addr, value)
    modifiedRegisters.add("R${r and 0x07}")
  }

  private fun writeRam(addr: Int, value: Int) {
    val a = addr and 0xFF
    ram[a] = value and 0xFF
    if (a < 128) modifiedRam.add(a)
  }

  private fun readDirect(addr: Int, readLatch: Boolean = false): Int {
    val a = addr and 0xFF
    if (a < 0x80) return ram[a] and 0xFF
    val raw = readSfrRaw(a)
    if (readLatch) return raw
    return when (a) {
      SFR_P0 -> raw and externalP0Input
      SFR_P1 -> readP1Pins()
      SFR_P3 -> raw and externalP3Input
      else -> raw
    }
  }

  private fun writeDirect(addr: Int, value: Int) {
    val a = addr and 0xFF
    if (a < 0x80) {
      writeRam(a, value)
    } else {
      writeSfr(a, value)
    }
  }

  private fun updateStepperState(p1Value: Int) {
    val nibble = p1Value and 0x0F
    val angle = when (nibble) {
      0x01 -> 0f
      0x03 -> 45f
      0x02 -> 90f
      0x06 -> 135f
      0x04 -> 180f
      0x0C -> 225f
      0x08 -> 270f
      0x09 -> 315f
      else -> null
    }
    if (angle != null && nibble != lastStepperNibble) {
      if (lastStepperNibble != -1) {
        stepperSteps += 1
      }
      lastStepperNibble = nibble
      stepperAngleDeg = angle
    }
  }

  private fun writeSfr(addr: Int, value: Int) {
    val v = value and 0xFF
    writeSfrRaw(addr, v)
    when (addr) {
      SFR_ACC -> {
        modifiedRegisters.add("A")
        updateParity(v)
      }
      SFR_B -> modifiedRegisters.add("B")
      SFR_SP -> modifiedRegisters.add("SP")
      SFR_PSW -> modifiedRegisters.add("PSW")
      SFR_DPL, SFR_DPH -> modifiedRegisters.add("DPTR")
      SFR_P0 -> modifiedRegisters.add("P0")
      SFR_P1 -> {
        modifiedRegisters.add("P1")
        updateStepperState(v)
      }
      SFR_P2 -> modifiedRegisters.add("P2")
      SFR_P3 -> modifiedRegisters.add("P3")
      SFR_SBUF -> {
        serialLog.add(SerialByte(v, cycles))
        // Immediately mark TI (bit 1 of SCON) so polling loops JNB TI, $ work cleanly
        writeSfrRaw(SFR_SCON, readSfrRaw(SFR_SCON) or 0x02)
      }
    }
  }

  private fun readBit(bitAddr: Int, readLatch: Boolean = false): Boolean {
    val b = bitAddr and 0xFF
    return if (b < 0x80) {
      val byteAddr = 0x20 + (b shr 3)
      val bitMask = 1 shl (b and 0x07)
      (ram[byteAddr] and bitMask) != 0
    } else {
      val sfrAddr = b and 0xF8
      val bitMask = 1 shl (b and 0x07)
      (readDirect(sfrAddr, readLatch) and bitMask) != 0
    }
  }

  private fun writeBit(bitAddr: Int, value: Boolean) {
    val b = bitAddr and 0xFF
    if (b < 0x80) {
      val byteAddr = 0x20 + (b shr 3)
      val bitMask = 1 shl (b and 0x07)
      val cur = ram[byteAddr]
      writeRam(byteAddr, if (value) cur or bitMask else cur and bitMask.inv())
    } else {
      val sfrAddr = b and 0xF8
      val bitMask = 1 shl (b and 0x07)
      val cur = readSfrRaw(sfrAddr)
      writeSfr(sfrAddr, if (value) cur or bitMask else cur and bitMask.inv())
    }
  }

  private fun pushByte(value: Int) {
    val nextSp = (readSfrRaw(SFR_SP) + 1) and 0xFF
    writeSfr(SFR_SP, nextSp)
    writeRam(nextSp, value and 0xFF)
  }

  private fun popByte(): Int {
    val sp = readSfrRaw(SFR_SP)
    val value = ram[sp] and 0xFF
    writeSfr(SFR_SP, (sp - 1) and 0xFF)
    return value
  }

  private fun push16(value: Int) {
    pushByte(value and 0xFF)
    pushByte((value shr 8) and 0xFF)
  }

  private fun pop16(): Int {
    val hi = popByte()
    val lo = popByte()
    return ((hi shl 8) or lo) and 0xFFFF
  }

  private fun addAcc(operand: Int, withCarry: Boolean) {
    val a = readAcc()
    val op = operand and 0xFF
    val c = if (withCarry && getCarry()) 1 else 0
    val sum = a + op + c
    val ac = ((a and 0x0F) + (op and 0x0F) + c) > 0x0F
    val c7 = sum > 0xFF
    val c6 = ((a and 0x7F) + (op and 0x7F) + c) > 0x7F
    setCarry(c7)
    setAuxCarry(ac)
    setOverflow(c7 != c6)
    writeAcc(sum and 0xFF)
  }

  private fun subbAcc(operand: Int) {
    val a = readAcc()
    val op = operand and 0xFF
    val c = if (getCarry()) 1 else 0
    val diff = a - op - c
    val ac = (a and 0x0F) < ((op and 0x0F) + c)
    val c7 = diff < 0
    val c6 = (a and 0x7F) < ((op and 0x7F) + c)
    setCarry(c7)
    setAuxCarry(ac)
    setOverflow(c7 != c6)
    writeAcc(diff and 0xFF)
  }

  private fun cjne(lhs: Int, rhs: Int, rel: Int) {
    val l = lhs and 0xFF
    val r = rhs and 0xFF
    setCarry(l < r)
    if (l != r) {
      pc = (pc + rel) and 0xFFFF
    }
    cycles += 1 // 2 total with base 1
  }

  private fun tickTimers(machineCycles: Int) {
    val tcon = readSfrRaw(SFR_TCON)
    val tmod = readSfrRaw(SFR_TMOD)
    // Timer 0 running if TR0 (bit 4) is set
    if ((tcon and 0x10) != 0) {
      val mode0 = tmod and 0x03
      when (mode0) {
        1 -> { // 16-bit timer
          val total = ((readSfrRaw(SFR_TH0) shl 8) or readSfrRaw(SFR_TL0)) + machineCycles
          if (total > 0xFFFF) {
            writeSfrRaw(SFR_TCON, readSfrRaw(SFR_TCON) or 0x20) // TF0
          }
          writeSfrRaw(SFR_TH0, (total shr 8) and 0xFF)
          writeSfrRaw(SFR_TL0, total and 0xFF)
        }
        2 -> { // 8-bit auto-reload
          var tl0 = readSfrRaw(SFR_TL0) + machineCycles
          if (tl0 > 0xFF) {
            tl0 = readSfrRaw(SFR_TH0)
            writeSfrRaw(SFR_TCON, readSfrRaw(SFR_TCON) or 0x20) // TF0
          }
          writeSfrRaw(SFR_TL0, tl0 and 0xFF)
        }
        else -> {
          val total = ((readSfrRaw(SFR_TH0) shl 8) or readSfrRaw(SFR_TL0)) + machineCycles
          writeSfrRaw(SFR_TH0, (total shr 8) and 0xFF)
          writeSfrRaw(SFR_TL0, total and 0xFF)
        }
      }
    }
    // Timer 1 running if TR1 (bit 6) is set
    if ((tcon and 0x40) != 0) {
      val mode1 = (tmod shr 4) and 0x03
      if (mode1 == 2) {
        var tl1 = readSfrRaw(SFR_TL1) + machineCycles
        if (tl1 > 0xFF) {
          tl1 = readSfrRaw(SFR_TH1)
          writeSfrRaw(SFR_TCON, readSfrRaw(SFR_TCON) or 0x80) // TF1
        }
        writeSfrRaw(SFR_TL1, tl1 and 0xFF)
      } else {
        val total = ((readSfrRaw(SFR_TH1) shl 8) or readSfrRaw(SFR_TL1)) + machineCycles
        if (total > 0xFFFF) {
          writeSfrRaw(SFR_TCON, readSfrRaw(SFR_TCON) or 0x80) // TF1
        }
        writeSfrRaw(SFR_TH1, (total shr 8) and 0xFF)
        writeSfrRaw(SFR_TL1, total and 0xFF)
      }
    }
  }
}
