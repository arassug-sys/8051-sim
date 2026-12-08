package com.example.engine

import com.example.model.AssemblyError
import com.example.model.AssemblyResult
import com.example.model.HexLineItem

/**
 * Two-pass Intel 8051 Assembler supporting standard directives (ORG, EQU, DB, END),
 * labels, symbolic SFR/bit names, immediate/direct/indirect/indexed addressing,
 * and the complete 8051 instruction set.
 */
object Assembler8051 {

  private val sfrMap = mapOf(
    "P0" to 0x80,
    "SP" to 0x81,
    "DPL" to 0x82,
    "DPH" to 0x83,
    "PCON" to 0x87,
    "TCON" to 0x88,
    "TMOD" to 0x89,
    "TL0" to 0x8A,
    "TL1" to 0x8B,
    "TH0" to 0x8C,
    "TH1" to 0x8D,
    "P1" to 0x90,
    "SCON" to 0x98,
    "SBUF" to 0x99,
    "P2" to 0xA0,
    "IE" to 0xA8,
    "P3" to 0xB0,
    "IP" to 0xB8,
    "PSW" to 0xD0,
    "ACC" to 0xE0,
    "A" to 0xE0,
    "B" to 0xF0,
  )

  private val bitMap = buildMap {
    // PSW bits (D0H)
    put("P", 0xD0)
    put("OV", 0xD2)
    put("RS0", 0xD3)
    put("RS1", 0xD4)
    put("F0", 0xD5)
    put("AC", 0xD6)
    put("CY", 0xD7)
    put("C", 0xD7)
    // TCON bits (88H)
    put("IT0", 0x88)
    put("IE0", 0x89)
    put("IT1", 0x8A)
    put("IE1", 0x8B)
    put("TR0", 0x8C)
    put("TF0", 0x8D)
    put("TR1", 0x8E)
    put("TF1", 0x8F)
    // SCON bits (98H)
    put("RI", 0x98)
    put("TI", 0x99)
    put("RB8", 0x9A)
    put("TB8", 0x9B)
    put("REN", 0x9C)
    put("SM2", 0x9D)
    put("SM1", 0x9E)
    put("SM0", 0x9F)
    // IE bits (A8H)
    put("EX0", 0xA8)
    put("ET0", 0xA9)
    put("EX1", 0xAA)
    put("ET1", 0xAB)
    put("ES", 0xAC)
    put("EA", 0xAF)
    // Port & ACC/B/PSW/TCON/SCON/IE/IP bit-dot notation
    val bitAddressableSfrs = listOf(
      "P0" to 0x80,
      "TCON" to 0x88,
      "P1" to 0x90,
      "SCON" to 0x98,
      "P2" to 0xA0,
      "IE" to 0xA8,
      "P3" to 0xB0,
      "IP" to 0xB8,
      "PSW" to 0xD0,
      "ACC" to 0xE0,
      "A" to 0xE0,
      "B" to 0xF0,
    )
    for ((name, base) in bitAddressableSfrs) {
      for (bit in 0..7) {
        put("$name.$bit", base + bit)
      }
    }
  }

  private data class ParsedLine(
    val lineNumber: Int,
    val rawLine: String,
    val label: String?,
    val mnemonic: String?,
    val operandsRaw: String,
    val operands: List<String>,
  )

  fun assemble(source: String): AssemblyResult {
    val rom = ByteArray(65536)
    val lines = source.lines()
    val parsed = mutableListOf<ParsedLine>()
    val errors = mutableListOf<AssemblyError>()
    val symbols = HashMap<String, Int>()
    val equSymbols = HashMap<String, String>()

    // Pre-parse lines
    for ((idx, raw) in lines.withIndex()) {
      val lineNum = idx + 1
      val stripped = stripComment(raw).trim()
      if (stripped.isEmpty()) continue

      var rest = stripped
      var label: String? = null
      val colonIdx = findColonOutsideQuotes(rest)
      if (colonIdx > 0) {
        label = rest.substring(0, colonIdx).trim().uppercase()
        if (!isValidIdentifier(label)) {
          errors.add(AssemblyError(lineNum, "Invalid label '$label'", raw))
          continue
        }
        rest = rest.substring(colonIdx + 1).trim()
      }

      if (rest.isEmpty()) {
        parsed.add(ParsedLine(lineNum, raw, label, null, "", emptyList()))
        continue
      }

      // Check for EQU form: NAME EQU VALUE
      val parts = rest.split(Regex("\\s+"), limit = 3)
      if (parts.size >= 3 && parts[1].equals("EQU", ignoreCase = true)) {
        val symName = parts[0].uppercase()
        if (!isValidIdentifier(symName)) {
          errors.add(AssemblyError(lineNum, "Invalid EQU symbol '$symName'", raw))
        } else {
          equSymbols[symName] = parts[2].trim()
        }
        continue
      }

      val splitOp = rest.split(Regex("\\s+"), limit = 2)
      val mnemonic = splitOp[0].uppercase()
      val operandsRaw = if (splitOp.size > 1) splitOp[1].trim() else ""
      val operands = splitOperands(operandsRaw)
      parsed.add(ParsedLine(lineNum, raw, label, mnemonic, operandsRaw, operands))
    }

    if (errors.isNotEmpty()) {
      return AssemblyResult(success = false, errors = errors)
    }

    // Resolve EQU symbols (multi-pass for chained EQUs)
    repeat(3) {
      for ((name, expr) in equSymbols) {
        val resolved = evaluateExpression(expr, 0, symbols)
        if (resolved != null) {
          symbols[name] = resolved
        }
      }
    }

    // Pass 1: Assign addresses to labels and compute instruction sizes
    var pc = 0
    for (line in parsed) {
      if (line.label != null) {
        if (symbols.containsKey(line.label)) {
          errors.add(AssemblyError(line.lineNumber, "Duplicate label '${line.label}'", line.rawLine))
        } else {
          symbols[line.label] = pc
        }
      }
      val mnem = line.mnemonic ?: continue
      when (mnem) {
        "ORG" -> {
          val addr = line.operands.firstOrNull()?.let { evaluateExpression(it, pc, symbols) }
          if (addr == null || addr < 0 || addr >= rom.size) {
            errors.add(AssemblyError(line.lineNumber, "Invalid ORG address", line.rawLine))
          } else {
            pc = addr
          }
        }
        "END" -> break
        "DB" -> {
          val count = countDbBytes(line.operandsRaw)
          if (count < 0) {
            errors.add(AssemblyError(line.lineNumber, "Invalid DB directive syntax", line.rawLine))
          } else {
            pc += count
          }
        }
        else -> {
          val size = estimateInstructionSize(mnem, line.operands)
          if (size <= 0) {
            errors.add(
              AssemblyError(
                line.lineNumber,
                "Unsupported instruction or operand format: $mnem ${line.operandsRaw}".trim(),
                line.rawLine,
              )
            )
          } else {
            pc += size
          }
        }
      }
    }

    if (errors.isNotEmpty()) {
      return AssemblyResult(success = false, errors = errors)
    }

    // Pass 2: Emit machine code
    pc = 0
    var maxAddr = 0
    var totalBytes = 0
    val addrToLine = HashMap<Int, Int>()
    val lineToAddr = HashMap<Int, Int>()
    val hexListing = mutableListOf<HexLineItem>()

    for (line in parsed) {
      val mnem = line.mnemonic ?: continue
      when (mnem) {
        "ORG" -> {
          pc = evaluateExpression(line.operands.first(), pc, symbols) ?: 0
        }
        "END" -> break
        "DB" -> {
          val bytes = encodeDb(line.operandsRaw, pc, symbols)
          if (bytes == null) {
            errors.add(AssemblyError(line.lineNumber, "Unable to evaluate DB values", line.rawLine))
          } else if (pc + bytes.size > rom.size) {
            errors.add(AssemblyError(line.lineNumber, "ROM overflow (>64KB)", line.rawLine))
          } else {
            lineToAddr[line.lineNumber] = pc
            for ((offset, b) in bytes.withIndex()) {
              rom[pc + offset] = b.toByte()
            }
            hexListing.add(HexLineItem(pc, bytes, line.lineNumber, line.rawLine.trim()))
            pc += bytes.size
            totalBytes += bytes.size
            if (pc > maxAddr) maxAddr = pc
          }
        }
        else -> {
          val encoded = encodeInstruction(mnem, line.operands, pc, symbols)
          if (encoded == null) {
            errors.add(
              AssemblyError(
                line.lineNumber,
                "Encoding error for '$mnem ${line.operandsRaw}'. Check operand or branch range.",
                line.rawLine,
              )
            )
          } else if (pc + encoded.size > rom.size) {
            errors.add(AssemblyError(line.lineNumber, "Program exceeds 64KB ROM limit", line.rawLine))
          } else {
            addrToLine[pc] = line.lineNumber
            lineToAddr[line.lineNumber] = pc
            for ((offset, b) in encoded.withIndex()) {
              rom[pc + offset] = b.toByte()
            }
            hexListing.add(HexLineItem(pc, encoded, line.lineNumber, line.rawLine.trim()))
            pc += encoded.size
            totalBytes += encoded.size
            if (pc > maxAddr) maxAddr = pc
          }
        }
      }
    }

    return if (errors.isEmpty()) {
      AssemblyResult(
        success = true,
        rom = rom,
        addressToLine = addrToLine,
        lineToAddress = lineToAddr,
        symbols = symbols,
        programSizeBytes = totalBytes,
        maxLoadedAddress = maxAddr,
        hexListing = hexListing,
      )
    } else {
      AssemblyResult(success = false, errors = errors)
    }
  }

  private fun stripComment(line: String): String {
    var inSingle = false
    var inDouble = false
    for (i in line.indices) {
      when (line[i]) {
        '\'' -> if (!inDouble) inSingle = !inSingle
        '"' -> if (!inSingle) inDouble = !inDouble
        ';' -> if (!inSingle && !inDouble) return line.substring(0, i)
      }
    }
    return line
  }

  private fun findColonOutsideQuotes(text: String): Int {
    var inSingle = false
    var inDouble = false
    for (i in text.indices) {
      when (text[i]) {
        '\'' -> if (!inDouble) inSingle = !inSingle
        '"' -> if (!inSingle) inDouble = !inDouble
        ':' -> if (!inSingle && !inDouble) return i
      }
    }
    return -1
  }

  private fun splitOperands(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    val result = mutableListOf<String>()
    val current = StringBuilder()
    var inSingle = false
    var inDouble = false
    for (ch in raw) {
      when (ch) {
        '\'' -> {
          if (!inDouble) inSingle = !inSingle
          current.append(ch)
        }
        '"' -> {
          if (!inSingle) inDouble = !inDouble
          current.append(ch)
        }
        ',' -> {
          if (!inSingle && !inDouble) {
            result.add(current.toString().trim())
            current.clear()
          } else {
            current.append(ch)
          }
        }
        else -> current.append(ch)
      }
    }
    if (current.isNotEmpty()) {
      result.add(current.toString().trim())
    }
    return result
  }

  private fun isValidIdentifier(name: String): Boolean {
    return name.matches(Regex("[A-Z_][A-Z0-9_]*"))
  }

  private fun parseRegIndex(op: String): Int? {
    val u = op.uppercase().trim()
    return if (u.length == 2 && u[0] == 'R' && u[1] in '0'..'7') u[1] - '0' else null
  }

  private fun parseIndirectReg(op: String): Int? {
    val u = op.uppercase().trim()
    return when (u) {
      "@R0" -> 0
      "@R1" -> 1
      else -> null
    }
  }

  private fun isAcc(op: String): Boolean = op.trim().equals("A", ignoreCase = true)
  private fun isCarry(op: String): Boolean = op.trim().equals("C", ignoreCase = true)
  private fun isDptr(op: String): Boolean = op.trim().equals("DPTR", ignoreCase = true)

  private fun isImmediate(op: String): Boolean = op.trim().startsWith("#")

  private fun evaluateImmediate(op: String, pc: Int, symbols: Map<String, Int>): Int? {
    val trimmed = op.trim()
    if (!trimmed.startsWith("#")) return null
    return evaluateExpression(trimmed.substring(1).trim(), pc, symbols)
  }

  private fun evaluateDirect(op: String, pc: Int, symbols: Map<String, Int>): Int? {
    val u = op.trim().uppercase()
    if (u.startsWith("#") || u.startsWith("@")) return null
    if (parseRegIndex(u) != null || u == "DPTR" || u == "AB") return null
    sfrMap[u]?.let { return it }
    val value = evaluateExpression(op, pc, symbols) ?: return null
    return if (value in 0..255) value else null
  }

  private fun evaluateBit(op: String, pc: Int, symbols: Map<String, Int>): Int? {
    val u = op.trim().uppercase()
    bitMap[u]?.let { return it }
    val dotIdx = u.indexOf('.')
    if (dotIdx > 0) {
      val basePart = u.substring(0, dotIdx).trim()
      val bitPart = u.substring(dotIdx + 1).trim()
      val bitIndex = bitPart.toIntOrNull()
      if (bitIndex != null && bitIndex in 0..7) {
        val baseAddr = sfrMap[basePart] ?: evaluateExpression(basePart, pc, symbols)
        if (baseAddr != null) {
          if (baseAddr in 0x20..0x2F) {
            return (baseAddr - 0x20) * 8 + bitIndex
          }
          if (baseAddr in 0x80..0xFF && (baseAddr % 8 == 0)) {
            return baseAddr + bitIndex
          }
        }
      }
      return null
    }
    val raw = evaluateExpression(op, pc, symbols) ?: return null
    return if (raw in 0..255) raw else null
  }

  private fun evaluateExpression(expr: String, pc: Int, symbols: Map<String, Int>): Int? {
    val trimmed = expr.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed == "$") return pc

    // Handle simple + or - outside quotes
    val plusIdx = findOperatorOutsideQuotes(trimmed, '+')
    if (plusIdx > 0) {
      val left = evaluateExpression(trimmed.substring(0, plusIdx), pc, symbols) ?: return null
      val right = evaluateExpression(trimmed.substring(plusIdx + 1), pc, symbols) ?: return null
      return left + right
    }
    val minusIdx = findOperatorOutsideQuotes(trimmed, '-')
    if (minusIdx > 0) {
      val left = evaluateExpression(trimmed.substring(0, minusIdx), pc, symbols) ?: return null
      val right = evaluateExpression(trimmed.substring(minusIdx + 1), pc, symbols) ?: return null
      return left - right
    }
    if (trimmed.startsWith("-")) {
      val v = evaluateExpression(trimmed.substring(1), pc, symbols) ?: return null
      return -v
    }

    // Char literal 'A'
    if (trimmed.length == 3 && trimmed.startsWith("'") && trimmed.endsWith("'")) {
      return trimmed[1].code
    }

    val upper = trimmed.uppercase()
    symbols[upper]?.let { return it }
    sfrMap[upper]?.let { return it }

    // 0x.. or 0X..
    if (upper.startsWith("0X")) {
      return upper.substring(2).toIntOrNull(16)
    }
    // ..H hex (must start with digit in standard 8051 asm, e.g. 0FFH, 0B5H, 30H)
    if (upper.endsWith("H") && upper.length >= 2 && upper[0].isDigit()) {
      return upper.dropLast(1).toIntOrNull(16)
    }
    // 0b.. binary (only when all digits after 0B are 0 or 1)
    if (upper.startsWith("0B") && upper.length > 2 && upper.substring(2).all { it == '0' || it == '1' }) {
      return upper.substring(2).toIntOrNull(2)
    }
    // ..B binary
    if (upper.endsWith("B") && upper.length >= 2 && upper.dropLast(1).all { it == '0' || it == '1' }) {
      return upper.dropLast(1).toIntOrNull(2)
    }
    // ..D decimal
    if (upper.endsWith("D") && upper.length >= 2 && upper.dropLast(1).all { it.isDigit() }) {
      return upper.dropLast(1).toIntOrNull(10)
    }
    // Plain decimal
    return trimmed.toIntOrNull(10)
  }

  private fun findOperatorOutsideQuotes(expr: String, op: Char): Int {
    var inSingle = false
    for (i in expr.indices.reversed()) {
      val ch = expr[i]
      if (ch == '\'') inSingle = !inSingle
      else if (!inSingle && ch == op && i > 0) return i
    }
    return -1
  }

  private fun countDbBytes(raw: String): Int {
    val parts = splitOperands(raw)
    if (parts.isEmpty()) return -1
    var total = 0
    for (part in parts) {
      val t = part.trim()
      if ((t.startsWith("\"") && t.endsWith("\"") && t.length >= 2) ||
        (t.startsWith("'") && t.endsWith("'") && t.length > 3)
      ) {
        total += t.length - 2
      } else {
        total += 1
      }
    }
    return total
  }

  private fun encodeDb(raw: String, pc: Int, symbols: Map<String, Int>): List<Int>? {
    val parts = splitOperands(raw)
    if (parts.isEmpty()) return null
    val bytes = mutableListOf<Int>()
    for (part in parts) {
      val t = part.trim()
      if ((t.startsWith("\"") && t.endsWith("\"") && t.length >= 2) ||
        (t.startsWith("'") && t.endsWith("'") && t.length > 3)
      ) {
        val inner = t.substring(1, t.length - 1)
        for (ch in inner) {
          bytes.add(ch.code and 0xFF)
        }
      } else {
        val v = evaluateExpression(t, pc + bytes.size, symbols) ?: return null
        bytes.add(v and 0xFF)
      }
    }
    return bytes
  }

  private fun estimateInstructionSize(mnem: String, ops: List<String>): Int {
    val op0 = ops.getOrNull(0)?.trim() ?: ""
    val op1 = ops.getOrNull(1)?.trim() ?: ""
    val op2 = ops.getOrNull(2)?.trim() ?: ""
    return when (mnem) {
      "NOP", "RET", "RETI" -> if (ops.isEmpty()) 1 else -1
      "AJMP", "ACALL" -> if (ops.size == 1) 2 else -1
      "LJMP", "LCALL" -> if (ops.size == 1) 3 else -1
      "SJMP", "JZ", "JNZ", "JC", "JNC" -> if (ops.size == 1) 2 else -1
      "JMP" -> if (ops.size == 1 && op0.uppercase().replace(" ", "") == "@A+DPTR") 1 else -1
      "JB", "JNB", "JBC" -> if (ops.size == 2) 3 else -1
      "CJNE" -> if (ops.size == 3) 3 else -1
      "DJNZ" -> if (ops.size == 2) {
        if (parseRegIndex(op0) != null) 2 else 3
      } else -1
      "PUSH", "POP" -> if (ops.size == 1) 2 else -1
      "SWAP", "RL", "RLC", "RR", "RRC", "DA" -> if (ops.size == 1 && isAcc(op0)) 1 else -1
      "MUL", "DIV" -> if (ops.size == 1 && op0.equals("AB", ignoreCase = true)) 1 else -1
      "CLR", "CPL" -> if (ops.size == 1) 1 else -1 // CLR bit / CPL bit is 2 bytes! Wait - fix below:
      "SETB" -> if (ops.size == 1) {
        if (isCarry(op0)) 1 else 2
      } else -1
      "INC" -> if (ops.size == 1) {
        if (isAcc(op0) || isDptr(op0) || parseRegIndex(op0) != null || parseIndirectReg(op0) != null) 1
        else 2
      } else -1
      "DEC" -> if (ops.size == 1) {
        if (isAcc(op0) || parseRegIndex(op0) != null || parseIndirectReg(op0) != null) 1
        else 2
      } else -1
      "MOVC" -> if (ops.size == 2 && isAcc(op0)) 1 else -1
      "MOVX" -> if (ops.size == 2) 1 else -1
      "XCH" -> if (ops.size == 2 && isAcc(op0)) {
        if (parseRegIndex(op1) != null || parseIndirectReg(op1) != null) 1 else 2
      } else -1
      "XCHD" -> if (ops.size == 2 && isAcc(op0) && parseIndirectReg(op1) != null) 1 else -1
      "ADD", "ADDC", "SUBB" -> if (ops.size == 2 && isAcc(op0)) {
        if (parseRegIndex(op1) != null || parseIndirectReg(op1) != null) 1 else 2
      } else -1
      "ANL", "ORL", "XRL" -> when {
        ops.size != 2 -> -1
        isAcc(op0) -> if (parseRegIndex(op1) != null || parseIndirectReg(op1) != null) 1 else 2
        isCarry(op0) -> if (mnem == "XRL") -1 else 2
        isImmediate(op1) -> 3
        isAcc(op1) -> 2
        else -> -1
      }
      "MOV" -> when {
        ops.size != 2 -> -1
        isDptr(op0) && isImmediate(op1) -> 3
        isCarry(op0) -> 2
        isCarry(op1) -> 2
        isAcc(op0) -> if (parseRegIndex(op1) != null || parseIndirectReg(op1) != null) 1 else 2
        parseRegIndex(op0) != null -> if (isAcc(op1)) 1 else 2
        parseIndirectReg(op0) != null -> if (isAcc(op1)) 1 else 2
        // direct, ...
        else -> when {
          isAcc(op1) || parseRegIndex(op1) != null || parseIndirectReg(op1) != null -> 2
          else -> 3 // direct, direct OR direct, #data
        }
      }
      else -> -1
    }.let { size ->
      if ((mnem == "CLR" || mnem == "CPL") && ops.size == 1) {
        if (isAcc(op0) || isCarry(op0)) 1 else 2
      } else size
    }
  }

  private fun relOffset(targetAddr: Int, nextPc: Int): Int? {
    val diff = targetAddr - nextPc
    return if (diff in -128..127) diff and 0xFF else null
  }

  private fun encodeInstruction(
    mnem: String,
    ops: List<String>,
    pc: Int,
    symbols: Map<String, Int>,
  ): List<Int>? {
    val op0 = ops.getOrNull(0)?.trim() ?: ""
    val op1 = ops.getOrNull(1)?.trim() ?: ""
    val op2 = ops.getOrNull(2)?.trim() ?: ""

    return when (mnem) {
      "NOP" -> listOf(0x00)
      "RET" -> listOf(0x22)
      "RETI" -> listOf(0x32)
      "JMP" -> if (op0.uppercase().replace(" ", "") == "@A+DPTR") listOf(0x73) else null
      "AJMP" -> {
        val addr = evaluateExpression(op0, pc, symbols) ?: return null
        val pageHigh = (addr shr 8) and 0x07
        listOf((pageHigh shl 5) or 0x01, addr and 0xFF)
      }
      "ACALL" -> {
        val addr = evaluateExpression(op0, pc, symbols) ?: return null
        val pageHigh = (addr shr 8) and 0x07
        listOf((pageHigh shl 5) or 0x11, addr and 0xFF)
      }
      "LJMP" -> {
        val addr = evaluateExpression(op0, pc, symbols) ?: return null
        listOf(0x02, (addr shr 8) and 0xFF, addr and 0xFF)
      }
      "LCALL" -> {
        val addr = evaluateExpression(op0, pc, symbols) ?: return null
        listOf(0x12, (addr shr 8) and 0xFF, addr and 0xFF)
      }
      "SJMP" -> {
        val addr = evaluateExpression(op0, pc, symbols) ?: return null
        val rel = relOffset(addr, pc + 2) ?: return null
        listOf(0x80, rel)
      }
      "JZ" -> {
        val addr = evaluateExpression(op0, pc, symbols) ?: return null
        val rel = relOffset(addr, pc + 2) ?: return null
        listOf(0x60, rel)
      }
      "JNZ" -> {
        val addr = evaluateExpression(op0, pc, symbols) ?: return null
        val rel = relOffset(addr, pc + 2) ?: return null
        listOf(0x70, rel)
      }
      "JC" -> {
        val addr = evaluateExpression(op0, pc, symbols) ?: return null
        val rel = relOffset(addr, pc + 2) ?: return null
        listOf(0x40, rel)
      }
      "JNC" -> {
        val addr = evaluateExpression(op0, pc, symbols) ?: return null
        val rel = relOffset(addr, pc + 2) ?: return null
        listOf(0x50, rel)
      }
      "JB" -> {
        val bit = evaluateBit(op0, pc, symbols) ?: return null
        val addr = evaluateExpression(op1, pc, symbols) ?: return null
        val rel = relOffset(addr, pc + 3) ?: return null
        listOf(0x20, bit, rel)
      }
      "JNB" -> {
        val bit = evaluateBit(op0, pc, symbols) ?: return null
        val addr = evaluateExpression(op1, pc, symbols) ?: return null
        val rel = relOffset(addr, pc + 3) ?: return null
        listOf(0x30, bit, rel)
      }
      "JBC" -> {
        val bit = evaluateBit(op0, pc, symbols) ?: return null
        val addr = evaluateExpression(op1, pc, symbols) ?: return null
        val rel = relOffset(addr, pc + 3) ?: return null
        listOf(0x10, bit, rel)
      }
      "CJNE" -> {
        val target = evaluateExpression(op2, pc, symbols) ?: return null
        val rel = relOffset(target, pc + 3) ?: return null
        when {
          isAcc(op0) && isImmediate(op1) -> {
            val imm = evaluateImmediate(op1, pc, symbols) ?: return null
            listOf(0xB4, imm and 0xFF, rel)
          }
          isAcc(op0) -> {
            val dir = evaluateDirect(op1, pc, symbols) ?: return null
            listOf(0xB5, dir, rel)
          }
          parseRegIndex(op0) != null && isImmediate(op1) -> {
            val r = parseRegIndex(op0)!!
            val imm = evaluateImmediate(op1, pc, symbols) ?: return null
            listOf(0xB8 or r, imm and 0xFF, rel)
          }
          parseIndirectReg(op0) != null && isImmediate(op1) -> {
            val ri = parseIndirectReg(op0)!!
            val imm = evaluateImmediate(op1, pc, symbols) ?: return null
            listOf(0xB6 or ri, imm and 0xFF, rel)
          }
          else -> null
        }
      }
      "DJNZ" -> {
        val r = parseRegIndex(op0)
        if (r != null) {
          val target = evaluateExpression(op1, pc, symbols) ?: return null
          val rel = relOffset(target, pc + 2) ?: return null
          listOf(0xD8 or r, rel)
        } else {
          val dir = evaluateDirect(op0, pc, symbols) ?: return null
          val target = evaluateExpression(op1, pc, symbols) ?: return null
          val rel = relOffset(target, pc + 3) ?: return null
          listOf(0xD5, dir, rel)
        }
      }
      "PUSH" -> {
        val dir = evaluateDirect(op0, pc, symbols) ?: return null
        listOf(0xC0, dir)
      }
      "POP" -> {
        val dir = evaluateDirect(op0, pc, symbols) ?: return null
        listOf(0xD0, dir)
      }
      "SWAP" -> if (isAcc(op0)) listOf(0xC4) else null
      "RL" -> if (isAcc(op0)) listOf(0x23) else null
      "RLC" -> if (isAcc(op0)) listOf(0x33) else null
      "RR" -> if (isAcc(op0)) listOf(0x03) else null
      "RRC" -> if (isAcc(op0)) listOf(0x13) else null
      "DA" -> if (isAcc(op0)) listOf(0xD4) else null
      "MUL" -> if (op0.equals("AB", ignoreCase = true)) listOf(0xA4) else null
      "DIV" -> if (op0.equals("AB", ignoreCase = true)) listOf(0x84) else null
      "CLR" -> when {
        isAcc(op0) -> listOf(0xE4)
        isCarry(op0) -> listOf(0xC3)
        else -> {
          val bit = evaluateBit(op0, pc, symbols) ?: return null
          listOf(0xC2, bit)
        }
      }
      "SETB" -> when {
        isCarry(op0) -> listOf(0xD3)
        else -> {
          val bit = evaluateBit(op0, pc, symbols) ?: return null
          listOf(0xD2, bit)
        }
      }
      "CPL" -> when {
        isAcc(op0) -> listOf(0xF4)
        isCarry(op0) -> listOf(0xB3)
        else -> {
          val bit = evaluateBit(op0, pc, symbols) ?: return null
          listOf(0xB2, bit)
        }
      }
      "INC" -> when {
        isAcc(op0) -> listOf(0x04)
        isDptr(op0) -> listOf(0xA3)
        parseRegIndex(op0) != null -> listOf(0x08 or parseRegIndex(op0)!!)
        parseIndirectReg(op0) != null -> listOf(0x06 or parseIndirectReg(op0)!!)
        else -> {
          val dir = evaluateDirect(op0, pc, symbols) ?: return null
          listOf(0x05, dir)
        }
      }
      "DEC" -> when {
        isAcc(op0) -> listOf(0x14)
        parseRegIndex(op0) != null -> listOf(0x18 or parseRegIndex(op0)!!)
        parseIndirectReg(op0) != null -> listOf(0x16 or parseIndirectReg(op0)!!)
        else -> {
          val dir = evaluateDirect(op0, pc, symbols) ?: return null
          listOf(0x15, dir)
        }
      }
      "MOVC" -> {
        val norm = op1.uppercase().replace(" ", "")
        when {
          isAcc(op0) && norm == "@A+DPTR" -> listOf(0x93)
          isAcc(op0) && norm == "@A+PC" -> listOf(0x83)
          else -> null
        }
      }
      "MOVX" -> when {
        isAcc(op0) && op1.uppercase().replace(" ", "") == "@DPTR" -> listOf(0xE0)
        op0.uppercase().replace(" ", "") == "@DPTR" && isAcc(op1) -> listOf(0xF0)
        isAcc(op0) && parseIndirectReg(op1) != null -> listOf(0xE2 or parseIndirectReg(op1)!!)
        parseIndirectReg(op0) != null && isAcc(op1) -> listOf(0xF2 or parseIndirectReg(op0)!!)
        else -> null
      }
      "XCH" -> if (isAcc(op0)) {
        when {
          parseRegIndex(op1) != null -> listOf(0xC8 or parseRegIndex(op1)!!)
          parseIndirectReg(op1) != null -> listOf(0xC6 or parseIndirectReg(op1)!!)
          else -> {
            val dir = evaluateDirect(op1, pc, symbols) ?: return null
            listOf(0xC5, dir)
          }
        }
      } else null
      "XCHD" -> if (isAcc(op0) && parseIndirectReg(op1) != null) {
        listOf(0xD6 or parseIndirectReg(op1)!!)
      } else null
      "ADD" -> encodeAluAcc(0x20, op0, op1, pc, symbols)
      "ADDC" -> encodeAluAcc(0x30, op0, op1, pc, symbols)
      "SUBB" -> encodeAluAcc(0x90, op0, op1, pc, symbols)
      "ANL" -> encodeLogic("ANL", op0, op1, pc, symbols)
      "ORL" -> encodeLogic("ORL", op0, op1, pc, symbols)
      "XRL" -> encodeLogic("XRL", op0, op1, pc, symbols)
      "MOV" -> encodeMov(op0, op1, pc, symbols)
      else -> null
    }
  }

  private fun encodeAluAcc(
    baseOpcode: Int,
    op0: String,
    op1: String,
    pc: Int,
    symbols: Map<String, Int>,
  ): List<Int>? {
    if (!isAcc(op0)) return null
    return when {
      isImmediate(op1) -> {
        val imm = evaluateImmediate(op1, pc, symbols) ?: return null
        listOf(baseOpcode or 0x04, imm and 0xFF)
      }
      parseRegIndex(op1) != null -> listOf(baseOpcode or 0x08 or parseRegIndex(op1)!!)
      parseIndirectReg(op1) != null -> listOf(baseOpcode or 0x06 or parseIndirectReg(op1)!!)
      else -> {
        val dir = evaluateDirect(op1, pc, symbols) ?: return null
        listOf(baseOpcode or 0x05, dir)
      }
    }
  }

  private fun encodeLogic(
    mnem: String,
    op0: String,
    op1: String,
    pc: Int,
    symbols: Map<String, Int>,
  ): List<Int>? {
    val base = when (mnem) {
      "ANL" -> 0x50
      "ORL" -> 0x40
      "XRL" -> 0x60
      else -> return null
    }
    if (isAcc(op0)) {
      return when {
        isImmediate(op1) -> {
          val imm = evaluateImmediate(op1, pc, symbols) ?: return null
          listOf(base or 0x04, imm and 0xFF)
        }
        parseRegIndex(op1) != null -> listOf(base or 0x08 or parseRegIndex(op1)!!)
        parseIndirectReg(op1) != null -> listOf(base or 0x06 or parseIndirectReg(op1)!!)
        else -> {
          val dir = evaluateDirect(op1, pc, symbols) ?: return null
          listOf(base or 0x05, dir)
        }
      }
    }
    if (isCarry(op0) && (mnem == "ANL" || mnem == "ORL")) {
      val complemented = op1.startsWith("/")
      val bitName = if (complemented) op1.substring(1).trim() else op1
      val bit = evaluateBit(bitName, pc, symbols) ?: return null
      val opcode = when {
        mnem == "ANL" && !complemented -> 0x82
        mnem == "ANL" && complemented -> 0xB0
        mnem == "ORL" && !complemented -> 0x72
        else -> 0xA0
      }
      return listOf(opcode, bit)
    }
    val dir = evaluateDirect(op0, pc, symbols) ?: return null
    return when {
      isAcc(op1) -> listOf(base or 0x02, dir)
      isImmediate(op1) -> {
        val imm = evaluateImmediate(op1, pc, symbols) ?: return null
        listOf(base or 0x03, dir, imm and 0xFF)
      }
      else -> null
    }
  }

  private fun encodeMov(
    op0: String,
    op1: String,
    pc: Int,
    symbols: Map<String, Int>,
  ): List<Int>? {
    if (isDptr(op0) && isImmediate(op1)) {
      val imm16 = evaluateImmediate(op1, pc, symbols) ?: return null
      return listOf(0x90, (imm16 shr 8) and 0xFF, imm16 and 0xFF)
    }
    if (isCarry(op0)) {
      val bit = evaluateBit(op1, pc, symbols) ?: return null
      return listOf(0xA2, bit)
    }
    if (isCarry(op1)) {
      val bit = evaluateBit(op0, pc, symbols) ?: return null
      return listOf(0x92, bit)
    }
    if (isAcc(op0)) {
      return when {
        isImmediate(op1) -> {
          val imm = evaluateImmediate(op1, pc, symbols) ?: return null
          listOf(0x74, imm and 0xFF)
        }
        parseRegIndex(op1) != null -> listOf(0xE8 or parseRegIndex(op1)!!)
        parseIndirectReg(op1) != null -> listOf(0xE6 or parseIndirectReg(op1)!!)
        else -> {
          val dir = evaluateDirect(op1, pc, symbols) ?: return null
          listOf(0xE5, dir)
        }
      }
    }
    val dstReg = parseRegIndex(op0)
    if (dstReg != null) {
      return when {
        isAcc(op1) -> listOf(0xF8 or dstReg)
        isImmediate(op1) -> {
          val imm = evaluateImmediate(op1, pc, symbols) ?: return null
          listOf(0x78 or dstReg, imm and 0xFF)
        }
        else -> {
          val dir = evaluateDirect(op1, pc, symbols) ?: return null
          listOf(0xA8 or dstReg, dir)
        }
      }
    }
    val dstRi = parseIndirectReg(op0)
    if (dstRi != null) {
      return when {
        isAcc(op1) -> listOf(0xF6 or dstRi)
        isImmediate(op1) -> {
          val imm = evaluateImmediate(op1, pc, symbols) ?: return null
          listOf(0x76 or dstRi, imm and 0xFF)
        }
        else -> {
          val dir = evaluateDirect(op1, pc, symbols) ?: return null
          listOf(0xA6 or dstRi, dir)
        }
      }
    }
    val dstDir = evaluateDirect(op0, pc, symbols) ?: return null
    return when {
      isAcc(op1) -> listOf(0xF5, dstDir)
      parseRegIndex(op1) != null -> listOf(0x88 or parseRegIndex(op1)!!, dstDir)
      parseIndirectReg(op1) != null -> listOf(0x86 or parseIndirectReg(op1)!!, dstDir)
      isImmediate(op1) -> {
        val imm = evaluateImmediate(op1, pc, symbols) ?: return null
        listOf(0x75, dstDir, imm and 0xFF)
      }
      else -> {
        val srcDir = evaluateDirect(op1, pc, symbols) ?: return null
        // Note: 8051 encoding for MOV dst_direct, src_direct is: 0x85, src_direct, dst_direct
        listOf(0x85, srcDir, dstDir)
      }
    }
  }
}
