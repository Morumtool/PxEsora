package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import coil.compose.AsyncImage
import com.example.data.model.AiFilter
import com.example.data.model.AppSettings
import com.example.data.model.BookmarkToastMode
import com.example.data.model.FilterOptions
import com.example.data.model.ImageQuality
import com.example.data.model.PixivUser
import com.example.data.model.SaveFilenameFormat
import com.example.data.model.AccountProfileStats
import com.example.data.model.SearchMode
import com.example.data.model.SearchTarget
import com.example.data.model.SortOrder
import com.example.data.model.StartTabOption
import com.example.ui.theme.PixivBlue
import com.example.ui.theme.PixivCyan
import java.util.Locale

@OptIn(ExperimentalCoilApi::class)
@Composable
fun ProfileScreen(
    currentUser: PixivUser?,
    accountStats: AccountProfileStats?,
    followingCount: Int,
    accountHistoryCount: Int,
    mutedUsersCount: Int,
    mutedTagsCount: Int,
    historyCount: Int,
    searchHistoryCount: Int,
    filterOptions: FilterOptions,
    appSettings: AppSettings,
    onOpenLoginDialog: () -> Unit,
    onOpenMyWorks: () -> Unit,
    onOpenFollowing: () -> Unit,
    onSyncAccountData: () -> Unit,
    onOpenMuteManager: () -> Unit,
    onOpenHistory: () -> Unit,
    onRandomIllust: () -> Unit,
    onUpdateFilter: (FilterOptions) -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onClearHistory: () -> Unit,
    onClearSearchHistory: () -> Unit,
    onClearImageCache: () -> Unit,
    onResetAllSettings: () -> Unit
) {
    val context = LocalContext.current
    var showResetDialog by remember { mutableStateOf(false) }
    var cacheSizeLabel by remember { mutableStateOf("計測中...") }

    LaunchedEffect(Unit) {
        val bytes = Coil.imageLoader(context).diskCache?.size ?: 0L
        cacheSizeLabel = String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("すべての設定をリセットしますか？") },
            text = { Text("セーフモード、AI表示、画質、ブックマーク保護などの設定が初期値に戻ります（ログイン状態と履歴は保持されます）。") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetAllSettings()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("リセット")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("キャンセル") }
            }
        )
    }

    // No extra statusBarsPadding here — MainActivity Scaffold already handles status bar insets!
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 92.dp)
    ) {
        // Title
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Text(
                text = "マイページ & 設定",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        // User Profile Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (currentUser?.avatarUrl?.isNotEmpty() == true && !currentUser.isGuest) {
                        AsyncImage(
                            model = currentUser.avatarUrl,
                            contentDescription = currentUser.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = "ゲスト",
                            tint = PixivBlue,
                            modifier = Modifier.size(56.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = currentUser?.name ?: "ゲスト",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (currentUser?.isPremium == true) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = PixivBlue.copy(alpha = 0.15f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Default.Star, contentDescription = null, tint = PixivBlue, modifier = Modifier.size(10.dp))
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text("PREMIUM", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = PixivBlue)
                                    }
                                }
                            }
                        }
                        Text(
                            text = if (currentUser?.isGuest == true) "未ログイン（設定は端末に自動保存）" else "@${currentUser?.account} • ID:${currentUser?.id}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = onOpenLoginDialog,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (currentUser?.isGuest == true) PixivBlue else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("profile_login_button")
                ) {
                    Text(
                        text = if (currentUser?.isGuest == true) "ログイン" else "アカウント",
                        fontWeight = FontWeight.Bold,
                        color = if (currentUser?.isGuest == true) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Real account stats synced from v1/user/detail
            if (currentUser != null && !currentUser.isGuest && accountStats != null) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { onOpenMyWorks() }
                    ) {
                        Text("${accountStats.totalIllusts + accountStats.totalManga}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = PixivBlue)
                        Text("投稿作品", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { onOpenFollowing() }
                    ) {
                        Text("${accountStats.totalFollowUsers}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = PixivBlue)
                        Text("フォロー中", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${accountStats.totalPublicBookmarks}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = PixivBlue)
                        Text("公開ブクマ", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Section 1: Account Sync & Quick Management
        SectionHeader("アカウント連携 & 管理")
        SettingsCard {
            if (currentUser != null && !currentUser.isGuest) {
                SettingMenuRow(
                    icon = Icons.Default.Sync,
                    title = "アカウントデータを今すぐ同期",
                    subtitle = "履歴・ブックマーク・タグ・フォロー・ミュートを再取得",
                    onClick = onSyncAccountData
                )
                SettingDivider()
                SettingMenuRow(
                    icon = Icons.Default.PhotoLibrary,
                    title = "自分の投稿作品",
                    subtitle = if (accountStats != null) "イラスト${accountStats.totalIllusts} / マンガ${accountStats.totalManga}" else "あなたの作品一覧を表示",
                    onClick = onOpenMyWorks
                )
                SettingDivider()
                SettingMenuRow(
                    icon = Icons.Default.People,
                    title = "フォロー中ユーザー",
                    subtitle = "アカウントのフォロー一覧 (${accountStats?.totalFollowUsers ?: followingCount}人)",
                    onClick = onOpenFollowing
                )
                SettingDivider()
            }
            SettingMenuRow(
                icon = Icons.Default.History,
                title = "閲覧履歴 (グリッド表示)",
                subtitle = if (currentUser != null && !currentUser.isGuest) {
                    "pixiv同期: ${accountHistoryCount}件 / 端末履歴: ${historyCount}件"
                } else {
                    "端末履歴: ${historyCount}件 / 検索履歴: ${searchHistoryCount}件"
                },
                onClick = onOpenHistory
            )
            SettingDivider()
            SettingMenuRow(
                icon = Icons.Default.Block,
                title = "非表示・ミュート管理 (無制限)",
                subtitle = "ユーザー: ${mutedUsersCount}人 / タグ: ${mutedTagsCount}件",
                badge = if (mutedUsersCount + mutedTagsCount > 0) "${mutedUsersCount + mutedTagsCount}" else null,
                badgeColor = MaterialTheme.colorScheme.error,
                onClick = onOpenMuteManager
            )
            SettingDivider()
            SettingMenuRow(
                icon = Icons.Default.Shuffle,
                title = "おまかせランダム表示",
                subtitle = "読み込み済み作品からランダムに1枚開きます",
                onClick = onRandomIllust
            )
        }

        // Section 2: Content & Safety (Persisted in DataStore!)
        SectionHeader("コンテンツ & 安全設定（再起動しても保持）")
        SettingsCard {
            SettingSwitchRow(
                icon = Icons.Default.Security,
                title = "セーフモード (R-18を非表示)",
                subtitle = "ONにするとR-18作品を自動除外します",
                checked = filterOptions.safeModeOnly,
                onCheckedChange = { onUpdateFilter(filterOptions.copy(safeModeOnly = it)) }
            )
            SettingDivider()
            SettingSwitchRow(
                icon = Icons.Default.SmartToy,
                title = "AI生成作品を自動除外",
                subtitle = "フィードや検索結果からAI作品を隠します",
                checked = filterOptions.aiFilter == AiFilter.HIDE_AI,
                onCheckedChange = {
                    val next = if (it) AiFilter.HIDE_AI else AiFilter.ALL
                    onUpdateFilter(filterOptions.copy(aiFilter = next))
                }
            )
            SettingDivider()
            SettingChipsRow(
                icon = Icons.Default.Sort,
                title = "デフォルトの並び順",
                options = listOf(
                    SortOrder.POPULARITY_BOOKMARKS to "人気順",
                    SortOrder.NEWEST to "新着順",
                    SortOrder.BOOKMARK_RATE to "ブクマ率",
                    SortOrder.OLDEST to "古い順"
                ),
                selected = filterOptions.sortOrder,
                onSelected = { onUpdateFilter(filterOptions.copy(sortOrder = it)) }
            )
        }

        // Section 3: Bookmark Protection & Notifications
        SectionHeader("ブックマーク保護 & 通知")
        SettingsCard {
            SettingSwitchRow(
                icon = Icons.Default.Shield,
                title = "連続ブックマーク保護",
                subtitle = "送信間隔を自動調整し、一時的な制限・ブロックを防止します",
                checked = appSettings.bookmarkRateLimitProtection,
                onCheckedChange = { onUpdateSettings(appSettings.copy(bookmarkRateLimitProtection = it)) }
            )
            SettingDivider()
            SettingChipsRow(
                icon = Icons.Default.NotificationsOff,
                title = "ブックマーク通知の表示",
                options = BookmarkToastMode.values().map { it to it.label },
                selected = appSettings.bookmarkToastMode,
                onSelected = { onUpdateSettings(appSettings.copy(bookmarkToastMode = it)) }
            )
            SettingDivider()
            SettingSwitchRow(
                icon = Icons.Default.Lock,
                title = "ワンタップで非公開ブックマーク",
                subtitle = "ONにすると通常タップが非公開ブクマになります",
                checked = appSettings.defaultPrivateBookmark,
                onCheckedChange = { onUpdateSettings(appSettings.copy(defaultPrivateBookmark = it)) }
            )
            SettingDivider()
            SettingSwitchRow(
                icon = Icons.Default.Block,
                title = "ブクマ一覧にもミュートを適用",
                subtitle = "非表示にした作者の作品をブクマ内から隠します",
                checked = appSettings.autoHideMutedInBookmarks,
                onCheckedChange = { onUpdateSettings(appSettings.copy(autoHideMutedInBookmarks = it)) }
            )
        }

        // Section 4: Display & Search Customization
        SectionHeader("表示 & 検索カスタマイズ")
        SettingsCard {
            SettingChipsRow(
                icon = Icons.Default.HighQuality,
                title = "画像表示画質",
                options = ImageQuality.values().map { it to it.label },
                selected = appSettings.imageQuality,
                onSelected = { onUpdateSettings(appSettings.copy(imageQuality = it)) }
            )
            SettingDivider()
            SettingChipsRow(
                icon = Icons.Default.GridView,
                title = "一覧のグリッド列数",
                options = listOf(2 to "2列 (標準)", 3 to "3列 (コンパクト)"),
                selected = appSettings.gridColumns,
                onSelected = { onUpdateSettings(appSettings.copy(gridColumns = it)) }
            )
            SettingDivider()
            SettingSwitchRow(
                icon = Icons.Default.Visibility,
                title = "カードにタイトル・絵師・★数を表示",
                subtitle = "OFFにすると画像だけのギャラリー風になります",
                checked = appSettings.showCardMetadata,
                onCheckedChange = { onUpdateSettings(appSettings.copy(showCardMetadata = it)) }
            )
            SettingDivider()
            SettingSwitchRow(
                icon = Icons.Default.Vibration,
                title = "操作時のバイブレーション",
                subtitle = "ブクマ・長押し時に軽い触覚フィードバックを返します",
                checked = appSettings.hapticFeedback,
                onCheckedChange = { onUpdateSettings(appSettings.copy(hapticFeedback = it)) }
            )
            SettingDivider()
            SettingChipsRow(
                icon = Icons.Default.Home,
                title = "起動時に開く画面",
                options = StartTabOption.values().map { it to it.label },
                selected = appSettings.startTab,
                onSelected = { onUpdateSettings(appSettings.copy(startTab = it)) }
            )
            SettingDivider()
            SettingChipsRow(
                icon = Icons.Default.Search,
                title = "デフォルトの検索モード",
                options = SearchMode.values().map { it to it.label },
                selected = appSettings.defaultSearchMode,
                onSelected = { onUpdateSettings(appSettings.copy(defaultSearchMode = it)) }
            )
            SettingDivider()
            SettingChipsRow(
                icon = Icons.Default.Search,
                title = "デフォルトの検索対象",
                options = SearchTarget.values().map { it to it.label },
                selected = appSettings.defaultSearchTarget,
                onSelected = { onUpdateSettings(appSettings.copy(defaultSearchTarget = it)) }
            )
            SettingDivider()
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("人気順集計で読み込むページ数", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${appSettings.deepSearchPages}ページ (約${appSettings.deepSearchPages * 30}件)",
                        fontSize = 12.sp,
                        color = PixivBlue,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = appSettings.deepSearchPages.toFloat(),
                    onValueChange = { onUpdateSettings(appSettings.copy(deepSearchPages = it.toInt().coerceIn(1, 6))) },
                    valueRange = 1f..6f,
                    steps = 4,
                    colors = SliderDefaults.colors(thumbColor = PixivBlue, activeTrackColor = PixivBlue)
                )
            }
        }

        // Section 5: Storage & Downloads
        SectionHeader("保存・キャッシュ・リセット")
        SettingsCard {
            SettingChipsRow(
                icon = Icons.Default.Folder,
                title = "保存ファイル名フォーマット",
                options = SaveFilenameFormat.values().map { it to it.label },
                selected = appSettings.saveFilenameFormat,
                onSelected = { onUpdateSettings(appSettings.copy(saveFilenameFormat = it)) }
            )
            SettingDivider()
            SettingMenuRow(
                icon = Icons.Default.DeleteSweep,
                title = "画像キャッシュを削除",
                subtitle = "保存先: Pictures/PxEsora • 現在のキャッシュ: $cacheSizeLabel",
                onClick = {
                    onClearImageCache()
                    cacheSizeLabel = "0.0 MB"
                }
            )
            SettingDivider()
            SettingMenuRow(
                icon = Icons.Default.History,
                title = "閲覧履歴をクリア",
                subtitle = "現在の履歴: ${historyCount}件",
                onClick = onClearHistory
            )
            SettingDivider()
            SettingMenuRow(
                icon = Icons.Default.Search,
                title = "検索履歴をクリア",
                subtitle = "現在の検索履歴: ${searchHistoryCount}件",
                onClick = onClearSearchHistory
            )
            SettingDivider()
            SettingMenuRow(
                icon = Icons.Default.RestartAlt,
                title = "すべての設定を初期値に戻す",
                subtitle = "設定のみリセットします（ログイン・ミュートは保持）",
                onClick = { showResetDialog = true }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // App Info Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = PixivCyan.copy(alpha = 0.08f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(Icons.Default.Info, contentDescription = null, tint = PixivCyan)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "PxEsora について",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = PixivBlue
                    )
                    Text(
                        text = "Version 1.2.0 • 非公式pixivサードパーティクライアント\n設定永続化・タグ補完・ID/ユーザー検索・注目のタグ・マンガタブ・連続ブックマーク保護・全画面ビューアーを搭載。",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
    ) {
        Column { content() }
    }
}

@Composable
private fun SettingDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

@Composable
private fun SettingMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String? = null,
    badgeColor: Color = PixivBlue,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (badge != null) {
                Badge(containerColor = badgeColor) { Text(badge) }
                Spacer(modifier = Modifier.width(6.dp))
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
private fun SettingSwitchRow(
    icon: ImageVector,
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
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = PixivBlue)
        )
    }
}

@Composable
private fun <T> SettingChipsRow(
    icon: ImageVector,
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelected: (T) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelected(value) },
                    label = { Text(label, fontSize = 11.sp, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PixivBlue,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
    }
}
