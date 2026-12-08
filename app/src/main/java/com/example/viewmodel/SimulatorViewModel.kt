package com.example.viewmodel

import android.util.Log
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PreferencesRepository
import com.example.data.ProgramRepository
import com.example.data.SamplePrograms
import com.example.engine.Assembler8051
import com.example.engine.Cpu8051
import com.example.model.AssemblyResult
import com.example.model.CpuSnapshot
import com.example.model.ExecutionStatus
import com.example.model.MemorySpace
import com.example.model.NumberRadix
import com.example.model.ProgramSample
import com.example.model.SavedProgram
import com.example.model.SimulationSpeed
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SimulatorTab(val label: String) {
  CODE("Code"),
  CPU_RAM("CPU & RAM"),
  IO_LAB("I/O Lab"),
  ISA_REF("ISA Ref"),
}

enum class InspectorPane(val label: String) {
  CPU_RAM("CPU & RAM"),
  IO_LAB("I/O Lab"),
  ISA_REF("ISA Ref"),
}

sealed interface SavedProgramsUiState {
  data object Loading : SavedProgramsUiState
  data class Success(val programs: List<SavedProgram>) : SavedProgramsUiState
  data class Error(val message: String) : SavedProgramsUiState
}

data class SimulatorUiState(
  val codeValue: TextFieldValue = TextFieldValue(SamplePrograms.all.first().code),
  val selectedSampleId: String = SamplePrograms.all.first().id,
  val activeSavedProgramId: String? = null,
  val activeProgramTitle: String = SamplePrograms.all.first().title,
  val hasUnsavedChanges: Boolean = false,
  val isCodeDirty: Boolean = false,
  val savedProgramsState: SavedProgramsUiState = SavedProgramsUiState.Loading,
  val programActionBusy: Boolean = false,
  val programErrorMessage: String? = null,
  val assemblyResult: AssemblyResult = AssemblyResult(success = false),
  val cpu: CpuSnapshot = CpuSnapshot(),
  val status: ExecutionStatus = ExecutionStatus.IDLE,
  val speed: SimulationSpeed = SimulationSpeed.MEDIUM,
  val radix: NumberRadix = NumberRadix.HEX,
  val darkTheme: Boolean = true,
  val activeTab: SimulatorTab = SimulatorTab.CODE,
  val mediumInspectorPane: InspectorPane = InspectorPane.CPU_RAM,
  val activeMemorySpace: MemorySpace = MemorySpace.INT_RAM,
  val xramViewBase: Int = 0x0000,
  val intRomViewBase: Int = 0x0000,
  val extRomViewBase: Int = 0x1000,
  val showHexListing: Boolean = false,
  val sevenSegRawMode: Boolean = true,
  val isaSearchQuery: String = "",
  val isaCategoryFilter: String = "All",
  val statusBannerMessage: String = "Ready to assemble",
) {
  val activeLineNumber: Int?
    get() = if (assemblyResult.success && !isCodeDirty) {
      assemblyResult.addressToLine[cpu.pc]
    } else null
}

class SimulatorViewModel(
  private val prefsRepo: PreferencesRepository,
  private val programRepo: ProgramRepository,
  private val currentUserId: String,
) : ViewModel() {
  private val cpu = Cpu8051()
  private var runJob: Job? = null
  private var saveCodeJob: Job? = null
  private var observeProgramsJob: Job? = null

  private val _uiState = MutableStateFlow(SimulatorUiState())
  val uiState: StateFlow<SimulatorUiState> = _uiState.asStateFlow()

  init {
    viewModelScope.launch {
      val prefs = prefsRepo.prefsFlow.first()
      val initialCode = prefs.lastCode?.takeIf { it.isNotBlank() } ?: SamplePrograms.all.first().code
      val matchedSample = SamplePrograms.all.find { it.code.trim() == initialCode.trim() }
      _uiState.update {
        it.copy(
          codeValue = TextFieldValue(initialCode),
          selectedSampleId = matchedSample?.id ?: "custom",
          activeProgramTitle = matchedSample?.title ?: "Custom Draft",
          hasUnsavedChanges = matchedSample == null,
          darkTheme = prefs.darkTheme,
          radix = prefs.radix,
          speed = prefs.speed,
        )
      }
      assembleInternal(initialCode)
    }
    startObservingSavedPrograms()
  }

  private fun startObservingSavedPrograms() {
    observeProgramsJob?.cancel()
    observeProgramsJob = viewModelScope.launch {
      programRepo.observePrograms(currentUserId)
        .map<List<SavedProgram>, SavedProgramsUiState> { SavedProgramsUiState.Success(it) }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val rootError = firestoreError ?: error
          Log.w(TAG, "Error observing saved programs", rootError)
          emit(SavedProgramsUiState.Error(rootError.message ?: "Failed to load saved programs"))
        }
        .collect { state ->
          _uiState.update { it.copy(savedProgramsState = state) }
        }
    }
  }

  fun prepareSignOut() {
    stopExecutionLoop()
    observeProgramsJob?.cancel()
    observeProgramsJob = null
    saveCodeJob?.cancel()
  }

  fun onCodeValueChange(newValue: TextFieldValue) {
    val textChanged = newValue.text != _uiState.value.codeValue.text
    if (textChanged) {
      stopExecutionLoop()
    }
    _uiState.update { current ->
      current.copy(
        codeValue = newValue,
        isCodeDirty = if (textChanged) true else current.isCodeDirty,
        hasUnsavedChanges = if (textChanged) true else current.hasUnsavedChanges,
        selectedSampleId = if (textChanged && current.activeSavedProgramId == null) "custom" else current.selectedSampleId,
        programErrorMessage = if (textChanged) null else current.programErrorMessage,
        status = if (textChanged && current.status == ExecutionStatus.RUNNING) {
          ExecutionStatus.IDLE
        } else if (textChanged && current.status != ExecutionStatus.ERROR) {
          ExecutionStatus.IDLE
        } else {
          current.status
        },
        statusBannerMessage = if (textChanged) "Code modified — Assemble to update ROM" else current.statusBannerMessage,
      )
    }
    if (textChanged) {
      saveCodeJob?.cancel()
      saveCodeJob = viewModelScope.launch {
        delay(500L)
        prefsRepo.saveLastCode(newValue.text)
      }
    }
  }

  fun createNewProgram() {
    stopExecutionLoop()
    val template = NEW_PROGRAM_TEMPLATE
    _uiState.update {
      it.copy(
        codeValue = TextFieldValue(template, TextRange(template.length)),
        selectedSampleId = "custom",
        activeSavedProgramId = null,
        activeProgramTitle = DEFAULT_NEW_TITLE,
        hasUnsavedChanges = false,
        isCodeDirty = false,
        showHexListing = false,
        programErrorMessage = null,
      )
    }
    assembleInternal(template, preserveUserMemory = false)
    _uiState.update { it.copy(statusBannerMessage = "Created new program ($DEFAULT_NEW_TITLE)") }
    viewModelScope.launch { prefsRepo.saveLastCode(template) }
  }

  fun loadSavedProgram(program: SavedProgram) {
    stopExecutionLoop()
    _uiState.update {
      it.copy(
        codeValue = TextFieldValue(program.code),
        selectedSampleId = "custom",
        activeSavedProgramId = program.id,
        activeProgramTitle = program.title,
        hasUnsavedChanges = false,
        isCodeDirty = false,
        showHexListing = false,
        programErrorMessage = null,
      )
    }
    assembleInternal(program.code, preserveUserMemory = false)
    _uiState.update { it.copy(statusBannerMessage = "Loaded '${program.title}'") }
    viewModelScope.launch { prefsRepo.saveLastCode(program.code) }
  }

  fun saveProgram(titleInput: String, saveAsNew: Boolean = false) {
    val state = _uiState.value
    val cleanTitle = titleInput.trim()
    val code = state.codeValue.text
    if (cleanTitle.isEmpty() || cleanTitle.length > ProgramRepository.MAX_TITLE_LENGTH) {
      _uiState.update {
        it.copy(programErrorMessage = "Title must be 1 to ${ProgramRepository.MAX_TITLE_LENGTH} characters.")
      }
      return
    }
    if (code.isBlank() || code.length > ProgramRepository.MAX_CODE_LENGTH) {
      _uiState.update {
        it.copy(programErrorMessage = "Program code cannot be empty or exceed ${ProgramRepository.MAX_CODE_LENGTH} chars.")
      }
      return
    }

    val existingId = state.activeSavedProgramId
    _uiState.update { it.copy(programActionBusy = true, programErrorMessage = null) }

    viewModelScope.launch {
      if (existingId != null && !saveAsNew) {
        val result = programRepo.updateProgram(existingId, cleanTitle, code)
        result.fold(
          onSuccess = {
            _uiState.update {
              it.copy(
                programActionBusy = false,
                activeProgramTitle = cleanTitle,
                hasUnsavedChanges = false,
                programErrorMessage = null,
                statusBannerMessage = "Saved '$cleanTitle'",
              )
            }
          },
          onFailure = { err ->
            val msg = err.localizedMessage ?: "Failed to save program"
            _uiState.update {
              it.copy(
                programActionBusy = false,
                programErrorMessage = msg,
                statusBannerMessage = msg,
              )
            }
          },
        )
      } else {
        val result = programRepo.createProgram(cleanTitle, code)
        result.fold(
          onSuccess = { created ->
            _uiState.update {
              it.copy(
                programActionBusy = false,
                activeSavedProgramId = created.id,
                activeProgramTitle = created.title,
                selectedSampleId = "custom",
                hasUnsavedChanges = false,
                programErrorMessage = null,
                statusBannerMessage = "Saved '${created.title}' to cloud",
              )
            }
          },
          onFailure = { err ->
            val msg = err.localizedMessage ?: "Failed to save program"
            _uiState.update {
              it.copy(
                programActionBusy = false,
                programErrorMessage = msg,
                statusBannerMessage = msg,
              )
            }
          },
        )
      }
    }
  }

  fun deleteSavedProgram(programId: String, title: String) {
    _uiState.update { it.copy(programActionBusy = true, programErrorMessage = null) }
    viewModelScope.launch {
      val result = programRepo.deleteProgram(programId)
      result.fold(
        onSuccess = {
          val deletedActive = _uiState.value.activeSavedProgramId == programId
          _uiState.update { it.copy(programActionBusy = false) }
          if (deletedActive) {
            createNewProgram()
          }
          _uiState.update {
            it.copy(statusBannerMessage = "Deleted '$title'")
          }
        },
        onFailure = { err ->
          val msg = err.localizedMessage ?: "Failed to delete program"
          _uiState.update {
            it.copy(
              programActionBusy = false,
              programErrorMessage = msg,
              statusBannerMessage = msg,
            )
          }
        },
      )
    }
  }

  fun dismissProgramError() {
    _uiState.update { it.copy(programErrorMessage = null) }
  }

  private fun currentSnapshot(): CpuSnapshot {
    val s = _uiState.value
    return cpu.snapshot(
      xramBase = s.xramViewBase,
      intRomBase = s.intRomViewBase,
      extRomBase = s.extRomViewBase,
    )
  }

  fun loadSample(sample: ProgramSample) {
    stopExecutionLoop()
    val nextXramBase = if (sample.id == "ext_mem_lab") 0x1000 else 0x0000
    val nextExtRomBase = if (sample.id == "ext_mem_lab") 0x2000 else 0x1000
    _uiState.update {
      it.copy(
        codeValue = TextFieldValue(sample.code),
        selectedSampleId = sample.id,
        activeSavedProgramId = null,
        activeProgramTitle = sample.title,
        hasUnsavedChanges = false,
        isCodeDirty = false,
        speed = sample.recommendedSpeed,
        showHexListing = false,
        xramViewBase = nextXramBase,
        extRomViewBase = nextExtRomBase,
        programErrorMessage = null,
      )
    }
    assembleInternal(sample.code, preserveUserMemory = false)
    viewModelScope.launch {
      prefsRepo.saveLastCode(sample.code)
      prefsRepo.setSpeed(sample.recommendedSpeed)
    }
  }

  fun insertSnippet(snippet: String) {
    val current = _uiState.value.codeValue
    val text = current.text
    val start = current.selection.start.coerceIn(0, text.length)
    val end = current.selection.end.coerceIn(0, text.length)
    val needsNewline = start > 0 && text[start - 1] != '\n' && snippet.contains("\n")
    val insertion = if (needsNewline) "\n$snippet" else snippet
    val updatedText = text.substring(0, start) + insertion + text.substring(end)
    val cursor = start + insertion.length
    onCodeValueChange(TextFieldValue(updatedText, TextRange(cursor)))
  }

  fun assemble() {
    stopExecutionLoop()
    assembleInternal(_uiState.value.codeValue.text, preserveUserMemory = true)
  }

  private fun assembleInternal(source: String, preserveUserMemory: Boolean = true): Boolean {
    val result = Assembler8051.assemble(source)
    return if (result.success) {
      cpu.loadRom(result.rom, result.maxLoadedAddress, preserveUserMemory = preserveUserMemory)
      val snap = currentSnapshot()
      _uiState.update {
        it.copy(
          assemblyResult = result,
          cpu = snap,
          isCodeDirty = false,
          status = ExecutionStatus.ASSEMBLED,
          statusBannerMessage = "Assembled ${result.programSizeBytes} bytes • Ready at 0000H",
        )
      }
      true
    } else {
      val firstErr = result.errors.firstOrNull()
      _uiState.update {
        it.copy(
          assemblyResult = result,
          isCodeDirty = false,
          status = ExecutionStatus.ERROR,
          statusBannerMessage = firstErr?.let { err -> "Line ${err.lineNumber}: ${err.message}" }
            ?: "Assembly failed",
        )
      }
      false
    }
  }

  fun step() {
    stopExecutionLoop()
    val state = _uiState.value
    if (!state.assemblyResult.success || state.isCodeDirty) {
      if (!assembleInternal(state.codeValue.text)) return
    }
    if (_uiState.value.cpu.halted) {
      cpu.reset(clearMemory = false)
    }
    cpu.step()
    val snap = currentSnapshot()
    _uiState.update {
      it.copy(
        cpu = snap,
        status = when {
          snap.faultMessage != null -> ExecutionStatus.ERROR
          snap.halted -> ExecutionStatus.HALTED
          else -> ExecutionStatus.PAUSED
        },
        statusBannerMessage = when {
          snap.faultMessage != null -> snap.faultMessage
          snap.halted -> "CPU halted cleanly at ${formatHex16(snap.pc)} (${snap.cycles} cycles)"
          else -> "Stepped to PC=${formatHex16(snap.pc)} • ${snap.cycles} cycles"
        },
      )
    }
  }

  fun toggleRun() {
    if (_uiState.value.status == ExecutionStatus.RUNNING) {
      stopExecutionLoop()
      _uiState.update {
        it.copy(
          status = ExecutionStatus.PAUSED,
          statusBannerMessage = "Paused at PC=${formatHex16(it.cpu.pc)}",
        )
      }
      return
    }

    val state = _uiState.value
    if (!state.assemblyResult.success || state.isCodeDirty) {
      if (!assembleInternal(state.codeValue.text)) return
    }
    if (_uiState.value.cpu.halted) {
      cpu.reset(clearMemory = false)
    }

    _uiState.update {
      it.copy(
        cpu = currentSnapshot(),
        status = ExecutionStatus.RUNNING,
        statusBannerMessage = "Executing at ${it.speed.label}",
      )
    }

    runJob = viewModelScope.launch {
      while (true) {
        val currentSpeed = _uiState.value.speed
        val stepsPerTick = if (currentSpeed == SimulationSpeed.TURBO) 20 else 1
        var keepRunning = true
        repeat(stepsPerTick) {
          if (keepRunning) {
            keepRunning = cpu.step()
          }
        }
        val snap = currentSnapshot()
        if (!keepRunning || snap.halted || snap.faultMessage != null) {
          _uiState.update {
            it.copy(
              cpu = snap,
              status = if (snap.faultMessage != null) ExecutionStatus.ERROR else ExecutionStatus.HALTED,
              statusBannerMessage = snap.faultMessage
                ?: "Halted at ${formatHex16(snap.pc)} (${snap.cycles} cycles)",
            )
          }
          break
        } else {
          _uiState.update { it.copy(cpu = snap) }
        }
        delay(currentSpeed.delayMs)
      }
    }
  }

  fun resetCpu() {
    stopExecutionLoop()
    cpu.reset(clearMemory = false)
    val snap = currentSnapshot()
    _uiState.update {
      it.copy(
        cpu = snap,
        status = if (it.assemblyResult.success) ExecutionStatus.ASSEMBLED else ExecutionStatus.IDLE,
        statusBannerMessage = "CPU Reset • PC=0000H, SP=07H (RAM preserved)",
      )
    }
  }

  private fun stopExecutionLoop() {
    runJob?.cancel()
    runJob = null
  }

  fun selectMemorySpace(space: MemorySpace) {
    _uiState.update { it.copy(activeMemorySpace = space) }
  }

  fun setMemoryPageBase(space: MemorySpace, baseAddress: Int) {
    val aligned = when (space) {
      MemorySpace.INT_RAM -> 0x0000
      MemorySpace.EXT_RAM -> baseAddress and 0xFF80
      MemorySpace.INT_ROM -> baseAddress and 0x0F80
      MemorySpace.EXT_ROM -> baseAddress and 0xFF80
    }
    _uiState.update {
      when (space) {
        MemorySpace.INT_RAM -> it
        MemorySpace.EXT_RAM -> it.copy(xramViewBase = aligned)
        MemorySpace.INT_ROM -> it.copy(intRomViewBase = aligned)
        MemorySpace.EXT_ROM -> it.copy(extRomViewBase = aligned)
      }
    }
    _uiState.update { it.copy(cpu = currentSnapshot()) }
  }

  fun stepMemoryPage(space: MemorySpace, deltaPages: Int) {
    val s = _uiState.value
    when (space) {
      MemorySpace.INT_RAM -> Unit
      MemorySpace.EXT_RAM -> setMemoryPageBase(space, (s.xramViewBase + deltaPages * 128) and 0xFF80)
      MemorySpace.INT_ROM -> setMemoryPageBase(space, (s.intRomViewBase + deltaPages * 128) and 0x0F80)
      MemorySpace.EXT_ROM -> setMemoryPageBase(space, (s.extRomViewBase + deltaPages * 128) and 0xFF80)
    }
  }

  fun toggleEaPin() {
    val next = !_uiState.value.cpu.eaPinHigh
    cpu.setEaPin(next)
    _uiState.update {
      it.copy(
        cpu = currentSnapshot(),
        statusBannerMessage = if (next) "EA=1 (Int ROM 0000H–0FFFH + Ext ROM)" else "EA=0 (External ROM 0000H–FFFFH)",
      )
    }
  }

  fun writeMemoryByte(space: MemorySpace, address: Int, value: Int) {
    val b = value and 0xFF
    when (space) {
      MemorySpace.INT_RAM -> cpu.writeInternalRamManual(address, b)
      MemorySpace.EXT_RAM -> cpu.writeExternalRamManual(address, b)
      MemorySpace.EXT_ROM -> cpu.writeExternalRomManual(address, b)
      MemorySpace.INT_ROM -> Unit
    }
    _uiState.update {
      it.copy(
        cpu = currentSnapshot(),
        statusBannerMessage = "${space.label} [${formatAddress(space, address)}] = ${formatByte(b, NumberRadix.HEX)}",
      )
    }
  }

  fun writeMemoryBytesBatch(space: MemorySpace, startAddress: Int, bytes: List<Int>) {
    if (bytes.isEmpty()) return
    bytes.forEachIndexed { idx, value ->
      val addr = startAddress + idx
      when (space) {
        MemorySpace.INT_RAM -> if (addr in 0..0xFF) cpu.writeInternalRamManual(addr, value)
        MemorySpace.EXT_RAM -> cpu.writeExternalRamManual(addr and 0xFFFF, value)
        MemorySpace.EXT_ROM -> cpu.writeExternalRomManual(addr and 0xFFFF, value)
        MemorySpace.INT_ROM -> Unit
      }
    }
    setMemoryPageBase(space, startAddress)
    _uiState.update {
      it.copy(
        cpu = currentSnapshot(),
        statusBannerMessage = "Wrote ${bytes.size} bytes to ${space.label} at ${formatAddress(space, startAddress)}",
      )
    }
  }

  fun clearMemorySpace(space: MemorySpace) {
    when (space) {
      MemorySpace.INT_RAM -> cpu.clearInternalRam()
      MemorySpace.EXT_RAM -> cpu.clearExternalRam()
      MemorySpace.EXT_ROM -> cpu.clearExternalRom()
      MemorySpace.INT_ROM -> Unit
    }
    _uiState.update {
      it.copy(
        cpu = currentSnapshot(),
        statusBannerMessage = "Cleared ${space.label}",
      )
    }
  }

  fun readMemoryByte(space: MemorySpace, address: Int): Int {
    return when (space) {
      MemorySpace.INT_RAM -> _uiState.value.cpu.internalRam.getOrElse(address and 0x7F) { 0 }
      MemorySpace.EXT_RAM -> cpu.readExternalRamByte(address)
      MemorySpace.INT_ROM -> cpu.readInternalRomByte(address)
      MemorySpace.EXT_ROM -> cpu.readExternalRomByte(address)
    }
  }

  private fun formatAddress(space: MemorySpace, address: Int): String {
    return if (space.is16BitAddress) {
      formatHex16(address)
    } else {
      (address and 0xFF).toString(16).uppercase().padStart(2, '0') + "H"
    }
  }

  fun toggleExternalPin(port: Int, pin: Int) {
    val currentVal = if (port == 0) _uiState.value.cpu.externalP0Input else _uiState.value.cpu.externalP3Input
    val currentlyHigh = (currentVal and (1 shl pin)) != 0
    cpu.setExternalPinInput(port, pin, !currentlyHigh)
    _uiState.update { it.copy(cpu = currentSnapshot()) }
  }

  fun toggleKeypadKey(row: Int, col: Int) {
    val cur = _uiState.value.cpu.activeKeypadKey
    if (cur != null && cur.first == row && cur.second == col) {
      cpu.setKeypadKey(null, null)
    } else {
      cpu.setKeypadKey(row, col)
    }
    _uiState.update { it.copy(cpu = currentSnapshot()) }
  }

  fun setAdcInput(value: Int) {
    cpu.setAdcInput(value)
    _uiState.update { it.copy(cpu = currentSnapshot()) }
  }

  fun clearPwmWaveform() {
    cpu.clearPwmHistory()
    _uiState.update { it.copy(cpu = currentSnapshot()) }
  }

  fun clearSerialLog() {
    cpu.clearSerialLog()
    _uiState.update { it.copy(cpu = currentSnapshot()) }
  }

  fun selectTab(tab: SimulatorTab) {
    _uiState.update { it.copy(activeTab = tab) }
  }

  fun selectMediumInspectorPane(pane: InspectorPane) {
    _uiState.update { it.copy(mediumInspectorPane = pane) }
  }

  fun setSpeed(speed: SimulationSpeed) {
    _uiState.update {
      it.copy(
        speed = speed,
        statusBannerMessage = if (it.status == ExecutionStatus.RUNNING) "Running at ${speed.label}" else it.statusBannerMessage,
      )
    }
    viewModelScope.launch { prefsRepo.setSpeed(speed) }
  }

  fun cycleRadix() {
    val next = when (_uiState.value.radix) {
      NumberRadix.HEX -> NumberRadix.DEC
      NumberRadix.DEC -> NumberRadix.BIN
      NumberRadix.BIN -> NumberRadix.HEX
    }
    _uiState.update { it.copy(radix = next) }
    viewModelScope.launch { prefsRepo.setRadix(next) }
  }

  fun toggleTheme() {
    val next = !_uiState.value.darkTheme
    _uiState.update { it.copy(darkTheme = next) }
    viewModelScope.launch { prefsRepo.setDarkTheme(next) }
  }

  fun toggleHexListing() {
    _uiState.update { it.copy(showHexListing = !it.showHexListing) }
  }

  fun toggleSevenSegMode() {
    _uiState.update { it.copy(sevenSegRawMode = !it.sevenSegRawMode) }
  }

  fun updateIsaSearch(query: String) {
    _uiState.update { it.copy(isaSearchQuery = query) }
  }

  fun updateIsaCategory(category: String) {
    _uiState.update { it.copy(isaCategoryFilter = category) }
  }

  fun formatByte(value: Int, radix: NumberRadix = _uiState.value.radix): String {
    val v = value and 0xFF
    return when (radix) {
      NumberRadix.HEX -> v.toString(16).uppercase().padStart(2, '0') + "H"
      NumberRadix.DEC -> v.toString(10).padStart(3, ' ')
      NumberRadix.BIN -> v.toString(2).padStart(8, '0')
    }
  }

  fun formatHex16(value: Int): String =
    (value and 0xFFFF).toString(16).uppercase().padStart(4, '0') + "H"

  override fun onCleared() {
    super.onCleared()
    stopExecutionLoop()
    observeProgramsJob?.cancel()
  }

  companion object {
    private const val TAG = "SimulatorVM"
    const val DEFAULT_NEW_TITLE = "Untitled.asm"
    const val NEW_PROGRAM_TEMPLATE = """; New 8051 Program
    ORG 0000H
    MOV A, #00H
    MOV P1, A
    SJMP $
    END"""
  }
}
