package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppSettings
import com.example.data.model.Author
import com.example.data.model.FilterOptions
import com.example.data.model.Illust
import com.example.data.model.RankingMode
import com.example.data.model.RegionFilter
import com.example.ui.components.IllustCard
import com.example.ui.theme.LocalPxThemeExtras
import com.example.ui.theme.PixivBlue
import com.example.ui.theme.PixivGold
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RankingScreen(
    illusts: List<Illust>,
    selectedMode: RankingMode,
    isLoading: Boolean,
    isDemo: Boolean,
    filterOptions: FilterOptions,
    appSettings: AppSettings,
    onSelectMode: (RankingMode) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenFilter: () -> Unit,
    onSelectIllust: (Illust) -> Unit,
    onBookmarkToggle: (Illust) -> Unit,
    onMuteAuthor: (Author) -> Unit,
    onDownload: (Illust) -> Unit,
    onMuteIllust: ((Illust) -> Unit)? = null,
    onReduceAuthorFrequency: ((Author) -> Unit)? = null,
    onOpenAuthor: ((Author) -> Unit)? = null,
    visitedIllustIds: Set<Long> = emptySet(),
    onBookmarkWithTags: ((Illust) -> Unit)? = null,
    selectedDate: String? = null,
    onSelectDate: (String?) -> Unit = {},
    onShiftDate: (Int) -> Unit = {},
    onSelectRegion: (RegionFilter) -> Unit = {}
) {
    val gridState = rememberLazyStaggeredGridState()
    val coroutineScope = rememberCoroutineScope()
    var showDatePicker by remember { mutableStateOf(false) }
    var showRegionMenu by remember { mutableStateOf(false) }

    val showScrollToTop by remember {
        derivedStateOf { gridState.firstVisibleItemIndex >= 6 }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 4
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = PixivGold,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "ランキング",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    val dateSuffix = selectedDate?.let { " • ${it.replace("-", "/")}" } ?: ""
                    Text(
                        text = if (isDemo) "${selectedMode.displayName}${dateSuffix}（下に引いて再読込）" else "${selectedMode.displayName}$dateSuffix",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(onClick = onOpenFilter, modifier = Modifier.testTag("ranking_filter_button")) {
                BadgedBox(
                    badge = {
                        if (filterOptions.activeFilterCount > 0) {
                            Badge(containerColor = PixivBlue) {
                                Text(filterOptions.activeFilterCount.toString())
                            }
                        }
                    }
                ) {
                    Icon(
                        Icons.Default.FilterAlt,
                        contentDescription = "絞り込み",
                        tint = if (filterOptions.activeFilterCount > 0) PixivBlue else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val visibleModes = remember(filterOptions.safeModeOnly) {
                RankingMode.values().filter { !it.isR18Mode || !filterOptions.safeModeOnly }
            }
            visibleModes.forEach { mode ->
                val isSelected = selectedMode == mode
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectMode(mode) },
                    label = {
                        Text(
                            text = mode.displayName,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (mode.isR18Mode) Color(0xFFDC2626) else PixivBlue,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        // Historical Ranking Date Bar (タイムマシン)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp)
        ) {
            IconButton(
                onClick = { onShiftDate(-1) },
                modifier = Modifier.testTag("ranking_prev_day_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "前日のランキング"
                )
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (selectedDate != null) PixivBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { showDatePicker = true }
                    .testTag("ranking_date_picker_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = if (selectedDate != null) PixivBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = selectedDate?.replace("-", "/") ?: "最新ランキング (日付指定)",
                        fontSize = 12.sp,
                        fontWeight = if (selectedDate != null) FontWeight.Bold else FontWeight.Medium,
                        color = if (selectedDate != null) PixivBlue else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (selectedDate != null) {
                IconButton(
                    onClick = { onSelectDate(null) },
                    modifier = Modifier.testTag("ranking_reset_date_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "最新に戻す",
                        tint = PixivBlue
                    )
                }
            }

            IconButton(
                onClick = { onShiftDate(1) },
                enabled = selectedDate != null,
                modifier = Modifier.testTag("ranking_next_day_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "翌日のランキング"
                )
            }
        }

        if (showDatePicker) {
            val utcFmt = remember {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
            }
            val initialMillis = remember(selectedDate) {
                selectedDate?.let { runCatching { utcFmt.parse(it)?.time }.getOrNull() }
                    ?: System.currentTimeMillis()
            }
            val maxSelectableMillis = remember { System.currentTimeMillis() }
            val datePickerState = rememberDatePickerState(
                initialSelectedDateMillis = initialMillis,
                selectableDates = object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                        // Pixiv launch date: 2007-09-10 (1189382400000L) up to today
                        return utcTimeMillis in 1189382400000L..maxSelectableMillis
                    }
                }
            )
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val millis = datePickerState.selectedDateMillis
                            showDatePicker = false
                            if (millis != null) {
                                val picked = utcFmt.format(Date(millis))
                                val todayUtc = utcFmt.format(Date(maxSelectableMillis))
                                onSelectDate(if (picked >= todayUtc) null else picked)
                            }
                        }
                    ) {
                        Text("この日のランキングを見る", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    Row {
                        if (selectedDate != null) {
                            TextButton(
                                onClick = {
                                    showDatePicker = false
                                    onSelectDate(null)
                                }
                            ) {
                                Text("最新に戻す")
                            }
                        }
                        TextButton(onClick = { showDatePicker = false }) {
                            Text("キャンセル")
                        }
                    }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp)
        ) {
            Box {
                val isRegionActive = filterOptions.regionFilter != RegionFilter.ALL
                FilterChip(
                    selected = isRegionActive,
                    onClick = { showRegionMenu = true },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (isRegionActive) "地域: ${filterOptions.regionFilter.shortLabel}" else "全地域",
                            fontSize = 11.sp
                        )
                    },
                    modifier = Modifier.testTag("ranking_region_filter_chip"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PixivBlue,
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White,
                        selectedTrailingIconColor = Color.White
                    )
                )
                DropdownMenu(
                    expanded = showRegionMenu,
                    onDismissRequest = { showRegionMenu = false }
                ) {
                    RegionFilter.values().forEach { region ->
                        DropdownMenuItem(
                            text = { Text(region.label, fontSize = 13.sp) },
                            leadingIcon = {
                                if (filterOptions.regionFilter == region) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = PixivBlue)
                                } else {
                                    Icon(Icons.Default.Public, contentDescription = null)
                                }
                            },
                            onClick = {
                                showRegionMenu = false
                                onSelectRegion(region)
                            },
                            modifier = Modifier.testTag("ranking_region_option_${region.name.lowercase()}")
                        )
                    }
                }
            }
            if (!filterOptions.safeModeOnly) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFDC2626).copy(alpha = 0.14f),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onOpenFilter() }
                ) {
                    Text(
                        text = "R-18表示中",
                        fontSize = 10.sp,
                        color = Color(0xFFDC2626),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Box(modifier = Modifier.fillMaxSize()) {
            PullToRefreshBox(
                isRefreshing = isLoading,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                if (isLoading && illusts.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PixivBlue)
                    }
                } else {
                    LazyVerticalStaggeredGrid(
                        state = gridState,
                        columns = StaggeredGridCells.Fixed(appSettings.gridColumns.coerceIn(2, 3)),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 84.dp),
                        horizontalArrangement = Arrangement.spacedBy(LocalPxThemeExtras.current.gridSpacing),
                        verticalItemSpacing = LocalPxThemeExtras.current.gridSpacing,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(illusts, key = { _, illust -> illust.id }) { index, illust ->
                            Box {
                                IllustCard(
                                    illust = illust,
                                    showMetadata = appSettings.showCardMetadata,
                                    imageQuality = appSettings.imageQuality,
                                    hapticEnabled = appSettings.hapticFeedback,
                                    isVisited = appSettings.showVisitedBadge && visitedIllustIds.contains(illust.id),
                                    onClick = { onSelectIllust(illust) },
                                    onBookmarkToggle = { onBookmarkToggle(illust) },
                                    onBookmarkWithTags = onBookmarkWithTags?.let { cb -> { cb(illust) } },
                                    onMuteAuthor = { onMuteAuthor(illust.author) },
                                    onMuteIllust = onMuteIllust?.let { cb -> { cb(illust) } },
                                    onReduceAuthorFrequency = onReduceAuthorFrequency?.let { cb -> { cb(illust.author) } },
                                    onOpenAuthor = onOpenAuthor?.let { cb -> { cb(illust.author) } },
                                    onDownload = { onDownload(illust) }
                                )

                                val rank = index + 1
                                val badgeColor = when (rank) {
                                    1 -> PixivGold
                                    2 -> Color(0xFFB0B8C1)
                                    3 -> Color(0xFFCD7F32)
                                    else -> Color.Black.copy(alpha = 0.65f)
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = badgeColor,
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .size(24.dp)
                                        .align(Alignment.TopStart)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "$rank",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showScrollToTop) {
                SmallFloatingActionButton(
                    onClick = {
                        coroutineScope.launch {
                            gridState.animateScrollToItem(0)
                        }
                    },
                    containerColor = PixivBlue,
                    contentColor = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 16.dp)
                        .testTag("ranking_scroll_top_fab")
                ) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "先頭に戻る")
                }
            }
        }
    }
}
