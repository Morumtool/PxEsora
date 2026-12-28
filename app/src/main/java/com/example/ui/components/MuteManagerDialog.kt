package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.local.MutedIllustEntity
import com.example.data.local.MutedTagEntity
import com.example.data.local.MutedUserEntity
import com.example.data.local.UserFrequencyWeightEntity
import com.example.data.model.Author
import com.example.ui.theme.PixivBlue

@Composable
fun MuteManagerDialog(
    mutedUsers: List<MutedUserEntity>,
    mutedTags: List<MutedTagEntity>,
    onDismiss: () -> Unit,
    onUnmuteUser: (Long) -> Unit,
    onUnmuteTag: (String) -> Unit,
    onAddMuteUser: (Author) -> Unit,
    onAddMuteTag: (String) -> Unit,
    onClearAllMutes: () -> Unit,
    mutedIllusts: List<MutedIllustEntity> = emptyList(),
    userFrequencyWeights: List<UserFrequencyWeightEntity> = emptyList(),
    onUnmuteIllust: (Long) -> Unit = {},
    onUpdateUserWeight: (Author, Int) -> Unit = { _, _ -> },
    onRemoveUserWeight: (Long) -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var inputUserName by remember { mutableStateOf("") }
    var inputTagName by remember { mutableStateOf("") }
    var showConfirmClearAll by remember { mutableStateOf(false) }
    var editingWeightTarget by remember { mutableStateOf<UserFrequencyWeightEntity?>(null) }

    editingWeightTarget?.let { entry ->
        FrequencyWeightSheet(
            author = Author(
                id = entry.userId,
                name = entry.userName,
                account = entry.userAccount,
                avatarUrl = entry.avatarUrl
            ),
            currentWeightPercent = entry.weightPercent,
            onApplyWeight = { weight ->
                onUpdateUserWeight(
                    Author(entry.userId, entry.userName, entry.userAccount, entry.avatarUrl),
                    weight
                )
            },
            onDismiss = { editingWeightTarget = null }
        )
    }

    if (showConfirmClearAll) {
        AlertDialog(
            onDismissRequest = { showConfirmClearAll = false },
            title = { Text("非表示リスト・頻度設定をクリア") },
            text = { Text("登録されているすべての非表示ユーザー・タグ・作品・出現頻度設定を解除しますか？") },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmClearAll = false
                        onClearAllMutes()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("すべて解除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClearAll = false }) {
                    Text("キャンセル")
                }
            }
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .testTag("mute_manager_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "非表示・頻度管理",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "閉じる")
                    }
                }

                Text(
                    text = "無制限のミュート（ユーザー・タグ・作品）と、確率だけ下げる出現頻度調整を管理できます。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 0.dp) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("ユーザー (${mutedUsers.size})") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("タグ (${mutedTags.size})") }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("作品 (${mutedIllusts.size})") }
                    )
                    Tab(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        text = { Text("頻度 (${userFrequencyWeights.size})") }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (selectedTab) {
                    0 -> Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = inputUserName,
                                onValueChange = { inputUserName = it },
                                placeholder = { Text("作者名またはユーザーID", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val name = inputUserName.trim()
                                    if (name.isNotEmpty()) {
                                        val id = name.toLongOrNull() ?: (System.currentTimeMillis() % 1_000_000)
                                        onAddMuteUser(Author(id = id, name = name, account = name))
                                        inputUserName = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("追加")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (mutedUsers.isEmpty()) {
                            EmptyStateText("非表示にしたユーザーはいません。\n作品メニューや作者ページから追加できます。")
                        } else {
                            LazyColumn(modifier = Modifier.weight(1f)) {
                                items(mutedUsers, key = { it.userId }) { user ->
                                    MuteRowCard {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            AvatarOrIcon(user.avatarUrl, user.userName)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(user.userName, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("ID: ${user.userId}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                            }
                                        }
                                        OutlinedButton(onClick = { onUnmuteUser(user.userId) }) {
                                            Text("解除", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = inputTagName,
                                onValueChange = { inputTagName = it },
                                placeholder = { Text("非表示にしたいタグ名を入力", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val tag = inputTagName.trim()
                                    if (tag.isNotEmpty()) {
                                        onAddMuteTag(tag)
                                        inputTagName = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("追加")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (mutedTags.isEmpty()) {
                            EmptyStateText("非表示にしたタグはありません。\nタグ長押しから簡単に追加できます。")
                        } else {
                            LazyColumn(modifier = Modifier.weight(1f)) {
                                items(mutedTags, key = { it.tagName }) { tag ->
                                    MuteRowCard {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Default.Tag, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(tag.tagName, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        }
                                        OutlinedButton(onClick = { onUnmuteTag(tag.tagName) }) {
                                            Text("解除", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> Column(modifier = Modifier.weight(1f)) {
                        if (mutedIllusts.isEmpty()) {
                            EmptyStateText("個別に非表示にした作品はありません。\n作品のメニューから「この作品を非表示」を選べます。")
                        } else {
                            LazyColumn(modifier = Modifier.weight(1f)) {
                                items(mutedIllusts, key = { it.illustId }) { work ->
                                    MuteRowCard {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            if (work.thumbnailUrl.isNotEmpty()) {
                                                AsyncImage(
                                                    model = work.thumbnailUrl,
                                                    contentDescription = work.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                )
                                            } else {
                                                Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(28.dp))
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(work.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${work.authorName} • ID:${work.illustId}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        OutlinedButton(onClick = { onUnmuteIllust(work.illustId) }) {
                                            Text("解除", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> Column(modifier = Modifier.weight(1f)) {
                        if (userFrequencyWeights.isEmpty()) {
                            EmptyStateText("出現頻度を下げた作者はいません。\n作者ページや作品メニューの「出現頻度を減らす」から調整できます。")
                        } else {
                            LazyColumn(modifier = Modifier.weight(1f)) {
                                items(userFrequencyWeights, key = { it.userId }) { entry ->
                                    MuteRowCard {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            AvatarOrIcon(entry.avatarUrl, entry.userName)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(entry.userName, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    text = "表示確率: ${entry.weightPercent}%",
                                                    color = PixivBlue,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = { editingWeightTarget = entry }) {
                                                Icon(Icons.Default.Tune, contentDescription = "確率を変更", tint = PixivBlue)
                                            }
                                            TextButton(onClick = { onRemoveUserWeight(entry.userId) }) {
                                                Text("戻す", fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val hasAny = mutedUsers.isNotEmpty() || mutedTags.isNotEmpty() ||
                        mutedIllusts.isNotEmpty() || userFrequencyWeights.isNotEmpty()
                    if (hasAny) {
                        TextButton(
                            onClick = { showConfirmClearAll = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("すべて解除", fontSize = 12.sp)
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = PixivBlue)
                    ) {
                        Text("完了")
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStateText(message: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp, horizontal = 12.dp)
    ) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun MuteRowCard(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            content = content
        )
    }
}

@Composable
private fun AvatarOrIcon(avatarUrl: String, name: String) {
    if (avatarUrl.isNotEmpty()) {
        AsyncImage(
            model = avatarUrl,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
        )
    } else {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(34.dp)
        ) {
            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.padding(6.dp))
        }
    }
}
