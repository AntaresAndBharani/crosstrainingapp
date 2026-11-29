package com.fractanomics.crosstraining.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractanomics.crosstraining.ui.draft.LibraryDraftBannerItem
import com.fractanomics.crosstraining.ui.draft.LibraryDraftKind

private fun LibraryDraftKind.bannerIcon(): ImageVector = when (this) {
    LibraryDraftKind.ROUTINE -> Icons.AutoMirrored.Filled.ListAlt
    LibraryDraftKind.COMPLEX -> Icons.Filled.ViewAgenda
    LibraryDraftKind.EXERCISE -> Icons.Filled.FitnessCenter
}

/**
 * In-tab resume card displayed above the list in Library when an unsaved draft or
 * unsaved edit exists for the active tab (Routines, Complexes, or Exercises).
 */
@Composable
fun LibraryDraftBanner(
    item: LibraryDraftBannerItem,
    onResume: () -> Unit,
    onRequestDiscard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLargeFont = LocalDensity.current.fontScale >= 1.3f

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
    ) {
        if (isLargeFont) {
            LargeFontLibraryDraftBannerContent(
                item = item,
                onResume = onResume,
                onRequestDiscard = onRequestDiscard
            )
        } else {
            CompactLibraryDraftBannerContent(
                item = item,
                onResume = onResume,
                onRequestDiscard = onRequestDiscard
            )
        }
    }
}

@Composable
private fun CompactLibraryDraftBannerContent(
    item: LibraryDraftBannerItem,
    onResume: () -> Unit,
    onRequestDiscard: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 56.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onResume)
                .semantics(mergeDescendants = true) {
                    contentDescription = item.accessibilityLabel
                }
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DraftIconBox(kind = item.kind)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DraftStatusBadge(label = item.badgeLabel)
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Resume",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        IconButton(
            onClick = onRequestDiscard,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = "Discard ${item.kind.singularLabel} draft",
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun LargeFontLibraryDraftBannerContent(
    item: LibraryDraftBannerItem,
    onResume: () -> Unit,
    onRequestDiscard: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DraftIconBox(kind = item.kind)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DraftStatusBadge(label = item.badgeLabel)
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onResume,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .semantics {
                        contentDescription = "Resume ${item.kind.singularLabel} draft: ${item.title}"
                    }
            ) {
                Text(
                    text = "Resume",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }

            OutlinedButton(
                onClick = onRequestDiscard,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Discard",
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun DraftIconBox(kind: LibraryDraftKind) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = kind.bannerIcon(),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun DraftStatusBadge(label: String) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}

/**
 * Confirmation dialog guarding destructive discard of a parked or open Library draft.
 */
@Composable
fun DiscardLibraryDraftDialog(
    kind: LibraryDraftKind,
    title: String,
    isEditMode: Boolean,
    onDismiss: () -> Unit,
    onConfirmDiscard: () -> Unit
) {
    val cleanTitle = title.trim()
    val dialogTitle = if (isEditMode) {
        "Discard unsaved edits?"
    } else {
        "Discard ${kind.singularLabel} draft?"
    }
    val body = if (isEditMode) {
        if (cleanTitle.isNotEmpty()) {
            "Your unsaved changes to \"$cleanTitle\" will be lost. The saved ${kind.singularLabel} in your library will remain unchanged."
        } else {
            "Your unsaved changes to this ${kind.singularLabel} will be lost. The saved ${kind.singularLabel} in your library will remain unchanged."
        }
    } else {
        if (cleanTitle.isNotEmpty()) {
            "Discard draft \"$cleanTitle\"? Any unsaved changes will be permanently deleted."
        } else {
            "Discard this ${kind.singularLabel} draft? Any unsaved changes will be permanently deleted."
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = { Text(body) },
        confirmButton = {
            TextButton(
                onClick = onConfirmDiscard,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = "Discard",
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Keep editing")
            }
        }
    )
}

/**
 * Three-way conflict dialog presented when starting a new or different editor item while
 * an unsaved draft of the same [LibraryDraftKind] is already parked.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryDraftConflictDialog(
    kind: LibraryDraftKind,
    existingTitle: String,
    existingIsEdit: Boolean,
    requestedActionLabel: String,
    onResumeExisting: () -> Unit,
    onReplace: () -> Unit,
    onCancel: () -> Unit
) {
    val cleanTitle = existingTitle.trim().ifBlank { "Untitled ${kind.singularLabel}" }
    val existingNoun = if (existingIsEdit) {
        "unsaved edits to \"$cleanTitle\""
    } else {
        "an unsaved ${kind.singularLabel} draft (\"$cleanTitle\")"
    }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("${kind.titleLabel} draft in progress") },
        text = {
            Text("You already have $existingNoun. Resume that draft or replace it with $requestedActionLabel?")
        },
        confirmButton = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
                TextButton(
                    onClick = onReplace,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "Replace",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                TextButton(
                    onClick = onResumeExisting,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Resume draft", fontWeight = FontWeight.Bold)
                }
            }
        }
    )
}
