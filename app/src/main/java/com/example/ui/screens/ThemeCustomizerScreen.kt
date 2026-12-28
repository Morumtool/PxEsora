package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ThemeColorSlot
import com.example.data.model.ThemeConfig
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePresets
import com.example.data.model.toComposeColor
import com.example.data.model.toHexRgbString
import com.example.data.model.toOpaqueArgbLong
import com.example.ui.components.ColorPickerDialog
import com.example.ui.theme.resolveSlotEffectiveColor
import kotlin.math.roundToInt

@Composable
fun ThemeCustomizerScreen(
    themeConfig: ThemeConfig,
    onUpdateTheme: (ThemeConfig) -> Unit,
    onResetTheme: () -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val clipboard = LocalClipboardManager.current
    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (themeConfig.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }

    var editingSlot by remember { mutableStateOf<ThemeColorSlot?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importCodeInput by remember { mutableStateOf("") }
    var showResetConfirm by remember { mutableStateOf(false) }

    editingSlot?.let { slot ->
        val currentEffective = resolveSlotEffectiveColor(slot, themeConfig, effectiveDark)
        val compareBg = when (slot) {
            ThemeColorSlot.TEXT, ThemeColorSlot.SUB_TEXT ->
                resolveSlotEffectiveColor(ThemeColorSlot.BACKGROUND, themeConfig, effectiveDark)
            ThemeColorSlot.PRIMARY, ThemeColorSlot.SECONDARY, ThemeColorSlot.TERTIARY ->
                resolveSlotEffectiveColor(ThemeColorSlot.CARD, themeConfig, effectiveDark)
            else -> null
        }
        ColorPickerDialog(
            title = "${slot.label}を選択",
            initialColor = currentEffective,
            compareAgainstColor = compareBg,
            hasCustomOverride = themeConfig.getSlotOverride(slot) != 0L,
            onConfirm = { picked ->
                onUpdateTheme(themeConfig.withSlotOverride(slot, picked.toOpaqueArgbLong()))
                editingSlot = null
            },
            onResetToAuto = {
                onUpdateTheme(themeConfig.withSlotOverride(slot, 0L))
            },
            onDismiss = { editingSlot = null }
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("テーマコードを読み込む") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "「PXTHEME:{...}」形式のコードを貼り付けて配色とレイアウトを一括適用できます。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = importCodeInput,
                        onValueChange = { importCodeInput = it },
                        label = { Text("テーマコード") },
                        placeholder = { Text("PXTHEME:{...}") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("theme_import_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        ThemeConfig.fromShareCode(importCodeInput)
                            .onSuccess { restored ->
                                onUpdateTheme(restored)
                                showImportDialog = false
                                importCodeInput = ""
                                onNotify("テーマコードを読み込みました")
                            }
                            .onFailure {
                                onNotify("テーマコードの形式が正しくありません")
                            }
                    }
                ) {
                    Text("適用")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("キャンセル") }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("テーマを初期状態に戻しますか？") },
            text = { Text("カスタム配色・角丸・余白・文字サイズがすべて初期値に戻ります。") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetTheme()
                        onNotify("テーマを初期値に戻しました")
                    }
                ) {
                    Text("リセット")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("キャンセル") }
            }
        )
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("theme_customizer_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                    }
                    Text(
                        text = "テーマ & 配色カスタマイズ",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = { showResetConfirm = true },
                    modifier = Modifier.testTag("theme_customizer_reset_button")
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "初期テーマに戻す")
                }
            }

            // Pinned Live Mini Preview
            ThemeLivePreviewCard(
                themeConfig = themeConfig,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )

            // Scrollable Controls
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp)
            ) {
                // 1. Appearance Mode & Material You
                ThemeSectionLabel("外観モード")
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                val selected = themeConfig.themeMode == mode
                                FilterChip(
                                    selected = selected,
                                    onClick = { onUpdateTheme(themeConfig.copy(themeMode = mode)) },
                                    label = { Text(mode.label, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                                )
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Spacer(modifier = Modifier.height(6.dp))
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onUpdateTheme(
                                            themeConfig.copy(useDynamicColor = !themeConfig.useDynamicColor)
                                        )
                                    }
                                    .padding(top = 10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Material You（壁紙の色と連動）",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Android 12+の端末壁紙から自動配色",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = themeConfig.useDynamicColor,
                                    onCheckedChange = {
                                        onUpdateTheme(themeConfig.copy(useDynamicColor = it))
                                    }
                                )
                            }
                        }
                    }
                }

                // 2. Curated Presets + Random Harmonized Generator
                ThemeSectionLabel("テーマプリセット (${ThemePresets.ALL.size}種)")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                ) {
                    ThemePresets.ALL.forEach { preset ->
                        val isSelected = !themeConfig.useDynamicColor &&
                            themeConfig.presetId == preset.id &&
                            !themeConfig.hasCustomOverrides
                        val pCol = (if (effectiveDark) preset.primaryDark else preset.primaryLight).toComposeColor()
                        val sCol = (if (effectiveDark) preset.secondaryDark else preset.secondaryLight).toComposeColor()
                        val tCol = preset.tertiary.toComposeColor()
                        val bgCol = (if (effectiveDark) preset.backgroundDark else preset.backgroundLight).toComposeColor()

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = bgCol,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .width(110.dp)
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) pCol else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onUpdateTheme(themeConfig.applyPreset(preset)) }
                                .testTag("theme_preset_${preset.id}")
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(pCol))
                                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(sCol))
                                    Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(tCol))
                                    Spacer(modifier = Modifier.weight(1f))
                                    if (isSelected) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = "選択中",
                                            tint = pCol,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = preset.name,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (effectiveDark) Color(0xFFE2E8F0) else Color(0xFF0F172A),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        onUpdateTheme(ThemeConfig.generateHarmonizedPalette(themeConfig, effectiveDark))
                        onNotify("調和したランダム配色を生成しました")
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(48.dp)
                        .testTag("theme_random_palette_button")
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("調和したランダム配色を自動生成", fontWeight = FontWeight.SemiBold)
                }

                // 3. Individual 9 Color Slots
                ThemeSectionLabel("個別カラーの細かい調整 (タップして編集)")
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column {
                        ThemeColorSlot.entries.forEachIndexed { index, slot ->
                            val override = themeConfig.getSlotOverride(slot)
                            val effectiveColor = resolveSlotEffectiveColor(slot, themeConfig, effectiveDark)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingSlot = slot }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("theme_slot_${slot.name.lowercase()}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(effectiveColor)
                                            .border(
                                                width = 1.5.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant,
                                                shape = CircleShape
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = slot.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = slot.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = effectiveColor.toHexRgbString(),
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (override != 0L) "カスタム" else "自動",
                                        fontSize = 10.sp,
                                        color = if (override != 0L) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                            if (index != ThemeColorSlot.entries.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }
                }

                // 4. Layout & Accessibility Polish
                ThemeSectionLabel("見た目・レイアウト微調整")
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        SliderLabelRow("カードの角丸", "${themeConfig.cardCornerRadiusDp} dp")
                        Slider(
                            value = themeConfig.cardCornerRadiusDp.toFloat(),
                            onValueChange = {
                                onUpdateTheme(themeConfig.copy(cardCornerRadiusDp = it.roundToInt().coerceIn(0, 24)))
                            },
                            valueRange = 0f..24f
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        SliderLabelRow("グリッドの余白", "${themeConfig.gridSpacingDp} dp")
                        Slider(
                            value = themeConfig.gridSpacingDp.toFloat(),
                            onValueChange = {
                                onUpdateTheme(themeConfig.copy(gridSpacingDp = it.roundToInt().coerceIn(2, 18)))
                            },
                            valueRange = 2f..18f
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        SliderLabelRow("UI文字サイズ", "${(themeConfig.uiFontScale * 100f).roundToInt()}%")
                        Slider(
                            value = themeConfig.uiFontScale,
                            onValueChange = {
                                val snapped = (it * 20f).roundToInt() / 20f
                                onUpdateTheme(themeConfig.copy(uiFontScale = snapped.coerceIn(0.85f, 1.20f)))
                            },
                            valueRange = 0.85f..1.20f
                        )

                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        ToggleSettingRow(
                            title = "高コントラスト文字",
                            subtitle = "文字を純白/純黒に寄せて視認性を高めます",
                            checked = themeConfig.highContrastText,
                            onCheckedChange = { onUpdateTheme(themeConfig.copy(highContrastText = it)) }
                        )
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        ToggleSettingRow(
                            title = "アクセント上の文字色を自動最適化",
                            subtitle = "ボタン背景の明るさに応じて白/黒を自動選択",
                            checked = themeConfig.autoContrastOnAccent,
                            onCheckedChange = { onUpdateTheme(themeConfig.copy(autoContrastOnAccent = it)) }
                        )
                    }
                }

                // 5. Theme Code Share & Import
                ThemeSectionLabel("テーマコード共有・読み込み")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(themeConfig.toShareCode()))
                            onNotify("テーマコードをコピーしました")
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("theme_copy_code_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("コピー", fontSize = 13.sp)
                    }
                    Button(
                        onClick = {
                            importCodeInput = clipboard.getText()?.text.orEmpty()
                                .takeIf { it.startsWith("PXTHEME:") }
                                .orEmpty()
                            showImportDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("theme_import_code_button")
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("読み込み", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeLivePreviewCard(
    themeConfig: ThemeConfig,
    modifier: Modifier = Modifier
) {
    val radius = themeConfig.cardCornerRadiusDp.dp
    val spacing = (themeConfig.gridSpacingDp * 0.7f).coerceAtLeast(3f).dp

    Surface(
        shape = RoundedCornerShape(radius.coerceAtLeast(8.dp)),
        color = MaterialTheme.colorScheme.background,
        tonalElevation = 2.dp,
        modifier = modifier.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
            shape = RoundedCornerShape(radius.coerceAtLeast(8.dp))
        )
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // Mini header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PxEsora プレビュー",
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = if (themeConfig.useDynamicColor) "Material You" else themeConfig.activePreset.name,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Mini artwork cards showing corner radius & spacing live
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                modifier = Modifier.fillMaxWidth()
            ) {
                MiniPreviewIllustCard(
                    title = "蒼い空の記憶",
                    author = "Demo Artist",
                    badgeText = "★ 2,480",
                    radiusDp = radius,
                    accentBrush = Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.secondary
                        )
                    ),
                    modifier = Modifier.weight(1f)
                )
                MiniPreviewIllustCard(
                    title = "夕暮れサイダー",
                    author = "Color Lab",
                    badgeText = "うごイラ",
                    radiusDp = radius,
                    accentBrush = Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.tertiary,
                            MaterialTheme.colorScheme.primaryContainer
                        )
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MiniPreviewIllustCard(
    title: String,
    author: String,
    badgeText: String,
    radiusDp: androidx.compose.ui.unit.Dp,
    accentBrush: Brush,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(radiusDp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(accentBrush)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = Color.White,
                        fontSize = 9.sp,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .size(16.dp)
                )
            }
            Column(modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)) {
                Text(
                    text = title,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = author,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ThemeSectionLabel(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun SliderLabelRow(label: String, valueText: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
