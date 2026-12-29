package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AiFilter
import com.example.data.model.AspectRatioFilter
import com.example.data.model.BookmarkStatusFilter
import com.example.data.model.FilterOptions
import com.example.data.model.IllustTypeFilter
import com.example.data.model.PageFilter
import com.example.data.model.RegionFilter
import com.example.data.model.SortOrder
import com.example.data.model.TimeRangeFilter
import com.example.data.network.MockIllustData
import com.example.ui.theme.PixivBlue
import com.example.ui.theme.PixivPink

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterBottomSheet(
    sheetState: SheetState,
    initialFilter: FilterOptions,
    onDismiss: () -> Unit,
    onApply: (FilterOptions) -> Unit
) {
    var sortOrder by remember { mutableStateOf(initialFilter.sortOrder) }
    var minBookmarks by remember { mutableIntStateOf(initialFilter.minBookmarks) }
    var minViews by remember { mutableIntStateOf(initialFilter.minViews) }
    var aspectRatio by remember { mutableStateOf(initialFilter.aspectRatio) }
    var illustType by remember { mutableStateOf(initialFilter.illustType) }
    var pageFilter by remember { mutableStateOf(initialFilter.pageFilter) }
    var aiFilter by remember { mutableStateOf(initialFilter.aiFilter) }
    var timeRange by remember { mutableStateOf(initialFilter.timeRange) }
    var bookmarkStatus by remember { mutableStateOf(initialFilter.bookmarkStatus) }
    var negativeTags by remember { mutableStateOf(initialFilter.negativeTags) }
    var safeModeOnly by remember { mutableStateOf(initialFilter.safeModeOnly) }
    var regionFilter by remember { mutableStateOf(initialFilter.regionFilter) }
    var strictRegionFilter by remember { mutableStateOf(initialFilter.strictRegionFilter) }
    var newNegativeTagInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("filter_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.FilterAlt,
                        contentDescription = null,
                        tint = PixivBlue,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "高度な絞り込み & 並び替え",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "閉じる")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 1. Sort Order Section
            SectionHeader(title = "並び替え順 (人気順・最新順)", icon = Icons.Default.Sort)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SortOrder.values().forEach { order ->
                    val isSelected = sortOrder == order
                    FilterChip(
                        selected = isSelected,
                        onClick = { sortOrder = order },
                        label = {
                            Text(
                                text = order.label,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PixivBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 2. Bookmark Count Threshold Section
            SectionHeader(title = "最低ブックマーク数 (人気絞り込み)", icon = Icons.Default.Star)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // "All" option
                FilterChip(
                    selected = minBookmarks == 0,
                    onClick = { minBookmarks = 0 },
                    label = { Text("指定なし (0+)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PixivBlue,
                        selectedLabelColor = Color.White
                    )
                )

                MockIllustData.bookmarkPresets.forEach { (threshold, label) ->
                    val isSelected = minBookmarks == threshold
                    FilterChip(
                        selected = isSelected,
                        onClick = { minBookmarks = threshold },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PixivBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 2b. Minimum Views Threshold Section
            SectionHeader(title = "最低閲覧数", icon = Icons.Default.Visibility)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    0 to "指定なし",
                    1000 to "1,000+",
                    5000 to "5,000+",
                    10000 to "1万+",
                    50000 to "5万+",
                    100000 to "10万+"
                ).forEach { (threshold, label) ->
                    FilterChip(
                        selected = minViews == threshold,
                        onClick = { minViews = threshold },
                        label = { Text(label) },
                        modifier = Modifier.testTag("filter_min_views_$threshold"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PixivBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 2c. Region / Language Sphere Filter Section
            SectionHeader(title = "地域・言語圏フィルター", icon = Icons.Default.Public)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                RegionFilter.values().forEach { region ->
                    val isSelected = regionFilter == region
                    FilterChip(
                        selected = isSelected,
                        onClick = { regionFilter = region },
                        label = {
                            Text(
                                text = region.label,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier.testTag("filter_region_${region.name.lowercase()}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PixivBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            if (regionFilter != RegionFilter.ALL) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "日本判定を厳密にする",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (strictRegionFilter) {
                                    "タイトル・説明文・作者名に日本語がある作品のみ日本と判定"
                                } else {
                                    "バランス判定（Skeb/FANBOXリンクや創作タグの日本絵師も保持）"
                                },
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = strictRegionFilter,
                            onCheckedChange = { strictRegionFilter = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = PixivBlue),
                            modifier = Modifier.testTag("filter_strict_region_switch")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 2d. Time Range Filter Section
            SectionHeader(title = "投稿期間", icon = Icons.Default.Schedule)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimeRangeFilter.values().forEach { range ->
                    FilterChip(
                        selected = timeRange == range,
                        onClick = { timeRange = range },
                        label = { Text(range.label) },
                        modifier = Modifier.testTag("filter_timerange_${range.name.lowercase()}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PixivBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 3. Aspect Ratio Section
            SectionHeader(title = "画像の縦横比")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AspectRatioFilter.values().forEach { ratio ->
                    FilterChip(
                        selected = aspectRatio == ratio,
                        onClick = { aspectRatio = ratio },
                        label = { Text(ratio.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PixivBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 4. Illust Type Section
            SectionHeader(title = "作品の種類 (イラスト/マンガ)")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IllustTypeFilter.values().forEach { type ->
                    FilterChip(
                        selected = illustType == type,
                        onClick = { illustType = type },
                        label = { Text(type.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PixivBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 5. Page Count Section
            SectionHeader(title = "ページ数 (単体/まとめ)")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PageFilter.values().forEach { pFilter ->
                    FilterChip(
                        selected = pageFilter == pFilter,
                        onClick = { pageFilter = pFilter },
                        label = { Text(pFilter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PixivBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 6. AI Generation Filter
            SectionHeader(title = "AI生成作品の表示")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AiFilter.values().forEach { aFilter ->
                    FilterChip(
                        selected = aiFilter == aFilter,
                        onClick = { aiFilter = aFilter },
                        label = { Text(aFilter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PixivBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 7. Bookmark Status Filter
            SectionHeader(title = "ブックマーク状態")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BookmarkStatusFilter.values().forEach { status ->
                    FilterChip(
                        selected = bookmarkStatus == status,
                        onClick = { bookmarkStatus = status },
                        label = { Text(status.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PixivBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 7b. Safe Mode (R-18)
            SectionHeader(title = "R-18 / セーフモード", icon = Icons.Default.Security)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (safeModeOnly) "セーフモード ON (R-18を非表示)" else "セーフモード OFF (R-18も表示)",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (safeModeOnly) "全年齢向けのみ表示します" else "おすすめ・ランキングにもR-18を含めます",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = safeModeOnly,
                        onCheckedChange = { safeModeOnly = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = PixivBlue),
                        modifier = Modifier.testTag("filter_safe_mode_switch")
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 8. Negative Tags (除外タグ)
            SectionHeader(title = "除外タグ (指定したタグを含む作品を非表示)")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = newNegativeTagInput,
                    onValueChange = { newNegativeTagInput = it },
                    placeholder = { Text("除外したいタグを入力", fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val clean = newNegativeTagInput.trim()
                        if (clean.isNotEmpty()) {
                            negativeTags = negativeTags + clean
                            newNegativeTagInput = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PixivBlue),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "追加")
                    Text("追加")
                }
            }

            if (negativeTags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    negativeTags.forEach { negTag ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                            ) {
                                Text(
                                    text = "除外: $negTag",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                IconButton(
                                    onClick = { negativeTags = negativeTags - negTag }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "削除",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Bottom Actions: Reset & Apply
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        sortOrder = SortOrder.POPULARITY_BOOKMARKS
                        minBookmarks = 0
                        minViews = 0
                        aspectRatio = AspectRatioFilter.ALL
                        illustType = IllustTypeFilter.ALL
                        pageFilter = PageFilter.ALL
                        aiFilter = AiFilter.HIDE_AI
                        timeRange = TimeRangeFilter.ALL
                        bookmarkStatus = BookmarkStatusFilter.ALL
                        negativeTags = emptySet()
                        regionFilter = RegionFilter.ALL
                        strictRegionFilter = false
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("リセット")
                }

                Button(
                    onClick = {
                        val newOptions = initialFilter.copy(
                            sortOrder = sortOrder,
                            minBookmarks = minBookmarks,
                            minViews = minViews,
                            aspectRatio = aspectRatio,
                            illustType = illustType,
                            pageFilter = pageFilter,
                            aiFilter = aiFilter,
                            timeRange = timeRange,
                            bookmarkStatus = bookmarkStatus,
                            negativeTags = negativeTags,
                            safeModeOnly = safeModeOnly,
                            regionFilter = regionFilter,
                            strictRegionFilter = strictRegionFilter
                        )
                        onApply(newOptions)
                    },
                    modifier = Modifier
                        .weight(2f)
                        .testTag("apply_filter_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = PixivBlue),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("適用して結果を見る", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
