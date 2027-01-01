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
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.data.backup.AutoBackupInfo
import com.example.data.model.AccountProfileStats
import com.example.data.model.AiFilter
import com.example.data.model.AppSettings
import com.example.data.model.BookmarkToastMode
import com.example.data.model.FilterOptions
import com.example.data.model.ImageQuality
import com.example.data.model.PixivUser
import com.example.data.model.SaveFilenameFormat
import com.example.data.model.SavedAccountSummary
import com.example.data.model.SearchMode
import com.example.data.model.SearchTarget
import com.example.data.model.SortOrder
import com.example.data.model.StartTabOption
import com.example.data.model.ThemeConfig
import com.example.data.model.ThemeMode
import com.example.data.update.GitHubUpdateChecker
import com.example.data.update.UpdateInfo
import com.example.ui.theme.PixivBlue
import com.example.ui.theme.PixivCyan
import com.example.util.ApkExporter
import java.text.SimpleDateFormat
import java.util.Date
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
    onResetAllSettings: () -> Unit,
    ugoiraCacheSizeBytes: Long = 0L,
    onClearUgoiraCache: () -> Unit = {},
    availableUpdate: UpdateInfo? = null,
    isCheckingUpdate: Boolean = false,
    lastUpdateStatus: String? = null,
    onCheckForUpdates: () -> Unit = {},
    onDownloadUpdate: (UpdateInfo) -> Unit = {},
    onOpenReleasesPage: (String) -> Unit = {},
    onExportApk: () -> Unit = {},
    onShareApk: () -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    autoBackupInfo: AutoBackupInfo? = null,
    onRunAutoBackupNow: () -> Unit = {},
    onRestoreAutoBackup: () -> Unit = {},
    themeConfig: ThemeConfig = ThemeConfig(),
    onUpdateThemeConfig: (ThemeConfig) -> Unit = {},
    onOpenThemeCustomizer: () -> Unit = {},
    savedAccounts: List<SavedAccountSummary> = emptyList(),
    isSwitchingAccount: Boolean = false,
    onSwitchAccount: (Long) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var showResetDialog by remember { mutableStateOf(false) }
    var showRestoreAutoBackupDialog by remember { mutableStateOf(false) }
    var showRepoDialog by remember { mutableStateOf(false) }
    var repoInput by remember(appSettings.githubRepo) { mutableStateOf(appSettings.githubRepo) }
    var cacheSizeLabel by remember { mutableStateOf("計測中...") }
    var ugoiraClearedLocal by remember { mutableStateOf(false) }
    var adbCopied by remember { mutableStateOf(false) }

    val autoBackupTimeLabel = remember(autoBackupInfo?.timestampMs, appSettings.lastAutoBackupAt) {
        val ts = autoBackupInfo?.timestampMs?.takeIf { it > 0L } ?: appSettings.lastAutoBackupAt
        if (ts <= 0L) {
            "まだ作成されていません"
        } else {
            SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.JAPAN).format(Date(ts))
        }
    }

    val apkInstallInfo = remember(context) { ApkExporter.getInstallInfo(context) }
    val apkSizeLabel = remember(apkInstallInfo) {
        val bytes = apkInstallInfo.totalSizeBytes
        if (bytes > 0L) String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0)) else "不明"
    }
    val exportFileName = remember(context) {
        ApkExporter.defaultExportFileName(context, BuildConfig.VERSION_NAME)
    }
    val adbInstallCommand = remember(context) {
        ApkExporter.buildAdbInstallCommand(context)
    }
    val ugoiraCacheLabel = remember(ugoiraCacheSizeBytes, ugoiraClearedLocal) {
        val bytes = if (ugoiraClearedLocal) 0L else ugoiraCacheSizeBytes
        String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
    val lastCheckedLabel = remember(appSettings.lastUpdateCheckAt) {
        if (appSettings.lastUpdateCheckAt <= 0L) {
            "未確認"
        } else {
            SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.JAPAN)
                .format(Date(appSettings.lastUpdateCheckAt))
        }
    }

    LaunchedEffect(Unit) {
        val bytes = Coil.imageLoader(context).diskCache?.size ?: 0L
        cacheSizeLabel = String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    if (showRepoDialog) {
        AlertDialog(
            onDismissRequest = { showRepoDialog = false },
            title = { Text("GitHubリポジトリ設定") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "「owner/repo」またはGitHub URLを入力してください。Releasesの最新.apkを参照します。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        label = { Text("リポジトリ") },
                        placeholder = { Text("例: morumtool/PxEsora") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_repo_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val normalized = GitHubUpdateChecker.normalizeRepoPath(repoInput)
                        val saved = if (normalized.isNotEmpty()) normalized else repoInput.trim()
                        onUpdateSettings(
                            appSettings.copy(
                                githubRepo = saved,
                                dismissedVersionTag = ""
                            )
                        )
                        showRepoDialog = false
                    },
                    modifier = Modifier.testTag("github_repo_save_button")
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRepoDialog = false }) { Text("キャンセル") }
            }
        )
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

    if (showRestoreAutoBackupDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreAutoBackupDialog = false },
            title = { Text("自動バックアップから復元しますか？") },
            text = {
                val infoText = autoBackupInfo?.let {
                    "\n\n保存日時: $autoBackupTimeLabel\n内容: ${it.summaryText}"
                } ?: ""
                Text("最後に自動保存されたフィルター・設定・テーマ・ミュート・頻度調整を適用します。$infoText")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRestoreAutoBackupDialog = false
                        onRestoreAutoBackup()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PixivBlue),
                    modifier = Modifier.testTag("confirm_restore_auto_backup_button")
                ) {
                    Text("復元する")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreAutoBackupDialog = false }) { Text("キャンセル") }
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
                    if (!currentUser?.avatarUrl.isNullOrEmpty()) {
                        AsyncImage(
                            model = currentUser?.avatarUrl,
                            contentDescription = currentUser?.name ?: "アカウント",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = "アカウント",
                            tint = PixivBlue,
                            modifier = Modifier.size(56.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = currentUser?.name ?: "Pixivアカウント",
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
                            text = "@${currentUser?.account.orEmpty()} • ID:${currentUser?.id ?: 0L}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = onOpenLoginDialog,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("profile_login_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = null,
                        tint = PixivBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (savedAccounts.size >= 2) "切替 (${savedAccounts.size})" else "アカウント",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (savedAccounts.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                        .testTag("profile_account_switcher_row")
                ) {
                    savedAccounts.forEach { acc ->
                        val isActive = acc.isActive || acc.user.id == currentUser?.id
                        FilterChip(
                            selected = isActive,
                            enabled = !isSwitchingAccount,
                            onClick = {
                                if (!isActive) onSwitchAccount(acc.user.id)
                            },
                            leadingIcon = {
                                if (acc.user.avatarUrl.isNotEmpty()) {
                                    AsyncImage(
                                        model = acc.user.avatarUrl,
                                        contentDescription = acc.user.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.AccountCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = acc.user.name.ifBlank { "@${acc.user.account}" },
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PixivBlue,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("profile_switch_account_${acc.user.id}")
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = onOpenLoginDialog,
                        leadingIcon = {
                            Icon(
                                Icons.Default.PersonAdd,
                                contentDescription = null,
                                tint = PixivBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("追加・管理", fontSize = 11.sp) },
                        modifier = Modifier.testTag("profile_add_account_chip")
                    )
                }
            }

            // Real account stats synced from v1/user/detail
            if (currentUser != null && accountStats != null) {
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
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onOpenMyWorks() }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("${accountStats.totalIllusts + accountStats.totalManga}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = PixivBlue)
                        Text("投稿作品", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onOpenFollowing() }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("${accountStats.totalFollowUsers}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = PixivBlue)
                        Text("フォロー中", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("${accountStats.totalPublicBookmarks}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = PixivBlue)
                        Text("公開ブクマ", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Section 0: Theme & Color Customization
        SectionHeader("テーマ & 配色カスタマイズ")
        SettingsCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenThemeCustomizer() }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("open_theme_customizer_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Default.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "配色・角丸・余白・文字サイズを編集",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        val modeLabel = themeConfig.themeMode.label
                        val presetLabel = when {
                            themeConfig.useDynamicColor -> "Material You"
                            themeConfig.hasCustomOverrides -> "カスタム配色"
                            else -> themeConfig.activePreset.name
                        }
                        Text(
                            text = "$presetLabel • $modeLabel • 角丸${themeConfig.cardCornerRadiusDp}dp",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary))
                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary))
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForwardIos,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            SettingDivider()
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    val selected = themeConfig.themeMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdateThemeConfig(themeConfig.copy(themeMode = mode)) },
                        label = { Text(mode.label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }
        }

        // Section 1: Account Sync & Quick Management
        SectionHeader("アカウント連携 & 管理")
        SettingsCard {
            if (currentUser != null) {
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
                subtitle = "pixiv同期: ${accountHistoryCount}件 / 端末履歴: ${historyCount}件",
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
                icon = Icons.Default.History,
                title = "閲覧済み作品に「既読」マークを表示",
                subtitle = "閲覧履歴にある作品のカード左下に既読バッジを表示します",
                checked = appSettings.showVisitedBadge,
                onCheckedChange = { onUpdateSettings(appSettings.copy(showVisitedBadge = it)) }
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
                icon = Icons.Default.Movie,
                title = "うごイラキャッシュを削除",
                subtitle = "展開済みアニメーションフレーム • 現在: $ugoiraCacheLabel",
                onClick = {
                    onClearUgoiraCache()
                    ugoiraClearedLocal = true
                }
            )
            SettingDivider()
            SettingSwitchRow(
                icon = Icons.Default.Sync,
                title = "自動バックアップ (標準ON)",
                subtitle = if (appSettings.autoBackupEnabled) {
                    val detail = autoBackupInfo?.let { " • ${it.summaryText} (履歴${it.snapshotCount}世代)" } ?: ""
                    "最終保存: $autoBackupTimeLabel$detail"
                } else {
                    "オフ（変更時の自動保存を停止中）"
                },
                checked = appSettings.autoBackupEnabled,
                onCheckedChange = { onUpdateSettings(appSettings.copy(autoBackupEnabled = it)) },
                modifier = Modifier.testTag("auto_backup_switch")
            )
            SettingDivider()
            SettingMenuRow(
                icon = Icons.Default.Save,
                title = "自動バックアップを今すぐ実行",
                subtitle = if (autoBackupInfo?.hasPublicDownloadsCopy == true) {
                    "アプリ内 + Downloads/PxEsora にも最新スナップショットを保存"
                } else {
                    "最新のスナップショットを即時作成（最大5世代保持）"
                },
                onClick = onRunAutoBackupNow,
                modifier = Modifier.testTag("run_auto_backup_now_button")
            )
            SettingDivider()
            SettingMenuRow(
                icon = Icons.Default.RestartAlt,
                title = "最新の自動バックアップから復元",
                subtitle = autoBackupInfo?.let { "$autoBackupTimeLabel • ${it.summaryText}" } ?: "作成済みの自動バックアップがありません",
                onClick = { showRestoreAutoBackupDialog = true },
                modifier = Modifier.testTag("restore_auto_backup_button")
            )
            SettingDivider()
            SettingMenuRow(
                icon = Icons.Default.Upload,
                title = "設定・非表示リストを書き出し (JSON)",
                subtitle = "任意の場所へ手動でJSON保存（トークン除外）",
                onClick = onExportBackup
            )
            SettingDivider()
            SettingMenuRow(
                icon = Icons.Default.Download,
                title = "JSONファイルから復元",
                subtitle = "端末のJSONファイルを選択してインポート",
                onClick = onImportBackup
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

        // Section 6: APK Export & GitHub Auto-Update
        SectionHeader("配布 & 更新 (GitHub / APK)")
        SettingsCard {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = onExportApk,
                    colors = ButtonDefaults.buttonColors(containerColor = PixivBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_apk_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (apkInstallInfo.isSplitInstall) ".apks書き出し" else "APK書き出し",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onShareApk,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_apk_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (apkInstallInfo.isSplitInstall) ".apksを共有" else "APKを共有",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Text(
                text = "書き出し形式: $exportFileName ($apkSizeLabel)" +
                    if (apkInstallInfo.isSplitInstall) " • Split ${apkInstallInfo.entryList.size}ファイル" else " • 単体APK",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            )
            if (apkInstallInfo.isSplitInstall) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Split APK構成を検出しました",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "この端末はGoogle Play等からSplit APK構成で導入されています。単体インストール可能な .apk はGitHubへpushするとGitHub Actionsが自動でReleasesに生成します。端末から書き出す場合は全split入りの .apks (ZIP) 形式になります。",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                            lineHeight = 15.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(adbInstallCommand))
                                adbCopied = true
                            },
                            modifier = Modifier.testTag("copy_adb_install_multiple_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (adbCopied) "adb install-multiple コマンドをコピーしました" else "adb install-multiple コマンドをコピー",
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
            SettingDivider()
            SettingSwitchRow(
                icon = Icons.Default.SystemUpdate,
                title = "起動時に更新を自動確認",
                subtitle = "新バージョンがある時だけ控えめに通知します",
                checked = appSettings.autoUpdateCheckEnabled,
                onCheckedChange = { onUpdateSettings(appSettings.copy(autoUpdateCheckEnabled = it)) }
            )
            SettingDivider()
            SettingChipsRow(
                icon = Icons.Default.Sync,
                title = "自動確認の頻度",
                options = listOf(
                    24 to "毎日",
                    168 to "週1回",
                    0 to "手動のみ"
                ),
                selected = appSettings.updateCheckIntervalHours,
                onSelected = { onUpdateSettings(appSettings.copy(updateCheckIntervalHours = it)) }
            )
            SettingDivider()
            SettingMenuRow(
                icon = Icons.Default.Link,
                title = "GitHubリポジトリ設定",
                subtitle = appSettings.githubRepo.ifBlank { "未設定（例: morumtool/PxEsora）" },
                onClick = {
                    repoInput = appSettings.githubRepo
                    showRepoDialog = true
                }
            )
            SettingDivider()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isCheckingUpdate) { onCheckForUpdates() }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("check_updates_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(
                            color = PixivBlue,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            Icons.Default.CloudDownload,
                            contentDescription = null,
                            tint = PixivBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isCheckingUpdate) "更新を確認中..." else "今すぐ更新を確認",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PixivBlue
                        )
                        Text(
                            text = lastUpdateStatus ?: "最終確認: $lastCheckedLabel",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (availableUpdate != null) {
                    Badge(containerColor = PixivBlue) { Text(availableUpdate.tagName) }
                }
            }
            if (availableUpdate != null) {
                Surface(
                    color = PixivBlue.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "新バージョン ${availableUpdate.tagName}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = PixivBlue
                            )
                            Text(
                                text = "GitHubからAPKをダウンロードして更新",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { onDownloadUpdate(availableUpdate) },
                            colors = ButtonDefaults.buttonColors(containerColor = PixivBlue),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Text(if (availableUpdate.apkDownloadUrl != null) "今すぐ更新" else "開く", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // App Info & Diagnostics Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = PixivCyan.copy(alpha = 0.08f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                            text = "Version ${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE}) • 非公式pixivクライアント\nID: ${context.packageName} • APK: $apkSizeLabel",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )
                    }
                }
                val releasesUrl = GitHubUpdateChecker.buildReleasesPageUrl(appSettings.githubRepo)
                if (releasesUrl != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = { onOpenReleasesPage(releasesUrl) },
                        modifier = Modifier.testTag("open_github_releases_button")
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("GitHub Releasesを開く", fontSize = 12.sp)
                    }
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
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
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
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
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
