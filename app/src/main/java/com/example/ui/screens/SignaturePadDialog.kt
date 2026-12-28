package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.util.AgreementMediaHelper
import com.example.util.SignatureStroke
import com.example.util.appStrings

@Composable
fun SignaturePadDialog(
    partyLabel: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit,
) {
    val s = appStrings()
    val completedStrokes = remember { mutableStateListOf<SignatureStroke>() }
    var currentPoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "${s.signPadTitle} • $partyLabel",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = s.signPadHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .onSizeChanged { canvasSize = it }
                                .pointerInput(Unit) {
                                    detectTapGestures { offset ->
                                        completedStrokes.add(SignatureStroke(listOf(offset.x to offset.y)))
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            currentPoints = listOf(start.x to start.y)
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val pos = change.position
                                            currentPoints = currentPoints + (pos.x to pos.y)
                                        },
                                        onDragEnd = {
                                            if (currentPoints.isNotEmpty()) {
                                                completedStrokes.add(SignatureStroke(currentPoints))
                                                currentPoints = emptyList()
                                            }
                                        },
                                        onDragCancel = {
                                            currentPoints = emptyList()
                                        },
                                    )
                                }
                                .testTag("signature_canvas"),
                        ) {
                            // Subtle baseline guide
                            val baselineY = size.height * 0.78f
                            drawLine(
                                color = Color(0xFFE2DDD2),
                                start = Offset(24f, baselineY),
                                end = Offset(size.width - 24f, baselineY),
                                strokeWidth = 2f,
                            )

                            val inkColor = Color(0xFF0C221D)
                            val strokeStyle = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)

                            fun drawPts(pts: List<Pair<Float, Float>>) {
                                if (pts.size == 1) {
                                    drawCircle(
                                        color = inkColor,
                                        radius = 3.2f,
                                        center = Offset(pts[0].first, pts[0].second),
                                    )
                                } else if (pts.size > 1) {
                                    val path = Path().apply {
                                        moveTo(pts[0].first, pts[0].second)
                                        for (i in 1 until pts.size) {
                                            lineTo(pts[i].first, pts[i].second)
                                        }
                                    }
                                    drawPath(path = path, color = inkColor, style = strokeStyle)
                                }
                            }

                            completedStrokes.forEach { drawPts(it.points) }
                            if (currentPoints.isNotEmpty()) drawPts(currentPoints)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            completedStrokes.clear()
                            currentPoints = emptyList()
                        },
                        modifier = Modifier.testTag("clear_signature_button"),
                    ) {
                        Text(s.clearSignBtn)
                    }

                    Row {
                        TextButton(onClick = onDismiss) { Text(s.cancel) }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val dataUrl = AgreementMediaHelper.renderStrokesToPngDataUrl(
                                    strokes = completedStrokes.toList(),
                                    canvasWidth = canvasSize.width.toFloat(),
                                    canvasHeight = canvasSize.height.toFloat(),
                                )
                                if (dataUrl.isNotBlank()) onApply(dataUrl)
                            },
                            enabled = completedStrokes.isNotEmpty() && canvasSize.width > 0 && canvasSize.height > 0,
                            modifier = Modifier.testTag("apply_signature_button"),
                        ) {
                            Text(s.applySignBtn)
                        }
                    }
                }
            }
        }
    }
}
