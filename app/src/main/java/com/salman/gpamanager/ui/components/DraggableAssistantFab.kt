package com.salman.gpamanager.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun DraggableAssistantFab(
    yRatio: Float,
    onDragYRatioChanged: (Float) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val maxHeightPx = constraints.maxHeight.toFloat()
        val fabSizePx = with(density) { 42.dp.toPx() }
        val minYPx = with(density) { 70.dp.toPx() }
        val maxYPx = (maxHeightPx - fabSizePx - with(density) { 84.dp.toPx() }).coerceAtLeast(minYPx)

        var isDragging by remember { mutableStateOf(false) }

        var offsetYPx by remember(yRatio, maxHeightPx) {
            mutableFloatStateOf((maxHeightPx * yRatio.coerceIn(0.1f, 0.9f)).coerceIn(minYPx, maxYPx))
        }

        val targetAlpha = if (isDragging) 0.90f else 0.40f
        val animatedAlpha by animateFloatAsState(
            targetValue = targetAlpha,
            animationSpec = tween(durationMillis = 300),
            label = "FabAlpha"
        )

        Box(
            modifier = modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(0, offsetYPx.roundToInt()) }
                .padding(start = 12.dp)
                .size(42.dp)
                .graphicsLayer { alpha = animatedAlpha }
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { isDragging = true },
                        onDragEnd = {
                            isDragging = false
                            val newRatio = if (maxHeightPx > 0f) offsetYPx / maxHeightPx else 0.78f
                            onDragYRatioChanged(newRatio)
                        },
                        onDragCancel = { isDragging = false },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            offsetYPx = (offsetYPx + dragAmount.y).coerceIn(minYPx, maxYPx)
                        }
                    )
                }
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Academic Assistant",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
