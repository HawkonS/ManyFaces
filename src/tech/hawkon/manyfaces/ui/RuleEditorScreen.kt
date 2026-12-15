package tech.hawkon.manyfaces.ui

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import tech.hawkon.manyfaces.IconUtils
import tech.hawkon.manyfaces.R
import tech.hawkon.manyfaces.RelayNotificationBuilder
import tech.hawkon.manyfaces.Rule

@Composable
internal fun RuleEditorScreen(
    draft: RuleDraft,
    onPickSource: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val logoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            try {
                val stem = draft.id + "_" + System.currentTimeMillis()
                draft.logoPath = IconUtils.importLogo(context, uri, stem)
                toast(context, "已选择 LOGO")
            } catch (t: Throwable) {
                toast(context, "读取图片失败：${t.message ?: "未知错误"}")
            }
        }
    }

    val soundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data ?: return@rememberLauncherForActivityResult
            val picked = if (Build.VERSION.SDK_INT >= 33) {
                data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            draft.soundUri = when {
                picked == null -> ""
                picked == Settings.System.DEFAULT_NOTIFICATION_URI ->
                    RelayNotificationBuilder.SOUND_DEFAULT
                else -> picked.toString()
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        SettingsGroup("监听来源") {
            SettingsCard {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (draft.sourcePkg.isBlank()) {
                        Text(
                            "尚未选择要监听的 App",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            draft.sourceLabel.ifBlank { draft.sourcePkg },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            draft.sourcePkg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onPickSource,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                        Text(
                            if (draft.sourcePkg.isBlank()) " 选择要监听的 App" else " 更换要监听的 App",
                        )
                    }
                }
            }
        }

        SettingsGroup("显示身份") {
            SettingsCard {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    OutlinedTextField(
                        value = draft.aliasName,
                        onValueChange = { draft.aliasName = it.take(24) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("通知里显示的名称") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        RuleLogoPreview(draft.logoPath)
                        Column(Modifier.weight(1f)) {
                            Text(
                                "通知 LOGO",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                "从图片导入，会同时生成状态栏小图标",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { logoLauncher.launch(arrayOf("image/*")) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Outlined.Image, null, Modifier.size(18.dp))
                            Text(" 选择 LOGO")
                        }
                        TextButton(
                            onClick = { draft.logoPath = "" },
                            enabled = draft.logoPath.isNotEmpty(),
                        ) { Text("恢复默认") }
                    }
                }
            }
        }

        SettingsGroup("提醒方式") {
            SettingsCard {
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        "提示音",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        RelayNotificationBuilder.describeSound(context, draft.soundUri),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { soundLauncher.launch(ringtonePickerIntent(context, draft.soundUri)) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) { Text("选择提示音") }
                        TextButton(onClick = {
                            if (draft.soundUri.isEmpty()) {
                                toast(context, "当前提示音是静音")
                            } else {
                                val uri = RelayNotificationBuilder.resolveSoundUri(context, draft.soundUri)
                                if (uri == null) {
                                    toast(context, "无法解析当前提示音")
                                } else {
                                    try {
                                        RingtoneManager(context).stopPreviousRingtone()
                                        val tone = RingtoneManager.getRingtone(context, uri)
                                        if (tone == null) toast(context, "无法播放这个提示音")
                                        else tone.play()
                                    } catch (t: Throwable) {
                                        toast(context, "试听失败：${t.message ?: "未知错误"}")
                                    }
                                }
                            }
                        }) { Text("试听") }
                        if (draft.soundUri.isNotEmpty()) {
                            TextButton(onClick = { draft.soundUri = "" }) { Text("静音") }
                        }
                    }
                    HorizontalDivider(
                        Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f),
                    )
                    ToggleRow(
                        title = "振动",
                        detail = "收到千面通知时振动",
                        checked = draft.vibrate,
                        onCheckedChange = { draft.vibrate = it },
                    )
                }
            }
        }

        SettingsGroup("更多选项") {
            SettingsCard {
                ToggleRow(
                    title = "只转发消息类通知",
                    detail = "关闭后转发该 App 所有可清除且带文字的通知",
                    checked = draft.onlyMessage,
                    onCheckedChange = { draft.onlyMessage = it },
                )
                HorizontalDivider(
                    Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f),
                )
                ToggleRow(
                    title = "替换标题/正文中的原 App 名",
                    detail = "把来源 App 的名称替换成上面的显示名称",
                    checked = draft.scrubSourceName,
                    onCheckedChange = { draft.scrubSourceName = it },
                )
            }
        }

        if (draft.original != null) {
            TextButton(
                onClick = { showDeleteConfirm = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("删除这条规则", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除这条规则") },
            text = {
                Text(
                    "删除后，来自「${draft.sourceLabel.ifBlank { draft.sourcePkg }}」的新通知将恢复原样显示。",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun RuleLogoPreview(logoPath: String) {
    val context = LocalContext.current
    val bitmap = remember(logoPath) {
        if (logoPath.isBlank()) null
        else {
            val temp = Rule().apply { this.logoPath = logoPath }
            runCatching { IconUtils.loadLogo(context, temp, 256) }.getOrNull()
        }
    }
    if (bitmap != null) {
        Image(
            bitmap.asImageBitmap(),
            contentDescription = "LOGO 预览",
            modifier = Modifier.size(58.dp).clip(RoundedCornerShape(16.dp)),
        )
    } else {
        Image(
            painterResource(R.drawable.ic_app_logo),
            contentDescription = "默认 LOGO",
            modifier = Modifier.size(58.dp).clip(RoundedCornerShape(16.dp)),
        )
    }
}

private fun ringtonePickerIntent(context: android.content.Context, soundUri: String): Intent {
    return Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "选择提示音")
        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
        putExtra(
            RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI,
            Settings.System.DEFAULT_NOTIFICATION_URI,
        )
        val existing = RelayNotificationBuilder.resolveSoundUri(context, soundUri)
        if (existing != null) {
            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existing)
        }
    }
}
