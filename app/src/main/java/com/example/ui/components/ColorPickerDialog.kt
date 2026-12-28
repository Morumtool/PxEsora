package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.bestOnColor
import com.example.data.model.contrastRatio
import com.example.data.model.parseHexColor
import com.example.data.model.toHexRgbString
import java.util.Locale
import kotlin.math.roundToInt

private val QUICK_SWATCHES: List<Color> = listOf(
    Color(0xFF0096FA), Color(0xFF2196F3), Color(0xFF3949AB), Color(0xFF6A4C93),
    Color(0xFF9C27B0), Color(0xFFE91E63), Color(0xFFFF4081), Color(0xFFD32F2F),
    Color(0xFFFF5722), Color(0xFFEF6C00), Color(0xFFFFB300), Color(0xFF558B2F),
    Color(0xFF2E7D32), Color(0xFF00897B), Color(0xFF00ACC1), Color(0xFF00D2FF),
    Color(0xFFFFFFFF), Color(0xFFF1F5F9), Color(0xFFCBD5E1), Color(0xFF64748B),
    Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0C101A), Color(0xFF000000)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPickerDialog(
    title: String,
    initialColor: Color,
    compareAgainstColor: Color?,
    hasCustomOverride: Boolean,
    onConfirm: (Color) -> Unit,
    onResetToAuto: () -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val initialHsv = remember(initialColor) { colorToHsv(initialColor) }

    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    var hexInput by remember { mutableStateOf(initialColor.toHexRgbString()) }
    var hexError by remember { mutableStateOf(false) }

    val currentColor = remember(hue, sat, value) {
        hsvToColor(hue, sat, value)
    }

    fun applyColor(c: Color) {
        val hsv = colorToHsv(c)
        hue = hsv[0]
        sat = hsv[1]
        value = hsv[2]
        hexInput = c.toHexRgbString()
        hexError = false
    }

    val contrastText = remember(currentColor, compareAgainstColor) {
        compareAgainstColor?.let { bg ->
            val ratio = contrastRatio(currentColor, bg)
            val level = when {
                ratio >= 7.0 -> "AAA"
                ratio >= 4.5 -> "AA"
                ratio >= 3.0 -> "AA大"
                else -> "低コントラスト"
            }
            String.format(Locale.US, "コントラスト %.1f:1 (%s)", ratio, level)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .testTag("color_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (hasCustomOverride) {
                        TextButton(
                            onClick = {
                                onResetToAuto()
                                onDismiss()
                            },
                            modifier = Modifier.testTag("color_picker_reset_button")
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("自動に戻す", fontSize = 12.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Before / After comparison strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .background(initialColor)
                    ) {
                        Text(
                            text = "変更前 ${initialColor.toHexRgbString()}",
                            color = bestOnColor(initialColor),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .background(currentColor)
                    ) {
                        Text(
                            text = "変更後 ${currentColor.toHexRgbString()}",
                            color = bestOnColor(currentColor),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                if (contrastText != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = contrastText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2D Saturation / Value Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    sat = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    value = (1f - offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                                    hexInput = hsvToColor(hue, sat, value).toHexRgbString()
                                    hexError = false
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    sat = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    value = (1f - change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                                    hexInput = hsvToColor(hue, sat, value).toHexRgbString()
                                    hexError = false
                                }
                            }
                    ) {
                        val pureHue = hsvToColor(hue, 1f, 1f)
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.White, pureHue)
                            )
                        )
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black)
                            )
                        )
                        val cx = sat * size.width
                        val cy = (1f - value) * size.height
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.55f),
                            radius = 12.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 3.dp.toPx())
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 10.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Hue Rainbow Slider
                Text("色相 (Hue): ${hue.roundToInt()}°", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(16.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                    ) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Red, Color.Yellow, Color.Green,
                                    Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                                )
                            )
                        )
                    }
                    Slider(
                        value = hue,
                        onValueChange = {
                            hue = it
                            hexInput = hsvToColor(hue, sat, value).toHexRgbString()
                            hexError = false
                        },
                        valueRange = 0f..360f,
                        colors = SliderDefaults.colors(
                            thumbColor = hsvToColor(hue, 1f, 1f),
                            activeTrackColor = Color.Transparent,
                            inactiveTrackColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // RGB fine-tune sliders
                val rInt = (currentColor.red * 255f).roundToInt()
                val gInt = (currentColor.green * 255f).roundToInt()
                val bInt = (currentColor.blue * 255f).roundToInt()

                RgbChannelSlider(
                    label = "R",
                    value = rInt,
                    tint = Color(0xFFEF4444),
                    onChange = { applyColor(Color(it, gInt, bInt)) }
                )
                RgbChannelSlider(
                    label = "G",
                    value = gInt,
                    tint = Color(0xFF22C55E),
                    onChange = { applyColor(Color(rInt, it, bInt)) }
                )
                RgbChannelSlider(
                    label = "B",
                    value = bInt,
                    tint = Color(0xFF3B82F6),
                    onChange = { applyColor(Color(rInt, gInt, it)) }
                )

                Spacer(modifier = Modifier.height(8.dp))

                // HEX Input
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { text ->
                        hexInput = text.take(9)
                        val parsed = parseHexColor(text)
                        if (parsed != null) {
                            val hsv = colorToHsv(parsed)
                            hue = hsv[0]
                            sat = hsv[1]
                            value = hsv[2]
                            hexError = false
                        } else {
                            hexError = text.isNotBlank()
                        }
                    },
                    label = { Text("HEXコード") },
                    placeholder = { Text("#0096FA") },
                    isError = hexError,
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = { clipboard.setText(AnnotatedString(currentColor.toHexRgbString())) }
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "HEXコピー")
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("color_picker_hex_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Quick swatches
                Text("クイックカラー", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QUICK_SWATCHES.forEach { swatch ->
                        val selected = swatch.toHexRgbString() == currentColor.toHexRgbString()
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                                .clickable { applyColor(swatch) }
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "選択中",
                                    tint = bestOnColor(swatch),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("キャンセル")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(currentColor) },
                        modifier = Modifier.testTag("color_picker_confirm_button")
                    ) {
                        Text("この色を適用", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RgbChannelSlider(
    label: String,
    value: Int,
    tint: Color,
    onChange: (Int) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = tint,
            modifier = Modifier.width(18.dp)
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(
                thumbColor = tint,
                activeTrackColor = tint
            ),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value.toString().padStart(3, ' '),
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(34.dp)
        )
    }
}

private fun colorToHsv(color: Color): FloatArray {
    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV(
        (color.red * 255f).roundToInt().coerceIn(0, 255),
        (color.green * 255f).roundToInt().coerceIn(0, 255),
        (color.blue * 255f).roundToInt().coerceIn(0, 255),
        hsv
    )
    return hsv
}

private fun hsvToColor(h: Float, s: Float, v: Float): Color {
    val argb = android.graphics.Color.HSVToColor(floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)))
    return Color(argb)
}
