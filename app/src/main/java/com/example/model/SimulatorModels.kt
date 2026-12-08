package com.example.model

enum class NumberRadix(val label: String) {
  HEX("HEX"),
  DEC("DEC"),
  BIN("BIN"),
}

enum class SimulationSpeed(val label: String, val delayMs: Long) {
  SLOW("2 Hz", 500L),
  MEDIUM("8 Hz", 125L),
  FAST("25 Hz", 40L),
  TURBO("Max", 10L),
}

enum class ExecutionStatus {
  IDLE,
  ASSEMBLED,
  RUNNING,
  PAUSED,
  HALTED,
  ERROR,
}

enum class MemorySpace(val label: String, val is16BitAddress: Boolean) {
  INT_RAM("Int RAM", false),
  EXT_RAM("Ext RAM", true),
  INT_ROM("Int ROM", true),
  EXT_ROM("Ext ROM", true),
}

data class SerialByte(
  val value: Int,
  val cycle: Long,
) {
  val charDisplay: String
    get() = if (value in 32..126) value.toChar().toString()
    else when (value) {
      10 -> "\\n"
      13 -> "\\r"
      9 -> "\\t"
      else -> "."
    }
}

data class AssemblyError(
  val lineNumber: Int,
  val message: String,
  val sourceLine: String = "",
)

data class AssemblyResult(
  val success: Boolean,
  val rom: ByteArray = ByteArray(65536),
  val addressToLine: Map<Int, Int> = emptyMap(),
  val lineToAddress: Map<Int, Int> = emptyMap(),
  val symbols: Map<String, Int> = emptyMap(),
  val errors: List<AssemblyError> = emptyList(),
  val programSizeBytes: Int = 0,
  val maxLoadedAddress: Int = 0,
  val hexListing: List<HexLineItem> = emptyList(),
)

data class HexLineItem(
  val address: Int,
  val bytes: List<Int>,
  val lineNumber: Int,
  val sourceText: String,
)

data class CpuSnapshot(
  val pc: Int = 0x0000,
  val sp: Int = 0x07,
  val acc: Int = 0x00,
  val b: Int = 0x00,
  val dptr: Int = 0x0000,
  val psw: Int = 0x00,
  val cycles: Long = 0L,
  val p0: Int = 0xFF,
  val p1: Int = 0xFF,
  val p2: Int = 0xFF,
  val p3: Int = 0xFF,
  val tcon: Int = 0x00,
  val tmod: Int = 0x00,
  val tl0: Int = 0x00,
  val th0: Int = 0x00,
  val tl1: Int = 0x00,
  val th1: Int = 0x00,
  val scon: Int = 0x00,
  val sbuf: Int = 0x00,
  val ie: Int = 0x00,
  val internalRam: List<Int> = List(128) { 0 },
  val xramPageBase: Int = 0x0000,
  val xramPageBytes: List<Int> = List(128) { 0 },
  val intRomPageBase: Int = 0x0000,
  val intRomPageBytes: List<Int> = List(128) { 0 },
  val extRomPageBase: Int = 0x1000,
  val extRomPageBytes: List<Int> = List(128) { 0 },
  val eaPinHigh: Boolean = true,
  val activeBankIndex: Int = 0,
  val registerBank: List<Int> = List(8) { 0 },
  val halted: Boolean = false,
  val faultMessage: String? = null,
  val serialOutput: List<SerialByte> = emptyList(),
  val lastModifiedRegisters: Set<String> = emptySet(),
  val lastModifiedRamAddresses: Set<Int> = emptySet(),
  val lastModifiedXramAddresses: Set<Int> = emptySet(),
  val externalP0Input: Int = 0xFF,
  val externalP3Input: Int = 0xFF,
  val activeKeypadKey: Pair<Int, Int>? = null,
  val pwmWaveform: List<Boolean> = emptyList(),
  val stepperAngleDeg: Float = 0f,
  val stepperSteps: Int = 0,
  val adcInputByte: Int = 0x80,
) {
  val cy: Boolean get() = (psw and 0x80) != 0
  val ac: Boolean get() = (psw and 0x40) != 0
  val f0: Boolean get() = (psw and 0x20) != 0
  val rs1: Boolean get() = (psw and 0x10) != 0
  val rs0: Boolean get() = (psw and 0x08) != 0
  val ov: Boolean get() = (psw and 0x04) != 0
  val p: Boolean get() = (psw and 0x01) != 0

  val dph: Int get() = (dptr shr 8) and 0xFF
  val dpl: Int get() = dptr and 0xFF
}

data class ProgramSample(
  val id: String,
  val title: String,
  val category: String,
  val subtitle: String,
  val recommendedSpeed: SimulationSpeed,
  val code: String,
)

data class IsaInstructionDoc(
  val mnemonic: String,
  val category: String,
  val syntax: String,
  val bytes: String,
  val cycles: String,
  val flags: String,
  val summary: String,
  val example: String,
)
