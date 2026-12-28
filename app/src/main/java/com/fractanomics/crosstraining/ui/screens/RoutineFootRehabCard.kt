package com.fractanomics.crosstraining.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractanomics.crosstraining.data.FootRehabCatalog
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.ui.components.ExerciseIllustrationThumbnail

/**
 * Compact completion-only card rendered inside an active workout session when a
 * Daily Routine includes an [com.fractanomics.crosstraining.data.model.ExerciseCategory.FOOT_REHAB]
 * exercise. Avoids weight/rep inputs and PR analytics while keeping timer and multi-session
 * check-off one tap away.
 */
@Composable
fun RoutineFootRehabCard(
    exercise: Exercise,
    sessionLogCount: Int,
    lastLoggedTimeLabel: String?,
    isCompleted: Boolean,
    onCardClick: () -> Unit,
    onOpenTimer: (workSeconds: Int, restSeconds: Int) -> Unit,
    onMarkDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val meta = remember(exercise) { FootRehabCatalog.resolveMetadata(exercise) }
    val stackActions = shouldStackCompactActions(LocalDensity.current.fontScale)
    val logged = isCompleted || sessionLogCount > 0

    val containerColor = if (logged) cs.secondaryContainer.copy(alpha = 0.45f) else cs.surfaceContainer
    val borderColor = if (logged) cs.primary else cs.outlineVariant
    val statusText = when {
        sessionLogCount > 1 && lastLoggedTimeLabel != null ->
            "Done $sessionLogCount× · Last $lastLoggedTimeLabel"
        sessionLogCount == 1 && lastLoggedTimeLabel != null ->
            "Done at $lastLoggedTimeLabel"
        isCompleted -> "Marked completed in session"
        else -> "Not logged yet in this session"
    }

    val infoA11y = buildString {
        append(exercise.name)
        append(", foot strength exercise, ").append(meta.intent.label)
        append(". Reference ").append(meta.prescriptionLabel).append(", ")
        append(meta.formattedRest).append(" rest. ").append(statusText)
        append(". Double-tap for full cues and history.")
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FootRehabIntentBadge(intent = meta.intent)
                Text(
                    text = "Foot Strength · Completion only",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (stackActions) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onCardClick)
                        .semantics(mergeDescendants = true) { contentDescription = infoA11y },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExerciseIllustrationThumbnail(
                        exercise = exercise,
                        size = 48.dp,
                        cornerRadius = 8.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = exercise.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = meta.formattedInlineCue,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = if (logged) cs.primary else cs.onSurfaceVariant,
                            fontWeight = if (logged) FontWeight.Medium else FontWeight.Normal
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedIconButton(
                        onClick = { onOpenTimer(meta.referenceWorkSec, meta.referenceRestSec) },
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = "Start timer for ${exercise.name}" }
                    ) {
                        Icon(Icons.Outlined.Timer, contentDescription = null)
                    }
                    RoutineFootRehabDoneButton(
                        logged = logged,
                        exerciseName = exercise.name,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onMarkDone()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onCardClick)
                            .semantics(mergeDescendants = true) { contentDescription = infoA11y },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExerciseIllustrationThumbnail(
                            exercise = exercise,
                            size = 48.dp,
                            cornerRadius = 8.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = exercise.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = cs.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = meta.formattedInlineCue,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (logged) cs.primary else cs.onSurfaceVariant,
                                fontWeight = if (logged) FontWeight.Medium else FontWeight.Normal
                            )
                        }
                    }
                    OutlinedIconButton(
                        onClick = { onOpenTimer(meta.referenceWorkSec, meta.referenceRestSec) },
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = "Start timer for ${exercise.name}" }
                    ) {
                        Icon(Icons.Outlined.Timer, contentDescription = null)
                    }
                    RoutineFootRehabDoneButton(
                        logged = logged,
                        exerciseName = exercise.name,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onMarkDone()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun RoutineFootRehabDoneButton(
    logged: Boolean,
    exerciseName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = if (logged) {
            ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
        } else {
            ButtonDefaults.buttonColors(
                containerColor = cs.primaryContainer,
                contentColor = cs.onPrimaryContainer
            )
        },
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics {
                contentDescription = if (logged) {
                    "Log another completion of $exerciseName"
                } else {
                    "Mark $exerciseName done"
                }
            }
    ) {
        if (logged) {
            Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("+1", maxLines = 1)
        } else {
            Text("Done", maxLines = 1)
        }
    }
}
