package com.fractanomics.crosstraining.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fractanomics.crosstraining.data.ExerciseIllustrationCatalog
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.ui.theme.BorderDarkModeSubtle
import com.fractanomics.crosstraining.ui.theme.DarkSurfaceContainer
import kotlin.math.roundToInt

private val ScrimOverlayBackground = Color(0xD6101012)
private val ScrimOverlayContent = Color(0xFFF4F4F5)
private val ZoomBackdropColor = Color(0xFF0A0A0C)
private val ZoomSecondaryText = Color(0xFFA1A1AA)
private val ZoomControlSurface = Color(0xFF27272C)
private val ZoomAccentBronze = Color(0xFFD49B6A)
private val ZoomAccentOnBronze = Color(0xFF1A1109)

/**
 * Compact square thumbnail showing the exercise's bundled Dark Graphite illustration.
 * Marked decorative (`contentDescription = null`) so enclosing list rows retain crisp,
 * single-announcement TalkBack semantics.
 */
@Composable
fun ExerciseIllustrationThumbnail(
    exercise: Exercise,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    cornerRadius: Dp = 10.dp
) {
    val illustration = remember(exercise.name, exercise.category) {
        ExerciseIllustrationCatalog.resolve(exercise)
    }
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(cornerRadius),
        color = DarkSurfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Image(
            painter = painterResource(id = illustration.resId),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
        )
    }
}

/**
 * Large 4:3 framed hero illustration card with a WCAG-safe dark scrim zoom affordance.
 * Tapping opens [ExerciseIllustrationZoomDialog].
 */
@Composable
fun ExerciseIllustrationHeroCard(
    exercise: Exercise,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val illustration = remember(exercise.name, exercise.category) {
        ExerciseIllustrationCatalog.resolve(exercise)
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "Expand illustration for ${exercise.name}"
            },
        shape = RoundedCornerShape(12.dp),
        color = DarkSurfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = illustration.resId),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
            )

            if (illustration.isFallback) {
                Surface(
                    color = ScrimOverlayBackground,
                    contentColor = ScrimOverlayContent,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "${exercise.category.label} illustration",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                color = ScrimOverlayBackground,
                contentColor = ScrimOverlayContent,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInFull,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Zoom",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

/**
 * Fullscreen pinch/pan/double-tap zoomable viewer for inspecting exercise setup,
 * joint angles, and anchor positions across any app theme.
 */
@Composable
fun ExerciseIllustrationZoomDialog(
    exercise: Exercise,
    subtitle: String? = null,
    onDismiss: () -> Unit
) {
    val illustration = remember(exercise.name, exercise.category) {
        ExerciseIllustrationCatalog.resolve(exercise)
    }
    var scale by remember(exercise.id) { mutableFloatStateOf(1f) }
    var offset by remember(exercise.id) { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    fun applyZoom(targetScale: Float) {
        val clamped = targetScale.coerceIn(1f, 3.5f)
        scale = clamped
        if (clamped <= 1.01f) {
            offset = Offset.Zero
        } else if (containerSize.width > 0 && containerSize.height > 0) {
            val maxX = (containerSize.width * (clamped - 1f)) / 2f
            val maxY = (containerSize.height * (clamped - 1f)) / 2f
            offset = Offset(
                x = offset.x.coerceIn(-maxX, maxX),
                y = offset.y.coerceIn(-maxY, maxY)
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = ZoomBackdropColor,
            contentColor = ScrimOverlayContent
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = exercise.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ScrimOverlayContent,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = ZoomSecondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        color = Color(0x1FFFFFFF),
                        contentColor = ScrimOverlayContent,
                        shape = CircleShape
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Close illustration" }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = null
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DarkSurfaceContainer)
                        .border(1.dp, BorderDarkModeSubtle, RoundedCornerShape(16.dp))
                        .onSizeChanged { containerSize = it }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.05f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.2f
                                    }
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 3.5f)
                                if (newScale <= 1.01f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    val maxX = (containerSize.width * (newScale - 1f)) / 2f
                                    val maxY = (containerSize.height * (newScale - 1f)) / 2f
                                    scale = newScale
                                    offset = Offset(
                                        x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                        y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                    )
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = illustration.resId),
                        contentDescription = "${exercise.name} illustration",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                    )

                    Surface(
                        color = ScrimOverlayBackground,
                        contentColor = ScrimOverlayContent,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "${(scale * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ZoomPresetButton(
                            label = "1.0× Fit",
                            selected = scale <= 1.15f,
                            onClick = { applyZoom(1f) }
                        )
                        ZoomPresetButton(
                            label = "1.75×",
                            selected = scale in 1.5f..2.0f,
                            onClick = { applyZoom(1.75f) }
                        )
                        ZoomPresetButton(
                            label = "2.5×",
                            selected = scale >= 2.25f,
                            onClick = { applyZoom(2.5f) }
                        )
                    }
                    Text(
                        text = "Pinch to zoom · Drag to pan · Double-tap to reset",
                        style = MaterialTheme.typography.labelSmall,
                        color = ZoomSecondaryText,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoomPresetButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) ZoomAccentBronze else ZoomControlSurface,
            contentColor = if (selected) ZoomAccentOnBronze else ScrimOverlayContent
        ),
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium)
    }
}
