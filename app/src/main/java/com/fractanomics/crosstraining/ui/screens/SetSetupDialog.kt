package com.fractanomics.crosstraining.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fractanomics.crosstraining.data.model.DropKind
import com.fractanomics.crosstraining.data.model.DropStep
import com.fractanomics.crosstraining.data.model.EffortScale
import com.fractanomics.crosstraining.data.model.EffortTarget
import com.fractanomics.crosstraining.data.model.ExecutionTag
import com.fractanomics.crosstraining.data.model.ExerciseSetSetup
import com.fractanomics.crosstraining.data.model.LoadBasis
import com.fractanomics.crosstraining.data.model.LoadPrescription
import com.fractanomics.crosstraining.data.model.PausedBoutKind
import com.fractanomics.crosstraining.data.model.PrescribedSet
import com.fractanomics.crosstraining.data.model.RepTarget
import com.fractanomics.crosstraining.data.model.RomZone
import com.fractanomics.crosstraining.data.model.SetPattern
import com.fractanomics.crosstraining.data.model.SetRole
import com.fractanomics.crosstraining.data.model.StructuralModifier
import com.fractanomics.crosstraining.data.model.TempoTarget
import com.fractanomics.crosstraining.ui.theme.OchreContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreContainerLight
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerDark
import com.fractanomics.crosstraining.ui.theme.OchreOnContainerLight
import com.fractanomics.crosstraining.ui.theme.OchreWarningDark
import com.fractanomics.crosstraining.ui.theme.OchreWarningLight
import com.fractanomics.crosstraining.ui.theme.isAppDarkTheme
import com.fractanomics.crosstraining.util.DailyRoutineTimerSpec
import com.fractanomics.crosstraining.util.SetPatternScaffold
import com.fractanomics.crosstraining.util.SetSetupSummaryFormatter
import com.fractanomics.crosstraining.util.SetSetupValidator
import java.util.UUID
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Edge-to-edge full-screen Compose Dialog for configuring bodybuilding / Heavy Duty
 * [ExerciseSetSetup] on a standalone `EXERCISE` (primary or custom alternative override).
 *
 * Hosted directly over `DailyRoutineComposerSheet` so the parent sheet stays mounted with its
 * exact scroll offset and avoids stacked Material 3 bottom-sheet gesture/IME conflicts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetSetupDialog(
    exerciseName: String,
    contextBadge: String, // "PRIMARY" or "ALT · CUSTOM"
    initialSetup: ExerciseSetSetup,
    waveTimerSpec: DailyRoutineTimerSpec? = null,
    hasRecorded1Rm: Boolean = false,
    weightUnit: String = "kg",
    onDismiss: () -> Unit,
    onApply: (ExerciseSetSetup) -> Unit
) {
    val isDark = isAppDarkTheme()
    val warningBg = if (isDark) OchreContainerDark else OchreContainerLight
    val warningFg = if (isDark) OchreOnContainerDark else OchreOnContainerLight
    val warningAccent = if (isDark) OchreWarningDark else OchreWarningLight

    var workingSetup by remember(initialSetup) { mutableStateOf(initialSetup) }
    var isDirty by remember(initialSetup) { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var pendingPatternSwitch by remember { mutableStateOf<SetPattern?>(null) }
    var defaultsExpanded by remember { mutableStateOf(false) }
    var modifierTraySetIndex by remember { mutableStateOf<Int?>(null) }
    var tempoPickerSetIndex by remember { mutableStateOf<Int?>(null) }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val fontScale = LocalConfiguration.current.fontScale

    val validation = remember(workingSetup, waveTimerSpec, hasRecorded1Rm) {
        SetSetupValidator.validate(
            setup = workingSetup,
            waveIntervalSeconds = waveTimerSpec?.waveIntervalSeconds,
            hasRecorded1Rm = hasRecorded1Rm
        )
    }
    val estRange = remember(workingSetup) { SetSetupValidator.estimateTotalMinutesRange(workingSetup) }

    fun updateSetup(transform: (ExerciseSetSetup) -> ExerciseSetSetup) {
        workingSetup = transform(workingSetup)
        isDirty = true
    }

    fun updateSet(index: Int, transform: (PrescribedSet) -> PrescribedSet) {
        updateSetup { cur ->
            if (index !in cur.sets.indices) return@updateSetup cur
            val next = cur.sets.toMutableList()
            next[index] = transform(next[index])
            cur.copy(sets = next)
        }
    }

    fun attemptClose() {
        if (isDirty) showDiscardDialog = true else onDismiss()
    }

    Dialog(
        onDismissRequest = { attemptClose() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(enabled = true) { attemptClose() }

        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize()
        ) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.statusBarsPadding()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = { attemptClose() },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Close Set Setup"
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Set Setup",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.tertiaryContainer
                                        ) {
                                            Text(
                                                text = contextBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = exerciseName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = { if (validation.isValid) onApply(workingSetup) },
                                    enabled = validation.isValid,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Apply", fontWeight = FontWeight.SemiBold)
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                },
                bottomBar = {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                if (!validation.isValid) {
                                    val firstIssue = validation.blockingErrors.first()
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .semantics { liveRegion = LiveRegionMode.Polite }
                                            .clickable {
                                                firstIssue.setIndex?.let { idx ->
                                                    scope.launch { listState.animateScrollToItem(idx + 2) }
                                                }
                                            }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ErrorOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "${validation.blockingErrors.size} issue(s): ${firstIssue.message}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                } else {
                                    Column(modifier = Modifier.weight(1f)) {
                                        val wuPart = if (workingSetup.warmupOrFeederCount > 0) {
                                            " · ${workingSetup.warmupOrFeederCount} WU/FD"
                                        } else {
                                            ""
                                        }
                                        Text(
                                            text = "${workingSetup.effectiveWorkingSetCount} effective$wuPart · Est. ${estRange.first}–${estRange.last} min",
                                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (validation.warnings.isNotEmpty()) {
                                            Text(
                                                text = "${validation.warnings.size} warning(s) · ${validation.warnings.first().message}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = warningFg,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                    ) {
                        // Item 0: Pattern scaffold strip
                        item(key = "pattern_strip") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Progression Pattern",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(SetPattern.entries) { pattern ->
                                        val selected = workingSetup.pattern == pattern && workingSetup.unknownPatternToken == null
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                if (selected) return@FilterChip
                                                if (isDirty || workingSetup.isAdvanced()) {
                                                    pendingPatternSwitch = pattern
                                                } else {
                                                    updateSetup { SetPatternScaffold.create(pattern) }
                                                }
                                            },
                                            label = { Text(pattern.shortLabel, maxLines = 1) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Item 1: Shared defaults & wave context
                        item(key = "defaults_card") {
                            OutlinedCard(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clickable { defaultsExpanded = !defaultsExpanded }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Timer,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            val waveText = if (waveTimerSpec != null) {
                                                "Wave ON: ${waveTimerSpec.formatCompactSummary()}"
                                            } else {
                                                "Wave OFF · Per-set rest active"
                                            }
                                            Text(
                                                text = "Defaults (${workingSetup.defaults.effortScale.label}) · $waveText",
                                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = if (defaultsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                            contentDescription = if (defaultsExpanded) "Collapse defaults" else "Expand defaults"
                                        )
                                    }
                                    if (defaultsExpanded) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.horizontalScroll(rememberScrollState())
                                            ) {
                                                Text("Effort:", style = MaterialTheme.typography.labelMedium)
                                                EffortScale.entries.forEach { scale ->
                                                    FilterChip(
                                                        selected = workingSetup.defaults.effortScale == scale,
                                                        onClick = {
                                                            updateSetup { it.copy(defaults = it.defaults.copy(effortScale = scale)) }
                                                        },
                                                        label = { Text(scale.label) },
                                                        modifier = Modifier.heightIn(min = 48.dp)
                                                    )
                                                }
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.horizontalScroll(rememberScrollState())
                                            ) {
                                                Text("Default load:", style = MaterialTheme.typography.labelMedium)
                                                LoadBasis.entries.forEach { basis ->
                                                    FilterChip(
                                                        selected = workingSetup.defaults.loadBasis == basis,
                                                        onClick = {
                                                            updateSetup { it.copy(defaults = it.defaults.copy(loadBasis = basis)) }
                                                        },
                                                        label = { Text(basis.shortLabel) },
                                                        modifier = Modifier.heightIn(min = 48.dp)
                                                    )
                                                }
                                            }
                                            if (waveTimerSpec != null) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = warningBg,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = "Wave timer controls set-to-set starts. Intra-set pauses (Rest-Pause, Cluster, Hold) still run inside each set.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = warningFg,
                                                        modifier = Modifier.padding(10.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Per-set cards (index offset = 2)
                        itemsIndexed(
                            items = workingSetup.sets,
                            key = { _, s -> s.id }
                        ) { idx, set ->
                            val rowErrors = validation.blockingErrors.filter { it.setIndex == idx }
                            val rowWarnings = validation.warnings.filter { it.setIndex == idx }
                            PrescribedSetEditorCard(
                                index = idx,
                                totalSets = workingSetup.sets.size,
                                set = set,
                                effortScale = workingSetup.defaults.effortScale,
                                waveTimerOn = waveTimerSpec != null,
                                weightUnit = weightUnit,
                                errors = rowErrors.map { it.message },
                                warnings = rowWarnings.map { it.message },
                                warningBg = warningBg,
                                warningFg = warningFg,
                                warningAccent = warningAccent,
                                onMoveUp = {
                                    if (idx > 0) {
                                        updateSetup { cur ->
                                            val next = cur.sets.toMutableList()
                                            val tmp = next[idx - 1]
                                            next[idx - 1] = next[idx]
                                            next[idx] = tmp
                                            cur.copy(sets = next)
                                        }
                                    }
                                },
                                onMoveDown = {
                                    if (idx < workingSetup.sets.lastIndex) {
                                        updateSetup { cur ->
                                            val next = cur.sets.toMutableList()
                                            val tmp = next[idx + 1]
                                            next[idx + 1] = next[idx]
                                            next[idx] = tmp
                                            cur.copy(sets = next)
                                        }
                                    }
                                },
                                onDuplicate = {
                                    updateSetup { cur ->
                                        val next = cur.sets.toMutableList()
                                        next.add(idx + 1, set.copy(id = "set-${UUID.randomUUID().toString().take(8)}"))
                                        cur.copy(sets = next)
                                    }
                                },
                                onRemove = {
                                    if (workingSetup.sets.size > 1) {
                                        updateSetup { cur ->
                                            cur.copy(sets = cur.sets.filterIndexed { i, _ -> i != idx })
                                        }
                                    }
                                },
                                onUpdateSet = { transformed -> updateSet(idx) { transformed } },
                                onOpenTempoPicker = { tempoPickerSetIndex = idx },
                                onOpenModifierTray = { modifierTraySetIndex = idx }
                            )
                        }

                        // Add row buttons
                        item(key = "add_row_controls") {
                            val stack = shouldStackCompactActions(fontScale)
                            val addWorking: () -> Unit = {
                                updateSetup { cur ->
                                    val defaultLoad = when (cur.defaults.loadBasis) {
                                        LoadBasis.AUTOREGULATED -> LoadPrescription.Autoregulated
                                        LoadBasis.RELATIVE_TO_TOP -> LoadPrescription.RelativeToTop(1.0)
                                        LoadBasis.PERCENT_OF_1RM -> LoadPrescription.PercentOf1Rm(75.0)
                                        LoadBasis.FIXED_WEIGHT -> LoadPrescription.FixedWeight(60.0)
                                    }
                                    val newSet = PrescribedSet(
                                        id = "set-${UUID.randomUUID().toString().take(8)}",
                                        role = SetRole.WORKING,
                                        reps = RepTarget.Fixed(8),
                                        load = defaultLoad,
                                        tempo = cur.defaults.tempo
                                    )
                                    cur.copy(sets = cur.sets + newSet)
                                }
                            }
                            val addBackoff: () -> Unit = {
                                updateSetup { cur ->
                                    val newSet = PrescribedSet(
                                        id = "set-${UUID.randomUUID().toString().take(8)}",
                                        role = SetRole.BACK_OFF,
                                        reps = RepTarget.Range(8, 10),
                                        load = LoadPrescription.RelativeToTop(0.85, displayAsOffset = true),
                                        effort = EffortTarget(rir = 1.0),
                                        restSec = 150
                                    )
                                    cur.copy(sets = cur.sets + newSet)
                                }
                            }
                            val addWarmup: () -> Unit = {
                                updateSetup { cur ->
                                    val wu = PrescribedSet(
                                        id = "set-${UUID.randomUUID().toString().take(8)}",
                                        role = SetRole.WARM_UP,
                                        reps = RepTarget.Fixed(12),
                                        load = LoadPrescription.RelativeToTop(0.50),
                                        restSec = 60
                                    )
                                    cur.copy(sets = listOf(wu) + cur.sets)
                                }
                            }

                            if (stack) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = addWorking, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add Set")
                                    }
                                    OutlinedButton(onClick = addBackoff, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add Back-off")
                                    }
                                    TextButton(onClick = addWarmup, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                        Text("+ Prepend Warm-up")
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(onClick = addWorking, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Add Set", maxLines = 1)
                                        }
                                        OutlinedButton(onClick = addBackoff, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Add Back-off", maxLines = 1)
                                        }
                                    }
                                    TextButton(onClick = addWarmup, modifier = Modifier.heightIn(min = 48.dp)) {
                                        Text("+ Prepend Warm-up")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Discard unsaved changes confirmation
    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard set setup changes?") },
            text = { Text("You have unapplied changes in this Set Setup editor.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        if (validation.isValid) onApply(workingSetup)
                    },
                    enabled = validation.isValid
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showDiscardDialog = false }) { Text("Keep editing") }
                    TextButton(
                        onClick = {
                            showDiscardDialog = false
                            onDismiss()
                        }
                    ) {
                        Text("Discard", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        )
    }

    // Switch pattern confirmation
    pendingPatternSwitch?.let { nextPattern ->
        AlertDialog(
            onDismissRequest = { pendingPatternSwitch = null },
            title = { Text("Replace current sets?") },
            text = {
                Text("Replace your current set rows with the ${nextPattern.displayLabel} template? Your free-text exercise note stays untouched.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingPatternSwitch = null
                        updateSetup { SetPatternScaffold.create(nextPattern) }
                    }
                ) {
                    Text("Replace")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPatternSwitch = null }) { Text("Cancel") }
            }
        )
    }

    // Tempo picker dialog
    tempoPickerSetIndex?.let { idx ->
        val currentSet = workingSetup.sets.getOrNull(idx)
        if (currentSet != null) {
            TempoPickerDialog(
                initialTempo = currentSet.tempo ?: workingSetup.defaults.tempo,
                onDismiss = { tempoPickerSetIndex = null },
                onSelect = { tempo ->
                    updateSet(idx) { it.copy(tempo = tempo) }
                    tempoPickerSetIndex = null
                }
            )
        }
    }

    // Intensity modifier & execution tag selector dialog
    modifierTraySetIndex?.let { idx ->
        val currentSet = workingSetup.sets.getOrNull(idx)
        if (currentSet != null) {
            IntensityModifierTrayDialog(
                currentSet = currentSet,
                onDismiss = { modifierTraySetIndex = null },
                onApplyModifier = { mod, tags ->
                    updateSet(idx) { it.copy(structuralModifier = mod, executionTags = tags) }
                    modifierTraySetIndex = null
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrescribedSetEditorCard(
    index: Int,
    totalSets: Int,
    set: PrescribedSet,
    effortScale: EffortScale,
    waveTimerOn: Boolean,
    weightUnit: String,
    errors: List<String>,
    warnings: List<String>,
    warningBg: androidx.compose.ui.graphics.Color,
    warningFg: androidx.compose.ui.graphics.Color,
    warningAccent: androidx.compose.ui.graphics.Color,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDuplicate: () -> Unit,
    onRemove: () -> Unit,
    onUpdateSet: (PrescribedSet) -> Unit,
    onOpenTempoPicker: () -> Unit,
    onOpenModifierTray: () -> Unit
) {
    var roleMenuOpen by remember { mutableStateOf(false) }
    var loadMenuOpen by remember { mutableStateOf(false) }
    var effortMenuOpen by remember { mutableStateOf(false) }

    val borderColor = when {
        errors.isNotEmpty() -> MaterialTheme.colorScheme.error
        set.role == SetRole.TOP -> MaterialTheme.colorScheme.primary
        warnings.isNotEmpty() -> warningAccent
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    OutlinedCard(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (errors.isNotEmpty() || set.role == SetRole.TOP) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row: #idx, Role Pill, Move/Dup/Remove
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "#${index + 1}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box {
                        val (bg, fg) = roleColors(set.role)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = bg,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { roleMenuOpen = true }
                                .semantics {
                                    contentDescription = "Set ${index + 1} role: ${set.role.displayLabel}, tap to change"
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(roleIcon(set.role), contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "${set.role.shortTag} · ${set.role.displayLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = fg
                                )
                            }
                        }
                        DropdownMenu(expanded = roleMenuOpen, onDismissRequest = { roleMenuOpen = false }) {
                            SetRole.entries.forEach { role ->
                                DropdownMenuItem(
                                    text = { Text("${role.shortTag} · ${role.displayLabel}") },
                                    leadingIcon = { Icon(roleIcon(role), contentDescription = null) },
                                    onClick = {
                                        roleMenuOpen = false
                                        val nextReps = if (role == SetRole.AMRAP) RepTarget.Amrap else set.reps
                                        onUpdateSet(set.copy(role = role, reps = nextReps, unknownRoleToken = null))
                                    }
                                )
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onMoveUp, enabled = index > 0, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = "Move set ${index + 1} up", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onMoveDown, enabled = index < totalSets - 1, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Move set ${index + 1} down", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDuplicate, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate set ${index + 1}", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onRemove, enabled = totalSets > 1, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Remove set ${index + 1}",
                            tint = if (totalSets > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Core prescription row (wraps cleanly under large font scale)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Reps target input
                RepTargetControl(
                    reps = set.reps,
                    onUpdate = { onUpdateSet(set.copy(reps = it)) }
                )

                // Load basis selector + value
                Box {
                    val loadLabel = when (val ld = set.load) {
                        is LoadPrescription.Autoregulated -> "Load: Auto"
                        is LoadPrescription.RelativeToTop -> "Load: ${SetSetupSummaryFormatter.formatRelativeLoad(ld)}"
                        is LoadPrescription.PercentOf1Rm -> "Load: ${SetSetupSummaryFormatter.formatNum(ld.percent)}% 1RM"
                        is LoadPrescription.FixedWeight -> "Load: ${SetSetupSummaryFormatter.formatNum(ld.value)} $weightUnit"
                        is LoadPrescription.Unknown -> "Load: ${ld.rawType}"
                    }
                    OutlinedButton(
                        onClick = { loadMenuOpen = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(loadLabel, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
                    }
                    DropdownMenu(expanded = loadMenuOpen, onDismissRequest = { loadMenuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Autoregulated (RIR/RPE)") },
                            onClick = {
                                loadMenuOpen = false
                                onUpdateSet(set.copy(load = LoadPrescription.Autoregulated))
                            }
                        )
                        listOf(0.50, 0.70, 0.75, 0.80, 0.85, 0.90, 0.95, 1.00).forEach { factor ->
                            val asOffset = factor in listOf(0.80, 0.85, 0.90, 0.95)
                            val lbl = if (asOffset) "-${((1.0 - factor) * 100).roundToInt()}% of Top" else "${(factor * 100).roundToInt()}% of Top"
                            DropdownMenuItem(
                                text = { Text(lbl) },
                                onClick = {
                                    loadMenuOpen = false
                                    onUpdateSet(set.copy(load = LoadPrescription.RelativeToTop(factor, displayAsOffset = asOffset)))
                                }
                            )
                        }
                        listOf(65.0, 75.0, 80.0, 85.0, 90.0).forEach { pct ->
                            DropdownMenuItem(
                                text = { Text("${pct.roundToInt()}% of 1RM") },
                                onClick = {
                                    loadMenuOpen = false
                                    onUpdateSet(set.copy(load = LoadPrescription.PercentOf1Rm(pct)))
                                }
                            )
                        }
                    }
                }

                // Inline load value editor for FixedWeight
                if (set.load is LoadPrescription.FixedWeight) {
                    val cur = (set.load as LoadPrescription.FixedWeight).value
                    var txt by remember(set.id) { mutableStateOf(SetSetupSummaryFormatter.formatNum(cur)) }
                    OutlinedTextField(
                        value = txt,
                        onValueChange = { raw ->
                            txt = raw
                            raw.replace(',', '.').toDoubleOrNull()?.let { v ->
                                onUpdateSet(set.copy(load = LoadPrescription.FixedWeight(v.coerceAtLeast(0.0))))
                            }
                        },
                        label = { Text(weightUnit) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.width(88.dp)
                    )
                }

                // Effort selector (RIR/RPE/Failure/Beyond Failure)
                Box {
                    val effortLabel = when (val ef = set.effort) {
                        null -> "Effort: —"
                        else -> when {
                            ef.beyondFailure -> "Fail+ (Beyond)"
                            ef.isFailure -> if (effortScale == EffortScale.RIR) "Fail (RIR 0)" else "Fail (RPE 10)"
                            ef.rir != null -> if (effortScale == EffortScale.RIR) {
                                "RIR ${SetSetupSummaryFormatter.formatNum(ef.rir)}"
                            } else {
                                "RPE ${SetSetupSummaryFormatter.formatNum(ef.rpe ?: 10.0)}"
                            }
                            else -> "Effort: —"
                        }
                    }
                    OutlinedButton(
                        onClick = { effortMenuOpen = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(effortLabel, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
                    }
                    DropdownMenu(expanded = effortMenuOpen, onDismissRequest = { effortMenuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Unset (—)") },
                            onClick = { effortMenuOpen = false; onUpdateSet(set.copy(effort = null)) }
                        )
                        listOf(3.0, 2.0, 1.0, 0.5, 0.0).forEach { rir ->
                            val lbl = if (rir == 0.0) "Failure (RIR 0 / RPE 10)" else "RIR ${SetSetupSummaryFormatter.formatNum(rir)} (RPE ${SetSetupSummaryFormatter.formatNum(10.0 - rir)})"
                            DropdownMenuItem(
                                text = { Text(lbl) },
                                onClick = { effortMenuOpen = false; onUpdateSet(set.copy(effort = EffortTarget(rir = rir, beyondFailure = false))) }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Beyond Failure (with modifier)") },
                            onClick = { effortMenuOpen = false; onUpdateSet(set.copy(effort = EffortTarget(rir = 0.0, beyondFailure = true))) }
                        )
                    }
                }
            }

            // Secondary chip row: Tempo, Rest, + Intensity
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = set.tempo != null,
                    onClick = onOpenTempoPicker,
                    label = {
                        Text(
                            text = "Tempo: ${set.tempo?.format() ?: "—"}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                )

                var restMenuOpen by remember { mutableStateOf(false) }
                Box {
                    FilterChip(
                        selected = !waveTimerOn && set.restSec != null,
                        onClick = { if (!waveTimerOn) restMenuOpen = true },
                        enabled = !waveTimerOn,
                        label = {
                            Text(
                                text = if (waveTimerOn) "Rest: Wave" else "Rest: ${set.restSec?.let { DailyRoutineTimerSpec.formatSecondsMmSs(it) } ?: "Auto"}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    DropdownMenu(expanded = restMenuOpen, onDismissRequest = { restMenuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Default (Auto)") },
                            onClick = { restMenuOpen = false; onUpdateSet(set.copy(restSec = null)) }
                        )
                        listOf(60, 90, 120, 150, 180, 240, 300).forEach { sec ->
                            DropdownMenuItem(
                                text = { Text(DailyRoutineTimerSpec.formatSecondsMmSs(sec)) },
                                onClick = { restMenuOpen = false; onUpdateSet(set.copy(restSec = sec)) }
                            )
                        }
                    }
                }

                FilterChip(
                    selected = set.structuralModifier != null || set.executionTags.isNotEmpty(),
                    onClick = onOpenModifierTray,
                    leadingIcon = { Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = {
                        val count = (if (set.structuralModifier != null) 1 else 0) + set.executionTags.size
                        Text(if (count > 0) "Intensity ($count)" else "+ Intensity")
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }

            // Active structural modifier inset
            set.structuralModifier?.let { mod ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val title = when (mod) {
                                is StructuralModifier.LoadSteps -> "${mod.kind.displayLabel} · ${mod.steps.size} step(s)"
                                is StructuralModifier.PausedBouts -> "${mod.kind.displayLabel} · ${mod.intraRestSec}s × ${mod.boutCount}"
                                is StructuralModifier.Unknown -> mod.rawType
                            }
                            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Base bout PR-eligible · Sub-bouts tracked as extension volume",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onUpdateSet(set.copy(structuralModifier = null)) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove structural modifier", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Active execution tags
            if (set.executionTags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    set.executionTags.forEachIndexed { tIdx, tag ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp)
                            ) {
                                Text(
                                    text = SetSetupSummaryFormatter.formatExecutionTagShort(tag),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Medium
                                )
                                IconButton(
                                    onClick = {
                                        onUpdateSet(set.copy(executionTags = set.executionTags.filterIndexed { i, _ -> i != tIdx }))
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove tag", modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Errors & Warnings
            errors.forEach { msg ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                        Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
            warnings.forEach { msg ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = warningBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = warningFg, modifier = Modifier.size(16.dp))
                        Text(msg, style = MaterialTheme.typography.labelSmall, color = warningFg)
                    }
                }
            }
        }
    }
}

@Composable
private fun RepTargetControl(
    reps: RepTarget,
    onUpdate: (RepTarget) -> Unit
) {
    var modeMenuOpen by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        when (reps) {
            is RepTarget.Fixed -> {
                var txt by remember(reps.reps) { mutableStateOf(reps.reps.toString()) }
                OutlinedTextField(
                    value = txt,
                    onValueChange = { raw ->
                        txt = raw
                        raw.toIntOrNull()?.let { onUpdate(RepTarget.Fixed(it.coerceAtLeast(0))) }
                    },
                    label = { Text("Reps") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(76.dp)
                )
            }
            is RepTarget.Range -> {
                var minTxt by remember(reps.min) { mutableStateOf(reps.min.toString()) }
                var maxTxt by remember(reps.max) { mutableStateOf(reps.max.toString()) }
                OutlinedTextField(
                    value = minTxt,
                    onValueChange = { raw ->
                        minTxt = raw
                        raw.toIntOrNull()?.let { onUpdate(RepTarget.Range(it.coerceAtLeast(0), reps.max)) }
                    },
                    label = { Text("Min") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(68.dp)
                )
                Text("–")
                OutlinedTextField(
                    value = maxTxt,
                    onValueChange = { raw ->
                        maxTxt = raw
                        raw.toIntOrNull()?.let { onUpdate(RepTarget.Range(reps.min, it.coerceAtLeast(0))) }
                    },
                    label = { Text("Max") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(68.dp)
                )
            }
            is RepTarget.Amrap -> {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text("AMRAP", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onTertiaryContainer, fontWeight = FontWeight.Bold)
                    }
                }
            }
            is RepTarget.IsometricHold -> {
                var secTxt by remember(reps.seconds) { mutableStateOf(reps.seconds.toString()) }
                OutlinedTextField(
                    value = secTxt,
                    onValueChange = { raw ->
                        secTxt = raw
                        raw.toIntOrNull()?.let { onUpdate(RepTarget.IsometricHold(it.coerceAtLeast(1))) }
                    },
                    label = { Text("Sec") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(80.dp)
                )
            }
        }
        Box {
            TextButton(onClick = { modeMenuOpen = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(
                    when (reps) {
                        is RepTarget.Fixed -> "Fixed"
                        is RepTarget.Range -> "Range"
                        is RepTarget.Amrap -> "AMRAP"
                        is RepTarget.IsometricHold -> "Hold"
                    },
                    style = MaterialTheme.typography.labelSmall
                )
            }
            DropdownMenu(expanded = modeMenuOpen, onDismissRequest = { modeMenuOpen = false }) {
                DropdownMenuItem(text = { Text("Fixed reps") }, onClick = { modeMenuOpen = false; onUpdate(RepTarget.Fixed(8)) })
                DropdownMenuItem(text = { Text("Rep range (e.g. 6–8)") }, onClick = { modeMenuOpen = false; onUpdate(RepTarget.Range(6, 8)) })
                DropdownMenuItem(text = { Text("AMRAP") }, onClick = { modeMenuOpen = false; onUpdate(RepTarget.Amrap) })
                DropdownMenuItem(text = { Text("Isometric hold (sec)") }, onClick = { modeMenuOpen = false; onUpdate(RepTarget.IsometricHold(20)) })
            }
        }
    }
}

@Composable
private fun TempoPickerDialog(
    initialTempo: TempoTarget?,
    onDismiss: () -> Unit,
    onSelect: (TempoTarget?) -> Unit
) {
    var e by remember { mutableStateOf((initialTempo?.eccentricSec ?: 3).toString()) }
    var b by remember { mutableStateOf((initialTempo?.bottomPauseSec ?: 1).toString()) }
    var c by remember { mutableStateOf(initialTempo?.concentric ?: "1") }
    var t by remember { mutableStateOf((initialTempo?.topPauseSec ?: 0).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tempo (E-P-C-P)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Eccentric · Bottom Pause · Concentric (X=explosive) · Top Pause", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = e, onValueChange = { e = it.take(2) }, label = { Text("E") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = b, onValueChange = { b = it.take(2) }, label = { Text("P") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = c, onValueChange = { c = it.take(2).uppercase() }, label = { Text("C") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = t, onValueChange = { t = it.take(2) }, label = { Text("P") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("3-1-1-0" to TempoTarget.CONTROLLED, "4-2-4-1" to TempoTarget.HEAVY_DUTY, "2-0-X-0" to TempoTarget.EXPLOSIVE).forEach { (lbl, preset) ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                e = preset.eccentricSec.toString()
                                b = preset.bottomPauseSec.toString()
                                c = preset.concentric
                                t = preset.topPauseSec.toString()
                            },
                            label = { Text(lbl) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = TempoTarget.parseOrNull("$e-$b-$c-$t") ?: TempoTarget.CONTROLLED
                    onSelect(parsed)
                }
            ) { Text("Set Tempo") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onSelect(null) }) { Text("Clear") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntensityModifierTrayDialog(
    currentSet: PrescribedSet,
    onDismiss: () -> Unit,
    onApplyModifier: (StructuralModifier?, List<ExecutionTag>) -> Unit
) {
    var selectedMod by remember { mutableStateOf(currentSet.structuralModifier) }
    var selectedTags by remember { mutableStateOf(currentSet.executionTags) }

    fun toggleTag(kind: String, factory: () -> ExecutionTag) {
        val existingIdx = selectedTags.indexOfFirst { tagKind(it) == kind }
        selectedTags = if (existingIdx >= 0) {
            selectedTags.filterIndexed { i, _ -> i != existingIdx }
        } else if (selectedTags.size < ExerciseSetSetup.MAX_EXECUTION_TAGS) {
            selectedTags + factory()
        } else {
            selectedTags
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Intensity & Modifiers") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Structural Modifier (choose at most 1)", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedMod == null,
                        onClick = { selectedMod = null },
                        label = { Text("None") }
                    )
                    FilterChip(
                        selected = selectedMod is StructuralModifier.PausedBouts && (selectedMod as StructuralModifier.PausedBouts).kind == PausedBoutKind.REST_PAUSE,
                        onClick = { selectedMod = StructuralModifier.PausedBouts(PausedBoutKind.REST_PAUSE, boutCount = 2, intraRestSec = 15) },
                        label = { Text("Rest-Pause") }
                    )
                    FilterChip(
                        selected = selectedMod is StructuralModifier.PausedBouts && (selectedMod as StructuralModifier.PausedBouts).kind == PausedBoutKind.MYO_REPS,
                        onClick = { selectedMod = StructuralModifier.PausedBouts(PausedBoutKind.MYO_REPS, boutCount = 3, intraRestSec = 10, stopDropOffReps = 1) },
                        label = { Text("Myo-Reps") }
                    )
                    FilterChip(
                        selected = selectedMod is StructuralModifier.PausedBouts && (selectedMod as StructuralModifier.PausedBouts).kind == PausedBoutKind.CLUSTER,
                        onClick = { selectedMod = StructuralModifier.PausedBouts(PausedBoutKind.CLUSTER, boutCount = 3, intraRestSec = 15, targetRepsPerBout = 3) },
                        label = { Text("Cluster") }
                    )
                    FilterChip(
                        selected = selectedMod is StructuralModifier.LoadSteps && (selectedMod as StructuralModifier.LoadSteps).kind == DropKind.DROP_SET,
                        onClick = { selectedMod = StructuralModifier.LoadSteps(DropKind.DROP_SET, listOf(DropStep(20.0), DropStep(20.0))) },
                        label = { Text("Drop Set") }
                    )
                    FilterChip(
                        selected = selectedMod is StructuralModifier.LoadSteps && (selectedMod as StructuralModifier.LoadSteps).kind == DropKind.MECHANICAL_DROP,
                        onClick = { selectedMod = StructuralModifier.LoadSteps(DropKind.MECHANICAL_DROP, listOf(DropStep(stageCue = "Easier leverage"))) },
                        label = { Text("Mech. Drop") }
                    )
                }

                // Inline quick params for selected structural modifier
                when (val mod = selectedMod) {
                    is StructuralModifier.PausedBouts -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            var pauseTxt by remember(mod.kind) { mutableStateOf(mod.intraRestSec.toString()) }
                            var boutsTxt by remember(mod.kind) { mutableStateOf(mod.boutCount.toString()) }
                            OutlinedTextField(
                                value = pauseTxt,
                                onValueChange = { raw ->
                                    pauseTxt = raw
                                    raw.toIntOrNull()?.let { selectedMod = mod.copy(intraRestSec = it.coerceIn(1, 120)) }
                                },
                                label = { Text("Pause (s)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = boutsTxt,
                                onValueChange = { raw ->
                                    boutsTxt = raw
                                    raw.toIntOrNull()?.let { selectedMod = mod.copy(boutCount = it.coerceIn(1, 6)) }
                                },
                                label = { Text("Mini-sets") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    is StructuralModifier.LoadSteps -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Steps: ${mod.steps.size}", style = MaterialTheme.typography.labelMedium)
                            TextButton(onClick = {
                                if (mod.steps.size < 4) {
                                    val nextStep = if (mod.kind == DropKind.DROP_SET) DropStep(20.0) else DropStep(stageCue = "Next angle")
                                    selectedMod = mod.copy(steps = mod.steps + nextStep)
                                }
                            }) { Text("+ Step") }
                            TextButton(onClick = {
                                if (mod.steps.size > 1) {
                                    selectedMod = mod.copy(steps = mod.steps.dropLast(1))
                                }
                            }) { Text("− Step") }
                        }
                    }
                    else -> Unit
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Execution Tags (up to 2)", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedTags.any { it is ExecutionTag.ForcedReps },
                        onClick = { toggleTag("FORCED_REPS") { ExecutionTag.ForcedReps(count = 2) } },
                        label = { Text("Forced Reps (+2)") }
                    )
                    FilterChip(
                        selected = selectedTags.any { it is ExecutionTag.Partials },
                        onClick = { toggleTag("PARTIALS") { ExecutionTag.Partials(count = 4, zone = RomZone.LENGTHENED) } },
                        label = { Text("Partials (Len.)") }
                    )
                    FilterChip(
                        selected = selectedTags.any { it is ExecutionTag.SlowNegatives },
                        onClick = { toggleTag("SLOW_NEGATIVES") { ExecutionTag.SlowNegatives(count = 2, eccentricSec = 6, supramaximal = false) } },
                        label = { Text("Slow Negatives") }
                    )
                    FilterChip(
                        selected = selectedTags.any { it is ExecutionTag.StaticHold },
                        onClick = { toggleTag("STATIC_HOLD") { ExecutionTag.StaticHold(seconds = 15, zone = RomZone.SHORTENED) } },
                        label = { Text("Static Hold (15s)") }
                    )
                    FilterChip(
                        selected = selectedTags.any { it is ExecutionTag.CheatReps },
                        onClick = { toggleTag("CHEAT_REPS") { ExecutionTag.CheatReps(maxExtraReps = 2) } },
                        label = { Text("Cheat Reps (+2)") }
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onApplyModifier(selectedMod, selectedTags) }) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun tagKind(tag: ExecutionTag): String = when (tag) {
    is ExecutionTag.ForcedReps -> "FORCED_REPS"
    is ExecutionTag.Partials -> "PARTIALS"
    is ExecutionTag.SlowNegatives -> "SLOW_NEGATIVES"
    is ExecutionTag.StaticHold -> "STATIC_HOLD"
    is ExecutionTag.CheatReps -> "CHEAT_REPS"
    is ExecutionTag.Unknown -> tag.rawType
}

private fun roleIcon(role: SetRole): ImageVector = when (role) {
    SetRole.WARM_UP -> Icons.Filled.Whatshot
    SetRole.FEEDER -> Icons.AutoMirrored.Filled.TrendingUp
    SetRole.TOP -> Icons.Filled.Star
    SetRole.WORKING -> Icons.Filled.FitnessCenter
    SetRole.BACK_OFF -> Icons.AutoMirrored.Filled.TrendingDown
    SetRole.AMRAP -> Icons.Filled.AllInclusive
}

@Composable
private fun roleColors(role: SetRole): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> =
    when (role) {
        SetRole.WARM_UP, SetRole.FEEDER -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        SetRole.TOP -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        SetRole.WORKING, SetRole.BACK_OFF, SetRole.AMRAP -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    }
