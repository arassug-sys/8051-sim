package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.CodeEditorPane
import com.example.ui.components.CpuRamPane
import com.example.ui.components.DeleteProgramDialog
import com.example.ui.components.IoHardwareLabPane
import com.example.ui.components.IsaReferencePane
import com.example.ui.components.SamplePickerSheet
import com.example.ui.components.SaveProgramDialog
import com.example.ui.components.StudioHeader
import com.example.ui.components.UnsavedChangesDialog
import com.example.viewmodel.InspectorPane
import com.example.viewmodel.SimulatorTab
import com.example.viewmodel.SimulatorUiState
import com.example.viewmodel.SimulatorViewModel

private enum class LayoutWidthClass {
  COMPACT,
  MEDIUM,
  EXPANDED,
}

@Composable
fun SimulatorScreen(
  uiState: SimulatorUiState,
  viewModel: SimulatorViewModel,
  userEmail: String?,
  onSignOut: () -> Unit,
) {
  var showSamplesSheet by remember { mutableStateOf(false) }
  var showSaveDialog by remember { mutableStateOf(false) }
  var showUnsavedNewDialog by remember { mutableStateOf(false) }
  var pendingDeleteProgram by remember { mutableStateOf<Pair<String, String>?>(null) }
  var showSignOutDialog by remember { mutableStateOf(false) }
  var createNewAfterSave by remember { mutableStateOf(false) }
  var expandedRightIsIsa by remember { mutableStateOf(false) }

  val requestNewProgram: () -> Unit = {
    if (uiState.hasUnsavedChanges) {
      showUnsavedNewDialog = true
    } else {
      viewModel.createNewProgram()
    }
  }

  val requestSaveProgram: () -> Unit = {
    if (uiState.activeSavedProgramId != null && uiState.hasUnsavedChanges) {
      viewModel.saveProgram(uiState.activeProgramTitle, saveAsNew = false)
    } else {
      createNewAfterSave = false
      showSaveDialog = true
    }
  }

  val requestDeleteActiveProgram: () -> Unit = {
    val activeId = uiState.activeSavedProgramId
    if (activeId != null) {
      pendingDeleteProgram = activeId to uiState.activeProgramTitle
    }
  }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
  ) {
    val widthClass = when {
      maxWidth < 600.dp -> LayoutWidthClass.COMPACT
      maxWidth < 840.dp -> LayoutWidthClass.MEDIUM
      else -> LayoutWidthClass.EXPANDED
    }

    // Support system Back navigation from secondary tabs on Compact screens
    if (widthClass == LayoutWidthClass.COMPACT && uiState.activeTab != SimulatorTab.CODE) {
      BackHandler {
        viewModel.selectTab(SimulatorTab.CODE)
      }
    }

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      topBar = {
        Column {
          StudioHeader(
            uiState = uiState,
            isCompact = widthClass == LayoutWidthClass.COMPACT,
            onOpenSamples = { showSamplesSheet = true },
            onAssemble = viewModel::assemble,
            onStep = viewModel::step,
            onToggleRun = viewModel::toggleRun,
            onReset = viewModel::resetCpu,
            onSelectSpeed = viewModel::setSpeed,
            onCycleRadix = viewModel::cycleRadix,
            onToggleTheme = viewModel::toggleTheme,
            onRequestSignOut = { showSignOutDialog = true },
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
      },
      bottomBar = {
        if (widthClass == LayoutWidthClass.COMPACT) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
          ) {
            SimulatorTab.entries.forEach { tab ->
              val selected = uiState.activeTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectTab(tab) },
                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                icon = {
                  Icon(
                    imageVector = when (tab) {
                      SimulatorTab.CODE -> if (selected) Icons.Filled.Code else Icons.Outlined.Code
                      SimulatorTab.CPU_RAM -> if (selected) Icons.Filled.Memory else Icons.Outlined.Memory
                      SimulatorTab.IO_LAB -> if (selected) Icons.Filled.DeveloperBoard else Icons.Outlined.DeveloperBoard
                      SimulatorTab.ISA_REF -> if (selected) Icons.AutoMirrored.Filled.MenuBook else Icons.AutoMirrored.Outlined.MenuBook
                    },
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label) },
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        when (widthClass) {
          LayoutWidthClass.COMPACT -> {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
              when (uiState.activeTab) {
                SimulatorTab.CODE -> CodeEditorPane(
                  uiState = uiState,
                  onCodeChange = viewModel::onCodeValueChange,
                  onInsertSnippet = viewModel::insertSnippet,
                  onToggleHexListing = viewModel::toggleHexListing,
                  onRequestNewProgram = requestNewProgram,
                  onRequestSaveProgram = requestSaveProgram,
                  onRequestDeleteProgram = requestDeleteActiveProgram,
                  onDismissProgramError = viewModel::dismissProgramError,
                )
                SimulatorTab.CPU_RAM -> CpuRamPane(
                  uiState = uiState,
                  formatByte = viewModel::formatByte,
                  formatHex16 = viewModel::formatHex16,
                  onSelectMemorySpace = viewModel::selectMemorySpace,
                  onStepMemoryPage = viewModel::stepMemoryPage,
                  onSetMemoryPageBase = viewModel::setMemoryPageBase,
                  onToggleEaPin = viewModel::toggleEaPin,
                  onReadMemoryByte = viewModel::readMemoryByte,
                  onWriteMemoryByte = viewModel::writeMemoryByte,
                  onWriteMemoryBatch = viewModel::writeMemoryBytesBatch,
                  onClearMemorySpace = viewModel::clearMemorySpace,
                )
                SimulatorTab.IO_LAB -> IoHardwareLabPane(
                  uiState = uiState,
                  onToggleExternalPin = viewModel::toggleExternalPin,
                  onToggleSevenSegMode = viewModel::toggleSevenSegMode,
                  onToggleKeypadKey = viewModel::toggleKeypadKey,
                  onSetAdcInput = viewModel::setAdcInput,
                  onClearPwmWaveform = viewModel::clearPwmWaveform,
                  onClearSerial = viewModel::clearSerialLog,
                )
                SimulatorTab.ISA_REF -> IsaReferencePane(
                  searchQuery = uiState.isaSearchQuery,
                  selectedCategory = uiState.isaCategoryFilter,
                  onSearchChange = viewModel::updateIsaSearch,
                  onCategoryChange = viewModel::updateIsaCategory,
                  onInsertExample = { ex ->
                    viewModel.insertSnippet(ex)
                    viewModel.selectTab(SimulatorTab.CODE)
                  },
                )
              }
            }
          }

          LayoutWidthClass.MEDIUM -> {
            Row(modifier = Modifier.fillMaxSize()) {
              NavigationRail(
                containerColor = MaterialTheme.colorScheme.surface,
              ) {
                InspectorPane.entries.forEach { pane ->
                  val selected = uiState.mediumInspectorPane == pane
                  NavigationRailItem(
                    selected = selected,
                    onClick = { viewModel.selectMediumInspectorPane(pane) },
                    modifier = Modifier.testTag("rail_pane_${pane.name.lowercase()}"),
                    icon = {
                      Icon(
                        imageVector = when (pane) {
                          InspectorPane.CPU_RAM -> if (selected) Icons.Filled.Memory else Icons.Outlined.Memory
                          InspectorPane.IO_LAB -> if (selected) Icons.Filled.DeveloperBoard else Icons.Outlined.DeveloperBoard
                          InspectorPane.ISA_REF -> if (selected) Icons.AutoMirrored.Filled.MenuBook else Icons.AutoMirrored.Outlined.MenuBook
                        },
                        contentDescription = pane.label,
                      )
                    },
                    label = { Text(pane.label) },
                  )
                }
              }
              VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

              Row(
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                CodeEditorPane(
                  uiState = uiState,
                  onCodeChange = viewModel::onCodeValueChange,
                  onInsertSnippet = viewModel::insertSnippet,
                  onToggleHexListing = viewModel::toggleHexListing,
                  onRequestNewProgram = requestNewProgram,
                  onRequestSaveProgram = requestSaveProgram,
                  onRequestDeleteProgram = requestDeleteActiveProgram,
                  onDismissProgramError = viewModel::dismissProgramError,
                  modifier = Modifier.weight(0.52f),
                )

                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Box(modifier = Modifier.weight(0.48f)) {
                  when (uiState.mediumInspectorPane) {
                    InspectorPane.CPU_RAM -> CpuRamPane(
                      uiState = uiState,
                      formatByte = viewModel::formatByte,
                      formatHex16 = viewModel::formatHex16,
                      onSelectMemorySpace = viewModel::selectMemorySpace,
                      onStepMemoryPage = viewModel::stepMemoryPage,
                      onSetMemoryPageBase = viewModel::setMemoryPageBase,
                      onToggleEaPin = viewModel::toggleEaPin,
                      onReadMemoryByte = viewModel::readMemoryByte,
                      onWriteMemoryByte = viewModel::writeMemoryByte,
                      onWriteMemoryBatch = viewModel::writeMemoryBytesBatch,
                      onClearMemorySpace = viewModel::clearMemorySpace,
                    )
                    InspectorPane.IO_LAB -> IoHardwareLabPane(
                      uiState = uiState,
                      onToggleExternalPin = viewModel::toggleExternalPin,
                      onToggleSevenSegMode = viewModel::toggleSevenSegMode,
                      onToggleKeypadKey = viewModel::toggleKeypadKey,
                      onSetAdcInput = viewModel::setAdcInput,
                      onClearPwmWaveform = viewModel::clearPwmWaveform,
                      onClearSerial = viewModel::clearSerialLog,
                    )
                    InspectorPane.ISA_REF -> IsaReferencePane(
                      searchQuery = uiState.isaSearchQuery,
                      selectedCategory = uiState.isaCategoryFilter,
                      onSearchChange = viewModel::updateIsaSearch,
                      onCategoryChange = viewModel::updateIsaCategory,
                      onInsertExample = { ex -> viewModel.insertSnippet(ex) },
                    )
                  }
                }
              }
            }
          }

          LayoutWidthClass.EXPANDED -> {
            Row(
              modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              CodeEditorPane(
                uiState = uiState,
                onCodeChange = viewModel::onCodeValueChange,
                onInsertSnippet = viewModel::insertSnippet,
                onToggleHexListing = viewModel::toggleHexListing,
                onRequestNewProgram = requestNewProgram,
                onRequestSaveProgram = requestSaveProgram,
                onRequestDeleteProgram = requestDeleteActiveProgram,
                onDismissProgramError = viewModel::dismissProgramError,
                modifier = Modifier.weight(0.38f),
              )

              VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

              CpuRamPane(
                uiState = uiState,
                formatByte = viewModel::formatByte,
                formatHex16 = viewModel::formatHex16,
                onSelectMemorySpace = viewModel::selectMemorySpace,
                onStepMemoryPage = viewModel::stepMemoryPage,
                onSetMemoryPageBase = viewModel::setMemoryPageBase,
                onToggleEaPin = viewModel::toggleEaPin,
                onReadMemoryByte = viewModel::readMemoryByte,
                onWriteMemoryByte = viewModel::writeMemoryByte,
                onWriteMemoryBatch = viewModel::writeMemoryBytesBatch,
                onClearMemorySpace = viewModel::clearMemorySpace,
                modifier = Modifier.weight(0.31f),
              )

              VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

              Column(
                modifier = Modifier.weight(0.31f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  ExpandedColumnSwitch(
                    label = "I/O Hardware Lab",
                    selected = !expandedRightIsIsa,
                    onClick = { expandedRightIsIsa = false },
                    modifier = Modifier.weight(1f),
                  )
                  ExpandedColumnSwitch(
                    label = "ISA Reference",
                    selected = expandedRightIsIsa,
                    onClick = { expandedRightIsIsa = true },
                    modifier = Modifier.weight(1f),
                  )
                }

                Box(modifier = Modifier.weight(1f)) {
                  if (expandedRightIsIsa) {
                    IsaReferencePane(
                      searchQuery = uiState.isaSearchQuery,
                      selectedCategory = uiState.isaCategoryFilter,
                      onSearchChange = viewModel::updateIsaSearch,
                      onCategoryChange = viewModel::updateIsaCategory,
                      onInsertExample = { ex -> viewModel.insertSnippet(ex) },
                    )
                  } else {
                    IoHardwareLabPane(
                      uiState = uiState,
                      onToggleExternalPin = viewModel::toggleExternalPin,
                      onToggleSevenSegMode = viewModel::toggleSevenSegMode,
                      onToggleKeypadKey = viewModel::toggleKeypadKey,
                      onSetAdcInput = viewModel::setAdcInput,
                      onClearPwmWaveform = viewModel::clearPwmWaveform,
                      onClearSerial = viewModel::clearSerialLog,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showSamplesSheet) {
    SamplePickerSheet(
      selectedSampleId = uiState.selectedSampleId,
      activeSavedProgramId = uiState.activeSavedProgramId,
      savedProgramsState = uiState.savedProgramsState,
      onSelectSample = viewModel::loadSample,
      onSelectSavedProgram = viewModel::loadSavedProgram,
      onRequestDeleteSavedProgram = { program ->
        pendingDeleteProgram = program.id to program.title
      },
      onRequestNewProgram = requestNewProgram,
      onDismiss = { showSamplesSheet = false },
    )
  }

  if (showSaveDialog) {
    SaveProgramDialog(
      initialTitle = uiState.activeProgramTitle,
      isUpdatingExisting = uiState.activeSavedProgramId != null,
      onSave = { title, saveAsNew ->
        viewModel.saveProgram(title, saveAsNew = saveAsNew)
        showSaveDialog = false
        if (createNewAfterSave) {
          createNewAfterSave = false
          viewModel.createNewProgram()
        }
      },
      onDismiss = {
        showSaveDialog = false
        createNewAfterSave = false
      },
    )
  }

  pendingDeleteProgram?.let { (programId, title) ->
    DeleteProgramDialog(
      programTitle = title,
      onConfirmDelete = {
        viewModel.deleteSavedProgram(programId, title)
        pendingDeleteProgram = null
      },
      onDismiss = { pendingDeleteProgram = null },
    )
  }

  if (showUnsavedNewDialog) {
    UnsavedChangesDialog(
      onDiscardAndCreateNew = {
        showUnsavedNewDialog = false
        viewModel.createNewProgram()
      },
      onSaveFirst = {
        showUnsavedNewDialog = false
        if (uiState.activeSavedProgramId != null) {
          viewModel.saveProgram(uiState.activeProgramTitle, saveAsNew = false)
          viewModel.createNewProgram()
        } else {
          createNewAfterSave = true
          showSaveDialog = true
        }
      },
      onDismiss = { showUnsavedNewDialog = false },
    )
  }

  if (showSignOutDialog) {
    AlertDialog(
      onDismissRequest = { showSignOutDialog = false },
      title = { Text("Sign Out", fontWeight = FontWeight.Bold) },
      text = {
        Text(
          text = userEmail?.let { "Signed in as $it.\nSign out of Sim8051?" }
            ?: "Sign out of Sim8051?",
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showSignOutDialog = false
            onSignOut()
          },
          modifier = Modifier.testTag("confirm_sign_out_button"),
        ) {
          Text(stringResource(R.string.action_sign_out))
        }
      },
      dismissButton = {
        TextButton(onClick = { showSignOutDialog = false }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }
}

@Composable
private fun ExpandedColumnSwitch(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(
      1.dp,
      if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
    ),
    modifier = modifier
      .clip(RoundedCornerShape(8.dp))
      .clickable(onClick = onClick),
  ) {
    Box(
      modifier = Modifier.padding(vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
